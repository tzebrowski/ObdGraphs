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
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean

internal const val CONNECT_ATTEMPTS = 3
internal const val CONNECT_RETRY_DELAY_MS = 1_000L

// An attempt that failed slower than this ran into a page timeout: the adapter is off or out of
// range, and another attempt would only add the same wait again.
internal const val CONNECT_SLOW_FAILURE_MS = 4_000L

/**
 * Runs [attempt] until it succeeds, at most [attempts] times. Only quick [IOException]s are
 * retried: an RFCOMM connect refused within milliseconds ("read failed, socket might closed or
 * timeout, read ret: -1") usually means the adapter has not released its previous link yet.
 */
internal fun <T> connectWithRetry(
    attempts: Int = CONNECT_ATTEMPTS,
    delayMs: Long = CONNECT_RETRY_DELAY_MS,
    slowFailureMs: Long = CONNECT_SLOW_FAILURE_MS,
    clock: () -> Long = System::currentTimeMillis,
    sleep: (Long) -> Unit = Thread::sleep,
    onRetry: (attempt: Int, e: IOException) -> Unit = { _, _ -> },
    attempt: (attempt: Int) -> T
): T {
    var number = 1
    while (true) {
        val started = clock()
        try {
            return attempt(number)
        } catch (e: IOException) {
            val slow = clock() - started >= slowFailureMs
            if (number >= attempts || slow) throw e
            onRetry(number, e)
            sleep(delayMs)
            number++
        }
    }
}

/**
 * ObdMetrics swallows whatever the *first* connect() throws (`Lifecycle.onConnecting` only logs it)
 * and its command loop then waits forever on a null connector: the workflow stays Connecting, AA
 * spins and the phone overlay times out. This reports that failure so the workflow can be stopped.
 * Later connect() calls are ObdMetrics' own reconnects, whose failures reach its error policy.
 */
internal class FirstConnectFailureGuard(
    private val delegate: AdapterConnection,
    private val onFirstConnectFailed: (Throwable) -> Unit
) : AdapterConnection {
    private val first = AtomicBoolean(true)

    override fun connect() {
        val isFirst = first.getAndSet(false)
        try {
            delegate.connect()
        } catch (e: Throwable) {
            if (isFirst) onFirstConnectFailed(e)
            throw e
        }
    }

    override fun update(commands: MutableList<org.obd.metrics.command.obd.ObdCommand>?) = delegate.update(commands)

    override fun openInputStream(): InputStream? = delegate.openInputStream()

    override fun openOutputStream(): OutputStream? = delegate.openOutputStream()

    override fun reconnect() = delegate.reconnect()

    override fun close() = delegate.close()
}
