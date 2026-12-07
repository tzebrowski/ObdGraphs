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

import org.obd.graphs.DiagnosticRequestIDManager
import org.obd.graphs.bl.datalogger.dtc.dtcScanModules
import org.obd.graphs.bl.query.ExtensionQuery
import org.obd.graphs.bl.query.QueryStrategyType
import org.obd.graphs.getContext
import org.obd.metrics.api.model.AdaptiveTimeoutPolicy
import org.obd.metrics.api.model.Adjustments
import org.obd.metrics.api.model.BatchPolicy
import org.obd.metrics.api.model.CachePolicy
import org.obd.metrics.api.model.ErrorsPolicy
import org.obd.metrics.api.model.FormulaExternalParams
import org.obd.metrics.api.model.PidDefinitionCustomization
import org.obd.metrics.api.model.ProducerPolicy
import org.obd.metrics.api.model.STNxxExtensions
import org.obd.metrics.api.model.SniffingPolicy
import java.io.File

internal class AdjustmentsStrategy {
    fun findAdjustmentFor(
        strategy: QueryStrategyType,
        preferences: DataLoggerSettings = dataLoggerSettings.instance()
    ): Adjustments =
        when (strategy) {
            QueryStrategyType.DRAG_RACING_QUERY -> getDragRacingAdjustments(preferences = preferences)
            QueryStrategyType.EXTENSION_QUERY ->
                getDefaultAdjustments(
                    preferences = preferences,
                    commandFrequency = extensionCommandFrequency(preferences)
                )
            else -> getDefaultAdjustments(preferences = preferences)
        }

    // An extension screen may ask for its own rate; ObdMetrics divides 1000 by it, so it must stay positive.
    private fun extensionCommandFrequency(preferences: DataLoggerSettings): Long =
        ExtensionQuery.commandFrequency?.takeIf { it > 0 } ?: preferences.adapter.commandFrequency

    private fun getDragRacingAdjustments(preferences: DataLoggerSettings): Adjustments {
        var builder =
            Adjustments
                .builder()
                .sniffing(SniffingPolicy.builder().enabled(false).build())
                .debugEnabled(preferences.debugLogging)
                .errorsPolicy(
                    ErrorsPolicy
                        .builder()
                        .numberOfRetries(preferences.adapter.maxReconnectNum)
                        .reconnectEnabled(preferences.adapter.reconnectWhenError)
                        .build()
                ).batchPolicy(
                    BatchPolicy
                        .builder()
                        .enabled(preferences.adapter.batchEnabled)
                        .calculateResponseFrames(preferences.adapter.calculateResponseFrames)
                        .mode01BatchSize(preferences.adapter.mode01BatchSize)
                        .otherModesBatchSize(preferences.adapter.otherModesBatchSize)
                        .build()
                ).collectRawConnectorResponseEnabled(false)
                .stNxx(
                    STNxxExtensions
                        .builder()
                        .enabled(dataLoggerSettings.instance().adapter.stnExtensionsEnabled)
                        .promoteSlowGroupsEnabled(false)
                        .promoteAllGroupsEnabled(false)
                        .build()
                ).vehicleMetadataReadingEnabled(false)
                .vehicleCapabilitiesReadingEnabled(false)
                .vehicleDtcReadingEnabled(false)
                .vehicleDtcCleaningEnabled(false)
                .cachePolicy(
                    CachePolicy
                        .builder()
                        .resultCacheEnabled(false)
                        .build()
                ).producerPolicy(
                    ProducerPolicy
                        .builder()
                        .pidPriority(0, 0) // vehicle speed, rpm
                        .pidPriority(5, 10) // atm pressure, ambient temp
                        .pidPriority(4, 4) // atm pressure, ambient temp
                        .conditionalSleepEnabled(false)
                        .build()
                ).adaptiveTimeoutPolicy(
                    AdaptiveTimeoutPolicy
                        .builder()
                        .enabled(preferences.adapter.adaptiveConnectionEnabled)
                        .checkInterval(5000)
                        .commandFrequency(preferences.dragRacingCommandFrequency)
                        .minimumTimeout(10)
                        .build()
                )

        if (dataLoggerSettings.instance().adapter.stnExtensionsEnabled) {
            val highPriorityOverridePolicy =
                PidDefinitionCustomization.builder().priority(0).build()
            builder =
                builder
                    .override(Pid.ATM_PRESSURE_PID_ID.id, highPriorityOverridePolicy)
                    .override(Pid.AMBIENT_TEMP_PID_ID.id, highPriorityOverridePolicy)
                    .override(Pid.DYNAMIC_SELECTOR_PID_ID.id, highPriorityOverridePolicy)
                    .override(
                        Pid.ENGINE_TORQUE_PID_ID.id,
                        PidDefinitionCustomization.builder().priority(4).build()
                    )
        }

        return builder.build()
    }

