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
package io.vertx.redis.client;

import io.vertx.codegen.annotations.DataObject;
import io.vertx.codegen.annotations.GenIgnore;
import io.vertx.codegen.json.annotations.JsonGen;
import io.vertx.core.Handler;
import io.vertx.core.json.JsonObject;
import io.vertx.core.net.NetClientOptions;
import io.vertx.core.tracing.TracingPolicy;
import io.vertx.redis.client.impl.RedisURI;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static io.vertx.redis.client.RedisConnectOptions.validateSuffix;

/**
 * Redis Client Configuration options.
 *
 * @author Paulo Lopes
 */
@DataObject
@JsonGen(publicConverter = false)
public class RedisOptions {

  /**
   * The default Redis endpoint: {@code redis://localhost:6379}
   */
  public static final String DEFAULT_ENDPOINT = "redis://localhost:6379";

  private RedisClientType type;
  private NetClientOptions netClientOptions;
  private List<String> endpoints;
  private RedisTopology topology;
  private PoolOptions poolOptions;
  private int maxWaitingHandlers;
  private int maxNestedArrays;
  private int maxMultiLength;
  private int maxLineLength;
  private long maxStringLength;
  private String masterName;
  private RedisRole role;
  private RedisReplicas useReplicas;
  private RedisClusterTransactions clusterTransactions;
  private volatile String user;
  private volatile String password;
  private boolean protocolNegotiation;
  private ProtocolVersion preferredProtocolVersion;
  private long topologyCacheTTL;
  private TracingPolicy tracingPolicy;
  private boolean autoFailover;
  private boolean clientId;
  private List<String> clientIdSuffixes;

  /**
   * Creates a default configuration object using Redis server defaults
   */
  public RedisOptions() {
    type = RedisClientType.STANDALONE;
    netClientOptions =
      new NetClientOptions()
        .setTcpKeepAlive(true)
        .setTcpNoDelay(true);
    topology = RedisTopology.DISCOVER;
    poolOptions = new PoolOptions();
    maxWaitingHandlers = 2048;
    maxNestedArrays = 32;
    maxMultiLength = 65535;
    maxLineLength = 128 * 1024;
    maxStringLength = 512 * 1024 * 1024;
    masterName = "mymaster";
    role = RedisRole.MASTER;
    useReplicas = RedisReplicas.NEVER;
    clusterTransactions = RedisClusterTransactions.DISABLED;
    protocolNegotiation = true;
    topologyCacheTTL = 1000;
    clientId = true;
  }

  /**
   * Copy constructor.
   *
   * @param other the object to clone.
   */
  public RedisOptions(RedisOptions other) {
    this();
    this.type = other.type;
    this.netClientOptions = other.netClientOptions;
    this.endpoints = other.endpoints;
    this.topology = other.topology;
    this.poolOptions = new PoolOptions(other.poolOptions);
    this.maxWaitingHandlers = other.maxWaitingHandlers;
    this.maxNestedArrays = other.maxNestedArrays;
    this.maxMultiLength = other.maxMultiLength;
    this.maxLineLength = other.maxLineLength;
    this.maxStringLength = other.maxStringLength;
    this.masterName = other.masterName;
    this.role = other.role;
    this.useReplicas = other.useReplicas;
    this.clusterTransactions = other.clusterTransactions;
    this.user = other.user;
    this.password = other.password;
    this.protocolNegotiation = other.protocolNegotiation;
    this.preferredProtocolVersion = other.preferredProtocolVersion;
    this.topologyCacheTTL = other.topologyCacheTTL;
    this.tracingPolicy = other.tracingPolicy;
    this.autoFailover = other.autoFailover;
    this.clientId = other.clientId;
    this.clientIdSuffixes = other.clientIdSuffixes == null ? null : new ArrayList<>(other.clientIdSuffixes);
  }

  /**
   * Copy from JSON constructor.
   *
   * @param json source json
   */
  public RedisOptions(JsonObject json) {
    this();
    RedisOptionsConverter.fromJson(json, this);
  }

  /**
   * Get the type of client to be created.
   *
   * @return the desired client type.
   */
  public RedisClientType getType() {
    return type;
  }

  /**
   * Set the desired client type to be created.
   *
   * @param type the client type.
   * @return fluent self.
   */
  public RedisOptions setType(RedisClientType type) {
    this.type = type;
    return this;
  }


