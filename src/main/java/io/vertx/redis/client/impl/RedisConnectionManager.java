/*
 * Copyright 2019 Red Hat, Inc.
 * <p>
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License v1.0
 * and Apache License v2.0 which accompanies this distribution.
 * <p>
 * The Eclipse Public License is available at
 * http://www.eclipse.org/legal/epl-v10.html
 * <p>
 * The Apache License v2.0 is available at
 * http://www.opensource.org/licenses/apache2.0.php
 * <p>
 * You may elect to redistribute this code under either of these licenses.
 */
package io.vertx.redis.client.impl;

import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.core.Promise;
import io.vertx.core.ThreadingModel;
import io.vertx.core.internal.pool.ConnectResult;
import io.vertx.core.internal.pool.ConnectionPool;
import io.vertx.core.internal.pool.DefaultConnectionPool;
import io.vertx.core.internal.pool.Lease;
import io.vertx.core.internal.pool.PoolConnector;
import io.vertx.core.internal.pool.PoolWaiter;
import io.vertx.core.internal.resource.ManagedResource;
import io.vertx.core.internal.resource.ResourceManager;
import io.vertx.core.net.ConnectOptions;
import io.vertx.core.net.NetClientOptions;
import io.vertx.core.net.NetSocket;
import io.vertx.core.internal.net.NetClientInternal;
import io.vertx.core.internal.ContextInternal;
import io.vertx.core.internal.VertxInternal;
import io.vertx.core.internal.logging.Logger;
import io.vertx.core.internal.logging.LoggerFactory;
import io.vertx.core.spi.metrics.ClientMetrics;
import io.vertx.core.spi.metrics.PoolMetrics;
import io.vertx.core.spi.metrics.VertxMetrics;
import io.vertx.core.tracing.TracingPolicy;
import io.vertx.redis.client.Command;
import io.vertx.redis.client.PoolOptions;
import io.vertx.redis.client.RedisConnectOptions;
import io.vertx.redis.client.RedisConnection;
import io.vertx.redis.client.Request;
import io.vertx.redis.client.Response;
import io.vertx.redis.client.impl.types.ErrorType;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.function.Supplier;

public class RedisConnectionManager implements Function<RedisConnectionManager.ConnectionKey, RedisConnectionManager.RedisEndpoint> {

  private static final Logger LOG = LoggerFactory.getLogger(RedisConnectionManager.class);

  private static final Handler<Throwable> DEFAULT_EXCEPTION_HANDLER = t -> LOG.error("Unhandled Error", t);

  private final VertxInternal vertx;
  private final NetClientInternal netClient;
  private final PoolMetrics metrics;
  private final NetClientOptions tcpOptions;
  private final PoolOptions poolOptions;
  private final Supplier<Future<RedisConnectOptions>> connectOptions;
  private final TracingPolicy tracingPolicy;

  private final ResourceManager<ConnectionKey, RedisEndpoint> pooledConnectionManager;
  private long timerID;

  RedisConnectionManager(VertxInternal vertx, NetClientOptions tcpOptions, PoolOptions poolOptions, Supplier<Future<RedisConnectOptions>> connectOptions, TracingPolicy tracingPolicy) {
    this.vertx = vertx;
    this.tcpOptions = tcpOptions;
    this.poolOptions = poolOptions;
    this.connectOptions = connectOptions;
    this.tracingPolicy = tracingPolicy;
    VertxMetrics metricsSPI = this.vertx.metrics();
    metrics = metricsSPI != null ? metricsSPI.createPoolMetrics("redis", poolOptions.getName(), poolOptions.getMaxSize()) : null;
    this.netClient = (NetClientInternal) vertx.createNetClient(tcpOptions);
    this.pooledConnectionManager = new ResourceManager<>();
  }

  private RedisEndpoint connectionEndpointProvider(String connectionString, Request setup) {
    return new RedisEndpoint(vertx, netClient, tcpOptions, poolOptions, connectOptions, tracingPolicy, connectionString, setup);
  }

