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

import android.util.Log
import java.net.URL
import java.util.ServiceLoader
import java.util.concurrent.ConcurrentHashMap

private const val LOG_TAG = "ResourceProviders"

/**
 * Supplies a PID module (a registry file such as `abs_module.json`) in place of the plain classpath resource, for
 * example one stored in another form and turned back into the file when it is opened. Found with [ServiceLoader]
 * (`META-INF/services/org.obd.graphs.ResourceProvider`); a build without one loads every module from the classpath.
 *
 * A module a provider supplies is PRIVATE: the app never shows or stores its PIDs' definitions (formula, PID code,
 * mode, CAN header); only their alert thresholds can be edited ([ResourceProviders.isPrivate]).
 */
interface ResourceProvider {
    /** URL whose stream yields the module [name], or null when this provider does not hold it. */
    fun url(name: String): URL?
}

object ResourceProviders {
    private val privateModules = ConcurrentHashMap<String, Boolean>()

    /** Replaces the ServiceLoader providers in unit tests; null = the real ones. */
    var testProviders: List<ResourceProvider>? = null
        set(value) {
            field = value
            privateModules.clear()
        }

    private val loaded: List<ResourceProvider> by lazy {
        try {
            ServiceLoader.load(ResourceProvider::class.java, ResourceProvider::class.java.classLoader).toList()
        } catch (e: Throwable) {
            Log.e(LOG_TAG, "Failed to load resource providers", e)
            emptyList()
        }
    }

    /** True when a provider supplies the module [name] (a PID's `resourceFile`): its definitions must stay hidden. */
    fun isPrivate(name: String?): Boolean =
        name != null && privateModules.getOrPut(name) { urlFor(name) != null }

    /** The first provider's URL for [name], else null (the caller then uses the classpath resource). */
    fun urlFor(name: String, providers: List<ResourceProvider> = testProviders ?: loaded): URL? =
        providers.firstNotNullOfOrNull {
            try {
                it.url(name)
            } catch (e: Throwable) {
                Log.e(LOG_TAG, "Resource provider failed for $name", e)
                null
            }
        }
}
