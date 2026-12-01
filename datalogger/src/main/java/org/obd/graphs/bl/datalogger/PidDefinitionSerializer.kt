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
@file:Suppress("DEPRECATION")

package org.obd.graphs.bl.datalogger

import android.util.Log
import com.fasterxml.jackson.core.JsonParser
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.KotlinModule
import org.obd.graphs.preferences.Prefs
import org.obd.graphs.preferences.updateString
import org.obd.metrics.pid.PidDefinition

private var mapper =
    ObjectMapper().apply {
        registerModule(KotlinModule())
        configure(JsonParser.Feature.ALLOW_UNQUOTED_FIELD_NAMES, true)
        configure(JsonParser.Feature.ALLOW_UNQUOTED_CONTROL_CHARS, true)
        configure(JsonParser.Feature.IGNORE_UNDEFINED, true)
        configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
    }

private const val PREF_KEY = "pref.pid.registry.overrides.pid"
private const val TAG = "PID_SER"

/**
 * Stores the user's changes to a registry PID. A private PID ([isPrivate]) stores only its id and alert thresholds:
 * the stored JSON is in the profile backup file, so its definition must never be written here.
 */
fun PidDefinition.serialize() =
    try {
        Prefs.updateString(key(), mapper.writeValueAsString(if (isPrivate) privateOverride() else this)).commit()
    } catch (e: Throwable) {
        Log.e(TAG, "Failed to serialize, PID id=$id", e)
        null
    }

fun PidDefinition.deserialize(): PidDefinition? =
    try {
        val data = Prefs.getString(key(), null)
        if (data == null) null else mapper.readValue(data, PidDefinition::class.java)
    } catch (e: Throwable) {
        Log.e(TAG, "Failed to deserialize, PID id=$id", e)
        null
    }

/** Rewrites a private PID's stored override without its definition (one stored before PIDs were private). */
fun PidDefinition.scrubPrivateOverride() {
    if (isPrivate && Prefs.getString(key(), null)?.contains("\"formula\"") == true) serialize()
}

private fun PidDefinition.privateOverride(): Map<String, Any?> =
    mapOf("id" to id, "alert" to mapOf("lowerThreshold" to alert.lowerThreshold, "upperThreshold" to alert.upperThreshold))

private fun PidDefinition.key() = "$PREF_KEY.$id"
