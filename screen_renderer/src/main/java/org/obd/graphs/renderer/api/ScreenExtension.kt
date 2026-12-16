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
import android.util.Log
import org.obd.graphs.Modules
import org.obd.graphs.bl.collector.MetricsCollector
import java.util.ServiceLoader

/** Smallest id an extension screen may use; 0-99 belong to [SurfaceRendererType] and the built-in screens. */
const val SCREEN_EXTENSION_MIN_ID = 100

// Ids of built-in Android Auto screens above SCREEN_EXTENSION_MIN_ID (routines, DTC).
private val RESERVED_SCREEN_IDS = setOf(222, 223)

private const val LOG_TAG = "ScreenExtensions"

/**
 * A surface screen contributed by a module that is not part of this repository. Modules are found at runtime
 * with [ServiceLoader] (`META-INF/services/org.obd.graphs.renderer.api.ScreenExtension`); a build without
 * any registers none and the app behaves as before. Spec: `doc/specs/screen-extensions.md`.
 */
interface ScreenExtension {
    /** Stable id, at least [SCREEN_EXTENSION_MIN_ID]; stored as the last visited Android Auto screen. */
    val identity: Identity

    fun title(context: Context): String

    /** Drawable resource id of the menu icon. */
    val icon: Int

    /** The PIDs the screen polls; fixed, not user-selectable. */
    fun queryPids(): Set<Long>

    /** PID resource files (file name to display name) the screen needs; always loaded, listed in the PID modules. */
    fun registryModules(): Map<String, String> = emptyMap()

    /** Offered in the phone's left drawer and in the bottom bar's views menu. */
    fun phone(): Boolean = true

    /** Offered in Android Auto's Available screens. */
    fun androidAuto(): Boolean = true

    /** Phone frame rate (frames per second). */
    fun frameRate(): Int = 10

    /**
     * Query rounds per second while the screen is shown: the adapter's pause between two rounds is 1000 / this ms
     * (`AdaptiveTimeoutPolicy.commandFrequency`). Null keeps the adapter setting (`pref.adapter.command.freq`).
     * Read each time the screen's query is sent, so it may come from the extension's own settings.
     */
    fun commandFrequency(): Long? = null

    /**
     * XML resource of the screen's settings (a `PreferenceScreen` of androidx.preference), or null for none.
     * Listed under Settings > Views by the screen's title, and opened from the phone's left drawer and View
     * configuration; values go to the app's default shared preferences. One level only (categories, no
     * nested `PreferenceScreen`): a nested screen is looked up in the app's own XML.
     */
    fun preferences(): Int? = null

    fun createRenderer(
        context: Context,
        settings: ScreenSettings,
        metricsCollector: MetricsCollector,
        fps: Fps
    ): SurfaceRenderer
}

object ScreenExtensions {
    private val loaded: List<ScreenExtension> by lazy {
        val found =
            try {
                ServiceLoader.load(ScreenExtension::class.java, ScreenExtension::class.java.classLoader).toList()
            } catch (e: Throwable) {
                Log.e(LOG_TAG, "Failed to load screen extensions", e)
                emptyList()
            }
        validated(found).also { list ->
            Modules.registerExtensionModules(list.fold(mutableMapOf()) { acc, it -> acc.apply { putAll(it.registryModules()) } })
            Log.i(LOG_TAG, "Screen extensions: ${list.map { it.identity.id() }}")
        }
    }

    /** Every registered extension, by id. Also registers their PID modules with [Modules] on first use. */
    fun all(): List<ScreenExtension> = loaded

    fun find(id: Int): ScreenExtension? = all().firstOrNull { it.identity.id() == id }

    fun find(identity: Identity): ScreenExtension? = find(identity.id())

    /** Drops extensions with an id below [SCREEN_EXTENSION_MIN_ID], reserved or already taken; sorted by id. */
    internal fun validated(found: Iterable<ScreenExtension>): List<ScreenExtension> {
        val seen = mutableSetOf<Int>()
        return found
            .filter {
                val id = it.identity.id()
                id >= SCREEN_EXTENSION_MIN_ID && id !in RESERVED_SCREEN_IDS && seen.add(id)
            }
            .sortedBy { it.identity.id() }
    }
}
