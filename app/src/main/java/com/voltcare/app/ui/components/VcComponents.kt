package com.voltcare.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.voltcare.app.ui.theme.CosmicCard
import com.voltcare.app.ui.theme.GlassCard
import com.voltcare.app.ui.theme.KleinCard
import com.voltcare.app.ui.theme.KleinShapeKind
import com.voltcare.app.ui.theme.KleinShapes
import com.voltcare.app.ui.theme.LocalReliefFamily
import com.voltcare.app.ui.theme.PhosphorCard
import com.voltcare.app.ui.theme.PhosphorBadgeSpec
import com.voltcare.app.ui.theme.PhosphorButton
import com.voltcare.app.ui.theme.PhosphorLamp
import com.voltcare.app.ui.theme.PhosphorShapes
import com.voltcare.app.ui.theme.VcAmber
import com.voltcare.app.ui.theme.VcGreen
import com.voltcare.app.ui.theme.VcOnAccent
import com.voltcare.app.ui.theme.VcRed
import com.voltcare.app.ui.theme.vcIsCosmic
import com.voltcare.app.ui.theme.vcIsGlass
import com.voltcare.app.ui.theme.vcIsKlein
import com.voltcare.app.ui.theme.phosphorBadge
import com.voltcare.app.ui.theme.phosphorRule
import com.voltcare.app.ui.theme.vcIsPhosphor
import com.voltcare.app.util.HapticHelper

/**
 * Komponen kartu bersama (Batch 1.0.23, refactor UI/UX). Satu bahasa visual untuk semua layar utama:
 * kartu `surface` (iOS grouped: putih di atas abu-abu terang / #1C1C1E di atas hitam) + garis tepi 0,5 dp,
 * TANPA shadow, blur, atau shader (guard GPU). Murni presentasi: tidak membaca DAO/service/receiver.
 */

/** Warna status semantik dari label bahasa Indonesia (Baik/Normal = OK, Cukup/Hangat = perhatian, lainnya = kritis). */
fun vcStatusColor(label: String): Color = when (label) {
    "Baik", "Normal" -> VcGreen
    "Cukup", "Hangat" -> VcAmber
    else -> VcRed
}

/** Warna teks dari aksen: dicampur ke warna teks utama supaya terbaca di mode terang maupun gelap. */
@Composable
fun vcTextTint(accent: Color): Color = lerp(accent, MaterialTheme.colorScheme.onSurface, 0.35f)

/**
 * Kartu dasar. [accent] != null -> kartu "sorotan" (latar aksen 12% + garis tepi aksen), dipakai untuk saran/peringatan.
 * [onClick] != null -> seluruh isi kartu bisa disentuh (ripple terpotong mengikuti sudut kartu).
 */
@Composable
fun VcCard(
    modifier: Modifier = Modifier,
    accent: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    // Batch 1.0.134: getar ketukan TEGAS ([HapticHelper.tap]) pada kartu ber-klik di semua tema selain Phosphor; PhosphorCard memicunya sendiri
    // (tidak dipasang dua kali).
    val context = LocalContext.current
    val tapClick: (() -> Unit)? = if (onClick != null) {
        {
            HapticHelper.tap(context)
            onClick()
        }
    } else {
        null
    }
    // Batch 1.0.29: tema Glass Burgundy memakai panel kaca translusen (ornamen latar tetap tampak menembus kartu).
    if (vcIsGlass()) {
        GlassCard(modifier = modifier, accent = accent, onClick = tapClick, content = content)
        return
    }
    // Batch 1.0.58: tema Cosmic Orange = panel indigo + sprite relief sumur DI DEPAN kartu.
    if (vcIsCosmic()) {
        CosmicCard(modifier = modifier, accent = accent, onClick = tapClick, content = content)
        return
    }
    // Batch 1.0.78: tema Neo-Brutalist Klein = lempeng beton timbul berekstrusi keras + ornamen cekung bervariasi (panduan v4).
    if (vcIsKlein()) {
        KleinCard(modifier = modifier, accent = accent, onClick = tapClick, content = content)
        return
    }
    // Batch 1.0.91: tema Phosphor CRT = panel cekung berscanline + vignette + bevel (panduan Phosphor, katalog PANEL).
    if (vcIsPhosphor()) {
        PhosphorCard(modifier = modifier, accent = accent, onClick = onClick, content = content)
        return
    }
    val surface = MaterialTheme.colorScheme.surface
    val container = if (accent != null) accent.copy(alpha = 0.12f).compositeOver(surface) else surface
    val borderColor = accent?.copy(alpha = 0.35f) ?: MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = container),
        border = BorderStroke(0.5.dp, borderColor)
    ) {
        val inner = if (tapClick != null) {
            Modifier.fillMaxWidth().clickable(onClick = tapClick)
        } else {
            Modifier.fillMaxWidth()
        }
        Column(modifier = inner, content = content)
    }
}

