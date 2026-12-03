package org.example.app.ui.call

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import org.example.app.R

/** What is missing before a call can start or be answered. */
enum class CallAccessKind { Microphone, Camera }

/** What to do next, before a call starts or is answered. */
sealed interface CallAccessStep {
    /** Everything needed is held: go on with the call. */
    data object Start : CallAccessStep

    /** Answering a video call without the camera: answer with the camera off. No dialog. */
    data object StartWithoutCamera : CallAccessStep

    /** Ask the system for this permission now. */
    data class Ask(val kind: CallAccessKind) : CallAccessStep

    /** It was asked and refused: the call does not start; tell the person and offer Settings. */
    data class Blocked(val kind: CallAccessKind) : CallAccessStep
}

/**
 * The first-use rule for calls: the microphone is needed for every call and the camera for a video call. On Android
 * the system never asks by itself, so the call screens do, before anything starts. Pure: tested without a device.
 */
object CallAccessPolicy {
    fun decide(
        video: Boolean,
        microphoneGranted: Boolean,
        cameraGranted: Boolean,
        microphoneAsked: Boolean = false,
        cameraAsked: Boolean = false,
        answering: Boolean = false,
    ): CallAccessStep = when {
        !microphoneGranted -> if (microphoneAsked) CallAccessStep.Blocked(CallAccessKind.Microphone) else CallAccessStep.Ask(CallAccessKind.Microphone)
        video && !cameraGranted && !cameraAsked -> CallAccessStep.Ask(CallAccessKind.Camera)
        // A refused camera stops a call being started, but not one being answered: that goes on with the camera off.
        video && !cameraGranted -> if (answering) CallAccessStep.StartWithoutCamera else CallAccessStep.Blocked(CallAccessKind.Camera)
        else -> CallAccessStep.Start
    }
}

/**
 * Runs [CallAccessPolicy] with the system behind it: [run] checks the permissions, asks for a missing one, and only
 * then calls its action. A refusal goes to [onBlocked] and the action never runs.
 */
class CallAccess(
    private val isGranted: (CallAccessKind) -> Boolean,
    /** Asks the system; the callback gets whether it was granted. */
    private val request: (CallAccessKind, (Boolean) -> Unit) -> Unit,
    private val onBlocked: (CallAccessKind) -> Unit,
) {
    /** [action] gets whether the camera may be on: false only when answering a video call with the camera refused. */
    fun run(video: Boolean, answering: Boolean = false, action: (cameraOn: Boolean) -> Unit) =
        step(video, answering, microphoneAsked = false, cameraAsked = false, action)

    private fun step(video: Boolean, answering: Boolean, microphoneAsked: Boolean, cameraAsked: Boolean, action: (Boolean) -> Unit) {
        when (
            val next = CallAccessPolicy.decide(
                video, isGranted(CallAccessKind.Microphone), isGranted(CallAccessKind.Camera), microphoneAsked, cameraAsked, answering,
            )
        ) {
            CallAccessStep.Start -> action(true)
            CallAccessStep.StartWithoutCamera -> action(false)
            is CallAccessStep.Blocked -> onBlocked(next.kind)
            is CallAccessStep.Ask -> request(next.kind) {
                step(video, answering, microphoneAsked || next.kind == CallAccessKind.Microphone, cameraAsked || next.kind == CallAccessKind.Camera, action)
            }
        }
    }
}

internal fun Context.holds(kind: CallAccessKind): Boolean {
    val permission = if (kind == CallAccessKind.Microphone) Manifest.permission.RECORD_AUDIO else Manifest.permission.CAMERA
    return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
}

/** Opens this app's page in the system Settings. */
fun Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

/**
 * The system-backed [CallAccess] for a screen, and the dialog it shows when a permission is refused. Put [CallAccessDialog]
 * once on the same screen.
 */
class CallAccessHolder internal constructor(val access: CallAccess, blockedState: androidx.compose.runtime.MutableState<CallAccessKind?>) {
    internal var blocked by blockedState
}

@Composable
fun rememberCallAccess(): CallAccessHolder {
    val context = LocalContext.current
    val pending = remember { arrayOfNulls<(Boolean) -> Unit>(1) }
    val blockedState = remember { mutableStateOf<CallAccessKind?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val callback = pending[0]
        pending[0] = null
        callback?.invoke(ok)
    }
    val launch by rememberUpdatedState(launcher)
    return remember(context) {
        CallAccessHolder(
            CallAccess(
                isGranted = { context.holds(it) },
                request = { kind, result ->
                    pending[0] = result
                    launch.launch(if (kind == CallAccessKind.Microphone) Manifest.permission.RECORD_AUDIO else Manifest.permission.CAMERA)
                },
                onBlocked = { blockedState.value = it },
            ),
            blockedState,
        )
    }
}

/** "Microphone access is off" or "Camera access is off", with Settings and Cancel. */
@Composable
fun CallAccessDialog(holder: CallAccessHolder) {
    val kind = holder.blocked ?: return
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = { holder.blocked = null },
        title = { Text(stringResource(if (kind == CallAccessKind.Microphone) R.string.call_mic_denied_title else R.string.call_camera_denied_title)) },
        confirmButton = { TextButton({ holder.blocked = null; context.openAppSettings() }) { Text(stringResource(R.string.call_open_settings)) } },
        dismissButton = { TextButton({ holder.blocked = null }) { Text(stringResource(R.string.cancel)) } },
    )
}
