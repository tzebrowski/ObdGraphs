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
package org.obd.graphs.aa.screen.nav

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.car.app.CarContext
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.lifecycle.LifecycleOwner
import org.obd.graphs.AA_HIGH_FREQ_PID_SELECTION_CHANGED_EVENT
import org.obd.graphs.AA_VIRTUAL_SCREEN_RENDERER_CHANGED_EVENT
import org.obd.graphs.LANGUAGE_CHANGE_EVENT
import org.obd.graphs.LocalizedStringProvider
import org.obd.graphs.SCREEN_REFRESH_EVENT
import org.obd.graphs.aa.CarSettings
import org.obd.graphs.aa.R
import org.obd.graphs.aa.mapColor
import org.obd.graphs.aa.screen.CarScreen
import org.obd.graphs.aa.screen.GIULIA_VIRTUAL_SCREEN_1_SETTINGS_CHANGED
import org.obd.graphs.aa.screen.GIULIA_VIRTUAL_SCREEN_2_SETTINGS_CHANGED
import org.obd.graphs.aa.screen.GIULIA_VIRTUAL_SCREEN_3_SETTINGS_CHANGED
import org.obd.graphs.aa.screen.GIULIA_VIRTUAL_SCREEN_4_SETTINGS_CHANGED
import org.obd.graphs.aa.screen.createAction
import org.obd.graphs.aa.screen.withDataLogger
import org.obd.graphs.aa.toast
import org.obd.graphs.bl.collector.MetricsCollector
import org.obd.graphs.bl.datalogger.DATA_LOGGER_DTC_NEW_CODES
import org.obd.graphs.bl.datalogger.dtc.DtcAnnouncement
import org.obd.graphs.getSerializableCompat
import org.obd.graphs.profile.PROFILE_CHANGED_EVENT
import org.obd.graphs.profile.PROFILE_RESET_EVENT
import org.obd.graphs.registerReceiver
import org.obd.graphs.renderer.api.Fps
import org.obd.graphs.renderer.api.Identity
import org.obd.graphs.renderer.api.ScreenExtensions
import org.obd.graphs.renderer.api.SurfaceRendererType
import org.obd.graphs.screen.behaviour.ScreenBehaviorController

// Codes listed in the new-DTC car toast; the rest as "+N more".
private const val AA_DTC_TOAST_LINES = 3

const val GAUGE_VIRTUAL_SCREEN_1_SETTINGS_CHANGED = "pref.aa.gauge.pids.profile_1.event.changed"
const val GAUGE_VIRTUAL_SCREEN_2_SETTINGS_CHANGED = "pref.aa.gauge.pids.profile_2.event.changed"
const val GAUGE_VIRTUAL_SCREEN_3_SETTINGS_CHANGED = "pref.aa.gauge.pids.profile_3.event.changed"
const val GAUGE_VIRTUAL_SCREEN_4_SETTINGS_CHANGED = "pref.aa.gauge.pids.profile_4.event.changed"

private const val AA_TRIP_INFO_PID_SELECTION_CHANGED_EVENT = "pref.aa.trip_info.pids.selected.event.changed"
private const val AA_TRIP_INFO_BOTTOM_PID_SELECTION_CHANGED_EVENT = "pref.aa.trip_info.bottom.pids.selected.event.changed"
private const val AA_PERFORMANCE_PID_SELECTION_CHANGED_EVENT = "pref.aa.performance.pids.selected.event.changed"
private const val AA_PERFORMANCE_BOTTOM_PID_SELECTION_CHANGED_EVENT = "pref.aa.performance.bottom.pids.selected.event.changed"

private enum class DefaultScreen(
    private val code: Int
) : Identity {
    NOT_SET(-1);

    override fun id(): Int = this.code
}

private const val LOW_FREQ_PID_SELECTION_CHANGED_EVENT = "pref.pids.generic.low.event.changed"
private const val LOG_TAG = "SurfaceRendererScreen"

