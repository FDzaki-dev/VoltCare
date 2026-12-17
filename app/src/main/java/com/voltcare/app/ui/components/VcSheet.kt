package com.voltcare.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.voltcare.app.ui.theme.LocalPhosphorLite
import com.voltcare.app.ui.theme.PhosphorButton
import com.voltcare.app.ui.theme.vcIsPhosphor
import kotlinx.coroutines.launch

/**
 * Keadaan lembar: [progress] 0 = tersembunyi, 1 = terbuka penuh (dipakai sebagai alpha: fade in/out). Dipegang pemanggil (perlu `hide()`
 * utk aksi yg menutup lembar dulu). [dragY] = offset tarik jari ke bawah (px, >= 0), terpisah dari [progress] agar fade tidak bergeser.
 */
@Stable
internal class VcSheetState {
    internal val progress = Animatable(0f)
    internal val dragY = Animatable(0f)

    suspend fun show() {
        progress.animateTo(1f, tween(durationMillis = OPEN_MS, easing = SheetEase))
    }

    suspend fun hide() {
        progress.animateTo(0f, tween(durationMillis = CLOSE_MS, easing = SheetEase))
    }
}

@Composable
internal fun rememberVcSheetState(): VcSheetState = remember { VcSheetState() }

/**
 * Batch 1.0.106: lembar bawah BERSAMA 4 tab, dibuat sendiri (menggantikan `ModalBottomSheet` M3 yang membuat lembar hanya setinggi
 * isi = "setengah layar" dan menggeser lewat fase layout). Perubahan:
 * - TERBUKA PENUH: lembar mengisi layar dari bawah bilah status sampai dasar (sisa tinggi kosong, isi tetap tanpa scroll);
 * - Batch 1.0.123: buka/tutup = FADE in/out (alpha lewat `graphicsLayer`, fase gambar tanpa ukur ulang), BUKAN menyusut/meluncur ke bawah;
 *   animasi baru dimulai SETELAH [WARMUP_FRAMES] bingkai pertama (komposisi + ukur + gambar perdana isi tidak memakan durasi animasi);
 *   selama itu isi digambar pada alpha ~0 supaya lapisan luar-layar sudah terbentuk (HWUI tidak menggambar simpul beralpha 0);
 * - isi digambar ke lapisan [CompositingStrategy.Offscreen]: alpha diterapkan pada satu tekstur, bukan per-anak;
 * - jendela Dialog tanpa redup bawaan (scrim digambar sendiri, alpha mengikuti progres), ketuk scrim / Back = tutup;
 * - tarik ke bawah tetap menutup: lembar mengikuti jari (offset terpisah), lepas melewati ambang = fade-out dari posisi itu.
 * Isi dan logika tiap lembar TIDAK berubah.
 */
@Composable
internal fun VcSheet(
    onDismissRequest: () -> Unit,
    sheetState: VcSheetState,
    content: @Composable ColumnScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    val dismiss: () -> Unit = {
        scope.launch {
            sheetState.hide()
            onDismissRequest()
        }
    }
    LaunchedEffect(Unit) {
        repeat(WARMUP_FRAMES) { withFrameNanos { } }
        sheetState.show()
    }
    Dialog(
        onDismissRequest = dismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }
        SheetLayers(sheetState = sheetState, dismiss = dismiss, content = content)
    }
}

@Composable
private fun SheetLayers(
    sheetState: VcSheetState,
    dismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    val outline = MaterialTheme.colorScheme.outline
    val surface = MaterialTheme.colorScheme.surface
    val sheetShape = remember { RoundedCornerShape(topStart = SHEET_CORNER_DP.dp, topEnd = SHEET_CORNER_DP.dp) }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val heightPx = with(LocalDensity.current) { maxHeight.toPx() }.coerceAtLeast(1f)
        val dragState = rememberDraggableState { delta ->
            scope.launch {
                sheetState.dragY.snapTo((sheetState.dragY.value + delta).coerceIn(0f, heightPx))
            }
        }
        // Scrim: alpha mengikuti progres fade + tarikan jari (dibaca di fase gambar).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = SHEET_SCRIM_ALPHA * sheetState.progress.value * dragFade(sheetState.dragY.value, heightPx) }
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = dismiss
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = SHEET_TOP_GAP_DP.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        // Fade: alpha = progres (0 sebelum animasi mulai); lantai WARMUP_ALPHA menjaga simpul tetap digambar selama pemanasan.
                        alpha = maxOf(sheetState.progress.value * dragFade(sheetState.dragY.value, heightPx), WARMUP_ALPHA)
                        translationY = sheetState.dragY.value
                    }
                    .draggable(
                        state = dragState,
                        orientation = Orientation.Vertical,
                        onDragStopped = { velocity ->
                            scope.launch {
                                if (velocity > FLING_DISMISS_PX_S || sheetState.dragY.value > heightPx * DRAG_DISMISS_FRACTION) {
                                    dismiss()
                                } else {
                                    sheetState.dragY.animateTo(0f, tween(durationMillis = SNAP_BACK_MS, easing = SheetEase))
                                }
                            }
                        }
                    )
                    // Tanpa `clip` (kliping sudut membulat pada lapisan layar penuh mahal di GPU saat bergeser): bentuk dipakai oleh latar + garis tepi.
                    .background(surface, sheetShape)
                    .border(width = 1.dp, color = outline.copy(alpha = 0.6f), shape = sheetShape)
            ) {
                SheetHandle(lineColor = outline)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                ) {
                    // Panel Phosphor RINGAN di dalam lembar (lihat `phosphorPanelLite`): komposisi+gambar perdana jauh lebih murah.
                    CompositionLocalProvider(LocalPhosphorLite provides true) { content() }
                }
            }
        }
    }
}