    private fun getDefaultAdjustments(
        preferences: DataLoggerSettings,
        commandFrequency: Long = preferences.adapter.commandFrequency
    ) =
        Adjustments
            .builder()
            .sniffing(SniffingPolicy.builder().enabled(false).build())
            .debugEnabled(preferences.debugLogging)
            .override(
                Pid.DISTANCE_PID_ID.id,
                PidDefinitionCustomization.builder().lastInTheQuery(true).build()
            ).formulaExternalParams(
                FormulaExternalParams
                    .builder()
                    .param("unit_tank_size", preferences.fuelTankSize)
                    .build()
            ).errorsPolicy(
                ErrorsPolicy
                    .builder()
                    .continueOnError(preferences.adapter.continueOnError)
                    .numberOfRetries(preferences.adapter.maxReconnectNum)
                    .reconnectEnabled(preferences.adapter.reconnectWhenError)
                    .build()
            ).batchPolicy(
                BatchPolicy
                    .builder()
                    .enabled(preferences.adapter.batchEnabled)
                    .strictValidationEnabled(preferences.adapter.batchStrictValidationEnabled)
                    .calculateResponseFrames(preferences.adapter.calculateResponseFrames)
                    .mode01BatchSize(preferences.adapter.mode01BatchSize)
                    .otherModesBatchSize(preferences.adapter.otherModesBatchSize)
                    .build()
            ).collectRawConnectorResponseEnabled(preferences.dumpRawConnectorResponse)
            .stNxx(
                STNxxExtensions
                    .builder()
                    .promoteSlowGroupsEnabled(false)
                    .stripWhitespaces(dataLoggerSettings.instance().adapter.connectionType != "mock")
                    .promoteAllGroupsEnabled(preferences.adapter.stnIgnorePIDsPriorities)
                    .enabled(preferences.adapter.stnExtensionsEnabled)
                    .build()
            ).vehicleMetadataReadingEnabled(preferences.adapter.vehicleMetadataReadingEnabled)
            // DTC reads are stamped and kept per vehicle by VIN; with metadata reading off the init still
            // reads the VIN alone (one request), so a change of car is seen on every connect.
            .vehicleMetadataVinReadingEnabled(preferences.adapter.dtcEnabled)
            .vehicleCapabilitiesReadingEnabled(preferences.adapter.vehicleCapabilitiesReadingEnabled)
            // With modules configured, the read on connect is a module scan scheduled by
            // WorkflowOrchestrator.onRunning; ObdMetrics' own read covers the default header only and
            // left untagged codes behind (replacing the grouped list, leaking into the next scan).
            .vehicleDtcReadingEnabled(
                preferences.adapter.dtcEnabled && dtcScanModules(DiagnosticRequestIDManager.getMappings(), emptySet()).isEmpty()
            ).vehicleDtcCleaningEnabled(preferences.adapter.dtcAutoCleanup)
            .cachePolicy(
                CachePolicy
                    .builder()
                    .resultCacheFilePath(
                        File(
                            getContext()?.cacheDir,
                            "formula_cache.json"
                        ).absolutePath
                    ).storeResultCacheOnDisk(false)
                    .resultCacheEnabled(preferences.adapter.resultsCacheEnabled)
                    .build()
            ).producerPolicy(
                ProducerPolicy
                    .builder()
                    .conditionalSleepEnabled(preferences.adapter.adaptiveConnectionEnabled)
                    .conditionalSleepSliceSize(10)
                    .build()
            ).adaptiveTimeoutPolicy(
                AdaptiveTimeoutPolicy
                    .builder()
                    .enabled(preferences.adapter.adaptiveConnectionEnabled)
                    .checkInterval(5000)
                    .commandFrequency(commandFrequency)
                    .minimumTimeout(10)
                    .build()
            ).build()
}
