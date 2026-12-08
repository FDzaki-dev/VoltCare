package com.voltcare.app.util

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.coroutines.resume

/**
 * Batch 1.0.21: pemasangan APK hasil unduhan [UpdateManager] secara otomatis, tanpa ketukan "Instal".
 * Urutan jalur (berhenti di jalur pertama yang berhasil):
 *
 * 1. **Shizuku** (hanya bila izin Shizuku sudah diberikan): [ShizukuManager.installApkSilently], benar-benar diam.
 * 2. **PackageInstaller session** dengan `USER_ACTION_NOT_REQUIRED` (Android 12+) + izin manifest
 *    `UPDATE_PACKAGES_WITHOUT_USER_ACTION`. Menurut dokumentasi PackageInstaller, OS hanya melewati konfirmasi bila
 *    seluruh syaratnya terpenuhi (antara lain: pemasang = installer-of-record atau sedang memperbarui dirinya sendiri,
 *    targetSdk memenuhi) dan nilai itu tidak menjamin tanpa konfirmasi. Bila OS tetap butuh konfirmasi, dialog
 *    sistem ditampilkan otomatis ([Result.UserActionRequested]).
 *
 * Bila [Result.PermissionRequired] atau [Result.Failed], pemanggil jatuh ke alur lama (`UpdateManager.installApk`).
 * Karena VoltCare memperbarui dirinya sendiri, proses app dimatikan sistem saat pemasangan sukses: [Result.Installed]
 * jarang sempat terbaca. Fungsi di sini tidak pernah melempar ke pemanggil kecuali pembatalan coroutine.
 */
object SilentInstaller {

    private const val TAG = "SilentInstaller"
    private const val APK_ENTRY_NAME = "voltcare_update.apk"
    private const val WRITE_BUFFER_BYTES = 64 * 1024
    private const val SESSION_TIMEOUT_MS = 60_000L
    private const val STATUS_ACTION_SUFFIX = ".action.INSTALL_STATUS"
    private const val MAX_DETAIL_CHARS = 200

    sealed class Result {
        /** Status sukses sempat terbaca (umumnya proses sudah dimatikan sistem sebelum ini). */
        data object Installed : Result()

        /** OS butuh konfirmasi: dialog installer sistem sudah ditampilkan. */
        data object UserActionRequested : Result()

        /** Izin "Install unknown apps" untuk VoltCare belum diberikan (jalur session tak bisa jalan). */
        data object PermissionRequired : Result()

        /** User membatalkan dialog konfirmasi sistem. */
        data object Cancelled : Result()

        data class Failed(val message: String) : Result()
    }

    suspend fun install(context: Context, apk: File): Result = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (!apk.isFile || apk.length() <= 0L) {
            return@withContext Result.Failed("Berkas APK tidak ditemukan atau kosong")
        }

        if (ShizukuManager.hasPermission()) {
            val shell = ShizukuManager.installApkSilently(apk)
            if (shell.isSuccess && shell.stdout.contains("Success", ignoreCase = true)) {
                return@withContext Result.Installed
            }
            val detail = shell.stdout.ifBlank { shell.stderr }.trim().take(MAX_DETAIL_CHARS)
            Log.w(TAG, "Pemasangan via Shizuku gagal, lanjut ke PackageInstaller: $detail")
        }

        if (!UpdateManager.canRequestInstallPackages(app)) {
            return@withContext Result.PermissionRequired
        }

        val sessionId = try {
            createAndWriteSession(app, apk)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal menyiapkan sesi pemasangan", e)
            return@withContext Result.Failed(e.message ?: "Gagal menyiapkan sesi pemasangan")
        }

