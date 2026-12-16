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
package org.obd.graphs.ui.extension

import android.os.Bundle
import org.obd.graphs.R
import org.obd.graphs.preferences.Prefs
import org.obd.graphs.renderer.api.Identity
import org.obd.graphs.renderer.api.ScreenExtension
import org.obd.graphs.renderer.api.ScreenExtensions
import org.obd.graphs.renderer.api.ScreenSettings
import org.obd.graphs.ui.SurfaceRendererFragment

/** Navigation argument: the id of the [ScreenExtension] to show. */
const val ARG_SCREEN_EXTENSION_ID = "screen.extension.id"

/** The extension shown last; read when the destination is restored without arguments (last visited screen). */
const val PREF_SCREEN_EXTENSION_LAST = "pref.navigation.screen_extension.last"

/**
 * The extension a destination with [arguments] shows. The arguments come first: after Back the extension on screen
 * is not the one opened last.
 */
internal fun shownExtensionId(arguments: Bundle?): Int =
    arguments?.getInt(ARG_SCREEN_EXTENSION_ID, -1)?.takeIf { it >= 0 } ?: Prefs.getInt(PREF_SCREEN_EXTENSION_LAST, -1)

/** One destination for every [ScreenExtension]; which one comes from [ARG_SCREEN_EXTENSION_ID]. */
internal class ExtensionRendererFragment : SurfaceRendererFragment(R.layout.fragment_extension) {
    private val extension: ScreenExtension by lazy {
        val id = shownExtensionId(arguments)
        ScreenExtensions.find(id) ?: throw IllegalStateException("No screen extension with id $id")
    }

    override val surfaceRendererType: Identity
        get() = extension.identity

    override val screenSettings: ScreenSettings by lazy { ExtensionScreenSettings(extension) }
}

internal class ExtensionScreenSettings(
    private val extension: ScreenExtension
) : ScreenSettings {
    override fun isStatisticsEnabled(): Boolean = false

    override fun getSurfaceFrameRate(): Int = extension.frameRate()

    override fun isStatusPanelEnabled(): Boolean = false
}
