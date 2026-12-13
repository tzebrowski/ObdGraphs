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
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.obd.graphs.Network
import org.obd.graphs.bl.TestSetup
import org.obd.graphs.bl.datalogger.DATA_LOGGER_ERROR_CONNECT_EVENT
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

private const val ADDRESS = "04:47:07:6A:2C:04"

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class BluetoothClassicConnectionTest : TestSetup() {

    @Before
    override fun setup() {
        super.setup()
        mockkObject(Network)
        every { Network.bluetoothAdapter() } returns null
        // An adapter that is no longer bonded fails at once, without the retry pauses.
        every { Network.findBluetoothAdapterByName(ADDRESS) } returns null
        mockkStatic("org.obd.graphs.BroadcastKt")
        every { org.obd.graphs.sendBroadcastEvent(any<String>()) } returns Unit
    }

    @After
    fun tearDown() = unmockkAll()

    private fun BluetoothClassicConnection.connectExpectingFailure() {
        try {
            connect()
            fail("expected IOException")
        } catch (_: IOException) {
        }
    }

    @Test
    fun `a failed first connect broadcasts the connect error`() {
        BluetoothClassicConnection(ADDRESS).connectExpectingFailure()

        verify(exactly = 1) { org.obd.graphs.sendBroadcastEvent(DATA_LOGGER_ERROR_CONNECT_EVENT) }
    }

    @Test
    fun `failed reconnects do not repeat the connect error`() {
        val connection = BluetoothClassicConnection(ADDRESS)

        repeat(3) { connection.connectExpectingFailure() }

        verify(exactly = 1) { org.obd.graphs.sendBroadcastEvent(DATA_LOGGER_ERROR_CONNECT_EVENT) }
    }
}
