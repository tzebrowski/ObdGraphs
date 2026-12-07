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
package org.obd.graphs.bl.query

/**
 * Fixed query of an extension screen: the PIDs and command frequency its screen behavior sets through
 * [Query.setExtension]; collector updates do not change it. One strategy serves every extension, so
 * [QueryStrategyType] stays closed.
 */
internal class ExtensionQueryStrategy : QueryStrategy() {
    private var commandFrequency: Long? = null

    fun set(newPIDs: Set<Long>, commandFrequency: Long?) {
        super.update(newPIDs)
        this.commandFrequency = commandFrequency
    }

    override fun update(newPIDs: Set<Long>) {}

    override fun getPIDs(): MutableSet<Long> = pids.toMutableSet()

    override fun commandFrequency(): Long? = commandFrequency
}