  /**
   * Get the net client options used to connect to the server.
   *
   * @return the net socket options.
   */
  public NetClientOptions getNetClientOptions() {
    return netClientOptions;
  }

  /**
   * Set the net client options to be used while connecting to the Redis server. Use this to tune your connection.
   *
   * @param netClientOptions custom net client options.
   * @return fluent self.
   */
  public RedisOptions setNetClientOptions(NetClientOptions netClientOptions) {
    this.netClientOptions = netClientOptions;
    return this;
  }

  /**
   * Gets the Redis endpoint to use
   *
   * @return the Redis connection string URI
   */
  @GenIgnore
  public String getEndpoint() {
    if (endpoints == null || endpoints.isEmpty()) {
      return DEFAULT_ENDPOINT;
    }

    return endpoints.get(0);
  }

  /**
   * Adds a connection string (endpoint) to use while connecting to the Redis server. Only the cluster mode will
   * consider more than 1 element. If more are provided, they are not considered by the client when in single server mode.
   *
   * @param connectionString a string URI following the scheme: redis://[username:password@][host][:port][/database]
   * @return fluent self.
   * @see <a href="https://www.iana.org/assignments/uri-schemes/prov/redis">Redis scheme on iana.org</a>
   */
  @GenIgnore
  public RedisOptions addConnectionString(String connectionString) {
    if (endpoints == null) {
      endpoints = new ArrayList<>();
    }
    this.endpoints.add(connectionString);
    return this;
  }

  /**
   * Sets a single connection string (endpoint) to use while connecting to the Redis server.
   * Will replace the previously configured connection strings.
   *
   * @param connectionString a string following the scheme: redis://[username:password@][host][:port][/[database].
   * @return fluent self.
   * @see <a href="https://www.iana.org/assignments/uri-schemes/prov/redis">Redis scheme on iana.org</a>
   */
  @GenIgnore
  public RedisOptions setConnectionString(String connectionString) {
    if (endpoints == null) {
      endpoints = new ArrayList<>();
    } else {
      endpoints.clear();
    }

    this.endpoints.add(connectionString);
    return this;
  }

  /**
   * Get how the {@linkplain RedisTopology topology} should be obtained. By default,
   * the topology is {@linkplain RedisTopology#DISCOVER discovered} automatically.
   * <p>
   * This is only meaningful in case of a {@linkplain RedisClientType#REPLICATION replication}
   * Redis client. In case of a {@linkplain RedisClientType#CLUSTER cluster} and
   * {@linkplain RedisClientType#SENTINEL sentinel} Redis client, topology is currently
   * always discovered automatically and the topology mode is ignored.
   * </p>
   *
   * @return the topology mode
   */
  public RedisTopology getTopology() {
    return topology;
  }

  /**
   * Set how the {@linkplain RedisTopology topology} should be obtained. By default,
   * the topology is {@linkplain RedisTopology#DISCOVER discovered} automatically.
   * <p>
   * This is only meaningful in case of a {@linkplain RedisClientType#REPLICATION replication}
   * Redis client. In case of a {@linkplain RedisClientType#CLUSTER cluster} and
   * {@linkplain RedisClientType#SENTINEL sentinel} Redis client, topology is currently
   * always discovered automatically and the topology mode is ignored.
   * </p>
   *
   * @param topology the topology mode
   * @return fluent self
   */
  public RedisOptions setTopology(RedisTopology topology) {
    this.topology = topology;
    return this;
  }

  /**
   * Gets the list of Redis endpoints to use (mostly used while connecting to a cluster)
   *
   * @return list of socket addresses.
   */
  public List<String> getEndpoints() {
    if (endpoints == null) {
      endpoints = new ArrayList<>();
      endpoints.add(DEFAULT_ENDPOINT);
    }
    return endpoints;
  }

  /**
   * Set the endpoints to use while connecting to the Redis server. Only the cluster mode will consider more than
   * 1 element. If more are provided, they are not considered by the client when in single server mode.
   *
   * @param endpoints list of socket addresses.
   * @return fluent self.
   */
  public RedisOptions setEndpoints(List<String> endpoints) {
    this.endpoints = endpoints;
    return this;
  }

  /**
   * The client will always work on pipeline mode, this means that messages can start queueing. You can control how much
   * backlog you're willing to accept. This methods returns how much handlers is the client willing to queue.
   *
   * @return max allowed queued waiting handlers.
   */
  public int getMaxWaitingHandlers() {
    return maxWaitingHandlers;
  }

