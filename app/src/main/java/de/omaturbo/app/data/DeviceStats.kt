package de.omaturbo.app.data

import android.app.ActivityManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.os.storage.StorageManager

data class StorageInfo(val freeBytes: Long, val totalBytes: Long)
data class RamInfo(val availableBytes: Long, val totalBytes: Long)

/** Real numbers from Android. Nothing is estimated or made up. */
object DeviceStats {
    /** Raw free space on the internal storage (StatFs). This is what changes when files are really deleted. */
    fun freeBytes(): Long = StatFs(Environment.getDataDirectory().path).availableBytes

    fun storage(context: Context): StorageInfo {
        val free = freeBytes()
        val total = runCatching {
            context.getSystemService(StorageStatsManager::class.java).getTotalBytes(StorageManager.UUID_DEFAULT)
        }.getOrElse { StatFs(Environment.getDataDirectory().path).totalBytes }
        return StorageInfo(free, total)
    }

    fun ram(context: Context): RamInfo {
        val am = context.getSystemService(ActivityManager::class.java)
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return RamInfo(info.availMem, info.totalMem)
    }

    fun uptimeDays(): Long = SystemClock.elapsedRealtime() / (24L * 60 * 60 * 1000)
}