  synchronized void start() {
    // the refresh period is validated positive, a sub-millisecond period rounds up to the timer resolution
    long period = Math.max(1, poolOptions.getRefreshPeriod().toMillis());
    this.timerID = vertx.setTimer(period, id -> refresh(period));
  }

  private void refresh(long period) {
    synchronized (this) {
      if (timerID == -1) {
        // cancelled
        return;
      }
      timerID = vertx.setTimer(period, id -> refresh(period));
    }
    // the refresh performs the pool maintenance tasks: it evicts and closes the stale
    // connections and times out the expired connection acquisitions
    pooledConnectionManager.forEach(e -> ((RedisEndpoint) e).pool.refresh());
  }

  public static class ConnectionKey {
    private final String string;
    private final Request setup;

    ConnectionKey(String string, Request setup) {
      this.string = string;
      this.setup = setup;
    }

    @Override
    public boolean equals(Object o) {
      if (this == o) return true;
      if (o == null || getClass() != o.getClass()) return false;
      ConnectionKey that = (ConnectionKey) o;
      return Objects.equals(string, that.string) && Objects.equals(setup, that.setup);
    }

    @Override
    public int hashCode() {
      return Objects.hash(string, setup);
    }
  }

  static class RedisConnectionProvider implements PoolConnector<RedisConnectionInternal> {

    private final VertxInternal vertx;
    private final NetClientInternal netClient;
    private final RedisURI redisURI;
    private final Request setup;
    private final NetClientOptions netClientOptions;
    private final PoolOptions poolOptions;
    private final Supplier<Future<RedisConnectOptions>> options;
    private final TracingPolicy tracingPolicy;

    public RedisConnectionProvider(VertxInternal vertx, NetClientInternal netClient, NetClientOptions netClientOptions, PoolOptions poolOptions, Supplier<Future<RedisConnectOptions>> options, TracingPolicy tracingPolicy, String connectionString, Request setup) {
      this.vertx = vertx;
      this.netClient = netClient;
      this.netClientOptions = netClientOptions;
      this.poolOptions = poolOptions;
      this.options = options;
      this.tracingPolicy = tracingPolicy;
      this.redisURI = new RedisURI(connectionString);
      this.setup = setup;
    }

    public boolean isValid(RedisConnectionInternal conn) {
      // the connection checker the pool is built with owns the connection validity
      throw new UnsupportedOperationException();
    }

    @Override
    public void close(RedisConnectionInternal conn) {
      // on close we reset the default handlers
      conn.handler(null);
      conn.endHandler(null);
      conn.exceptionHandler(null);
      conn.forceClose();
    }

    @Override
    public Future<ConnectResult<RedisConnectionInternal>> connect(ContextInternal ctx, Listener listener) {
      // verify if we can make this connection
      final boolean netClientSsl = netClientOptions.isSsl();
      final boolean connectionStringSsl = redisURI.ssl();
      final boolean connectionStringInetSocket = redisURI.socketAddress().isInetSocket();

      // when dealing with sockets, ssl is only covered in case of inet sockets
      // not domain sockets
      if (connectionStringInetSocket) {
        // net client is ssl and connection string is not ssl is not allowed
        if (netClientSsl && !connectionStringSsl) {
          return ctx.failedFuture("Pool initialized with SSL but connection requested plain socket");
        }
      }

      // all calls the user handler will happen in the user context (ctx)
      return getConnectOptions(ctx, listener, connectionStringInetSocket, connectionStringSsl, netClientSsl);
    }

    private Future<ConnectResult<RedisConnectionInternal>> getConnectOptions(ContextInternal ctx, Listener listener,
        boolean connectionStringInetSocket, boolean connectionStringSsl, boolean netClientSsl) {
      return options.get()
        .compose(opts -> connectAndSetup(ctx, opts, listener, connectionStringInetSocket, connectionStringSsl, netClientSsl));
    }