  /**
   * The client will always work on pipeline mode, this means that messages can start queueing. You can control how much
   * backlog you're willing to accept. This methods sets how much handlers is the client willing to queue.
   *
   * @param maxWaitingHandlers max allowed queued waiting handlers.
   * @return fluent self.
   */
  public RedisOptions setMaxWaitingHandlers(int maxWaitingHandlers) {
    this.maxWaitingHandlers = maxWaitingHandlers;
    return this;
  }

  /**
   * Get the name of the master set.
   * <p>
   * This is only meaningful in case of a {@linkplain RedisClientType#SENTINEL sentinel} Redis client
   * and is ignored otherwise.
   * </p>
   *
   * @return the master set name
   */
  public String getMasterName() {
    return masterName;
  }

  /**
   * Set the name of the master set.
   * <p>
   * This is only meaningful in case of a {@linkplain RedisClientType#SENTINEL sentinel} Redis client
   * and is ignored otherwise.
   * </p>
   *
   * @param masterName the master set name
   * @return fluent self
   */
  public RedisOptions setMasterName(String masterName) {
    this.masterName = masterName;
    return this;
  }

  /**
   * Get the client role; that is, to which kind of node should the connection be established.
   * <p>
   * This is only meaningful in case of a {@linkplain RedisClientType#SENTINEL sentinel} Redis client
   * and is ignored otherwise.
   * </p>
   *
   * @return the role
   */
  public RedisRole getRole() {
    return role;
  }

  /**
   * Set the client role; that is, to which kind of node should the connection be established.
   * <p>
   * This is only meaningful in case of a {@linkplain RedisClientType#SENTINEL sentinel} Redis client
   * and is ignored otherwise.
   * </p>
   *
   * @param role the role
   * @return fluent self
   */
  public RedisOptions setRole(RedisRole role) {
    this.role = role;
    return this;
  }

  /**
   * Get whether to use replica nodes for read only queries.
   * <p>
   * This is only meaningful in case of a {@linkplain RedisClientType#REPLICATION replication} and
   * {@linkplain RedisClientType#CLUSTER cluster} Redis client and is ignored otherwise.
   * </p>
   *
   * @return the cluster replica node use mode.
   */
  public RedisReplicas getUseReplicas() {
    return useReplicas;
  }

  /**
   * Set whether to use replica nodes for read only queries.
   * <p>
   * This is only meaningful in case of a {@linkplain RedisClientType#REPLICATION replication} and
   * {@linkplain RedisClientType#CLUSTER cluster} Redis client and is ignored otherwise.
   * </p>
   *
   * @param useReplicas the cluster replica use mode.
   * @return fluent self.
   */
  public RedisOptions setUseReplicas(RedisReplicas useReplicas) {
    this.useReplicas = useReplicas;
    return this;
  }

  /**
   * Get how Redis transactions are handled in cluster mode.
   *
   * @return how transactions are handled
   */
  public RedisClusterTransactions getClusterTransactions() {
    return clusterTransactions;
  }

  /**
   * Set how Redis transactions are handled in cluster mode.
   *
   * @param clusterTransactions transaction handling mode
   * @return fluent self
   */
  public RedisOptions setClusterTransactions(RedisClusterTransactions clusterTransactions) {
    this.clusterTransactions = clusterTransactions;
    return this;
  }

  /**
   * Tune how much nested arrays are allowed on a Redis response. This affects the parser performance.
   *
   * @return the configured max nested arrays allowance.
   */
  public int getMaxNestedArrays() {
    return maxNestedArrays;
  }

  /**
   * Tune how much nested arrays are allowed on a Redis response. This affects the parser performance.
   *
   * @param maxNestedArrays the configured max nested arrays allowance.
   * @return fluent self.
   */
  public RedisOptions setMaxNestedArrays(int maxNestedArrays) {
    this.maxNestedArrays = maxNestedArrays;
    return this;
  }

  /**
   * Get the maximum number of elements allowed in any single RESP multi-bulk response
   * (array, map, set, push, attribute). Responses exceeding this limit cause the connection
   * to be closed with an error.
   * <p>
   * Users with legitimate large responses (e.g. large {@code LRANGE}) can increase this value.
   *
   * @return the configured maximum multi-bulk length.
   */
  public int getMaxMultiLength() {
    return maxMultiLength;
  }