/** Gagang + garis batas atas penuh-lebar (tinggi total 24 dp, lebih ringkas dari gagang bawaan M3 yang 48 dp). */
@Composable
private fun SheetHandle(lineColor: Color) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .padding(top = 10.dp, bottom = 10.dp)
                .align(Alignment.CenterHorizontally)
                .width(32.dp)
                .height(4.dp)
                .background(color = lineColor, shape = RoundedCornerShape(2.dp))
        )
    }
}

/**
 * Kontrol halaman seragam untuk daftar berhalaman di lembar: tombol panah kiri/kanan SELEBAR dan SETINGGI sama (simetris), label
 * "Hal. n dari m" di tengah. Batch 1.0.125: tanpa `TextOverflow.Ellipsis`/`maxLines` (label tidak pernah terpotong) dan tanpa riak M3 di
 * Phosphor (panah = `PhosphorButton`, depth 3D seketika); tema lain tetap `IconButton` M3.
 */
@Composable
internal fun SheetPager(current: Int, pages: Int, onPage: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PagerArrow(
            icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            description = "Halaman sebelumnya",
            enabled = current > 0,
            onClick = { onPage(current - 1) }
        )
        Text(
            text = "Hal. ${current + 1} dari $pages",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        PagerArrow(
            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            description = "Halaman berikutnya",
            enabled = current < pages - 1,
            onClick = { onPage(current + 1) }
        )
    }
}

/** Satu tombol panah pager: ukuran tetap [PAGER_ARROW_DP] di kedua sisi supaya pasangan simetris. */
@Composable
private fun PagerArrow(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    if (vcIsPhosphor()) {
        PhosphorButton(onClick = onClick, enabled = enabled, modifier = Modifier.width(PAGER_ARROW_DP.dp)) {
            Icon(icon, contentDescription = description)
        }
    } else {
        IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.width(PAGER_ARROW_DP.dp)) {
            Icon(icon, contentDescription = description)
        }
    }
}

/** Lebar tombol panah pager (dp), sama kiri dan kanan. */
private const val PAGER_ARROW_DP = 64

/** Radius sudut atas lembar (dp). */
private const val SHEET_CORNER_DP = 20

/** Jarak lembar penuh dari bawah bilah status (dp). */
private const val SHEET_TOP_GAP_DP = 8

/** Kegelapan scrim di belakang lembar saat terbuka penuh. */
private const val SHEET_SCRIM_ALPHA = 0.6f

/** Alpha minimum (hampir 0 tapi bukan 0, agar simpul tetap digambar dan lapisan luar-layar terbentuk selama pemanasan). */
private const val WARMUP_ALPHA = 0.004f

/** Bingkai pemanasan sebelum animasi mulai: komposisi + ukur + gambar perdana (bayangan, shader, bitmap) selesai dulu. */
private const val WARMUP_FRAMES = 4

/** Durasi fade in/out (ms) dan kembali-ke-posisi setelah tarikan dibatalkan. */
private const val OPEN_MS = 260
private const val CLOSE_MS = 200
private const val SNAP_BACK_MS = 180

/** Tutup bila dilepas dgn kecepatan turun > ini (px/dtk) atau lembar sudah ditarik lebih dari 25% tinggi. */
private const val FLING_DISMISS_PX_S = 1500f
private const val DRAG_DISMISS_FRACTION = 0.25f

/** Kurva standar (cubic-bezier 0.4, 0, 0.2, 1): mulai lembut, mendarat lembut; cocok untuk fade. */
private val SheetEase = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

/** Pengali alpha dari tarikan jari: 1 saat diam, memudar sampai 0 di tarikan sepanjang layar. */
private fun dragFade(dragY: Float, heightPx: Float): Float = 1f - (dragY / heightPx).coerceIn(0f, 1f)