    private Future<ConnectResult<RedisConnectionInternal>> connectAndSetup(ContextInternal ctx, RedisConnectOptions options, Listener listener, boolean connectionStringInetSocket, boolean connectionStringSsl, boolean netClientSsl) {
      try {
        ConnectOptions connectOptions = new ConnectOptions()
          .setRemoteAddress(redisURI.socketAddress())
          .setSsl(netClientOptions.isSsl())
          .setSslOptions(netClientOptions.getSslOptions());
        Promise<NetSocket> promise = ctx.promise();
        netClient.connectInternal(connectOptions, promise, ctx);
        return promise.future()
          .compose(so -> {
            // upgrade to ssl is only possible for inet sockets
            if (connectionStringInetSocket && !netClientSsl && connectionStringSsl) {
              // must upgrade protocol
              return so
                .upgradeToSsl()
                .compose(v -> init(ctx, options, so, listener))
                .onFailure(ex-> so.close());
            } else {
              // no need to upgrade
              return init(ctx, options, so, listener);
            }
          });
      } catch (RuntimeException err) {
        // the netClient is in a closed state?
        return ctx.failedFuture(err);
      }
    }

    private Future<ConnectResult<RedisConnectionInternal>> init(ContextInternal ctx, RedisConnectOptions options, NetSocket netSocket, PoolConnector.Listener connectionListener) {
      // the connection will inherit the user event loop context
      VertxMetrics vertxMetrics = vertx.metrics();
      ClientMetrics metrics = vertxMetrics != null
        ? vertxMetrics.createClientMetrics(redisURI.socketAddress(), "redis", netClientOptions.getMetricsName())
        : null;
      final RedisStandaloneConnection connection = new RedisStandaloneConnection(vertx, ctx, connectionListener, netSocket, poolOptions, options.getMaxWaitingHandlers(), redisURI, metrics, tracingPolicy);
      // initialization
      connection.exceptionHandler(DEFAULT_EXCEPTION_HANDLER);

      // parser utility
      netSocket
        .handler(new RESPParser(connection, new RESPParserOptions()
          .setMaxNestingDepth(options.getMaxNestedArrays())
          .setMaxMultiCount(options.getMaxMultiLength())
          .setMaxLineLength(options.getMaxLineLength())
          .setMaxStringLength(options.getMaxStringLength())))
        .closeHandler(connection::end)
        .exceptionHandler(connection::fail);

      // initial handshake
      return hello(ctx, connection, redisURI, options)
        .compose(hello -> {
          // self-identification (best effort, ignored by servers older than Redis 7.2)
          return clientSetInfo(ctx, connection, options);
        })
        .compose(setInfo -> {
          // perform select
          return select(ctx, connection, redisURI.select());
        })
        .compose(select -> {
          // perform setup
          return setup(ctx, connection, setup);
        })
        .map(setup -> {
          // connection is valid
          connection.setValid();
          return new ConnectResult<>((RedisConnectionInternal) connection, 1, 0);
        })
        .onFailure(err -> connection.forceClose());
    }

    private Future<Void> hello(ContextInternal ctx, RedisStandaloneConnection connection, RedisURI redisURI, RedisConnectOptions options) {
      if (!options.isProtocolNegotiation()) {
        return ping(ctx, connection, options);
      } else {
        String version = RESPParser.VERSION;
        if (redisURI.param("protocol") != null) {
          version = redisURI.param("protocol");
        } else if (options.getPreferredProtocolVersion() != null) {
          version = options.getPreferredProtocolVersion().getValue();
        }
        Request hello = Request.cmd(Command.HELLO).arg(version);

        String password = redisURI.password() != null ? redisURI.password() : options.getPassword();
        String user = redisURI.user() != null ? redisURI.user() : options.getUser();

        if (password != null) {
          // will perform auth at hello level
          hello
            .arg("AUTH")
            .arg(user == null ? "default" : user)
            .arg(password);
        }

        String client = redisURI.param("client");
        if (client != null) {
          hello.arg("SETNAME").arg(client);
        }

        return connection
          .send(hello)
          .<Void>map(response -> {
            LOG.debug(response);
            Response server = response.get("server");
            if (server != null) {
              connection.setServerType(server.toString());
            }
            return null;
          })
          .recover(err -> {
            if (err instanceof ErrorType) {
              final ErrorType redisErr = (ErrorType) err;
              if (redisErr.is("NOAUTH") || redisErr.is("WRONGPASS")) {
                // Pika/PikiwiDB doesn't support authentication through `HELLO`, need to use `AUTH`
                return authenticate(ctx, connection, user, password);
              }
              if (redisErr.is("ERR")) {
                String msg = redisErr.getMessage();
                if (msg.startsWith("ERR unknown command") || msg.startsWith("ERR unknown or unsupported command")) {
                  // chatting to an old server
                  return ping(ctx, connection, options);
                }
              }
            }
            return Future.failedFuture(err);
          });
      }
    }

