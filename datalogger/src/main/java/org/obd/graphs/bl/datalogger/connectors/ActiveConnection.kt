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

import org.obd.metrics.transport.AdapterConnection

/**
 * The connection of the workflow that was started last. ObdMetrics closes its connector only on a
 * forced (non-graceful) stop or before a reconnect, so after a normal stop the transport stayed
 * open until the GC finalized it ("A resource failed to call close", "IOException: socket not
 * created" from BluetoothSocket.finalize) and the adapter kept the old link meanwhile.
 */
internal class ActiveConnection(
    private val onCloseFailed: (Throwable) -> Unit = {}
) {
    private var current: AdapterConnection? = null

    /** Records [connection] as the running one; a connection still held from an earlier start is closed. */
    @Synchronized
    fun hold(connection: AdapterConnection) {
        val previous = current
        current = connection
        if (previous !== connection) previous?.let(::closeQuietly)
    }

    /** Closes the held connection, if any. Safe to call more than once. */
    @Synchronized
    fun release() {
        current?.let(::closeQuietly)
        current = null
    }

    private fun closeQuietly(connection: AdapterConnection) {
        try {
            connection.close()
        } catch (e: Throwable) {
            onCloseFailed(e)
        }
    }
}
