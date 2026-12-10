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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExtensionPreferencesTest {
    @Test
    fun `an extension settings key maps back to its id`() {
        assertEquals(100, extensionIdOfPreferencesKey(extensionPreferencesKey(100)))
    }

    @Test
    fun `other keys are not extension settings`() {
        assertNull(extensionIdOfPreferencesKey(PREFERENCE_SCREEN_KEY_VIEWS))
        assertNull(extensionIdOfPreferencesKey("pref.extension."))
        assertNull(extensionIdOfPreferencesKey("pref.extension.abc"))
        assertNull(extensionIdOfPreferencesKey(null))
    }
}