    private Future<Void> clientSetInfo(ContextInternal ctx, RedisConnection connection, RedisConnectOptions options) {
      if (!options.isClientId()) {
        return ctx.succeededFuture();
      }

      String libName = RedisClientVersion.formatLibraryName(options.getClientIdSuffixes());

      // `CLIENT SETINFO` was added in Redis 7.2; older servers reject it, in which case the error
      // is ignored so the connection stays usable. When both commands are sent they are written
      // before awaiting any reply so they are pipelined (single round-trip).
      Future<Response> libNameSent = connection.send(
        Request.cmd(Command.CLIENT).arg("SETINFO").arg("lib-name").arg(libName));

      Future<?> sent;
      if (RedisClientVersion.VERSION != null) {
        Future<Response> libVerSent = connection.send(
          Request.cmd(Command.CLIENT).arg("SETINFO").arg("lib-ver").arg(RedisClientVersion.VERSION));
        sent = Future.all(libNameSent, libVerSent);
      } else {
        // lib-ver is omitted when the version cannot be resolved from the JAR manifest
        sent = libNameSent;
      }

      return sent.transform(ar -> {
        if (ar.failed()) {
          LOG.debug("CLIENT SETINFO failed (server likely predates Redis 7.2), ignoring", ar.cause());
        }
        return ctx.succeededFuture();
      });
    }

    private Future<Void> ping(ContextInternal ctx, RedisConnection connection, RedisConnectOptions options) {
      Request ping = Request.cmd(Command.PING);

      return connection
        .send(ping)
        .onSuccess(LOG::debug)
        .transform(ar -> {
          if (ar.failed()) {
            Throwable err = ar.cause();
            if (err instanceof ErrorType) {
              if (((ErrorType) err).is("NOAUTH")) {
                // old authentication required
                String password = redisURI.password() != null ? redisURI.password() : options.getPassword();
                String user = redisURI.user() != null ? redisURI.user() : options.getUser();
                return this.authenticate(ctx, connection, user, password);
              }
            }
          }
          return ((Future<Response>) ar).mapEmpty();
        });
    }

    private Future<Void> authenticate(ContextInternal ctx, RedisConnection connection, String user, String password) {
      if (password == null) {
        return ctx.succeededFuture();
      }

      // perform authentication
      final Request cmd = Request.cmd(Command.AUTH);
      // when working with ACLs (Redis >= 6) we may use usernames
      if (user != null) {
        cmd.arg(user);
      }
      cmd.arg(password);

      return connection.send(cmd).mapEmpty();
    }

    private Future<Void> select(ContextInternal ctx, RedisConnection connection, Integer select) {
      if (select == null) {
        return ctx.succeededFuture();
      }
      // perform select
      return connection
        .send(Request.cmd(Command.SELECT).arg(select))
        .mapEmpty();
    }

    private Future<Void> setup(ContextInternal ctx, RedisConnection connection, Request setup) {
      if (setup == null) {
        return ctx.succeededFuture();
      }
      // perform setup
      return connection
        .send(setup)
        .mapEmpty();
    }
  }

  @Override
  public RedisEndpoint apply(ConnectionKey key) {
    return connectionEndpointProvider(key.string, key.setup);
  }

