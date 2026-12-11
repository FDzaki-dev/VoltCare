package com.voltcare.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.buffer
import okio.sink
import com.voltcare.app.BuildConfig
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * In-app updater bawaan VoltCare — cek rilis terbaru di GitHub Releases lalu
 * download APK signed langsung dari dalam aplikasi (tanpa Play Store).
 *
 * Kepatuhan Release Downloader Spec (PROJECT_STATE):
 * - Streaming chunk-by-chunk (buffer 8KB) via Okio [okio.BufferedSink] langsung ke disk,
 *   TIDAK PERNAH memuat body APK utuh ke RAM (tidak ada readBytes()/ByteArray besar/
 *   response.body.string() untuk biner).
 * - OkHttpClient timeout eksplisit: connect 15s, read 20s.
 * - followRedirects(true) — browser_download_url GitHub Release redirect (302) ke CDN.
 * - Header Accept: application/octet-stream saat unduh biner; Authorization: Bearer <token>
 *   HANYA disertakan jika [GITHUB_TOKEN] diisi (repo publik VoltCare tidak butuh token untuk
 *   baca release/download asset — lihat catatan PROJECT_STATE Batch 19/20).
 * - Fail-safe: seluruh proses dibungkus try-catch, file parsial dihapus jika gagal/interrupted.
 */
object UpdateManager {

    private const val TAG = "UpdateManager"

    // Sesuai konvensi PROJECT_STATE (Batch 28/29): repo GitHub sudah di-rename ke VoltCare,
    // konstanta ini WAJIB ikut diupdate setiap kali repo/username di-rename (lihat Batch 30).
    private const val GITHUB_OWNER = "FDzaki-dev"
    private const val GITHUB_REPO = "VoltCare"
    private const val API_LATEST_RELEASE =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    private const val BUFFER_SIZE = 8L * 1024 // 8KB per chunk, sesuai spec

    /** Isi jika suatu saat repo di-private-kan / butuh rate-limit lebih tinggi. Default null. */
    private val GITHUB_TOKEN: String? = null

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    data class UpdateInfo(
        val latestVersionName: String,
        val currentVersionName: String,
        val downloadUrl: String,
        val fileSizeBytes: Long,
        val releaseNotes: String,
        // Batch 38 (Pending #23): run_number rilis terbaru (dari tag_name "v{version}-{run}"),
        // dipakai UI utk label "(build N)" -- krusial saat latestVersionName == currentVersionName
        // (kasus fallback run_number Batch 36) supaya user tidak kira dialog salah tampil versi sama.
        val latestRunNumber: Int
    )

    /** Hasil cek update — 3 kemungkinan yang HARUS dibedakan di UI (Pending Queue #21).
     * Sebelumnya [checkForUpdate] return `UpdateInfo?`, di mana null dipakai untuk 2 arti
     * berbeda ("beneran sudah versi terbaru" DAN "cek gagal/404/network error") — user jadi
     * dikira "sudah terbaru" padahal ceknya sendiri gagal (mis. repo belum punya Release). */
    sealed class UpdateCheckResult {
        data object UpToDate : UpdateCheckResult()
        data class Available(val info: UpdateInfo) : UpdateCheckResult()
        data class CheckFailed(val reason: String) : UpdateCheckResult()
    }

    sealed class DownloadResult {
        data class Success(val file: File) : DownloadResult()
        data class Failed(val message: String) : DownloadResult()
    }

    /**
     * Cek rilis terbaru di GitHub. TIDAK PERNAH throw ke caller (fail-safe internal via
     * try-catch), tapi SEKARANG hasil gagal-cek dibedakan eksplisit dari benar-benar-terbaru
     * lewat [UpdateCheckResult.CheckFailed] (lihat Batch 33).
     */
    suspend fun checkForUpdate(context: Context): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val requestBuilder = Request.Builder()
                .url(API_LATEST_RELEASE)
                .header("Accept", "application/vnd.github+json")
            GITHUB_TOKEN?.let { requestBuilder.header("Authorization", "Bearer $it") }

