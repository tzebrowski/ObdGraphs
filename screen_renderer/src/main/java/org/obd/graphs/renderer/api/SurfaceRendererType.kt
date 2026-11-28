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
package org.obd.graphs.renderer.api

enum class SurfaceRendererType(
    private val code: Int
) : Identity {
    GIULIA(0),
    GAUGE(4),
    DRAG_RACING(1),
    TRIP_INFO(3),
    PERFORMANCE(5)
    ;

    override fun id(): Int = this.code

    companion object {
        /** The type with [value] as its code, or null (e.g. an extension screen's id). */
        fun find(value: Int): SurfaceRendererType? = SurfaceRendererType.values().firstOrNull { it.code == value }

        /** The type with [value] as its code; [GIULIA] for an unknown code (a stored id of a screen no longer built in). */
        fun fromInt(value: Int): SurfaceRendererType = find(value) ?: GIULIA
    }
}
