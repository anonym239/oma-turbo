package de.omaturbo.app.data

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri

/**
 * Direct links into the phone's settings. Not every manufacturer has every page,
 * so each link has fallbacks. Returns false if nothing could be opened.
 */
object SettingsLinks {
    private fun tryStart(context: Context, intents: List<Intent>): Boolean {
        for (intent in intents) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
        return false
    }

    private fun pkgUri(context: Context) = "package:${context.packageName}".toUri()

    fun appDetails(context: Context) = tryStart(
        context,
        listOf(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri(context)), Intent(Settings.ACTION_SETTINGS)),
    )

    fun allFilesAccess(context: Context) = tryStart(
        context,
        listOf(
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, pkgUri(context)),
            Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
        ),
    )

    fun usageAccess(context: Context) = tryStart(
        context,
        listOf(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS), Intent(Settings.ACTION_SETTINGS)),
    )

    fun storage(context: Context) = tryStart(
        context,
        listOf(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS), Intent(Settings.ACTION_SETTINGS)),
    )

    fun appList(context: Context) = tryStart(
        context,
        listOf(Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS), Intent(Settings.ACTION_SETTINGS)),
    )

    /** Manufacturer-specific autostart pages. These are not official Android pages and may be missing. */
    fun autostart(context: Context): Boolean {
        val m = Build.MANUFACTURER.lowercase()
        val components = buildList {
            if ("xiaomi" in m || "redmi" in m || "poco" in m) {
                add(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))
            }
            if ("huawei" in m || "honor" in m) {
                add(ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"))
            }
            if ("oppo" in m || "realme" in m || "oneplus" in m) {
                add(ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"))
            }
            if ("vivo" in m) {
                add(ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"))
            }
        }
        return components.isNotEmpty() && tryStart(context, components.map { Intent().setComponent(it) })
    }

    fun battery(context: Context) = tryStart(
        context,
        listOf(
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            Intent(Intent.ACTION_POWER_USAGE_SUMMARY),
            Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        ),
    )

    fun accessibility(context: Context) = tryStart(
        context,
        listOf(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), Intent(Settings.ACTION_SETTINGS)),
    )

    fun systemUpdate(context: Context) = tryStart(
        context,
        listOf(
            Intent("android.settings.SYSTEM_UPDATE_SETTINGS"),
            Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        ),
    )

    fun animatorScale(context: Context): Float =
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

    fun openChrome(context: Context): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(CHROME) ?: return false
        return tryStart(context, listOf(intent))
    }

    fun isChromeInstalled(context: Context): Boolean =
        context.packageManager.getLaunchIntentForPackage(CHROME) != null

    private const val CHROME = "com.android.chrome"
}