  /**
   * Set the maximum number of elements allowed in any single RESP multi-bulk response
   * (array, map, set, push, attribute). Responses exceeding this limit cause the connection
   * to be closed with an error. The default value is 65535.
   * <p>
   * Users with legitimate large responses (e.g. large {@code LRANGE}) can increase this value.
   *
   * @param maxMultiLength the maximum multi-bulk length.
   * @return fluent self.
   */
  public RedisOptions setMaxMultiLength(int maxMultiLength) {
    this.maxMultiLength = maxMultiLength;
    return this;
  }

  /**
   * Get the maximum length (in bytes) of a single RESP line (a simple string, an error, or a
   * type header) that may be buffered before its {@code \r\n} terminator is found. This bounds
   * memory against a peer that never terminates a line. The default value is 128 KB.
   *
   * @return the configured maximum line length.
   */
  public int getMaxLineLength() {
    return maxLineLength;
  }

  /**
   * Set the maximum length (in bytes) of a single RESP line (a simple string, an error, or a
   * type header) that may be buffered before its {@code \r\n} terminator is found. Lines exceeding
   * this limit cause the connection to be closed with an error. The default value is 128 KB.
   *
   * @param maxLineLength the maximum line length, in bytes.
   * @return fluent self.
   */
  public RedisOptions setMaxLineLength(int maxLineLength) {
    this.maxLineLength = maxLineLength;
    return this;
  }

  /**
   * Get the maximum length (in bytes) of a single RESP bulk (bulk string or verbatim string) payload.
   * Responses exceeding this limit cause the connection to be closed with an error. The default value is 512 MB.
   *
   * @return the configured maximum string length.
   */
  public long getMaxStringLength() {
    return maxStringLength;
  }

  /**
   * Set the maximum length (in bytes) of a single RESP bulk (bulk string or verbatim string) payload.
   * Responses exceeding this limit cause the connection to be closed with an error. The default value is 512 MB.
   *
   * @param maxStringLength the maximum string length, in bytes.
   * @return fluent self.
   */
  public RedisOptions setMaxStringLength(long maxStringLength) {
    this.maxStringLength = maxStringLength;
    return this;
  }

  /**
   * @return the tracing policy
   */
  public TracingPolicy getTracingPolicy() {
    return tracingPolicy;
  }

  /**
   * Set the tracing policy for the client behavior when Vert.x has tracing enabled.
   *
   * @param tracingPolicy the tracing policy
   * @return fluent self.
   */
  public RedisOptions setTracingPolicy(TracingPolicy tracingPolicy) {
    this.tracingPolicy = tracingPolicy;
    return this;
  }

  /**
   * @return the pool options
   */
  @GenIgnore
  public PoolOptions getPoolOptions() {
    return poolOptions;
  }

  /**
   * Get how often the connection pool will be cleaned. Cleaning the connection pool
   * means scanning for unused, too old and invalid connections and if any are found,
   * they are forcibly closed and evicted from the pool.
   * <p>
   * A connection is marked invalid if it enters a exception or fatal state. It is marked unused
   * if it is unused for longer than the {@linkplain #getPoolRecycleTimeout() recycle timeout}.
   * It is marked too old if it exists longer than the {@linkplain #getPoolMaxLifetime() maximum lifetime}.
   * <p>
   * The return value is in milliseconds. By default, the cleaning interval is 30 seconds.
   * The value of -1 means connection pool cleaning is disabled.
   *
   * @return the cleaning interval in milliseconds, or -1 for never
   *
   * @deprecated the cleaner interval is unused, instead use {@link #getPoolRefreshPeriod()}
   */
  @Deprecated
  public int getPoolCleanerInterval() {
    return poolOptions.getCleanerInterval();
  }

  /**
   * Set how often the connection pool will be cleaned. Cleaning the connection pool
   * means scanning for unused, too old and invalid connections and if any are found,
   * they are forcibly closed and evicted from the pool.
   * <p>
   * A connection is marked invalid if it enters a exception or fatal state. It is marked unused
   * if it is unused for longer than the {@linkplain #setPoolRecycleTimeout(int) recycle timeout}.
   * It is marked too old if it exists longer than the {@linkplain #setPoolMaxLifetime(long) maximum lifetime}.
   * <p>
   * The value is in milliseconds. By default, the cleaning interval is 30 seconds.
   * The value of -1 means connection pool cleaning is disabled.
   *
   * @param poolCleanerInterval the cleaning interval in milliseconds, or -1 for never
   * @return fluent self
   *
   * @deprecated the cleaner interval is unused, instead use {@link #setPoolRefreshPeriod(Duration)}
   */
  @Deprecated
  public RedisOptions setPoolCleanerInterval(int poolCleanerInterval) {
    poolOptions.setCleanerInterval(poolCleanerInterval);
    return this;
  }

