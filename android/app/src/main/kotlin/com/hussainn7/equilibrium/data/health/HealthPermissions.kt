package com.hussainn7.equilibrium.data.health

import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.Vo2MaxRecord

/**
 * What to ask for. Ask for [data] first, and for [history] and [background] on their own
 * later: Health Connect shows them on separate screens and only after data was shared.
 * A set is empty when this phone does not support it.
 */
data class HealthPermissions(val data: Set<String>, val history: Set<String>, val background: Set<String>) {
    companion object {
        private val recordTypes = setOf(
            SleepSessionRecord::class, HeartRateRecord::class, HeartRateVariabilityRmssdRecord::class,
            RestingHeartRateRecord::class, RespiratoryRateRecord::class, OxygenSaturationRecord::class,
            StepsRecord::class, DistanceRecord::class, ActiveCaloriesBurnedRecord::class,
            TotalCaloriesBurnedRecord::class, ExerciseSessionRecord::class, Vo2MaxRecord::class,
        )

        internal fun supported(hasFeature: (Int) -> Boolean): HealthPermissions {
            val types = if (hasFeature(HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE)) {
                recordTypes + SkinTemperatureRecord::class
            } else {
                recordTypes
            }
            fun optional(feature: Int, permission: String) = if (hasFeature(feature)) setOf(permission) else emptySet()
            return HealthPermissions(
                data = types.map { HealthPermission.getReadPermission(it) }.toSet(),
                history = optional(
                    HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY,
                    HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY,
                ),
                background = optional(
                    HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND,
                    HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND,
                ),
            )
        }
    }
}
