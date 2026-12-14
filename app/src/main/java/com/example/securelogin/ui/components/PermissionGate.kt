package com.example.securelogin.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.example.securelogin.domain.challenge.PermissionPolicy
import com.example.securelogin.domain.challenge.PermissionStep
import com.example.securelogin.ui.theme.VaultColors

/**
 * Escalating permission request: 1st time the plain system dialog, after one denial an explanation
 * dialog before asking again, after a permanent denial a dialog that sends the user to Settings.
 * Show the dialogs with [PermissionDialogs].
 */
@Stable
class PermissionGate internal constructor(
    val permission: String?,
    private val context: Context,
    private val activity: Activity?,
    private val prefs: SharedPreferences,
    private val launch: (String) -> Unit,
    private val onResult: (Boolean) -> Unit,
) {
    /** Dialog currently shown, if any. */
    var dialog by mutableStateOf<PermissionStep?>(null)
        internal set

    fun isGranted(): Boolean = permission == null ||
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun request() {
        if (isGranted()) return onResult(true)
        val p = permission ?: return
        val rationale = activity?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, p) } == true
        when (PermissionPolicy.nextStep(prefs.getBoolean(p, false), rationale)) {
            PermissionStep.REQUEST -> launchSystemDialog()
            PermissionStep.RATIONALE -> dialog = PermissionStep.RATIONALE
            PermissionStep.SETTINGS -> dialog = PermissionStep.SETTINGS
        }
    }

    internal fun launchSystemDialog() {
        val p = permission ?: return
        dialog = null
        prefs.edit { putBoolean(p, true) }
        launch(p)
    }

    internal fun openAppSettings() {
        dialog = null
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

@Composable
fun rememberPermissionGate(permission: String?, onResult: (Boolean) -> Unit): PermissionGate {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val currentOnResult by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { currentOnResult(it) }
    return remember(permission) {
        PermissionGate(
            permission = permission,
            context = context,
            activity = activity,
            // Only remembers *that* we asked (needed to tell "never asked" from "permanently denied").
            prefs = context.getSharedPreferences("permission_requests", Context.MODE_PRIVATE),
            launch = { launcher.launch(it) },
            onResult = { currentOnResult(it) },
        )
    }
}

/** [what] e.g. "Camera"; [why] explains what the permission is used for. */
@Composable
fun PermissionDialogs(gate: PermissionGate, what: String, why: String) {
    when (gate.dialog) {
        PermissionStep.RATIONALE -> AlertDialog(
            onDismissRequest = { gate.dialog = null },
            title = { Text("$what access needed") },
            text = { Text("$why\n\nIt is only used while this challenge is open and is processed entirely on this device.") },
            confirmButton = { TextButton(onClick = gate::launchSystemDialog) { Text("Continue") } },
            dismissButton = { TextButton(onClick = { gate.dialog = null }) { Text("Not now") } },
            containerColor = VaultColors.SurfaceRaised,
        )
        PermissionStep.SETTINGS -> AlertDialog(
            onDismissRequest = { gate.dialog = null },
            title = { Text("Enable $what in Settings") },
            text = {
                Text(
                    "$what access was denied, so Android will no longer ask for it. $why\n\n" +
                        "Open Settings → Permissions → $what and choose Allow, then return to Secret Vault.",
                )
            },
            confirmButton = { TextButton(onClick = gate::openAppSettings) { Text("Open settings") } },
            dismissButton = { TextButton(onClick = { gate.dialog = null }) { Text("Cancel") } },
            containerColor = VaultColors.SurfaceRaised,
        )
        else -> Unit
    }
}