  /**
   * Get the period of the connection pool refresh timer.
   * <p>
   * By default, the refresh period is 100 milliseconds.
   *
   * @return the pool refresh period
   */
  public Duration getPoolRefreshPeriod() {
    return poolOptions.getRefreshPeriod();
  }

  /**
   * Set the period of the connection pool refresh timer: the refresh performs the pool
   * maintenance tasks, it reaps the connections that exceeded their
   * {@linkplain #setPoolRecycleTimeout(int) recycle timeout} or
   * {@linkplain #setPoolMaxLifetime(long) maximum lifetime} and times out the expired
   * connection acquisitions. The period bounds the resolution of
   * {@link #setPoolConnectTimeout(Duration)}.
   * <p>
   * The period must be positive: the pool relies on the refresh for its maintenance tasks.
   * <p>
   * By default, the refresh period is 100 milliseconds.
   *
   * @param poolRefreshPeriod the pool refresh period
   * @return fluent self
   * @throws NullPointerException when the period is {@code null}
   * @throws IllegalArgumentException when the period is not positive
   */
  public RedisOptions setPoolRefreshPeriod(Duration poolRefreshPeriod) {
    poolOptions.setRefreshPeriod(poolRefreshPeriod);
    return this;
  }

  /**
   * Get how long an acquisition can wait for a pooled connection before it times out.
   * <p>
   * By default, the connect timeout is 30 seconds.
   *
   * @return the connect timeout
   */
  public Duration getPoolConnectTimeout() {
    return poolOptions.getConnectTimeout();
  }

  /**
   * Set how long an acquisition can wait for a pooled connection before it times out. The
   * timeout resolution is bounded by the {@linkplain #setPoolRefreshPeriod(Duration) refresh period}.
   * <p>
   * The timeout must be positive: every connection acquisition has a deadline.
   * <p>
   * By default, the connect timeout is 30 seconds.
   *
   * @param poolConnectTimeout the connect timeout
   * @return fluent self
   * @throws NullPointerException when the timeout is {@code null}
   * @throws IllegalArgumentException when the timeout is not positive
   */
  public RedisOptions setPoolConnectTimeout(Duration poolConnectTimeout) {
    poolOptions.setConnectTimeout(poolConnectTimeout);
    return this;
  }

  /**
   * Get the maximum size of the connection pool.
   * <p>
   * By default, the maximum pool size is 6.
   *
   * @return the maximum pool size
   */
  public int getMaxPoolSize() {
    return poolOptions.getMaxSize();
  }

  /**
   * Set the maximum size of the connection pool.
   * <p>
   * By default, the maximum pool size is 6.
   * <p>
   * When working with cluster or sentinel, this value should be at least the total
   * number of cluster member (or number of sentinels + 1).
   *
   * @param maxPoolSize the maximum pool size
   * @return fluent self
   */
  public RedisOptions setMaxPoolSize(int maxPoolSize) {
    poolOptions.setMaxSize(maxPoolSize);
    return this;
  }

  /**
   * Get the maximum number of requests waiting for a connection from the pool.
   * <p>
   * By default, the maximum number of waiting requests size is 24.
   *
   * @return the maximum number of waiting requests
   */
  public int getMaxPoolWaiting() {
    return poolOptions.getMaxWaiting();
  }

  /**
   * Set the maximum number of requests waiting for a connection from the pool.
   * <p>
   * By default, the maximum number of waiting requests size is 24.
   *
   * @param maxPoolWaiting the maximum number of waiting requests
   * @return fluent self
   */
  public RedisOptions setMaxPoolWaiting(int maxPoolWaiting) {
    poolOptions.setMaxWaiting(maxPoolWaiting);
    return this;
  }

  /**
   * Get how long a connection can stay unused before it is recycled during connection pool
   * {@linkplain #getPoolRefreshPeriod() refresh}.
   * <p>
   * The value is in milliseconds. By default, the recycle timeout is 3 minutes.
   * The value of -1 means connection recycling is disabled.
   *
   * @return the recycle timeout
   */
  public int getPoolRecycleTimeout() {
    return poolOptions.getRecycleTimeout();
  }

