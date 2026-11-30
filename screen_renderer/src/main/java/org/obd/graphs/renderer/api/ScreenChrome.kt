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
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import org.obd.graphs.LocalizedStringProvider
import org.obd.graphs.bl.collector.MetricsCollector
import org.obd.graphs.renderer.AbstractDrawer
import org.obd.graphs.renderer.MARGIN_TOP

private const val DEFAULT_TOP_MARGIN = 20f

/**
 * The frame every surface screen shares (background, optional status panel, the app's language), for
 * [ScreenExtension] renderers, which cannot extend the module's internal drawer classes.
 */
class ScreenChrome(
    private val context: Context,
    private val settings: ScreenSettings
) {
    private val drawer = object : AbstractDrawer(context, settings) {}
    private val strings = LocalizedStringProvider(context)

    fun isLandscape(): Boolean = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    /** A string in the language chosen in the app (may differ from the system's). */
    fun string(id: Int): String = strings.getString(id)

    /** The area to draw in: [drawArea], or the whole canvas when it is empty. */
    fun area(
        drawArea: Rect,
        canvas: Canvas
    ): Rect =
        if (drawArea.isEmpty) {
            Rect(0, 0, canvas.width - 1, canvas.height)
        } else {
            Rect(drawArea)
        }

    /**
     * Draws the background and, when enabled in [settings], the status panel at the top of [area].
     * Returns the y at which the screen's own content starts.
     */
    fun drawFrame(
        canvas: Canvas,
        area: Rect,
        fps: Fps,
        metricsCollector: MetricsCollector
    ): Float {
        drawer.drawBackground(canvas, area)
        var top = area.top + DEFAULT_TOP_MARGIN
        if (settings.isStatusPanelEnabled()) {
            val left = drawer.getMarginLeft(area.left.toFloat())
            drawer.drawStatusPanel(canvas, top, left, fps, metricsCollector, drawContextInfo = true)
            top += MARGIN_TOP
            drawer.drawDivider(canvas, left, area.width().toFloat(), top, Color.DKGRAY)
            top += 40
        } else {
            top += MARGIN_TOP
        }
        return top
    }

    /** Re-reads localized labels (language changed). */
    fun invalidate() = drawer.invalidate()

    fun recycle() = drawer.recycle()
}
