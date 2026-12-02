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
import io.vertx.codegen.json.annotations.JsonGen;
import io.vertx.core.json.JsonObject;

import java.time.Duration;
import java.util.Objects;
import java.util.UUID;

@DataObject
@JsonGen(publicConverter = false)
public class PoolOptions {

  private String name;
  private int cleanerInterval;
  private Duration refreshPeriod;
  private Duration connectTimeout;
  private int maxSize;
  private int maxWaiting;
  private int recycleTimeout;
  private long maxLifetime;

  public PoolOptions() {
    name = UUID.randomUUID().toString();
    cleanerInterval = 30_000;
    refreshPeriod = Duration.ofMillis(100);
    connectTimeout = Duration.ofSeconds(30);
    // thumb guess based on web browser defaults
    maxSize = 6;
    maxWaiting = 24;
    recycleTimeout = 180_000;
    maxLifetime = -1;
  }

  public PoolOptions(PoolOptions other) {
    this.name = other.name;
    this.cleanerInterval = other.cleanerInterval;
    this.refreshPeriod = other.refreshPeriod;
    this.connectTimeout = other.connectTimeout;
    this.maxSize = other.maxSize;
    this.maxWaiting = other.maxWaiting;
    this.recycleTimeout = other.recycleTimeout;
    this.maxLifetime = other.maxLifetime;
  }

  public PoolOptions(JsonObject json) {
    this();
    PoolOptionsConverter.fromJson(json, this);
  }

  /**
   * Get the connection pool name to be used for metrics reporting. The default name is a random UUID.
   *
   * @return the pool name
   */
  public String getName() {
    return this.name;
  }

  /**
   * Set the connection pool name to be used for metrics reporting. The default name is a random UUID.
   *
   * @param name the pool name
   * @return fluent self
   */
  public PoolOptions setName(String name) {
    this.name = name;
    return this;
  }

  /**
   * Get how often the connection pool will be cleaned. Cleaning the connection pool
   * means scanning for unused, too old and invalid connections and if any are found,
   * they are forcibly closed and evicted from the pool.
   * <p>
   * A connection is marked invalid if it enters a exception or fatal state. It is marked unused
   * if it is unused for longer than the {@linkplain #getRecycleTimeout() recycle timeout}.
   * It is marked too old if it exists longer than the {@linkplain #getMaxLifetime() maximum lifetime}.
   * <p>
   * The return value is in milliseconds. By default, the cleaning interval is 30 seconds.
   * The value of -1 means connection pool cleaning is disabled.
   *
   * @return the cleaning interval in milliseconds, or -1 for never
   *
   * @deprecated the cleaner interval is unused, instead use {@link #getRefreshPeriod()}
   */
  @Deprecated
  public int getCleanerInterval() {
    return cleanerInterval;
  }

  /**
   * Set how often the connection pool will be cleaned. Cleaning the connection pool
   * means scanning for unused, too old and invalid connections and if any are found,
   * they are forcibly closed and evicted from the pool.
   * <p>
   * A connection is marked invalid if it enters a exception or fatal state. It is marked unused
   * if it is unused for longer than the {@linkplain #setRecycleTimeout(int) recycle timeout}.
   * It is marked too old if it exists longer than the {@linkplain #setMaxLifetime(long) maximum lifetime}.
   * <p>
   * The value is in milliseconds. By default, the cleaning interval is 30 seconds.
   * The value of -1 means connection pool cleaning is disabled.
   *
   * @param cleanerInterval the cleaning interval in milliseconds, or -1 for never
   * @return fluent self
   *
   * @deprecated the cleaner interval is unused, instead use {@link #setRefreshPeriod(Duration)}
   */
  @Deprecated
  public PoolOptions setCleanerInterval(int cleanerInterval) {
    this.cleanerInterval = cleanerInterval;
    return this;
  }

  /**
   * Get the period of the pool refresh timer.
   * <p>
   * By default, the refresh period is 100 milliseconds.
   *
   * @return the pool refresh period
   */
  public Duration getRefreshPeriod() {
    return refreshPeriod;
  }

  /**
   * Set the period of the pool refresh timer: the refresh performs the pool maintenance tasks,
   * it reaps the connections that exceeded their {@linkplain #setRecycleTimeout(int) recycle timeout}
   * or {@linkplain #setMaxLifetime(long) maximum lifetime} and times out the expired connection
   * acquisitions. The period bounds the resolution of {@link #setConnectTimeout(Duration)}.
   * <p>
   * The period must be positive: the pool relies on the refresh for its maintenance tasks.
   * <p>
   * By default, the refresh period is 100 milliseconds.
   *
   * @param refreshPeriod the pool refresh period
   * @return fluent self
   * @throws NullPointerException when the period is {@code null}
   * @throws IllegalArgumentException when the period is not positive
   */
  public PoolOptions setRefreshPeriod(Duration refreshPeriod) {
    Objects.requireNonNull(refreshPeriod, "refreshPeriod must not be null");
    if (refreshPeriod.isZero() || refreshPeriod.isNegative()) {
      throw new IllegalArgumentException("refreshPeriod must be positive");
    }
    this.refreshPeriod = refreshPeriod;
    return this;
  }

