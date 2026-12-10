package id.mystralcam.camera.core.performance

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DevicePerformanceManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private fun memoryInfo(): ActivityManager.MemoryInfo {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
    }

    fun isThermalSevere(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.currentThermalStatus >= PowerManager.THERMAL_STATUS_SEVERE
    }

    fun profile(): PerformanceProfile {
        val info = memoryInfo()
        return PerformanceProfile.select(
            totalMemMb = info.totalMem / (1024 * 1024),
            cores = Runtime.getRuntime().availableProcessors(),
            lowMemory = info.lowMemory,
            thermalSevere = isThermalSevere(),
        )
    }

    fun hasMemoryFor(requiredMb: Int): Boolean {
        val info = memoryInfo()
        return !info.lowMemory && info.availMem / (1024 * 1024) >= requiredMb
    }
}
