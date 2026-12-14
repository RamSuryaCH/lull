package app.stillwater.system

import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class PermissionState(
    val usageAccess: Boolean,
    val overlay: Boolean,
    val notifications: Boolean,
    val exactAlarms: Boolean,
    val batteryUnrestricted: Boolean,
) {
    /** Blocking cannot work without these two. */
    val coreReady get() = usageAccess && overlay
}

@Singleton
class Permissions @Inject constructor(@ApplicationContext private val context: Context) {

    fun state(): PermissionState = PermissionState(
        usageAccess = hasUsageAccess(),
        overlay = Settings.canDrawOverlays(context),
        notifications = notificationsAllowed(),
        exactAlarms = canExactAlarms(),
        batteryUnrestricted = (context.getSystemService(Context.POWER_SERVICE) as PowerManager)
            .isIgnoringBatteryOptimizations(context.packageName),
    )

    fun hasUsageAccess(): Boolean {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        @Suppress("DEPRECATION")
        val mode = if (android.os.Build.VERSION.SDK_INT >= 29) ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        else ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun notificationsAllowed(): Boolean =
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).areNotificationsEnabled()

    fun canExactAlarms(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()

    private fun pkgUri() = Uri.parse("package:${context.packageName}")
    private fun task(i: Intent) = i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * Opens a system settings screen without crashing on phones that don't have it (some OEM, Go and TV
     * builds, LULL-SEC-015). Falls back to Lull's app-info page, then gives up quietly.
     */
    fun open(i: Intent) {
        for (candidate in listOf(i, appDetailsIntent())) {
            try { context.startActivity(candidate); return } catch (_: android.content.ActivityNotFoundException) { } catch (_: SecurityException) { }
        }
    }

    fun usageAccessIntent() = task(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, pkgUri()))
    fun overlayIntent() = task(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkgUri()))
    fun exactAlarmIntent() = task(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkgUri()))
    fun batteryIntent() = task(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri()))
    fun appDetailsIntent() = task(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri()))
    fun notificationSettingsIntent() = task(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
    )
}
