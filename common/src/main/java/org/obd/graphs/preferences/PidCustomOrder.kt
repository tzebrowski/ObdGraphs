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
package org.obd.graphs.preferences

/**
 * The one switch for drag-and-drop PID order (spec doc/specs/pid-custom-order-setting.md): phone Graph, Gauge and
 * Giulia screens and the Android Auto Giulia and Gauge screens. Lives under "Manage OBD2 PIDs settings".
 */
const val PREF_PIDS_CUSTOM_ORDER_ENABLED = "pref.pids.custom_order.enabled"

/** The former AA-only switch. Read once by [migrateLegacyPidOrderSetting], then removed. */
const val PREF_LEGACY_AA_SORT_ORDER_ENABLED = "pref.aa.virtual_screens.sort_order.enabled"

fun isPidCustomOrderEnabled(): Boolean {
    migrateLegacyPidOrderSetting()
    return Prefs.getBoolean(PREF_PIDS_CUSTOM_ORDER_ENABLED, false)
}

/**
 * Folds the old AA switch into the shared one: on in either means on, so nobody loses an order they use. Runs on
 * every read because a profile stored before the merge can bring the old key back when it is loaded.
 */
fun migrateLegacyPidOrderSetting() {
    if (!Prefs.contains(PREF_LEGACY_AA_SORT_ORDER_ENABLED)) return

    val aaEnabled = Prefs.getBoolean(PREF_LEGACY_AA_SORT_ORDER_ENABLED, false)
    val editor = Prefs.edit()
    if (aaEnabled) editor.putBoolean(PREF_PIDS_CUSTOM_ORDER_ENABLED, true)
    editor.remove(PREF_LEGACY_AA_SORT_ORDER_ENABLED).apply()
}
