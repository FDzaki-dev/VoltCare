package com.voltcare.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Batch 1.0.105: pembungkus lembar bawah BERSAMA untuk keempat tab (Dashboard, Riwayat, Penguras, Aturan). Satu tempat untuk:
 * - tampilan baku: sudut atas membulat, garis batas atas + gagang ringkas (sebelumnya lembar menyatu dgn latar tanpa tepi),
 *   scrim lebih gelap supaya lembar terpisah jelas dari layar di belakangnya;
 * - kelancaran buka/tutup: isi lembar digambar ke lapisan luar-layar ([CompositingStrategy.Offscreen]) sehingga selama lembar
 *   bergeser, GPU hanya menggeser satu tekstur (bukan memutar ulang puluhan operasi gambar panel/scanline/vignette tiap bingkai).
 *   Lapisan dirender ulang hanya saat isi berubah.
 * Isi dan logika tiap lembar TIDAK berubah; pemanggil tetap memegang [SheetState] (perlu untuk `hide()`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VcSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    content: @Composable ColumnScope.() -> Unit
) {
    val outline = MaterialTheme.colorScheme.outline
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = SHEET_CORNER_DP.dp, topEnd = SHEET_CORNER_DP.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = SHEET_SCRIM_ALPHA),
        dragHandle = { SheetHandle(lineColor = outline) }
    ) {
        Column(
            modifier = Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
            content = content
        )
    }
}

/** Gagang + garis batas atas penuh-lebar (tinggi total 24 dp, lebih ringkas dari gagang bawaan M3 yang 48 dp). */
@Composable
private fun SheetHandle(lineColor: Color) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 1.dp, color = lineColor.copy(alpha = 0.6f))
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

/** Kegelapan scrim di belakang lembar. */
private const val SHEET_SCRIM_ALPHA = 0.6f