  /**
   * Set how long a connection can stay unused before it is recycled during connection pool
   * {@linkplain #setPoolRefreshPeriod(Duration) refresh}.
   * <p>
   * The value is in milliseconds. By default, the recycle timeout is 3 minutes.
   * The value of -1 means connection recycling is disabled.
   *
   * @param poolRecycleTimeout the recycle timeout
   * @return fluent self
   */
  public RedisOptions setPoolRecycleTimeout(int poolRecycleTimeout) {
    poolOptions.setRecycleTimeout(poolRecycleTimeout);
    return this;
  }

  /**
   * Get how long a connection can exist before it is recycled during connection pool
   * {@linkplain #getPoolRefreshPeriod() refresh}.
   * <p>
   * The value is in milliseconds. By default, the maximum lifetime is -1.
   * The value of -1 means connections are never too old.
   * <p>
   * As opposed to {@linkplain #getPoolRecycleTimeout() recycle timeout}, this property
   * does not take into account when the connection was last used. If the connection
   * is too old, it is evicted even if it was used very recently.
   *
   * @return the maximum lifetime
   */
  public long getPoolMaxLifetime() {
    return poolOptions.getMaxLifetime();
  }

  /**
   * Set how long a connection can exist before it is recycled during connection pool
   * {@linkplain #setPoolRefreshPeriod(Duration) refresh}.
   * <p>
   * The value is in milliseconds. By default, the maximum lifetime is -1.
   * The value of -1 means connections are never too old.
   * <p>
   * As opposed to {@linkplain #setPoolRecycleTimeout(int) recycle timeout}, this property
   * does not take into account when the connection was last used. If the connection
   * is too old, it is evicted even if it was used very recently.
   *
   * @param maxLifetime the maximum lifetime
   * @return fluent self
   */
  public RedisOptions setPoolMaxLifetime(long maxLifetime) {
    poolOptions.setMaxLifetime(maxLifetime);
    return this;
  }

  /**
   * Get the default username for Redis connections. If not set, it will try to
   * extract it from the current default endpoint ({@link #getEndpoint()}).
   *
   * @return username
   */
  public String getUser() {
    if (user == null) {
      // try to fetch it from the endpoint
      synchronized (this) {
        if (user == null) {
          RedisURI uri = new RedisURI(getEndpoint());
          // use the parsed value
          user = uri.user();
        }
      }
    }
    return user;
  }

  /**
   * Set the default username for Redis connections.
   *
   * @param user the default username
   * @return fluent self
   */
  public RedisOptions setUser(String user) {
    this.user = user;
    return this;
  }

  /**
   * Get the default password for Redis connections. If not set, it will try to
   * extract it from the current default endpoint ({@link #getEndpoint()}).
   *
   * @return password
   */
  public String getPassword() {
    if (password == null) {
      // try to fetch it from the endpoint
      synchronized (this) {
        if (password == null) {
          RedisURI uri = new RedisURI(getEndpoint());
          // use the parsed value
          password = uri.password();
        }
      }
    }
    return password;
  }

  /**
   * Set the default password for Redis connections.
   *
   * @param password the default password
   * @return fluent self
   */
  public RedisOptions setPassword(String password) {
    this.password = password;
    return this;
  }

  /**
   * Should the client perform {@code RESP} protocol negotiation during the connection handshake.
   * By default, this is {@code true}, but there are situations when using broken servers it may
   * be useful to skip this and always fallback to {@code RESP2} without using the {@code HELLO}
   * command.
   *
   * @return true to perform negotiation.
   */
  public boolean isProtocolNegotiation() {
    return protocolNegotiation;
  }

  /**
   * Should the client perform {@code RESP} protocol negotiation during the connection acquire.
   * By default, this is {@code true}, but there are situations when using broken servers it may
   * be useful to skip this and always fallback to {@code RESP2} without using the {@code HELLO}
   * command.
   *
   * @param protocolNegotiation false to disable {@code HELLO} (not recommended) unless reasons...
   * @return fluent self
   */
  public RedisOptions setProtocolNegotiation(boolean protocolNegotiation) {
    this.protocolNegotiation = protocolNegotiation;
    return this;
  }

