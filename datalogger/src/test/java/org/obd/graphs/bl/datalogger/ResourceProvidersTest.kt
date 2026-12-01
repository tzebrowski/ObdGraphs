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
package org.obd.graphs.bl.datalogger

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.obd.graphs.ResourceProvider
import org.obd.graphs.ResourceProviders
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.URL

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class ResourceProvidersTest {
    private fun provider(vararg names: String) =
        object : ResourceProvider {
            override fun url(name: String): URL? = if (name in names) URL("file:///provided/$name") else null
        }

    private val failing =
        object : ResourceProvider {
            override fun url(name: String): URL? = throw IllegalStateException("broken")
        }

    @Test
    fun noProviderAnswersMeansClasspath() {
        assertNull(ResourceProviders.urlFor("mode01.json", listOf(provider("a.json"))))
        assertNull(ResourceProviders.urlFor("mode01.json", emptyList()))
    }

    @Test
    fun firstProviderHoldingTheNameWins() {
        val url = ResourceProviders.urlFor("b.json", listOf(provider("a.json"), provider("b.json"), provider("b.json", "c")))
        assertEquals(URL("file:///provided/b.json"), url)
    }

    @Test
    fun aFailingProviderIsSkipped() {
        assertEquals(URL("file:///provided/a.json"), ResourceProviders.urlFor("a.json", listOf(failing, provider("a.json"))))
    }
}
