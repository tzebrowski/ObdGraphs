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

/** Settings > Views: the views screen extension settings are listed in. */
internal const val PREFERENCE_SCREEN_KEY_VIEWS = "pref.views"

private const val EXTENSION_PREFERENCES_PREFIX = "pref.extension."

/** Key of the settings screen of the screen extension [id] (`ScreenExtension.preferences()`). */
internal fun extensionPreferencesKey(id: Int): String = "$EXTENSION_PREFERENCES_PREFIX$id"

/** The extension id of an [extensionPreferencesKey], null for any other key. */
internal fun extensionIdOfPreferencesKey(key: String?): Int? =
    key?.takeIf { it.startsWith(EXTENSION_PREFERENCES_PREFIX) }?.removePrefix(EXTENSION_PREFERENCES_PREFIX)?.toIntOrNull()