  /**
   * Get how long an acquisition can wait for a pooled connection before it times out.
   * <p>
   * By default, the connect timeout is 30 seconds.
   *
   * @return the connect timeout
   */
  public Duration getConnectTimeout() {
    return connectTimeout;
  }

  /**
   * Set how long an acquisition can wait for a pooled connection before it times out. The
   * timeout resolution is bounded by the {@linkplain #setRefreshPeriod(Duration) refresh period}.
   * <p>
   * The timeout must be positive: every connection acquisition has a deadline.
   * <p>
   * By default, the connect timeout is 30 seconds.
   *
   * @param connectTimeout the connect timeout
   * @return fluent self
   * @throws NullPointerException when the timeout is {@code null}
   * @throws IllegalArgumentException when the timeout is not positive
   */
  public PoolOptions setConnectTimeout(Duration connectTimeout) {
    Objects.requireNonNull(connectTimeout, "connectTimeout must not be null");
    if (connectTimeout.isZero() || connectTimeout.isNegative()) {
      throw new IllegalArgumentException("connectTimeout must be positive");
    }
    this.connectTimeout = connectTimeout;
    return this;
  }

  /**
   * Get the maximum size of the connection pool.
   * <p>
   * By default, the maximum pool size is 6.
   *
   * @return the maximum pool size
   */
  public int getMaxSize() {
    return maxSize;
  }

  /**
   * Set the maximum size of the connection pool.
   * <p>
   * By default, the maximum pool size is 6.
   * <p>
   * When working with cluster or sentinel, this value should be at least the total
   * number of cluster member (or number of sentinels + 1).
   *
   * @param maxSize the maximum pool size
   * @return fluent self
   */
  public PoolOptions setMaxSize(int maxSize) {
    this.maxSize = maxSize;
    return this;
  }

  /**
   * Get the maximum number of requests waiting for a connection from the pool.
   * <p>
   * By default, the maximum number of waiting requests size is 24.
   *
   * @return the maximum number of waiting requests
   */
  public int getMaxWaiting() {
    return maxWaiting;
  }

  /**
   * Set the maximum number of requests waiting for a connection from the pool.
   * <p>
   * By default, the maximum number of waiting requests size is 24.
   *
   * @param maxWaiting the maximum number of waiting requests
   * @return fluent self
   */
  public PoolOptions setMaxWaiting(int maxWaiting) {
    this.maxWaiting = maxWaiting;
    return this;
  }

  /**
   * Get how long a connection can stay unused before it is recycled during connection pool
   * {@linkplain #getRefreshPeriod() refresh}.
   * <p>
   * The value is in milliseconds. By default, the recycle timeout is 3 minutes.
   * The value of -1 means connection recycling is disabled.
   *
   * @return the recycle timeout
   */
  public int getRecycleTimeout() {
    return recycleTimeout;
  }

  /**
   * Set how long a connection can stay unused before it is recycled during connection pool
   * {@linkplain #setRefreshPeriod(Duration) refresh}.
   * <p>
   * The value is in milliseconds. By default, the recycle timeout is 3 minutes.
   * The value of -1 means connection recycling is disabled.
   *
   * @param recycleTimeout the recycle timeout
   * @return fluent self
   */
  public PoolOptions setRecycleTimeout(int recycleTimeout) {
    this.recycleTimeout = recycleTimeout;
    return this;
  }

  /**
   * Get how long a connection can exist before it is recycled during connection pool
   * {@linkplain #getRefreshPeriod() refresh}.
   * <p>
   * The value is in milliseconds. By default, the maximum lifetime is -1.
   * The value of -1 means connections are never too old.
   * <p>
   * As opposed to {@linkplain #getRecycleTimeout() recycle timeout}, this property
   * does not take into account when the connection was last used. If the connection
   * is too old, it is evicted even if it was used very recently.
   *
   * @return the maximum lifetime
   */
  public long getMaxLifetime() {
    return maxLifetime;
  }

  /**
   * Set how long a connection can exist before it is recycled during connection pool
   * {@linkplain #setRefreshPeriod(Duration) refresh}.
   * <p>
   * The value is in milliseconds. By default, the maximum lifetime is -1.
   * The value of -1 means connections are never too old.
   * <p>
   * As opposed to {@linkplain #setRecycleTimeout(int) recycle timeout}, this property
   * does not take into account when the connection was last used. If the connection
   * is too old, it is evicted even if it was used very recently.
   *
   * @param maxLifetime the maximum lifetime
   * @return fluent self
   */
  public PoolOptions setMaxLifetime(long maxLifetime) {
    this.maxLifetime = maxLifetime;
    return this;
  }

  /**
   * Converts this object to JSON notation.
   *
   * @return JSON
   */
  public JsonObject toJson() {
    final JsonObject json = new JsonObject();
    PoolOptionsConverter.toJson(this, json);
    return json;
  }
}