  /**
   * Returns the preferred protocol version to be used during protocol negotiation. When not set,
   * defaults to RESP 3. When protocol negotiation is disabled, this setting has no effect.
   *
   * @return preferred protocol version
   */
  public ProtocolVersion getPreferredProtocolVersion() {
    return preferredProtocolVersion;
  }

  /**
   * Sets the preferred protocol version to be used during protocol negotiation. When not set,
   * defaults to RESP 3. When protocol negotiation is disabled, this setting has no effect.
   *
   * @param preferredProtocolVersion preferred protocol version
   * @return fluent self
   */
  public RedisOptions setPreferredProtocolVersion(ProtocolVersion preferredProtocolVersion) {
    this.preferredProtocolVersion = preferredProtocolVersion;
    return this;
  }


  /**
   * Get the connection pool name to be used for metrics reporting. The default name is a random UUID.
   *
   * @return the pool name
   */
  public String getPoolName() {
    return poolOptions.getName();
  }

  /**
   * Set the connection pool name to be used for metrics reporting. The default name is a random UUID.
   *
   * @param poolName the pool name
   * @return fluent self
   */
  public RedisOptions setPoolName(String poolName) {
    poolOptions.setName(poolName);
    return this;
  }

  /**
   * @return the metrics name identifying the reported metrics.
   */
  public String getMetricsName() {
    return netClientOptions.getMetricsName();
  }

  /**
   * Set the metrics name identifying the reported metrics, useful for grouping metrics
   * with the same name.
   *
   * @param metricsName the metrics name
   * @return a reference to this, so the API can be used fluently
   */
  public RedisOptions setMetricsName(String metricsName) {
    netClientOptions.setMetricsName(metricsName);
    return this;
  }

  @Deprecated
  @GenIgnore
  public long getHashSlotCacheTTL() {
    return getTopologyCacheTTL();
  }

  /**
   * Returns the TTL of the topology cache. The TTL is expressed in milliseconds.
   * Defaults to 1000 millis (1 second).
   * <p>
   * This is only meaningful in case of a {@linkplain RedisClientType#CLUSTER cluster}
   * or {@linkplain RedisClientType#SENTINEL sentinel} Redis client and is ignored otherwise.
   * </p>
   *
   * @return the TTL of the topology cache
   */
  public long getTopologyCacheTTL() {
    return topologyCacheTTL;
  }

  @Deprecated
  @GenIgnore
  public RedisOptions setHashSlotCacheTTL(long hashSlotCacheTTL) {
    return setTopologyCacheTTL(hashSlotCacheTTL);
  }

  /**
   * Sets the TTL of the topology cache. The TTL is expressed in milliseconds.
   * Defaults to 1000 millis (1 second).
   * <p>
   * This is only meaningful in case of a {@linkplain RedisClientType#CLUSTER cluster}
   * or {@linkplain RedisClientType#SENTINEL sentinel} Redis client and is ignored otherwise.
   * </p>
   *
   * @param topologyCacheTTL the TTL of the topology cache, in millis
   * @return fluent self
   */
  public RedisOptions setTopologyCacheTTL(long topologyCacheTTL) {
    this.topologyCacheTTL = topologyCacheTTL;
    return this;
  }

  /**
   * Returns whether automatic failover is enabled. This only makes sense for sentinel clients
   * with role of {@link RedisRole#MASTER} and is ignored otherwise.
   * <p>
   * If enabled, the sentinel client will additionally create a connection to one sentinel node
   * and watch for failover events. When new master is elected, all connections to the old master
   * are automatically closed and new connections to the new master are created. Note that
   * these new connections will <em>not</em> have the same event handlers
   * ({@link RedisConnection#handler(Handler) handler()},
   * {@link RedisConnection#exceptionHandler(Handler) exceptionHandler()} and
   * {@link RedisConnection#endHandler(Handler) endHandler()}), will <em>not</em> be
   * in the same streaming mode ({@link RedisConnection#pause() pause()},
   * {@link RedisConnection#resume() resume()} and {@link RedisConnection#fetch(long) fetch()}),
   * and will <em>not</em> watch the same subscriptions ({@code SUBSCRIBE}, {@code PSUBSCRIBE}, etc.)
   * as the old ones. In other words, automatic failover makes sense for connections executing
   * regular commands, but not for connections used to subscribe to Redis pub/sub channels.
   * <p>
   * Note that there is a brief period of time between the old master failing and the new
   * master being elected when the existing connections will temporarily fail all operations.
   * After the new master is elected, the connections will automatically fail over and
   * start working again.
   *
   * @return whether automatic failover is enabled
   */
  public boolean isAutoFailover() {
    return autoFailover;
  }