            client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    val reason = if (response.code == 404) {
                        "Belum ada Release yang dipublikasikan di repo $GITHUB_OWNER/$GITHUB_REPO (cek tab Actions apakah workflow build sukses)"
                    } else {
                        "Cek update gagal, HTTP ${response.code}"
                    }
                    Log.w(TAG, reason)
                    return@withContext UpdateCheckResult.CheckFailed(reason)
                }

                // Body JSON metadata rilis berukuran kecil (bukan biner APK) — aman dibaca penuh.
                // Batch 1.0.54: OkHttp 5 -> `Response.body` non-null (4.x: ResponseBody?).
                val body = response.body.string()
                val json = JSONObject(body)

                val tagName = json.optString("tag_name", "")
                // tag_name format workflow: "v{version}-{run_number}" (mis. "v1.0.1-23").
                // Ambil bagian versi murni sebelum "-" agar tidak merusak parsing numerik.
                val latestVersion = tagName.removePrefix("v").removePrefix("V").substringBefore("-")
                // Batch 36: run_number dipakai sbg fallback pembanding KALAU versionName sama
                // persis dgn yang terpasang (kasus umum: fix/patch dirilis tanpa bump versi
                // manual) -- sebelumnya kasus ini SELALU dianggap "Sudah Versi Terbaru" walau
                // ada build baru yang sukses ter-publish. Lihat laporan bug user + BuildConfig
                // .CI_RUN_NUMBER (app/build.gradle.kts).
                val latestRunNumber = tagName.substringAfter("-", "0").toIntOrNull() ?: 0
                val releaseNotes = json.optString("body", "").take(2000)

                val assets = json.optJSONArray("assets")
                var apkUrl: String? = null
                var apkSize = 0L
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        val name = asset.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url", "")
                            apkSize = asset.optLong("size", 0L)
                            break
                        }
                    }
                }

                if (apkUrl.isNullOrBlank() || latestVersion.isBlank()) {
                    val reason = "Rilis terbaru ($tagName) tidak punya asset .apk atau tag_name kosong"
                    Log.w(TAG, reason)
                    return@withContext UpdateCheckResult.CheckFailed(reason)
                }

                val currentVersion = getCurrentVersionName(context)
                val currentRunNumber = BuildConfig.CI_RUN_NUMBER.toIntOrNull() ?: 0
                val hasNewerRelease = isNewerVersion(latestVersion, currentVersion) ||
                    (isSameVersion(latestVersion, currentVersion) && latestRunNumber > currentRunNumber)
                if (!hasNewerRelease) {
                    return@withContext UpdateCheckResult.UpToDate
                }

                UpdateCheckResult.Available(
                    UpdateInfo(
                        latestVersionName = latestVersion,
                        currentVersionName = currentVersion,
                        downloadUrl = apkUrl,
                        fileSizeBytes = apkSize,
                        releaseNotes = releaseNotes,
                        latestRunNumber = latestRunNumber
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gagal cek update", e)
            UpdateCheckResult.CheckFailed(e.message ?: "Gagal cek update (kemungkinan jaringan)")
        }
    }

    /**
     * Download APK streaming chunk-by-chunk (Okio sink) ke [Context.getExternalFilesDir]
     * (tidak butuh permission storage legacy). [onProgress] dipanggil dengan persen 0-100
     * di thread IO (caller wajib switch ke Main jika update UI langsung).
     */
    suspend fun downloadUpdate(
        context: Context,
        info: UpdateInfo,
        onProgress: (Int) -> Unit
    ): DownloadResult = withContext(Dispatchers.IO) {
        val destDir = File(context.getExternalFilesDir(null), "updates")
        if (!destDir.isDirectory && !destDir.mkdirs()) Log.w(TAG, "Gagal membuat folder updates: $destDir")
        val destFile = File(destDir, "VoltCare_${info.latestVersionName}.apk")

        try {
            val requestBuilder = Request.Builder()
                .url(info.downloadUrl)
                .header("Accept", "application/octet-stream")
            GITHUB_TOKEN?.let { requestBuilder.header("Authorization", "Bearer $it") }

            client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext DownloadResult.Failed("HTTP ${response.code}")
                }

                // Batch 1.0.54: OkHttp 5 -> `Response.body` non-null; cabang "Body kosong" tak terjangkau lagi (dihapus).
                val responseBody = response.body

                val totalBytes = responseBody.contentLength().takeIf { it > 0 } ?: info.fileSizeBytes
                var downloadedBytes = 0L
                var lastReportedPercent = -1

                val source = responseBody.source()
                destFile.sink().buffer().use { sink ->
                    while (true) {
                        // Batch 1.0.13 (#36): berhenti segera bila unduhan dibatalkan user (tombol Batal).
                        ensureActive()
                        // Baca max BUFFER_SIZE (8KB) per iterasi ke buffer internal sink,
                        // lalu emit() ke disk — TIDAK PERNAH menampung seluruh body di RAM.
                        val read = source.read(sink.buffer, BUFFER_SIZE)
                        if (read == -1L) break
                        sink.emit()
                        downloadedBytes += read
                        if (totalBytes > 0) {
                            val percent = ((downloadedBytes * 100) / totalBytes).toInt().coerceIn(0, 100)
                            if (percent != lastReportedPercent) {
                                lastReportedPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                    sink.flush()
                }

                DownloadResult.Success(destFile)
            }
        } catch (e: CancellationException) {
            // Dibatalkan user: buang file parsial lalu lempar ulang supaya coroutine benar-benar berhenti.
            if (destFile.exists() && !destFile.delete()) Log.w(TAG, "Gagal menghapus file parsial: ${destFile.name}")
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gagal download update", e)
            // buang file parsial, jangan sisakan sampah
            if (destFile.exists() && !destFile.delete()) Log.w(TAG, "Gagal menghapus file parsial: ${destFile.name}")
            DownloadResult.Failed(e.message ?: "Unknown error")
        }
    }

    /**
     * Cek apakah izin "Install unknown apps" sudah diberikan untuk VoltCare (minSdk 29 >= API 26,
     * jadi `canRequestPackageInstalls()` selalu tersedia).
     */
    fun canRequestInstallPackages(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    /** Intent untuk membuka halaman izin "Install unknown apps" khusus VoltCare. */
    fun installPermissionSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())

    /** Trigger installer sistem lewat FileProvider (butuh entry <provider> di AndroidManifest). */
    fun installApk(context: Context, apkFile: File) {
        try {
            val authority = "${context.packageName}.fileprovider"
            val uri: Uri = FileProvider.getUriForFile(context, authority, apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal buka installer APK", e)
        }
    }

    private fun getCurrentVersionName(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.0.0"
    } catch (e: Exception) {
        "0.0.0"
    }

    /** Bandingkan dua versi dot-separated secara numerik (mis. 1.2.10 > 1.2.9). */
    private fun isNewerVersion(latest: String, current: String): Boolean {
        val latestParts = latest.split(".").mapNotNull { it.trim().toIntOrNull() }
        val currentParts = current.split(".").mapNotNull { it.trim().toIntOrNull() }
        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }

    /** Versi identik secara numerik (dipakai Batch 36 sbg trigger fallback run_number). */
    private fun isSameVersion(a: String, b: String): Boolean =
        !isNewerVersion(a, b) && !isNewerVersion(b, a)
}
