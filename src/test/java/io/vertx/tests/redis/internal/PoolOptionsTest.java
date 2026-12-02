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
package io.vertx.tests.redis.internal;

import io.vertx.redis.client.PoolOptions;
import io.vertx.redis.client.RedisOptions;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class PoolOptionsTest {

  @Test
  public void testRefreshPeriodValidation() {
    PoolOptions options = new PoolOptions();

    assertThrows(NullPointerException.class, () -> options.setRefreshPeriod(null));
    assertThrows(IllegalArgumentException.class, () -> options.setRefreshPeriod(Duration.ZERO));
    assertThrows(IllegalArgumentException.class, () -> options.setRefreshPeriod(Duration.ofMillis(-1)));

    // the failed settings left the default refresh period untouched
    assertEquals(Duration.ofMillis(100), options.getRefreshPeriod());

    options.setRefreshPeriod(Duration.ofSeconds(1));
    assertEquals(Duration.ofSeconds(1), options.getRefreshPeriod());
  }

  @Test
  public void testConnectTimeoutValidation() {
    PoolOptions options = new PoolOptions();

    assertThrows(NullPointerException.class, () -> options.setConnectTimeout(null));
    assertThrows(IllegalArgumentException.class, () -> options.setConnectTimeout(Duration.ZERO));
    assertThrows(IllegalArgumentException.class, () -> options.setConnectTimeout(Duration.ofSeconds(-1)));

    // the failed settings left the default connect timeout untouched
    assertEquals(Duration.ofSeconds(30), options.getConnectTimeout());

    options.setConnectTimeout(Duration.ofSeconds(5));
    assertEquals(Duration.ofSeconds(5), options.getConnectTimeout());
  }

  @Test
  public void testRedisOptionsDelegateValidation() {
    RedisOptions options = new RedisOptions();

    assertThrows(NullPointerException.class, () -> options.setPoolRefreshPeriod(null));
    assertThrows(IllegalArgumentException.class, () -> options.setPoolRefreshPeriod(Duration.ZERO));
    assertThrows(NullPointerException.class, () -> options.setPoolConnectTimeout(null));
    assertThrows(IllegalArgumentException.class, () -> options.setPoolConnectTimeout(Duration.ofMillis(-1)));

    options.setPoolRefreshPeriod(Duration.ofMillis(250));
    options.setPoolConnectTimeout(Duration.ofSeconds(10));
    assertEquals(Duration.ofMillis(250), options.getPoolRefreshPeriod());
    assertEquals(Duration.ofSeconds(10), options.getPoolConnectTimeout());
  }
}
