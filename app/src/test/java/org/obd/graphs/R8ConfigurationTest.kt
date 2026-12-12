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
package org.obd.graphs

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.util.Properties

/**
 * Release builds run R8 (doc/specs/r8-opt-in-obfuscation.md), which unit tests cannot. In full mode R8 strips
 * `@kotlin.Metadata`, and Jackson's KotlinModule then fails on every Kotlin class it builds: no PID sort order
 * loaded in release builds. Pins compat mode.
 */
class R8ConfigurationTest {
    @Test
    fun `R8 runs in compat mode so Kotlin metadata survives release builds`() {
        val file = listOf(File("gradle.properties"), File("../gradle.properties")).first { it.isFile && it.readText().contains("android.useAndroidX") }
        val properties = Properties().apply { file.inputStream().use { load(it) } }

        assertEquals("false", properties.getProperty("android.enableR8.fullMode"))
    }
}
