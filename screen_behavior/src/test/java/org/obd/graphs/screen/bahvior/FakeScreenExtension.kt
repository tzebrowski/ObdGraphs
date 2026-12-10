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
package org.obd.graphs.screen.bahvior

import android.content.Context
import io.mockk.mockk
import org.obd.graphs.bl.collector.MetricsCollector
import org.obd.graphs.renderer.api.Fps
import org.obd.graphs.renderer.api.Identity
import org.obd.graphs.renderer.api.ScreenExtension
import org.obd.graphs.renderer.api.ScreenSettings
import org.obd.graphs.renderer.api.SurfaceRenderer

internal const val FAKE_EXTENSION_ID = 150

/** Registered for tests in src/test/resources/META-INF/services. */
class FakeScreenExtension : ScreenExtension {
    override val identity: Identity = object : Identity {
        override fun id(): Int = FAKE_EXTENSION_ID
    }

    override fun title(context: Context): String = "Fake"

    override val icon: Int = 0

    override fun queryPids(): Set<Long> = setOf(1001L, 1002L)

    override fun registryModules(): Map<String, String> = mapOf("fake.json" to "Fake module")

    override fun commandFrequency(): Long = 20

    override fun createRenderer(
        context: Context,
        settings: ScreenSettings,
        metricsCollector: MetricsCollector,
        fps: Fps
    ): SurfaceRenderer = renderer

    companion object {
        val renderer: SurfaceRenderer = mockk(relaxed = true)
    }
}
