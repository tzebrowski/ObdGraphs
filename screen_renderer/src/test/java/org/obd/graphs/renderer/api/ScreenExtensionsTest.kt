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
package org.obd.graphs.renderer.api

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.obd.graphs.bl.collector.MetricsCollector

class ScreenExtensionsTest {
    private fun extension(id: Int) =
        object : ScreenExtension {
            override val identity: Identity = object : Identity {
                override fun id(): Int = id
            }

            override fun title(context: Context): String = "x$id"

            override val icon: Int = 0

            override fun queryPids(): Set<Long> = emptySet()

            override fun createRenderer(
                context: Context,
                settings: ScreenSettings,
                metricsCollector: MetricsCollector,
                fps: Fps
            ): SurfaceRenderer = throw UnsupportedOperationException()
        }

    @Test
    fun `keeps ids from 100, drops built-in, reserved and duplicate ids, sorts by id`() {
        val list = ScreenExtensions.validated(listOf(extension(150), extension(5), extension(100), extension(222), extension(150)))
        assertEquals(listOf(100, 150), list.map { it.identity.id() })
    }

    @Test
    fun `unknown stored screen id falls back to Giulia instead of throwing`() {
        assertEquals(SurfaceRendererType.GIULIA, SurfaceRendererType.fromInt(6))
        assertEquals(SurfaceRendererType.GIULIA, SurfaceRendererType.fromInt(100))
        assertNull(SurfaceRendererType.find(100))
        assertEquals(SurfaceRendererType.PERFORMANCE, SurfaceRendererType.fromInt(5))
    }
}
