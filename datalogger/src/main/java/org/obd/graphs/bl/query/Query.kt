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

interface Query : java.io.Serializable {
    fun getDefaultPIDs(): Set<Long>
    fun getIDs(): MutableSet<Long>
    fun getStrategy(): QueryStrategyType
    fun setStrategy(queryStrategyType: QueryStrategyType): Query
    fun update(newPIDs: Set<Long>): Query
    fun filterBy(filter: String): Set<Long>
    fun apply(filter: String): Query
    fun apply(filter: Set<Long>): Query

    /**
     * Sets this query's extension screen part (`EXTENSION_QUERY`): its fixed PIDs and its own command frequency
     * (query rounds per second, null = the adapter setting). Kept per query, so each screen behavior (phone,
     * Android Auto) and the copy sent to the data logger carry their own.
     */
    fun setExtension(pids: Set<Long>, commandFrequency: Long?): Query

    /** Command frequency the current strategy asks for, null = the adapter setting. */
    fun getCommandFrequency(): Long?

    /** True when [other] polls the same PIDs at the same rate, so the running query need not be replaced. */
    fun isSameAs(other: Query): Boolean = getIDs() == other.getIDs() && getCommandFrequency() == other.getCommandFrequency()

    companion object {
        fun instance(queryStrategyType: QueryStrategyType = QueryStrategyType.SHARED_QUERY): Query = QueryStrategyOrchestrator().apply {
            setStrategy(queryStrategyType)
        }
    }
}
