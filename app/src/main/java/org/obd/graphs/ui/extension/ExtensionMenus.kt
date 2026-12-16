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

// Menu item ids of screen extensions, added at runtime: base + extension id. Resource ids are 0x7f......,
// so these ranges cannot clash with ids from the menu XML.
private const val DRAWER_ITEM_BASE = 0x00E00000
private const val VIEWS_ITEM_BASE = 0x00E10000
private const val SETTINGS_ITEM_BASE = 0x00E20000
private const val RANGE = 0x10000

/** Id of the left drawer item of the extension with [extensionId]. */
internal fun drawerMenuItemId(extensionId: Int): Int = DRAWER_ITEM_BASE + extensionId

/** Id of the bottom bar views-menu item of the extension with [extensionId]. */
internal fun viewsMenuItemId(extensionId: Int): Int = VIEWS_ITEM_BASE + extensionId

/** Id of the left drawer "Settings" item of the extension with [extensionId]. */
internal fun settingsMenuItemId(extensionId: Int): Int = SETTINGS_ITEM_BASE + extensionId

/** The extension id a settings item stands for, or null for any other item. */
internal fun extensionIdOfSettingsMenuItem(itemId: Int): Int? =
    if (itemId in SETTINGS_ITEM_BASE until SETTINGS_ITEM_BASE + RANGE) itemId - SETTINGS_ITEM_BASE else null

/** The extension id a menu item that shows its screen stands for, or null for any other item. */
internal fun extensionIdOfMenuItem(itemId: Int): Int? =
    when (itemId) {
        in DRAWER_ITEM_BASE until DRAWER_ITEM_BASE + RANGE -> itemId - DRAWER_ITEM_BASE
        in VIEWS_ITEM_BASE until VIEWS_ITEM_BASE + RANGE -> itemId - VIEWS_ITEM_BASE
        else -> null
    }