internal class SurfaceRendererScreen(
    carContext: CarContext,
    settings: CarSettings,
    metricsCollector: MetricsCollector,
    fps: Fps,
    private val parent: NavTemplateCarScreen
) : CarScreen(carContext, settings, metricsCollector, fps) {

    private val stringProvider = LocalizedStringProvider(carContext)

    private var screenId: Identity = SurfaceRendererType.GIULIA

    private var screenBehaviorController = ScreenBehaviorController(
        carContext,
        metricsCollector,
        mapOf(
            SurfaceRendererType.GAUGE to settings,
            SurfaceRendererType.GIULIA to settings,
            SurfaceRendererType.TRIP_INFO to settings,
            SurfaceRendererType.DRAG_RACING to settings,
            SurfaceRendererType.PERFORMANCE to settings
        ),
        fps,
        extensionSettings = settings
    )

    private val surfaceRendererController = SurfaceRendererController(
        carContext,
        settings,
        screenBehaviorController.getScreenBehavior(SurfaceRendererType.GIULIA)?.getSurfaceRenderer()
    )

    private var broadcastReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context?,
                intent: Intent?
            ) {
                when (intent?.action) {
                    // Only while this screen is shown; the phone notification covers the rest.
                    DATA_LOGGER_DTC_NEW_CODES -> {
                        intent.getSerializableCompat<DtcAnnouncement>()?.let {
                            val (lines, more) = it.shown(AA_DTC_TOAST_LINES)
                            val codes = (lines + listOfNotNull(more.takeIf { n -> n > 0 }?.let { n -> carContext.getString(R.string.aa_dtc_codes_more, n) }))
                            val text = if (it.firstScan) R.string.aa_dtc_codes_found else R.string.aa_dtc_new_codes
                            toast.show(carContext, carContext.getString(text, it.lines.size, codes.joinToString(", ")))
                        }
                    }

                    AA_VIRTUAL_SCREEN_RENDERER_CHANGED_EVENT -> {
                        switchSurfaceRenderer(getSurfaceRendererType())
                    }

                    LANGUAGE_CHANGE_EVENT -> {
                        metricsCollector.invalidate()
                        screenBehaviorController.invalidate()

                        val behavior = screenBehaviorController.getScreenBehavior(screenId) ?: return
                        behavior.syncFilters()

                        renderFrame()
                    }

                    SCREEN_REFRESH_EVENT,
                    AA_TRIP_INFO_PID_SELECTION_CHANGED_EVENT,
                    AA_TRIP_INFO_BOTTOM_PID_SELECTION_CHANGED_EVENT,
                    AA_PERFORMANCE_PID_SELECTION_CHANGED_EVENT,
                    AA_PERFORMANCE_BOTTOM_PID_SELECTION_CHANGED_EVENT,
                    AA_HIGH_FREQ_PID_SELECTION_CHANGED_EVENT,
                    LOW_FREQ_PID_SELECTION_CHANGED_EVENT
                    -> {
                        dataLoggerUpdateQuery()
                        renderFrame()
                    }

                    GIULIA_VIRTUAL_SCREEN_1_SETTINGS_CHANGED, GAUGE_VIRTUAL_SCREEN_1_SETTINGS_CHANGED -> handlePIDsListChangedEvent(1)
                    GIULIA_VIRTUAL_SCREEN_2_SETTINGS_CHANGED, GAUGE_VIRTUAL_SCREEN_2_SETTINGS_CHANGED -> handlePIDsListChangedEvent(2)
                    GIULIA_VIRTUAL_SCREEN_3_SETTINGS_CHANGED, GAUGE_VIRTUAL_SCREEN_3_SETTINGS_CHANGED -> handlePIDsListChangedEvent(3)
                    GIULIA_VIRTUAL_SCREEN_4_SETTINGS_CHANGED, GAUGE_VIRTUAL_SCREEN_4_SETTINGS_CHANGED -> handlePIDsListChangedEvent(4)

                    PROFILE_CHANGED_EVENT -> {
                        settings.handleProfileChanged()
                        dataLoggerUpdateQuery()
                        switchSurfaceRenderer(getSurfaceRendererType())
                        renderFrame()
                    }

                    PROFILE_RESET_EVENT -> {
                        dataLoggerUpdateQuery()
                        switchSurfaceRenderer(getSurfaceRendererType())
                        renderFrame()
                    }
                }
            }

            private fun handlePIDsListChangedEvent(id: Int) {
                val behavior = screenBehaviorController.getScreenBehavior(screenId) ?: return

                if (behavior.getCurrentVirtualScreen() == id) {
                    behavior.setCurrentVirtualScreen(id = id)
                }

                dataLoggerUpdateQuery()
                renderFrame()
            }
        }

    fun getLifecycleObserver() = surfaceRendererController

    fun resetSurfaceRenderer() {
        screenId = DefaultScreen.NOT_SET
    }

    fun switchSurfaceRenderer(newScreenId: Identity) {
        this.screenId = newScreenId
        if (isSurfaceRendererScreen(newScreenId)) {
            if (Log.isLoggable(LOG_TAG, Log.DEBUG)) {
                Log.d(LOG_TAG, "[${Thread.currentThread()}] Switch to new surface renderer screen: ${this.screenId} and updating query...")
            }

            val surfaceRenderer = screenBehaviorController.getScreenBehavior(newScreenId)?.getSurfaceRenderer()
            surfaceRendererController.updateSurfaceRenderer(surfaceRenderer)

            val behavior = screenBehaviorController.getScreenBehavior(newScreenId) ?: return

            withDataLogger {
                updateQuery(behavior.query())
            }
        }
        renderFrame()
    }

    private fun dataLoggerUpdateQuery() {
        val behavior = screenBehaviorController.getScreenBehavior(screenId) ?: return
        withDataLogger {
            updateQuery(behavior.query())
        }
    }

    override fun dataLoggerStart() {
        val behavior = screenBehaviorController.getScreenBehavior(screenId) ?: return
        withDataLogger {
            start(behavior.query())
        }
    }

    fun isSurfaceRendererScreen(identity: Identity) =
        identity is SurfaceRendererType || ScreenExtensions.find(identity) != null

    override fun getFeatureDescription(): List<FeatureDescription> =
        mutableListOf(
            FeatureDescription(
                SurfaceRendererType.DRAG_RACING,
                org.obd.graphs.commons.R.drawable.action_drag_race,
                stringProvider.getString(R.string.available_features_drag_race_screen_title)
            ),
            FeatureDescription(
                SurfaceRendererType.GAUGE,
                R.drawable.action_gauge,
                stringProvider.getString(R.string.available_features_gauge_screen_title)
            ),
            FeatureDescription(
                SurfaceRendererType.GIULIA,
                R.drawable.action_giulia_metics,
                stringProvider.getString(R.string.available_features_giulia_screen_title)
            )
        ).apply {
            if (settings.getTripInfoScreenSettings().viewEnabled) {
                add(
                    FeatureDescription(
                        SurfaceRendererType.TRIP_INFO,
                        R.drawable.action_giulia,
                        stringProvider.getString(R.string.available_features_trip_info_screen_title)
                    )
                )
            }
            if (settings.getPerformanceScreenSettings().viewEnabled) {
                add(
                    FeatureDescription(
                        SurfaceRendererType.PERFORMANCE,
                        org.obd.graphs.commons.R.drawable.action_drag_race,
                        stringProvider.getString(R.string.available_features_performance_screen_title)
                    )
                )
            }
            ScreenExtensions.all().filter { it.androidAuto() }.forEach {
                add(FeatureDescription(it.identity, it.icon, it.title(carContext)))
            }
        }

    fun renderFrame() {
        if (isSurfaceRendererScreen(screenId)) {
            surfaceRendererController.renderFrame()
        }
    }

    override fun onCarConfigurationChanged() {
        if (isSurfaceRendererScreen(screenId)) {
            surfaceRendererController.renderFrame()
        }
    }

    override fun onGetTemplate(): Template {
        var template = NavigationTemplate.Builder()

        if (screenId == SurfaceRendererType.GIULIA || screenId == SurfaceRendererType.GAUGE) {
            getVerticalActionStrip()?.let {
                template = template.setMapActionStrip(it)
            }
        }

        return template.setActionStrip(getHorizontalActionStrip()).build()
    }

    override fun onCreate(owner: LifecycleOwner) {
        registerReceiver(carContext, broadcastReceiver) {
            it.addAction(AA_HIGH_FREQ_PID_SELECTION_CHANGED_EVENT)
            it.addAction(LOW_FREQ_PID_SELECTION_CHANGED_EVENT)
            it.addAction(GIULIA_VIRTUAL_SCREEN_1_SETTINGS_CHANGED)
            it.addAction(GIULIA_VIRTUAL_SCREEN_2_SETTINGS_CHANGED)
            it.addAction(GIULIA_VIRTUAL_SCREEN_3_SETTINGS_CHANGED)
            it.addAction(GIULIA_VIRTUAL_SCREEN_4_SETTINGS_CHANGED)
            it.addAction(PROFILE_CHANGED_EVENT)
            it.addAction(PROFILE_RESET_EVENT)
            it.addAction(SCREEN_REFRESH_EVENT)
            it.addAction(AA_VIRTUAL_SCREEN_RENDERER_CHANGED_EVENT)
            it.addAction(AA_TRIP_INFO_PID_SELECTION_CHANGED_EVENT)
            it.addAction(AA_TRIP_INFO_BOTTOM_PID_SELECTION_CHANGED_EVENT)
            it.addAction(AA_PERFORMANCE_PID_SELECTION_CHANGED_EVENT)
            it.addAction(AA_PERFORMANCE_BOTTOM_PID_SELECTION_CHANGED_EVENT)

            it.addAction(GAUGE_VIRTUAL_SCREEN_1_SETTINGS_CHANGED)
            it.addAction(GAUGE_VIRTUAL_SCREEN_2_SETTINGS_CHANGED)
            it.addAction(GAUGE_VIRTUAL_SCREEN_3_SETTINGS_CHANGED)
            it.addAction(GAUGE_VIRTUAL_SCREEN_4_SETTINGS_CHANGED)
            it.addAction(LANGUAGE_CHANGE_EVENT)
            it.addAction(DATA_LOGGER_DTC_NEW_CODES)
        }

        val screenBehavior = screenBehaviorController.getScreenBehavior(screenId) ?: return
        withDataLogger {
            updateQuery(screenBehavior.query())
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        carContext.unregisterReceiver(broadcastReceiver)
        screenBehaviorController.recycle()
    }

    private fun getVerticalActionStrip(): ActionStrip? {
        var added = false
        var builder = ActionStrip.Builder()

        mapOf(
            1 to R.drawable.action_virtual_screen_1,
            2 to R.drawable.action_virtual_screen_2,
            3 to R.drawable.action_virtual_screen_3,
            4 to R.drawable.action_virtual_screen_4
        ).forEach { (k, v) ->
            if (settings.isVirtualScreenEnabled(k)) {
                added = true
                val behavior = screenBehaviorController.getScreenBehavior(screenId)

                val color =
                    if (behavior?.getCurrentVirtualScreen() == k) {
                        CarColor.GREEN
                    } else {
                        mapColor(settings.getColorTheme().actionsBtnVirtualScreensColor)
                    }

                builder =
                    builder.addAction(
                        createAction(carContext, v, color) {
                            parent.invalidate()
                            behavior?.setCurrentVirtualScreen(id = k)
                            dataLoggerUpdateQuery()
                            renderFrame()
                        }
                    )
            }
        }

        return if (added) {
            builder.build()
        } else {
            null
        }
    }

    private fun getSurfaceRendererType(): Identity =
        if (isSurfaceRendererScreen(screenId)) screenId else SurfaceRendererType.GIULIA

    init {
        renderFrame()
    }
}
