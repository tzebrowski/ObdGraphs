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
package org.obd.graphs.preferences.pid

import org.junit.Assert.assertEquals
import org.junit.Test

class PidDefinitionDialogModeTest {
    @Test
    fun `select all warns only in the dialogs listing the whole PID registry`() {
        val warned =
            listOf("trip_info", "trip_info_bottom", "performance", "performance_bottom", "low", "high", "dashboard")
                .filter { PidDefinitionDialogMode.fromString(it).warnsOnSelectAll }

        assertEquals(listOf("trip_info", "performance"), warned)
    }

    @Test
    fun `only the screens gated by the custom PID order setting gate dragging`() {
        val gated = listOf("graph", "gauge", "giulia", "aa")
        listOf(
            "edit", "alert", "trip_info", "trip_info_bottom", "performance", "performance_bottom", "low", "high",
            "dashboard", "graph", "gauge", "giulia", "aa", "extension_x"
        ).forEach {
            assertEquals(it, it in gated, PidDefinitionDialogMode.fromString(it).dragOrderFollowsCustomOrderSetting)
        }
    }
}
