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

import android.content.SharedPreferences
import android.os.Bundle
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.obd.graphs.preferences.Prefs

class ShownExtensionTest {
    @Before
    fun setup() {
        val prefs = mockk<SharedPreferences>()
        every { prefs.getInt(PREF_SCREEN_EXTENSION_LAST, -1) } returns 101
        mockkStatic("org.obd.graphs.preferences.PreferencesKt")
        every { Prefs } returns prefs
    }

    @After
    fun tearDown() = unmockkAll()

    private fun arguments(id: Int) = mockk<Bundle> { every { getInt(ARG_SCREEN_EXTENSION_ID, -1) } returns id }

    // Opened 100, then 101, then Back: 100 is on screen, 101 is the last opened.
    @Test
    fun `the destination's argument wins over the extension opened last`() {
        assertEquals(100, shownExtensionId(arguments(100)))
    }

    @Test
    fun `without an argument the extension opened last is used`() {
        assertEquals(101, shownExtensionId(null))
        assertEquals(101, shownExtensionId(arguments(-1)))
    }
}