  public Future<PooledRedisConnection> getConnection(String connectionString, Request setup) {
    final ContextInternal context = vertx.getOrCreateContext();
    final ContextInternal eventLoopContext;
    if (context.isEventLoopContext()) {
      eventLoopContext = context;
    } else {
      eventLoopContext = vertx.contextBuilder()
        .withThreadingModel(ThreadingModel.EVENT_LOOP)
        .withEventLoop(context.nettyEventLoop())
        .withWorkerPool(context.workerPool())
        .build();
    }

    final boolean metricsEnabled = metrics != null;
    final Object queueMetric = metricsEnabled ? metrics.enqueue() : null;
    Future<Lease<RedisConnectionInternal>> future = pooledConnectionManager.withResourceAsync(new ConnectionKey(connectionString, setup), this, (endpoint, created) -> {
      return endpoint.requestConnection(eventLoopContext);
    });
    return future
      .andThen(ar -> {
        if (metricsEnabled) {
          metrics.dequeue(queueMetric);
        }
      })
      .map(lease -> new PooledRedisConnection(lease, metrics, metricsEnabled ? metrics.begin() : null));
  }

  public Future<Void> close() {
    synchronized (this) {
      if (timerID >= 0) {
        vertx.cancelTimer(timerID);
        timerID = -1;
      }
    }
    pooledConnectionManager.close();
    Future<Void> fut = netClient.close();
    if (metrics != null) {
      metrics.close();
    }
    return fut;
  }

  private static final TimeoutException POOL_CONNECT_TIMEOUT_EXCEPTION = new TimeoutException("Timeout waiting for connection") {
    @Override
    public synchronized Throwable fillInStackTrace() {
      return this;
    }
  };

  public static class RedisEndpoint extends ManagedResource {

    final ConnectionPool<RedisConnectionInternal> pool;
    final Duration connectTimeout;

    public ConnectionPool<RedisConnectionInternal> pool() {
      return pool;
    }

    public RedisEndpoint(VertxInternal vertx, NetClientInternal netClient, NetClientOptions netClientOptions, PoolOptions poolOptions, Supplier<Future<RedisConnectOptions>> connectOptions, TracingPolicy tracingPolicy, String connectionString, Request setup) {
      PoolConnector<RedisConnectionInternal> connector = new RedisConnectionProvider(vertx, netClient, netClientOptions, poolOptions, connectOptions, tracingPolicy, connectionString, setup);
      pool = DefaultConnectionPool.builder(connector)
        .withMaxSizes(new int[]{poolOptions.getMaxSize()})
        .withMaxWaiters(poolOptions.getMaxWaiting())
        .withConnectionChecker(RedisConnectionInternal::isValid)
        .build();
      connectTimeout = poolOptions.getConnectTimeout();
    }

    public Future<Lease<RedisConnectionInternal>> requestConnection(ContextInternal ctx) {
      Promise<Lease<RedisConnectionInternal>> promise = ctx.promise();
      // The pool settles an acquisition exactly once: either it delivers the outcome to the
      // completable, or it times out the waiter and signals the listener, handling the timed
      // out acquisition is up to the borrower
      PoolWaiter.Listener<RedisConnectionInternal> listener = new PoolWaiter.Listener<RedisConnectionInternal>() {
        @Override
        public void onDequeue(PoolWaiter<RedisConnectionInternal> waiter, boolean timedOut) {
          if (timedOut) {
            promise.fail(POOL_CONNECT_TIMEOUT_EXCEPTION);
          }
        }
      };
      pool.acquire(ctx, listener, 0, connectTimeout, (lease, err) -> {
        if (err == null) {
          // increment the reference counter to avoid the pool to be closed too soon
          // once there are no more connections the pool is collected, so this counter needs
          // to be as up to date as possible.
          incRefCount();
          // Integration between endpoint/pool and the standalone connection
          ((RedisStandaloneConnection) lease.get()).evictHandler(this::decRefCount);
          // proceed to user
        }
        promise.complete(lease, err);
      });
      return promise.future();
    }
  }
}
