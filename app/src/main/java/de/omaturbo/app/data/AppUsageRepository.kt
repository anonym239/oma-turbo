package de.omaturbo.app.data

import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Process
import androidx.core.graphics.drawable.toBitmap

data class AppInfo(
    val packageName: String,
    val label: String,
    val icon: Bitmap?,
    /** 0 = Android has no record of it being used. */
    val lastUsedMillis: Long,
    val sizeBytes: Long,
)

class AppUsageRepository(private val context: Context) {
    private val pm = context.packageManager

    /** User-installed apps with a home screen icon that were not used for [unusedDays] days. */
    fun rarelyUsedApps(unusedDays: Int = 30): List<AppInfo> {
        val now = System.currentTimeMillis()
        val day = 86_400_000L
        val usm = context.getSystemService(UsageStatsManager::class.java)
        val lastUsed = HashMap<String, Long>()
        usm.queryUsageStats(UsageStatsManager.INTERVAL_BEST, now - 2 * 365 * day, now).forEach { s ->
            val t = s.lastTimeVisible // last time the user actually saw the app
            if (t > (lastUsed[s.packageName] ?: 0L)) lastUsed[s.packageName] = t
        }

        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val packages = pm.queryIntentActivities(launcher, 0).map { it.activityInfo.packageName }.toSet()
        val storage = context.getSystemService(StorageStatsManager::class.java)

        return packages.mapNotNull { pkg ->
            if (pkg == context.packageName) return@mapNotNull null
            val info = runCatching { @Suppress("DEPRECATION") pm.getPackageInfo(pkg, 0) }.getOrNull() ?: return@mapNotNull null
            val app = info.applicationInfo ?: return@mapNotNull null
            if (app.flags and ApplicationInfo.FLAG_SYSTEM != 0) return@mapNotNull null // cannot be uninstalled
            if (now - info.firstInstallTime < 14 * day) return@mapNotNull null // just installed
            val used = lastUsed[pkg] ?: 0L
            if (used > 0 && now - used < unusedDays * day) return@mapNotNull null
            val size = runCatching {
                val st = storage.queryStatsForPackage(app.storageUuid, pkg, Process.myUserHandle())
                st.appBytes + st.dataBytes + st.cacheBytes
            }.getOrDefault(0L)
            AppInfo(
                packageName = pkg,
                label = app.loadLabel(pm).toString(),
                icon = runCatching { app.loadIcon(pm).toBitmap(128, 128) }.getOrNull(),
                lastUsedMillis = used,
                sizeBytes = size,
            )
        }.sortedWith(compareBy<AppInfo> { it.lastUsedMillis }.thenByDescending { it.sizeBytes })
    }

    fun isInstalled(pkg: String): Boolean = try {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(pkg, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** Name of the app inside an APK file and whether that app is already installed. */
    fun describeApk(path: String): Pair<String?, Boolean> = runCatching {
        @Suppress("DEPRECATION")
        val info = pm.getPackageArchiveInfo(path, 0) ?: return@runCatching null to false
        val app = info.applicationInfo ?: return@runCatching null to false
        app.sourceDir = path
        app.publicSourceDir = path
        app.loadLabel(pm).toString() to isInstalled(info.packageName)
    }.getOrDefault(null to false)
}
