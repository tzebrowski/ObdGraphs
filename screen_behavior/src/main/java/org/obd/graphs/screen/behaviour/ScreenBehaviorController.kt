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
package org.obd.graphs.screen.behaviour

import android.content.Context
import org.obd.graphs.bl.collector.MetricsCollector
import org.obd.graphs.renderer.api.Fps
import org.obd.graphs.renderer.api.Identity
import org.obd.graphs.renderer.api.ScreenExtensions
import org.obd.graphs.renderer.api.ScreenSettings
import org.obd.graphs.renderer.api.SurfaceRenderer
import org.obd.graphs.renderer.api.SurfaceRendererType
import java.util.concurrent.ConcurrentHashMap

class ScreenBehaviorController(
    private val context: Context,
    private val metricsCollector: MetricsCollector,
    private val settings: Map<SurfaceRendererType, ScreenSettings>,
    private val fps: Fps,
    /** Settings of screen extensions; null = the first of [settings]. */
    private val extensionSettings: ScreenSettings? = null
) {

    private val behaviorsCache = ConcurrentHashMap<Int, ScreenBehavior>()

    fun recycle() {
        behaviorsCache.values.forEach { it.getSurfaceRenderer().recycle() }
        behaviorsCache.clear()
    }

    fun invalidate() {
        behaviorsCache.values.forEach { it.getSurfaceRenderer().invalidate() }
    }

    fun getScreenBehavior(screenId: Identity): ScreenBehavior? {
        if (screenId !is SurfaceRendererType) return getExtensionBehavior(screenId)

        return behaviorsCache.getOrPut(screenId.id()) {
            when (screenId) {
                SurfaceRendererType.GIULIA ->
                    GiuliaScreenBehavior(context, metricsCollector, settings, fps)

                SurfaceRendererType.GAUGE ->
                    GaugeScreenBehavior(context, metricsCollector, settings, fps)

                SurfaceRendererType.DRAG_RACING ->
                    DragRacingScreenBehavior(context, metricsCollector, settings, fps)

                SurfaceRendererType.PERFORMANCE ->
                    PerformanceScreenBehavior(context, metricsCollector, settings, fps)

                SurfaceRendererType.TRIP_INFO ->
                    TripInfoScreenBehavior(context, metricsCollector, settings, fps)
            }
        }
    }

    private fun getExtensionBehavior(screenId: Identity): ScreenBehavior? {
        behaviorsCache[screenId.id()]?.let { return it }
        val extension = ScreenExtensions.find(screenId) ?: return null
        val screenSettings = extensionSettings ?: settings.values.firstOrNull() ?: return null
        val renderer =
            SurfaceRenderer.allocateExtension(context, screenSettings, metricsCollector, fps, screenId) ?: return null
        return behaviorsCache.getOrPut(screenId.id()) {
            ExtensionScreenBehavior(extension, metricsCollector, screenSettings, renderer)
        }
    }
}
