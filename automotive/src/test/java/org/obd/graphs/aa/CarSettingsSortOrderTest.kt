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
package org.obd.graphs.aa

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.car.app.CarContext
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.obd.graphs.ViewPreferencesSerializer
import org.obd.graphs.preferences.setPreferencesContext
import org.obd.graphs.setActivityContext

private const val SORT_ORDER_ENABLED = "pref.pids.custom_order.enabled"
private const val LEGACY_AA_SORT_ORDER_ENABLED = "pref.aa.virtual_screens.sort_order.enabled"
private const val GIULIA_CURRENT = "pref.aa.pids.vs.current"
private const val GAUGE_CURRENT = "pref.aa.gauge.pids.vs.current"

class CarSettingsSortOrderTest {
    private companion object {
        // Prefs can be set only once per JVM, so every test shares one instance and clears it.
        val prefs = InMemoryPrefs()

        // Held here: the app keeps only a weak reference. The colour constants CarSettings uses resolve through it.
        val appContext = mockk<ContextWrapper>(relaxed = true)
    }

    @Before
    fun setUp() {
        val context = mockk<Context>(relaxed = true)
        every { context.applicationContext } returns context
        every { context.getSharedPreferences(any(), any()) } returns prefs
        setPreferencesContext(context)
        setActivityContext(appContext)

        prefs.values.clear()
        prefs.values[SORT_ORDER_ENABLED] = true
        // Present so the constructor does not copy the Giulia selection over the gauges.
        prefs.values["pref.aa.gauge.pids.selected"] = setOf<String>()
    }

    @Test
    fun `gauge screen keeps its own order after the Giulia screen loads its order`() {
        storeOrder("pref.aa.pids.profile_1", 1L, 2L, 3L)
        storeOrder("pref.aa.gauge.pids.profile_2", 30L, 10L, 20L)
        val settings = CarSettings(mockk(relaxed = true))

        settings.getGaugeScreenSettings().setVirtualScreen(2)
        settings.getGiuliaScreenSettings().setVirtualScreen(1)

        assertEquals(mapOf(30L to 0, 10L to 1, 20L to 2), settings.getGaugeScreenSettings().getPIDsSortOrder())
        assertEquals(mapOf(1L to 0, 2L to 1, 3L to 2), settings.getGiuliaScreenSettings().getPIDsSortOrder())
    }

    @Test
    fun `gauge order is read from the current gauge virtual screen without selecting it first`() {
        prefs.values[GIULIA_CURRENT] = "pref.aa.pids.profile_1"
        prefs.values[GAUGE_CURRENT] = "pref.aa.gauge.pids.profile_3"
        storeOrder("pref.aa.pids.profile_1", 1L, 2L)
        storeOrder("pref.aa.gauge.pids.profile_3", 20L, 10L)

        val settings = CarSettings(mockk<CarContext>(relaxed = true))

        assertEquals(mapOf(20L to 0, 10L to 1), settings.getGaugeScreenSettings().getPIDsSortOrder())
    }

    @Test
    fun `an order dragged on the phone applies without reselecting the virtual screen`() {
        prefs.values[GAUGE_CURRENT] = "pref.aa.gauge.pids.profile_1"
        storeOrder("pref.aa.gauge.pids.profile_1", 10L, 20L)
        val settings = CarSettings(mockk(relaxed = true))
        settings.getGaugeScreenSettings().getPIDsSortOrder()

        storeOrder("pref.aa.gauge.pids.profile_1", 20L, 10L)

        assertEquals(mapOf(20L to 0, 10L to 1), settings.getGaugeScreenSettings().getPIDsSortOrder())
    }

    @Test
    fun `gauge default virtual screen is the first gauge screen, not the first Giulia screen`() {
        storeOrder("pref.aa.pids.profile_1", 1L, 2L)
        storeOrder("pref.aa.gauge.pids.profile_1", 20L, 10L)

        val settings = CarSettings(mockk(relaxed = true))

        assertEquals(mapOf(20L to 0, 10L to 1), settings.getGaugeScreenSettings().getPIDsSortOrder())
    }

    @Test
    fun `no order when sorting is disabled`() {
        prefs.values[SORT_ORDER_ENABLED] = false
        storeOrder("pref.aa.gauge.pids.profile_1", 20L, 10L)

        val settings = CarSettings(mockk(relaxed = true))

        assertNull(settings.getGaugeScreenSettings().getPIDsSortOrder())
        assertNull(settings.getGiuliaScreenSettings().getPIDsSortOrder())
    }

