package com.voltcare.app.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import com.voltcare.app.BuildConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Crash logger bawaan VoltCare.
 * - Menyimpan exception ke Documents/VoltCare/logs/ via MediaStore (API 29+), tanpa
 *   permission legacy WRITE_EXTERNAL_STORAGE.
 * - Fail-safe: seluruh proses penulisan dibungkus try-catch agar logger sendiri tidak pernah
 *   menyebabkan crash tambahan.
 * - FIFO retention: menyimpan maksimal 50 file log, menghapus yang tertua saat melebihi batas.
 *
 * Batch 1.0.22: [logCaught] menyimpan exception yang SEBELUMNYA ditelan `catch` kosong di jalur alarm
 * (AlarmPlayer, service, receiver) ke berkas `caught_*.txt` di folder yang sama (retensi FIFO 50 terpisah
 * dari `crash_*.txt`). Isi berkas = identitas minimal + stack trace MENTAH; tidak ada penjelasan/kesimpulan.
 *
 * Batch 1.0.24: `crash_*.txt` kini juga memuat nomor build CI, PID, umur proses, dan EKOR LOGCAT (maks 150 baris, uid
 * aplikasi ini, batas waktu 1,2 dtk) yang diambil sebelum sistem menulis FATAL EXCEPTION. [saveReport] = penulis
 * MediaStore bersama, dipakai juga oleh laporan debug (`debug_*.txt`, lihat [DebugReporter]).
 */
object CrashLogger {

    private const val APP_FOLDER = "VoltCare"
    private const val MAX_LOGS = 50

    /** Hasil [saveReport]: nama berkas + Uri MediaStore (null bila sistem menolak membuat entri). */
    data class SavedReport(val fileName: String, val uri: Uri?)
    private const val TAG = "CrashLogger"

    /** Batas laju [logCaught]: 1 berkas per label per 10 menit (in-memory) agar kegagalan berulang tak membanjiri storage. */
    private const val CAUGHT_MIN_INTERVAL_MS = 10 * 60 * 1000L
    private val lastCaughtAt = HashMap<String, Long>()

    fun install(context: Context) {
        val appContext = context.applicationContext
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                writeCrashLog(appContext, thread, throwable)
            } catch (loggingError: Throwable) {
                Log.e(TAG, "Gagal menulis crash log", loggingError)
            } finally {
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    /**
     * Batch 1.0.22: simpan exception yang ditangkap (bukan crash) dengan stack trace mentah. Fail-safe total:
     * tidak pernah melempar ke pemanggil. Dibatasi 1 berkas per [label] per 10 menit.
     */
    fun logCaught(context: Context, label: String, throwable: Throwable) {
        try {
            val now = System.currentTimeMillis()
            synchronized(lastCaughtAt) {
                val last = lastCaughtAt[label]
                if (last != null && now - last < CAUGHT_MIN_INTERVAL_MS) return
                lastCaughtAt[label] = now
            }
            writeCrashLog(context.applicationContext, Thread.currentThread(), throwable, label)
        } catch (loggingError: Throwable) {
            Log.e(TAG, "Gagal menulis log exception tertangkap", loggingError)
        }
    }

    private fun writeCrashLog(context: Context, thread: Thread, throwable: Throwable, label: String? = null) {
        val prefix = if (label == null) "crash" else "caught"
        // Batch 1.0.24: ekor logcat hanya untuk crash sungguhan (bukan `caught`, yang bisa terjadi di jalur alarm).
        val logTail = if (label == null) LogcatCollector.crashTailBlocking() else emptyList()

        val content = buildString {
            appendLine(if (label == null) "=== VoltCare Crash Report ===" else "=== VoltCare Caught Exception ===")
            if (label != null) appendLine("Label       : $label")
            appendLine("Timestamp   : ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}")
            appendLine("App Version : ${getVersionName(context)}")
            appendLine("OS Version  : Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Device      : ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Thread      : ${thread.name}")
            appendLine("Build       : CI run ${BuildConfig.CI_RUN_NUMBER}")
            appendLine("Proses      : pid=${android.os.Process.myPid()} umur=${(SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime()) / 1000} dtk")
            appendLine()
            appendLine("--- Stack Trace ---")
            appendLine(Log.getStackTraceString(throwable))
            if (label == null) {
                appendLine()
                appendLine("--- Logcat (ekor ${logTail.size} baris sebelum crash, uid aplikasi ini; urut lama ke baru) ---")
                if (logTail.isEmpty()) appendLine("(kosong: logcat gagal, ditolak ROM, atau melewati batas waktu)") else logTail.forEach { appendLine(it) }
            }
        }

        saveReport(context, prefix, content)
    }

    /**
     * Batch 1.0.24: tulis [content] ke `Documents/VoltCare/logs/<prefix>_<yyyyMMdd_HHmmss>_<uuid8>.txt` via MediaStore lalu
     * terapkan retensi FIFO [maxKeep] untuk berkas berawalan [prefix]. Exception TIDAK ditelan di sini (pemanggil
     * membungkusnya sesuai kebutuhan).
     */
    fun saveReport(context: Context, prefix: String, content: String, maxKeep: Int = MAX_LOGS): SavedReport {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val uuid = UUID.randomUUID().toString().take(8)
        val fileName = "${prefix}_${timestamp}_$uuid.txt"

        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Documents/$APP_FOLDER/logs")
        }

        val uri = resolver.insert(MediaStore.Files.getContentUri("external"), values)
        if (uri != null) {
            resolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray())
            }
        }

        enforceFifoRetention(context, prefix, maxKeep)
        return SavedReport(fileName, uri)
    }

    /** Menjaga agar jumlah log berawalan [prefix] tidak melebihi [maxKeep], menghapus yang paling lama. */
    private fun enforceFifoRetention(context: Context, prefix: String, maxKeep: Int) {
        val resolver = context.contentResolver
        val collection = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATE_ADDED)
        val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf("%Documents/$APP_FOLDER/logs%", "${prefix}_%.txt")

        val entries = mutableListOf<Pair<Long, Long>>() // id to dateAdded
        resolver.query(collection, projection, selection, selectionArgs, "${MediaStore.MediaColumns.DATE_ADDED} ASC")
            ?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                while (cursor.moveToNext()) {
                    entries.add(cursor.getLong(idCol) to cursor.getLong(dateCol))
                }
            }

        if (entries.size > maxKeep) {
            val toDelete = entries.size - maxKeep
            entries.take(toDelete).forEach { (id, _) ->
                try {
                    val uri = MediaStore.Files.getContentUri("external", id)
                    resolver.delete(uri, null, null)
                } catch (e: Exception) {
                    Log.e(TAG, "Gagal hapus log lama id=$id", e)
                }
            }
        }
    }

    private fun getVersionName(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
    } catch (e: Exception) {
        "unknown"
    }
}