  /**
   * Returns whether automatic failover is enabled. This only makes sense for sentinel clients
   * with role of {@link RedisRole#MASTER} and is ignored otherwise.
   * <p>
   * If enabled, the sentinel client will additionally create a connection to one sentinel node
   * and watch for failover events. When new master is elected, all connections to the old master
   * are automatically closed and new connections to the new master are created. Note that
   * these new connections will <em>not</em> have the same event handlers
   * ({@link RedisConnection#handler(Handler) handler()},
   * {@link RedisConnection#exceptionHandler(Handler) exceptionHandler()} and
   * {@link RedisConnection#endHandler(Handler) endHandler()}), will <em>not</em> be
   * in the same streaming mode ({@link RedisConnection#pause() pause()},
   * {@link RedisConnection#resume() resume()} and {@link RedisConnection#fetch(long) fetch()}),
   * and will <em>not</em> watch the same subscriptions ({@code SUBSCRIBE}, {@code PSUBSCRIBE}, etc.)
   * as the old ones. In other words, automatic failover makes sense for connections executing
   * regular commands, but not for connections used to subscribe to Redis pub/sub channels.
   * <p>
   * Note that there is a brief period of time between the old master failing and the new
   * master being elected when the existing connections will temporarily fail all operations.
   * After the new master is elected, the connections will automatically fail over and
   * start working again.
   *
   * @param autoFailover whether automatic failover should be enabled
   * @return fluent self
   */
  public RedisOptions setAutoFailover(boolean autoFailover) {
    this.autoFailover = autoFailover;
    return this;
  }

  /**
   * Whether the client identifies itself to the server after the handshake using {@code CLIENT SETINFO}
   * (Redis 7.2+), so that connections are attributable in {@code CLIENT INFO} / {@code CLIENT LIST}.
   * Defaults to {@code true}.
   *
   * @return true when self-identification is enabled.
   */
  public boolean isClientId() {
    return clientId;
  }

  /**
   * Sets whether the client identifies itself to the server after the handshake using
   * {@code CLIENT SETINFO} (Redis 7.2+). Disabling this skips the identification commands entirely.
   *
   * @param clientId false to disable self-identification.
   * @return fluent self.
   */
  public RedisOptions setClientId(boolean clientId) {
    this.clientId = clientId;
    return this;
  }

  /**
   * Gets the framework suffixes appended to the reported {@code lib-name}. These allow upstream
   * libraries to attribute themselves on top of the base {@code vertx-redis-client} name.
   *
   * @return the configured library suffixes, may be {@code null}.
   */
  public List<String> getClientIdSuffixes() {
    return clientIdSuffixes;
  }

  /**
   * Sets the framework suffixes appended to the reported {@code lib-name}. The composed name has the
   * form {@code vertx-redis-client(suffix1;suffix2)}. Suffixes must consist of printable ASCII
   * characters and must not contain {@code (}, {@code )} or {@code ;}.
   *
   * @param clientIdSuffixes the library suffixes, may be {@code null} to report only the base name.
   * @return fluent self.
   */
  public RedisOptions setClientIdSuffixes(List<String> clientIdSuffixes) {
    if (clientIdSuffixes != null) {
      for (String suffix : clientIdSuffixes) {
        validateSuffix(suffix);
      }
    }
    this.clientIdSuffixes = clientIdSuffixes;
    return this;
  }

  /**
   * Adds a single framework suffix appended to the reported {@code lib-name}.
   *
   * @param clientIdSuffix the library suffix, must consist of printable ASCII characters and must not contain {@code (}, {@code )} or {@code ;}.
   * @return fluent self.
   */
  @GenIgnore
  public RedisOptions addClientIdSuffix(String clientIdSuffix) {
    validateSuffix(clientIdSuffix);
    if (clientIdSuffixes == null) {
      clientIdSuffixes = new ArrayList<>();
    }
    clientIdSuffixes.add(clientIdSuffix);
    return this;
  }

  /**
   * Converts this object to JSON notation.
   *
   * @return JSON
   */
  public JsonObject toJson() {
    final JsonObject json = new JsonObject();
    RedisOptionsConverter.toJson(this, json);
    return json;
  }
}
