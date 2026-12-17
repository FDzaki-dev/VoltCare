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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.voltcare.app.ui.theme.LocalPhosphorLite
import kotlinx.coroutines.launch

/**
 * Keadaan lembar: [progress] 0 = tersembunyi, 1 = terbuka penuh. Dipegang pemanggil (perlu `hide()` utk aksi yg menutup lembar dulu).
 * Satu [Animatable] dipakai buka, tutup, DAN geser jari, jadi tidak ada dua sumber posisi yang bisa berebut.
 */
@Stable
internal class VcSheetState {
    internal val progress = Animatable(0f)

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
 * - MULUS (gaya iOS): geser HANYA lewat `graphicsLayer` (fase gambar, tanpa ukur ulang), kurva `cubic-bezier(0.32,0.72,0,1)`, dan
 *   animasi baru dimulai SETELAH dua bingkai pertama (komposisi + ukur + gambar perdana isi tidak memakan durasi animasi, jadi
 *   tidak ada "diam lalu lompat"); selama dua bingkai itu isi digambar pada alpha ~0 supaya lapisan luar-layar sudah terbentuk
 *   sebelum terlihat (HWUI tidak menggambar simpul di luar layar);
 * - isi digambar ke lapisan [CompositingStrategy.Offscreen]: selama bergeser GPU hanya menggeser satu tekstur;
 * - jendela Dialog tanpa redup bawaan (scrim digambar sendiri, alpha mengikuti posisi), tarik ke bawah / ketuk scrim / Back = tutup.
 * Isi dan logika tiap lembar TIDAK berubah.
 */
@Composable
internal fun VcSheet(
    onDismissRequest: () -> Unit,
    sheetState: VcSheetState,
    content: @Composable ColumnScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    var ready by remember { mutableStateOf(false) }
    val dismiss: () -> Unit = {
        scope.launch {
            sheetState.hide()
            onDismissRequest()
        }
    }
    LaunchedEffect(Unit) {
        repeat(WARMUP_FRAMES) { withFrameNanos { } }
        ready = true
        sheetState.show()
    }
    Dialog(
        onDismissRequest = dismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }
        SheetLayers(sheetState = sheetState, ready = ready, dismiss = dismiss, content = content)
    }
}

@Composable
private fun SheetLayers(
    sheetState: VcSheetState,
    ready: Boolean,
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
                sheetState.progress.snapTo((sheetState.progress.value - delta / heightPx).coerceIn(0f, 1f))
            }
        }
        // Scrim: alpha mengikuti posisi lembar (dibaca di fase gambar).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = SHEET_SCRIM_ALPHA * sheetState.progress.value }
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
                        if (ready) {
                            translationY = (1f - sheetState.progress.value) * heightPx
                        } else {
                            alpha = WARMUP_ALPHA
                        }
                    }
                    .draggable(
                        state = dragState,
                        orientation = Orientation.Vertical,
                        onDragStopped = { velocity ->
                            scope.launch {
                                if (velocity > FLING_DISMISS_PX_S || sheetState.progress.value < DRAG_DISMISS_BELOW) {
                                    sheetState.hide()
                                    dismiss()
                                } else {
                                    sheetState.show()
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
 * Kontrol halaman seragam untuk daftar berhalaman di lembar: tombol panah 48 dp di kiri/kanan, label "Hal. n dari m" di tengah
 * (satu baris). Menggantikan tombol teks "Sebelumnya"/"Berikutnya" yang terbungkus ("Berikutn/ya") pada font lebar.
 */
@Composable
internal fun SheetPager(current: Int, pages: Int, onPage: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = { onPage(current - 1) }, enabled = current > 0) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Halaman sebelumnya")
        }
        Text(
            text = "Hal. ${current + 1} dari $pages",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        IconButton(onClick = { onPage(current + 1) }, enabled = current < pages - 1) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Halaman berikutnya")
        }
    }
}

/** Radius sudut atas lembar (dp). */
private const val SHEET_CORNER_DP = 20

/** Jarak lembar penuh dari bawah bilah status (dp). */
private const val SHEET_TOP_GAP_DP = 8

/** Kegelapan scrim di belakang lembar saat terbuka penuh. */
private const val SHEET_SCRIM_ALPHA = 0.6f

/** Alpha selama dua bingkai pemanasan (hampir 0 tapi bukan 0, agar simpul tetap digambar dan lapisan luar-layar terbentuk). */
private const val WARMUP_ALPHA = 0.004f

/** Bingkai pemanasan sebelum animasi mulai: komposisi + ukur + gambar perdana (bayangan, shader, bitmap) selesai dulu. */
private const val WARMUP_FRAMES = 4

/** Durasi buka/tutup (ms). */
private const val OPEN_MS = 420
private const val CLOSE_MS = 300

/** Tutup bila dilepas dgn kecepatan turun > ini (px/dtk) atau lembar sudah turun di bawah 75%. */
private const val FLING_DISMISS_PX_S = 1500f
private const val DRAG_DISMISS_BELOW = 0.75f

/** Kurva iOS (cubic-bezier 0.32, 0.72, 0, 1): start cepat, mendarat lembut. */
private val SheetEase = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