/** Judul layar seragam; [trailing] untuk aksi di kanan (mis. ikon Shizuku/Update di Dashboard). */
@Composable
fun VcScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() }
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            trailing()
        }
        // Batch 1.0.93: Phosphor = garis pembatas terminal putus-putus di bawah judul layar (`.crt-bar`).
        if (vcIsPhosphor()) Box(modifier = Modifier.padding(top = 8.dp).fillMaxWidth().height(2.dp).phosphorRule())
    }
}

/** Label kelompok kecil di atas sekumpulan kartu. Phosphor: prompt terminal `> LABEL` + garis putus-putus sampai tepi kanan (Batch 1.0.93). */
@Composable
fun VcSectionLabel(text: String, modifier: Modifier = Modifier) {
    if (vcIsPhosphor()) {
        Row(
            modifier = modifier.padding(start = 4.dp, top = 4.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "> " + text.uppercase(),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Box(modifier = Modifier.padding(start = 8.dp).weight(1f).height(2.dp).phosphorRule())
        }
        return
    }
    Text(
        text = text,
        modifier = modifier
            .padding(start = 4.dp, top = 4.dp)
            .semantics { heading() },
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Garis pemisah 0,5 dp antar baris di dalam satu kartu. Phosphor: garis pembatas terminal putus-putus (Batch 1.0.93). */
@Composable
fun VcDivider(modifier: Modifier = Modifier) {
    if (vcIsPhosphor()) {
        Box(modifier = modifier.fillMaxWidth().height(2.dp).phosphorRule())
        return
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    )
}

/** Bentuk lencana/pil: bulat di tema lain, plat bersiluet keluarga tema relief aktif di tema relief (panduan v4: 0 px radius; Batch 1.0.86). */
@Composable
private fun vcBadgeShape(): Shape = when {
    vcIsKlein() -> KleinShapes.of(KleinShapeKind.PLATE, LocalReliefFamily.current.silhouette)
    vcIsPhosphor() -> PhosphorShapes.Control
    else -> CircleShape
}

/** Bentuk tombol aksi: plat relief di tema relief, sudut 2 dp di Phosphor, bawaan M3 (pil) di tema lain. */
@Composable
internal fun vcButtonShape(): Shape = when {
    vcIsKlein() -> KleinShapes.of(KleinShapeKind.PLATE, LocalReliefFamily.current.silhouette)
    vcIsPhosphor() -> PhosphorShapes.Control
    else -> ButtonDefaults.shape
}

/**
 * Pil status berwarna (mis. "Baik", "Hangat"). Teks tidak pernah dipatah: satu baris. Phosphor (Batch 1.0.93, `.crt-badge`): label kotak
 * `[ BAIK ]` = dua siku kurung berwarna status di latar cekung + lampu status + teks huruf besar.
 */
@Composable
fun VcStatusChip(text: String, color: Color, modifier: Modifier = Modifier) {
    if (vcIsPhosphor()) {
        Row(
            modifier = modifier
                .phosphorBadge(color)
                .padding(horizontal = PhosphorBadgeSpec.PAD_H_DP.dp, vertical = PhosphorBadgeSpec.PAD_V_DP.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PhosphorLamp(color = color)
            Text(
                text = PhosphorBadgeSpec.label(text),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = vcTextTint(color),
                maxLines = 1
            )
        }
        return
    }
    Text(
        text = text,
        modifier = modifier
            .clip(vcBadgeShape())
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = vcTextTint(color),
        maxLines = 1
    )
}

/** Lingkaran ikon dengan latar aksen transparan. Ikon dekoratif (nama kontrol dibaca dari teks di sebelahnya). */
@Composable
fun VcIconBadge(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = 36.dp) {
    Box(
        modifier = modifier
            .size(size)
            .clip(vcBadgeShape())
            .background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.55f)
        )
    }
}

/**
 * Ubin metrik untuk grid 2 kolom. Tinggi disamakan oleh pemanggil lewat `Row(Modifier.height(IntrinsicSize.Min))` +
 * `fillMaxHeight()`. Label boleh membungkus 2 baris tanpa mendorong ikon keluar (weight pada label).
 */
@Composable
fun VcStatTile(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    unit: String? = null,
    chipText: String? = null,
    chipColor: Color = accent,
    sub: String? = null
) {
    VcCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VcIconBadge(icon = icon, tint = accent, size = 28.dp)
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                if (unit != null) {
                    Text(
                        text = unit,
                        modifier = Modifier.padding(start = 2.dp, bottom = 2.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            if (chipText != null) {
                VcStatusChip(text = chipText, color = chipColor)
            }
            if (sub != null) {
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Kartu satu baris penuh: ikon + judul/keterangan di kiri, nilai besar di kanan (mis. Siklus Charge). */
@Composable
fun VcValueRowCard(
    title: String,
    subtitle: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    VcCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VcIconBadge(icon = icon, tint = tint)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

/**
 * Baris saklar penuh-lebar: seluruh baris disentuh (`toggleable`, role Switch) sehingga TalkBack membaca satu kontrol;
 * `Switch` hanya visual. Dipakai di dalam [VcCard].
 */
@Composable
fun VcToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.6f)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            VcIconBadge(icon = icon, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/**
 * Baris aksi di dalam [VcCard]. [onClick] != null -> seluruh baris bisa disentuh dan [trailing] default = tanda panah;
 * [onClick] == null -> baris statis dan [trailing] bebas (mis. tombol sendiri).
 */
@Composable
fun VcActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
) {
    val rowModifier = if (onClick != null) modifier.fillMaxWidth().clickable(onClick = onClick) else modifier.fillMaxWidth()
    Row(
        modifier = rowModifier.padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VcIconBadge(icon = icon, tint = tint)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        trailing()
    }
}

/**
 * Kartu saran/insight: ikon aksen + judul + isi, opsional tombol aksi penuh-lebar berwarna aksen di bawah
 * ([actionLabel] + [onAction], keduanya harus terisi). [highlighted] true = kartu sorotan berwarna aksen
 * (butuh perhatian); false = kartu biasa.
 */
@Composable
fun VcInsightCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    VcCard(modifier = modifier.fillMaxWidth(), accent = if (highlighted) accent else null) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                VcIconBadge(icon = icon, tint = accent)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (actionLabel != null && onAction != null) {
                // Batch 1.0.96: Phosphor = `.crt-btn` (PhosphorButton; warna aksen diganti token panduan), tema lain tetap Button M3.
                if (vcIsPhosphor()) {
                    PhosphorButton(onClick = onAction, modifier = Modifier.fillMaxWidth()) {
                        Text(actionLabel)
                    }
                } else {
                    Button(
                        onClick = onAction,
                        modifier = Modifier.fillMaxWidth(),
                        shape = vcButtonShape(),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VcOnAccent)
                    ) {
                        Text(actionLabel)
                    }
                }
            }
        }
    }
}
