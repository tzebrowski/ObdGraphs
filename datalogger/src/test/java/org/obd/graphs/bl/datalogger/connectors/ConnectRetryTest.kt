/*
 * Copyright 2019-2026, Tomasz Żebrowski
 *
 * <p>Licensed to the Apache Software Foundation (ASF) under one or more contributor license
 * agreements. See the NOTICE file distributed with this work for additional information regarding
 * copyright ownership. The ASF licenses this file to You under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance with the License. You may obtain a
 * copy of the License at
 *
 * <p>http://www.apache.org/licenses/LICENSE-2.0
 *
 * <p>Unless required by applicable law or agreed to in writing, software distributed under the
 * License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either
 * express or implied. See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.obd.graphs.bl.datalogger.connectors

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.obd.metrics.transport.AdapterConnection
import java.io.IOException

class ConnectRetryTest {
    private var now = 0L
    private val sleeps = mutableListOf<Long>()

    private fun <T> retry(attempt: (Int) -> T): T =
        connectWithRetry(
            clock = { now },
            sleep = { sleeps.add(it) },
            attempt = attempt
        )

    @Test
    fun `a connect that succeeds is not retried`() {
        var calls = 0
        assertEquals(
            "ok",
            retry {
                calls++
                "ok"
            }
        )
        assertEquals(1, calls)
        assertTrue(sleeps.isEmpty())
    }

    @Test
    fun `a quickly refused connect is retried after a pause`() {
        var calls = 0
        val result =
            retry { attempt ->
                calls++
                if (attempt < 3) throw IOException("read failed, socket might closed or timeout, read ret: -1")
                "ok"
            }
        assertEquals("ok", result)
        assertEquals(3, calls)
        assertEquals(listOf(CONNECT_RETRY_DELAY_MS, CONNECT_RETRY_DELAY_MS), sleeps)
    }

    @Test
    fun `the last failure is thrown once all attempts are used`() {
        var calls = 0
        try {
            retry<Unit> { attempt ->
                calls++
                throw IOException("attempt $attempt")
            }
            fail("expected IOException")
        } catch (e: IOException) {
            assertEquals("attempt $CONNECT_ATTEMPTS", e.message)
        }
        assertEquals(CONNECT_ATTEMPTS, calls)
    }

    @Test
    fun `a page timeout is not retried`() {
        var calls = 0
        try {
            retry<Unit> {
                calls++
                now += CONNECT_SLOW_FAILURE_MS
                throw IOException("timeout")
            }
            fail("expected IOException")
        } catch (e: IOException) {
            assertEquals(1, calls)
        }
    }

    @Test
    fun `errors other than IO are not retried`() {
        var calls = 0
        try {
            retry<Unit> {
                calls++
                throw IllegalStateException()
            }
            fail("expected IllegalStateException")
        } catch (e: IllegalStateException) {
            assertEquals(1, calls)
        }
    }

    @Test
    fun `a failed first connect is reported and still thrown to ObdMetrics`() {
        val failure = IOException("refused")
        val delegate = mockk<AdapterConnection>(relaxed = true)
        every { delegate.connect() } throws failure
        val reported = mutableListOf<Throwable>()

        try {
            FirstConnectFailureGuard(delegate) { reported.add(it) }.connect()
            fail("expected IOException")
        } catch (e: IOException) {
            assertSame(failure, e)
        }
        assertEquals(listOf<Throwable>(failure), reported)
    }

    @Test
    fun `a failed reconnect is left to ObdMetrics' error policy`() {
        val delegate = mockk<AdapterConnection>(relaxed = true)
        val reported = mutableListOf<Throwable>()
        val guard = FirstConnectFailureGuard(delegate) { reported.add(it) }

        guard.connect()
        every { delegate.connect() } throws IOException("link lost")
        try {
            guard.connect()
            fail("expected IOException")
        } catch (_: IOException) {
        }
        assertTrue(reported.isEmpty())
    }

    @Test
    fun `the guard passes the streams and close through`() {
        val delegate = mockk<AdapterConnection>(relaxed = true)
        val guard = FirstConnectFailureGuard(delegate) { }

        guard.openInputStream()
        guard.openOutputStream()
        guard.reconnect()
        guard.close()

        verify { delegate.openInputStream() }
        verify { delegate.openOutputStream() }
        verify { delegate.reconnect() }
        verify { delegate.close() }
    }
}
