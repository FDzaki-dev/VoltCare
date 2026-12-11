package com.voltcare.app.util

import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.core.content.edit

/**
 * Batch 1.0.20: saklar "Sembunyikan dari Recent Apps" (exclude from recents) yang bisa dinyalakan/dimatikan
 * saat runtime. Atribut manifest `android:excludeFromRecents` bersifat statis, jadi dipakai
 * [ActivityManager.AppTask.setExcludeFromRecents] pada task milik `MainActivity`.
 *
 * - Pilihan disimpan di `voltcare_prefs` (kunci [KEY_EXCLUDE]) dan diterapkan ulang oleh [applySaved] tiap
 *   `MainActivity.onCreate()` (task baru, rotasi, process recreation).
 * - Hanya task yang intent dasarnya `MainActivity` yang disentuh: task `AlarmActivity` yang berdiri sendiri tetap
 *   tak muncul di Recents lewat atribut manifest-nya.
 * - Hanya mengatur tampilan Recents; `BatteryMonitorService` dan alarm tidak terpengaruh.
 */
object RecentsHelper {

    private const val PREFS_NAME = "voltcare_prefs"
    private const val KEY_EXCLUDE = "exclude_from_recents"

    /** Pilihan tersimpan; default `false` (VoltCare tampil di Recents seperti sebelumnya). */
    fun isExcluded(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_EXCLUDE, false)

    /** Simpan pilihan lalu terapkan ke task `MainActivity` yang sedang berjalan. [context] harus berasal dari Activity. */
    fun setExcluded(context: Context, excluded: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_EXCLUDE, excluded) }
        applyToTask(context, excluded)
    }

    /** Terapkan pilihan tersimpan ke task saat ini; dipanggil dari `MainActivity.onCreate()`. */
    fun applySaved(activity: Activity) {
        applyToTask(activity, isExcluded(activity))
    }

    private fun applyToTask(context: Context, excluded: Boolean) {
        try {
            val activity = findActivity(context) ?: return
            val manager = activity.getSystemService(ActivityManager::class.java) ?: return
            val self = activity.componentName
            for (task in manager.appTasks) {
                // Tipe nullable eksplisit: nullability anotasi SDK tidak boleh memicu peringatan kompilator.
                val info: ActivityManager.RecentTaskInfo? = task.taskInfo
                val base: Intent? = info?.baseIntent
                val component: ComponentName? = base?.component
                if (component == self) task.setExcludeFromRecents(excluded)
            }
        } catch (e: Throwable) {
            // Fail-safe: OEM/ROM tertentu bisa menolak API ini - jangan crash. Pilihan tetap tersimpan
            // dan dicoba lagi pada peluncuran berikutnya lewat applySaved().
        }
    }

    private tailrec fun findActivity(context: Context): Activity? = when (context) {
        is Activity -> context
        is ContextWrapper -> findActivity(context.baseContext)
        else -> null
    }
}
