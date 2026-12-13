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
import org.junit.Test
import org.obd.metrics.transport.AdapterConnection
import java.io.IOException

class ActiveConnectionTest {
    private val first = mockk<AdapterConnection>(relaxed = true)
    private val second = mockk<AdapterConnection>(relaxed = true)

    @Test
    fun `releasing closes the held connection once`() {
        val active = ActiveConnection()
        active.hold(first)

        active.release()
        active.release()

        verify(exactly = 1) { first.close() }
    }

    @Test
    fun `holding a new connection closes the previous one`() {
        val active = ActiveConnection()
        active.hold(first)
        active.hold(second)

        verify(exactly = 1) { first.close() }
        verify(exactly = 0) { second.close() }

        active.release()
        verify(exactly = 1) { second.close() }
    }

    @Test
    fun `holding the same connection again does not close it`() {
        val active = ActiveConnection()
        active.hold(first)
        active.hold(first)

        verify(exactly = 0) { first.close() }
    }

    @Test
    fun `releasing with nothing held does nothing`() {
        ActiveConnection().release()
    }

    @Test
    fun `a failing close is reported and the connection is dropped`() {
        every { first.close() } throws IOException("socket not created")
        val failures = mutableListOf<Throwable>()
        val active = ActiveConnection { failures.add(it) }
        active.hold(first)

        active.release()
        active.release()

        assertEquals(1, failures.size)
        verify(exactly = 1) { first.close() }
    }
}
