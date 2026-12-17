package com.voltcare.app.ui.screens.shizuku

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.voltcare.app.R
import com.voltcare.app.ui.theme.PhosphorButton
import com.voltcare.app.ui.theme.PhosphorPressState
import com.voltcare.app.ui.theme.VcAmber
import com.voltcare.app.ui.theme.VcGreen
import com.voltcare.app.ui.theme.VcTextSecondary
import com.voltcare.app.ui.theme.vcIsPhosphor
import com.voltcare.app.util.ShizukuManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * ShizukuStatusAction (Batch 26 - Pending Queue #17: Shizuku UI Wiring)
 *
 * Lanjutan langsung ShizukuManager.kt (Batch 23, engine-only). Entry point non-invasif:
 * ikon status + AlertDialog, dipasang di NavGraph.kt (overlay Dashboard, TopStart) supaya
 * DashboardScreen.kt TIDAK perlu disentuh — pola sama persis dengan UpdateCheckAction
 * (TopEnd, Batch 21).
 *
 * Self-contained: listener binder/permission didaftarkan di sini (bukan di
 * VoltCareApplication.kt) supaya batch ini tetap 3 file sesuai Strict Micro-Batching Rule.
 * Registrasi listener level-Application (utk lifecycle di luar layar Dashboard) di-queue
 * terpisah jika terbukti dibutuhkan.
 */
class ShizukuStatusViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(ShizukuManager.currentState())
    val uiState: StateFlow<ShizukuManager.State> = _uiState.asStateFlow()

    init {
        refresh()
        ShizukuManager.addBinderListeners(onReceived = { refresh() }, onDead = { refresh() })
        ShizukuManager.addPermissionResultListener { refresh() }
    }

    fun refresh() {
        _uiState.value = ShizukuManager.currentState()
    }

    fun requestPermission() {
        ShizukuManager.requestPermission()
    }
}

@Composable
fun ShizukuStatusAction(viewModel: ShizukuStatusViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDialog by remember { mutableStateOf(false) }

    // Re-cek status tiap kali Composable ini masuk komposisi (mis. balik dari app Shizuku).
    DisposableEffect(Unit) {
        viewModel.refresh()
        onDispose { }
    }

    val tint = when (state) {
        ShizukuManager.State.Ready -> VcGreen
        ShizukuManager.State.PermissionDenied -> VcAmber
        else -> VcTextSecondary
    }

    HeaderIconButton(onClick = { showDialog = true }) {
        Icon(
            Icons.Filled.AdminPanelSettings,
            contentDescription = stringResource(R.string.shizuku_status_action),
            tint = tint
        )
    }

    if (showDialog) {
        val (titleRes, bodyRes) = when (state) {
            ShizukuManager.State.NotInstalled -> R.string.shizuku_not_installed_title to R.string.shizuku_not_installed_body
            ShizukuManager.State.NotRunning -> R.string.shizuku_not_running_title to R.string.shizuku_not_running_body
            ShizukuManager.State.PermissionDenied -> R.string.shizuku_permission_denied_title to R.string.shizuku_permission_denied_body
            ShizukuManager.State.Ready -> R.string.shizuku_ready_title to R.string.shizuku_ready_body
        }
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(stringResource(titleRes)) },
            text = { Text(stringResource(bodyRes)) },
            confirmButton = {
                if (state == ShizukuManager.State.PermissionDenied || state == ShizukuManager.State.NotRunning) {
                    DialogButton(onClick = {
                        viewModel.requestPermission()
                        showDialog = false
                    }) { Text(stringResource(R.string.shizuku_request_permission)) }
                } else {
                    DialogButton(onClick = { showDialog = false }) { Text(stringResource(R.string.shizuku_close)) }
                }
            },
            dismissButton = {
                if (state == ShizukuManager.State.PermissionDenied || state == ShizukuManager.State.NotRunning) {
                    DialogButton(onClick = { showDialog = false }) { Text(stringResource(R.string.shizuku_close)) }
                }
            }
        )
    }
}

/**
 * Batch 1.0.127: tombol ikon header (Shizuku/Update) tanpa riak M3. Phosphor = lingkaran tipis yang muncul SEKETIKA di sentuhan awal
 * (pelacak [PhosphorPressState] tanpa konsumsi sentuhan, bukan `collectIsPressedAsState` yang ditunda ~100 ms di pager tab); tema lain
 * tetap [IconButton] M3 (tidak berubah). Kotak selalu 48 dp supaya pasangan ikon kiri/kanan header simetris.
 */
@Composable
internal fun HeaderIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    if (vcIsPhosphor()) {
        val press = remember { PhosphorPressState() }
        Box(
            modifier = Modifier
                .size(HEADER_ICON_BOX_DP.dp)
                .clip(CircleShape)
                .background(if (press.pressed) MaterialTheme.colorScheme.onSurface.copy(alpha = HEADER_PRESS_ALPHA) else Color.Transparent)
                .pointerInput(press) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        press.pressed = true
                        waitForUpOrCancellation()
                        press.pressed = false
                    }
                }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center
        ) { content() }
    } else {
        IconButton(onClick = onClick) { content() }
    }
}

/**
 * Batch 1.0.127: tombol dialog (AlertDialog) Shizuku/Update. Phosphor = [PhosphorButton] (depth 3D seketika, tanpa riak M3, lebar minimal
 * sama untuk pasangan); tema lain tetap [TextButton] M3.
 */
@Composable
internal fun DialogButton(onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    if (vcIsPhosphor()) {
        PhosphorButton(onClick = onClick, modifier = Modifier.widthIn(min = DIALOG_BUTTON_MIN_DP.dp), content = content)
    } else {
        TextButton(onClick = onClick, content = content)
    }
}

private const val HEADER_ICON_BOX_DP = 48
private const val HEADER_PRESS_ALPHA = 0.14f
private const val DIALOG_BUTTON_MIN_DP = 136
