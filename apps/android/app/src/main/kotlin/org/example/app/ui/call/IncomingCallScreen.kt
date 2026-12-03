package org.example.app.ui.call

import androidx.compose.ui.platform.LocalHapticFeedback
import org.example.app.ui.theme.Haptics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.example.app.R
import org.example.app.ui.Avatar

private val Backdrop = Brush.verticalGradient(listOf(Color(0xFF2A3560), Color(0xFF11142B), Color(0xFF070914)))
private val AnswerGreen = Color(0xFF2FB457)

/** A ringing call shown in the app: who is calling, Decline and Answer. Always dark. */
@Composable
fun IncomingCallScreen(viewModel: CallViewModel, modifier: Modifier = Modifier) {
    val call by viewModel.call.collectAsStateWithLifecycle()
    val current = call ?: return
    // Answering asks for the microphone (and the camera for video) first; a refusal leaves the call ringing.
    val access = rememberCallAccess()
    CallAccessDialog(access)
    IncomingCallContent(
        name = viewModel.contactName(current),
        onDecline = viewModel::decline,
        onAnswer = {
            access.access.run(current.isVideoCall, answering = true) { cameraOn ->
                viewModel.answer(current.isVideoCall)
                if (!cameraOn) viewModel.videoOff()
            }
        },
        modifier = modifier,
        colorKey = current.contactId,
        isVideo = current.isVideoCall,
    )
}

/**
 * The incoming-call screen itself, also shown over the lock screen by [LockScreenCallActivity] (the Android form
 * of the iPhone's CallKit screen).
 */
@Composable
fun IncomingCallContent(name: String, onDecline: () -> Unit, onAnswer: () -> Unit, modifier: Modifier = Modifier, colorKey: String? = null, isVideo: Boolean = false) {
    CallTheme {
        CallBackHandler(onMinimise = null)
        Box(modifier.fillMaxSize().background(Backdrop).consumeTouches()) {
            val landscape = isLandscape()
            val stage: @Composable (Modifier) -> Unit = { m ->
                Column(
                    m.verticalScroll(rememberScrollState()).padding(top = if (landscape) 8.dp else 64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.padding(bottom = 8.dp).ringingRings(true)) { Avatar(name, size = 160.dp, colorKey = colorKey) }
                    Text(name, style = MaterialTheme.typography.headlineLarge, color = Color.White, textAlign = TextAlign.Center)
                    Text(stringResource(if (isVideo) R.string.call_incoming_video else R.string.call_incoming), style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.7f))
                }
            }
            val haptic = LocalHapticFeedback.current
            val decline: @Composable () -> Unit = { CallControl(stringResource(R.string.call_decline), R.drawable.ic_call_end, tint = EndRed, onClick = { Haptics.ended(haptic); onDecline() }, buttonSize = 76.dp) }
            val answer: @Composable () -> Unit = { CallControl(stringResource(R.string.call_answer), if (isVideo) R.drawable.ic_videocam else R.drawable.ic_call, tint = AnswerGreen, onClick = { Haptics.connected(haptic); onAnswer() }, buttonSize = 76.dp) }
            if (landscape) {
                // The two buttons sit along the short edge, beside the name.
                Row(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    stage(Modifier.weight(1f).fillMaxWidth())
                    Column(
                        Modifier.verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) { decline(); answer() }
                }
            } else Column(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                stage(Modifier.weight(1f).fillMaxWidth())
                Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), horizontalArrangement = Arrangement.SpaceEvenly) { decline(); answer() }
            }
        }
    }
}