    @Test
    fun `the AA screens follow the shared custom PID order setting`() {
        prefs.values[SORT_ORDER_ENABLED] = true
        storeOrder("pref.aa.gauge.pids.profile_1", 20L, 10L)

        val settings = CarSettings(mockk(relaxed = true))

        assertEquals(mapOf(20L to 0, 10L to 1), settings.getGaugeScreenSettings().getPIDsSortOrder())
        assertEquals(true, settings.getGaugeScreenSettings().isPIDsSortOrderEnabled())
    }

    @Test
    fun `an enabled former AA switch turns the shared setting on and is removed`() {
        prefs.values.remove(SORT_ORDER_ENABLED)
        prefs.values[LEGACY_AA_SORT_ORDER_ENABLED] = true
        storeOrder("pref.aa.gauge.pids.profile_1", 20L, 10L)

        val settings = CarSettings(mockk(relaxed = true))

        assertEquals(mapOf(20L to 0, 10L to 1), settings.getGaugeScreenSettings().getPIDsSortOrder())
        assertEquals(true, prefs.values[SORT_ORDER_ENABLED])
        assertFalse(prefs.values.containsKey(LEGACY_AA_SORT_ORDER_ENABLED))
    }

    @Test
    fun `a disabled former AA switch leaves the shared setting as it is`() {
        prefs.values[SORT_ORDER_ENABLED] = true
        prefs.values[LEGACY_AA_SORT_ORDER_ENABLED] = false
        storeOrder("pref.aa.gauge.pids.profile_1", 20L, 10L)

        val settings = CarSettings(mockk(relaxed = true))

        assertEquals(mapOf(20L to 0, 10L to 1), settings.getGaugeScreenSettings().getPIDsSortOrder())
        assertFalse(prefs.values.containsKey(LEGACY_AA_SORT_ORDER_ENABLED))
    }

    @Test
    fun `a disabled former AA switch does not enable the order`() {
        prefs.values[SORT_ORDER_ENABLED] = false
        prefs.values[LEGACY_AA_SORT_ORDER_ENABLED] = false
        storeOrder("pref.aa.gauge.pids.profile_1", 20L, 10L)

        val settings = CarSettings(mockk(relaxed = true))

        assertNull(settings.getGaugeScreenSettings().getPIDsSortOrder())
    }

    private fun storeOrder(
        virtualScreenKey: String,
        vararg ids: Long
    ) = ViewPreferencesSerializer("$virtualScreenKey.view.settings").store(ids.toList())
}

private class InMemoryPrefs : SharedPreferences {
    val values = mutableMapOf<String, Any?>()

    override fun getAll(): MutableMap<String, *> = values

    override fun getString(
        key: String?,
        defValue: String?
    ): String? = values[key] as String? ?: defValue

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(
        key: String?,
        defValues: MutableSet<String>?
    ): MutableSet<String>? = (values[key] as Set<String>?)?.toMutableSet() ?: defValues

    override fun getInt(
        key: String?,
        defValue: Int
    ): Int = values[key] as Int? ?: defValue

    override fun getLong(
        key: String?,
        defValue: Long
    ): Long = values[key] as Long? ?: defValue

    override fun getFloat(
        key: String?,
        defValue: Float
    ): Float = values[key] as Float? ?: defValue

    override fun getBoolean(
        key: String?,
        defValue: Boolean
    ): Boolean = values[key] as Boolean? ?: defValue

    override fun contains(key: String?): Boolean = values.containsKey(key)

    override fun edit(): SharedPreferences.Editor = Editor()

    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

    private inner class Editor : SharedPreferences.Editor {
        override fun putString(
            key: String,
            value: String?
        ) = apply { values[key] = value }

        override fun putStringSet(
            key: String,
            value: MutableSet<String>?
        ) = apply { values[key] = value?.toSet() }

        override fun putInt(
            key: String,
            value: Int
        ) = apply { values[key] = value }

        override fun putLong(
            key: String,
            value: Long
        ) = apply { values[key] = value }

        override fun putFloat(
            key: String,
            value: Float
        ) = apply { values[key] = value }

        override fun putBoolean(
            key: String,
            value: Boolean
        ) = apply { values[key] = value }

        override fun remove(key: String) = apply { values.remove(key) }

        override fun clear() = apply { values.clear() }

        override fun commit(): Boolean = true

        override fun apply() {}
    }
}
