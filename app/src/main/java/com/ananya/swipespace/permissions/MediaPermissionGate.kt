package com.ananya.swipespace.permissions

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.ananya.swipespace.R

/** What the permission screen should say after the user has answered the system dialog. */
private enum class DenialState { NotAsked, Denied, Blocked }

/**
 * Shows [content] once the app can read media, or a permission screen otherwise.
 *
 * - Re-checks every time the app comes back to the foreground, because the user may have changed
 *   the permission in Settings, and Android 14 can reset "selected photos" access.
 * - [content] receives the current [MediaAccess] and a callback that re-opens the system picker,
 *   used by the "Choose more" banner when access is [MediaAccess.Partial].
 */
@Composable
fun MediaPermissionGate(content: @Composable (access: MediaAccess, requestMore: () -> Unit) -> Unit) {
    val context = LocalContext.current
    val sdk = Build.VERSION.SDK_INT
    val permissions = MediaPermissions.toRequest(sdk)

    fun currentAccess() = MediaPermissions.resolve(sdk) {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    var access by rememberSaveable { mutableStateOf(currentAccess()) }
    var denial by rememberSaveable { mutableStateOf(DenialState.NotAsked) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        access = currentAccess()
        if (access == MediaAccess.None) {
            // Android stops showing the dialog after the user denies twice. When that happens,
            // shouldShowRequestPermissionRationale returns false and the only way back is Settings.
            val activity = context.findActivity()
            val canAskAgain = activity?.shouldShowRequestPermissionRationale(permissions.first()) == true
            denial = if (canAskAgain) DenialState.Denied else DenialState.Blocked
        }
    }

    LifecycleResumeEffect(Unit) {
        access = currentAccess()
        onPauseOrDispose { }
    }

    when (access) {
        MediaAccess.None -> PermissionScreen(
            denial = denial,
            onRequest = { launcher.launch(permissions) },
            onOpenSettings = { context.openAppSettings() },
        )
        else -> content(access) { launcher.launch(permissions) }
    }
}

@Composable
private fun PermissionScreen(denial: DenialState, onRequest: () -> Unit, onOpenSettings: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                Icons.Outlined.PhotoLibrary,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            Text(
                stringResource(R.string.permission_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Text(
                when (denial) {
                    DenialState.NotAsked -> stringResource(R.string.permission_body)
                    DenialState.Denied -> stringResource(R.string.permission_denied_body)
                    DenialState.Blocked -> stringResource(R.string.permission_blocked_body)
                },
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            when (denial) {
                DenialState.NotAsked -> Button(onClick = onRequest) { Text(stringResource(R.string.permission_allow)) }
                DenialState.Denied -> Button(onClick = onRequest) { Text(stringResource(R.string.permission_try_again)) }
                DenialState.Blocked -> Button(onClick = onOpenSettings) { Text(stringResource(R.string.permission_open_settings)) }
            }
            if (denial == DenialState.Denied) {
                OutlinedButton(onClick = onOpenSettings) { Text(stringResource(R.string.permission_open_settings)) }
            }
        }
    }
}

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private fun Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