        withTimeoutOrNull(SESSION_TIMEOUT_MS) { commitAndAwait(app, sessionId) }
            ?: Result.Failed("Installer sistem tidak merespons dalam ${SESSION_TIMEOUT_MS / 1000} detik")
    }

    /** Blocking, non-suspend: buat sesi, tulis APK streaming (tanpa memuat seluruh berkas ke RAM), kembalikan id sesi. */
    private fun createAndWriteSession(app: Context, apk: File): Int {
        val installer = app.packageManager.packageInstaller
        abandonStaleSessions(installer)

        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(app.packageName)
            setSize(apk.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val sessionId = installer.createSession(params)
        try {
            installer.openSession(sessionId).use { session ->
                apk.inputStream().use { input ->
                    // fsync butuh stream mentah dari openWrite (bukan pembungkus buffered).
                    session.openWrite(APK_ENTRY_NAME, 0, apk.length()).use { out ->
                        input.copyTo(out, WRITE_BUFFER_BYTES)
                        session.fsync(out)
                    }
                }
            }
        } catch (e: Exception) {
            abandonQuietly(installer, sessionId)
            throw e
        }
        return sessionId
    }

    private suspend fun commitAndAwait(app: Context, sessionId: Int): Result =
        suspendCancellableCoroutine { cont ->
            val action = app.packageName + STATUS_ACTION_SUFFIX
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    if (intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) != sessionId) return
                    unregisterQuietly(app, this)
                    if (cont.isActive) cont.resume(statusToResult(app, intent))
                }
            }
            ContextCompat.registerReceiver(
                app, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED
            )
            // Pembatalan/timeout: lepas receiver. Sesi TIDAK di-abandon di sini (bisa sudah ter-commit);
            // sesi sisa dibersihkan [abandonStaleSessions] pada pemasangan berikutnya.
            cont.invokeOnCancellation { unregisterQuietly(app, receiver) }

            try {
                // Intent eksplisit (setPackage) + mutable: sistem mengisi extra status ke intent ini.
                val pending = PendingIntent.getBroadcast(
                    app, sessionId, Intent(action).setPackage(app.packageName), statusPendingFlags()
                )
                app.packageManager.packageInstaller.openSession(sessionId).use { it.commit(pending.intentSender) }
            } catch (e: Exception) {
                Log.e(TAG, "Gagal commit sesi pemasangan", e)
                unregisterQuietly(app, receiver)
                if (cont.isActive) cont.resume(Result.Failed(e.message ?: "Gagal memulai pemasangan"))
            }
        }

    private fun statusPendingFlags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

    private fun statusToResult(app: Context, intent: Intent): Result {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        return when (status) {
            PackageInstaller.STATUS_SUCCESS -> Result.Installed
            PackageInstaller.STATUS_PENDING_USER_ACTION -> launchConfirmation(app, intent)
            PackageInstaller.STATUS_FAILURE_ABORTED -> Result.Cancelled
            else -> Result.Failed("kode $status${if (message.isBlank()) "" else ": $message"}")
        }
    }

    /** OS butuh konfirmasi user: buka dialog installer sistem (app sedang di layar saat unduhan selesai). */
    private fun launchConfirmation(app: Context, intent: Intent): Result {
        val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
            ?: return Result.Failed("Intent konfirmasi pemasangan tidak tersedia")
        return try {
            confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            app.startActivity(confirm)
            Result.UserActionRequested
        } catch (e: Exception) {
            Log.e(TAG, "Gagal membuka dialog konfirmasi pemasangan", e)
            Result.Failed(e.message ?: "Gagal membuka dialog konfirmasi pemasangan")
        }
    }

    private fun abandonStaleSessions(installer: PackageInstaller) {
        try {
            for (info in installer.mySessions) abandonQuietly(installer, info.sessionId)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membersihkan sesi lama: ${e.message}")
        }
    }

    private fun abandonQuietly(installer: PackageInstaller, sessionId: Int) {
        try {
            installer.abandonSession(sessionId)
        } catch (e: Exception) {
            Log.w(TAG, "abandonSession($sessionId) gagal: ${e.message}")
        }
    }

    private fun unregisterQuietly(app: Context, receiver: BroadcastReceiver) {
        try {
            app.unregisterReceiver(receiver)
        } catch (e: IllegalArgumentException) {
            // Sudah dilepas sebelumnya (mis. status tiba lalu coroutine dibatalkan): aman diabaikan.
        }
    }
}
