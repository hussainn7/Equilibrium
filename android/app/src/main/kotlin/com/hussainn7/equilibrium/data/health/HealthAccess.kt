package com.hussainn7.equilibrium.data.health

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.PermissionController
import com.hussainn7.equilibrium.core.data.HealthSource

enum class HealthStatus {
    AVAILABLE,

    /** Health Connect is there but too old. */
    NEEDS_UPDATE,

    /** Not installed, or this phone cannot have it. */
    MISSING,
}

/** The phone's health store as the rest of the app sees it. */
interface HealthAccess {
    val status: HealthStatus
    val permissions: HealthPermissions

    suspend fun granted(): Set<String>

    fun source(granted: Set<String>): HealthSource
}

class HealthConnectAccess(private val context: Context) : HealthAccess {
    private val client by lazy { HealthConnectClient.getOrCreate(context) }

    override val status: HealthStatus
        get() = when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthStatus.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthStatus.NEEDS_UPDATE
            else -> HealthStatus.MISSING
        }

    override val permissions: HealthPermissions
        get() = HealthPermissions.supported { status == HealthStatus.AVAILABLE && has(it) }

    override suspend fun granted(): Set<String> = client.permissionController.getGrantedPermissions()

    override fun source(granted: Set<String>): HealthSource =
        HealthConnectSource(client, granted, has(HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE))

    private fun has(feature: Int) =
        client.features.getFeatureStatus(feature) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE

    companion object {
        private const val PROVIDER = "com.google.android.apps.healthdata"

        /**
         * Launch with one of the sets in [HealthPermissions]. After two refusals Android answers
         * for the person without showing anything; then only [manageIntent] helps.
         */
        fun requestContract() = PermissionController.createRequestPermissionResultContract()

        /** False on Android 13 and older until someone installs it. Later versions have it built in. */
        fun isInstalled(context: Context): Boolean = try {
            context.packageManager.getPackageInfo(PROVIDER, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }

        /** Where Health Connect can be installed or updated. */
        fun installIntent(context: Context): Intent = Intent(Intent.ACTION_VIEW)
            .setPackage("com.android.vending")
            .setData("market://details?id=$PROVIDER&url=healthconnect%3A%2F%2Fonboarding".toUri())
            .putExtra("overlay", true)
            .putExtra("callerId", context.packageName)

        /** Health Connect's own screen, where "App permissions" changes what Equilibrium may read. */
        fun manageIntent(): Intent = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)
    }
}
