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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExtensionMenusTest {
    @Test
    fun `menu item ids map back to the extension id`() {
        assertEquals(100, extensionIdOfMenuItem(drawerMenuItemId(100)))
        assertEquals(100, extensionIdOfMenuItem(viewsMenuItemId(100)))
        assertNotEquals(drawerMenuItemId(100), viewsMenuItemId(100))
    }

    @Test
    fun `a settings item is not mistaken for the item that shows the screen`() {
        assertEquals(100, extensionIdOfSettingsMenuItem(settingsMenuItemId(100)))
        assertNull(extensionIdOfMenuItem(settingsMenuItemId(100)))
        assertNull(extensionIdOfSettingsMenuItem(drawerMenuItemId(100)))
        assertNull(extensionIdOfSettingsMenuItem(viewsMenuItemId(100)))
        assertNull(extensionIdOfSettingsMenuItem(0x7f0a0123))
    }

    @Test
    fun `resource ids are not extension items`() {
        assertNull(extensionIdOfMenuItem(0x7f0a0123))
        assertNull(extensionIdOfMenuItem(0))
    }
}
