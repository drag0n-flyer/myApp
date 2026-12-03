package org.example.app.ui.media

import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import org.example.app.ui.theme.Motion
import org.example.app.ui.theme.rememberReduceMotion
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import org.example.app.ui.theme.appColors
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.flow.StateFlow
import org.example.app.core.chats.DeliveryStatus
import org.example.app.media.videoClock
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.Canvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.example.app.R
import org.example.app.ui.chat.messageClickable
import org.example.app.core.chats.MediaBubbleState
import org.example.app.core.chats.MediaState
import org.example.app.core.chats.Message

/**
 * What a chat's media bubbles need from outside the bubble. [opener] decrypts a download so it can be decoded or played;
 * without one (sample data, signed out) a downloaded photo shows the neutral placeholder.
 */
class MediaHost(
    val opener: AttachmentOpener?,
    val photos: PhotoCache,
    val onOpenPhoto: (messageId: String) -> Unit = {},
    val onOpenFile: (messageId: String, name: String) -> Unit = { _, _ -> },
    val onShareFile: (messageId: String, name: String) -> Unit = { _, _ -> },
    val fileExists: (String) -> Boolean = { File(it).exists() },
    /** Plays voice messages; null leaves the play button without effect. */
    val voice: VoicePlayer? = null,
    /** The fraction uploaded of each outgoing attachment still uploading, by message id; null shows no progress. */
    val uploads: StateFlow<Map<String, Double>>? = null,
    /** Cancel on an outgoing attachment that is still uploading. */
    val onCancelUpload: (messageId: String) -> Unit = {},
)

private val NO_UPLOADS: StateFlow<Map<String, Double>> = MutableStateFlow(emptyMap())

/** True for an outgoing attachment that has not finished uploading: it has no stored copy yet and is still on its way. */
private fun Message.isUploading() = status == DeliveryStatus.Sending && media == null

/** The progress ring with Cancel (×) inside it. [fraction] is 0.0 to 1.0. */
@Composable
fun UploadRing(fraction: Double, onCancel: () -> Unit, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val sending = stringResource(R.string.media_sending)
    val cancel = stringResource(R.string.media_cancel_upload)
    Box(modifier, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { fraction.toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.semantics { contentDescription = sending }.size(size),
        )
        IconButton(onClick = onCancel, modifier = Modifier.size(size)) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = cancel, modifier = Modifier.size(size / 2))
        }
    }
}

@Composable
private fun UploadBox(message: Message, host: MediaHost?) {
    val fractions by (host?.uploads ?: NO_UPLOADS).collectAsState()
    Box(
        Modifier.width(BUBBLE_PHOTO_WIDTH).height(PLACEHOLDER_HEIGHT).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        UploadRing(fractions[message.id] ?: 0.0, onCancel = { host?.onCancelUpload?.invoke(message.id) })
    }
}

/**
 * The bubble's state from the message's media state. Whether a downloaded file is still there is asked off the main
 * thread; until the answer arrives the file is assumed to be there, and a stale answer never replaces a newer one.
 */
@Composable
fun rememberBubbleState(media: MediaState?, host: MediaHost?): MediaBubbleState {
    val local = media?.phase as? MediaState.Phase.Local
    // The other phases name no file, so there is nothing to look up.
    if (local == null) return MediaBubbleState(media) { true }
    // Sample data draws its pictures itself: there is no file to look for.
    if (local.path.startsWith(MediaState.SAMPLE_PREFIX)) return MediaBubbleState.Ready(local.path)
    val exists = host?.fileExists ?: { File(it).exists() }
    val state by produceState<MediaBubbleState>(MediaBubbleState.Ready(local.path), media) {
        value = withContext(Dispatchers.IO) { MediaBubbleState(media, exists) }
    }
    return state
}

private val BUBBLE_PHOTO_WIDTH = 276.dp
private val BUBBLE_PHOTO_HEIGHT = 320.dp
private val PLACEHOLDER_HEIGHT = 190.dp

@Composable
fun PhotoBubble(
    message: Message,
    title: String,
    wait: Boolean,
    host: MediaHost?,
    onDownload: () -> Unit,
    /** A video (file content): shown as a frame with a play mark; a photo whose bytes are not an image shows the broken-photo state. */
    video: Boolean = false,
    /** Drawn over the picture (the time on its dark gradient). */
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val state = rememberBubbleState(message.media, host)
    // The picture fills the bubble edge to edge; the bubble's rounded corners cut it. [title] is the screen reader's description.
    Box(Modifier.semantics { contentDescription = title }) {
        if (message.isUploading()) {
            UploadBox(message, host)
        } else if (state is MediaBubbleState.Ready) {
            PhotoImage(message, host, video)
        } else {
            MediaPlaceholder(state, wait = wait, blurred = true, onDownload = onDownload)
        }
        overlay()
    }
}

private val NO_VOICE = MutableStateFlow(VoiceState())

private const val WAVE_BARS = 32

/** Bar heights (0.2 to 1.0) that are the same for the same message every time: there is no waveform in the file to draw. */
private fun waveShape(seed: String): List<Float> {
    var h = seed.hashCode().toLong() and 0xFFFFFFFFL
    return List(WAVE_BARS) {
        h = (h * 1103515245L + 12345L) and 0x7FFFFFFFL
        0.2f + 0.8f * ((h shr 8) % 100) / 100f
    }
}

/** Bars of a voice message: the played part in [played], the rest in [rest]. */
@Composable
private fun Waveform(seed: String, progress: androidx.compose.runtime.State<Float>, played: Color, rest: Color, modifier: Modifier = Modifier) {
    val shape = androidx.compose.runtime.remember(seed) { waveShape(seed) }
    Canvas(modifier) {
        val fill = progress.value
        val gap = 2.dp.toPx()
        val bar = (size.width - gap * (WAVE_BARS - 1)) / WAVE_BARS
        for (i in 0 until WAVE_BARS) {
            val height = size.height * shape[i]
            val x = i * (bar + gap)
            drawRoundRect(
                if ((i + 0.5f) / WAVE_BARS <= fill) played else rest,
                topLeft = Offset(x, (size.height - height) / 2f), size = Size(bar, height), cornerRadius = CornerRadius(bar / 2f),
            )
        }
    }
}

/**
 * A voice message: a round play button, a waveform that fills as it plays, the elapsed time while it plays (its length
 * otherwise) and a speed button while it plays. Not yet downloaded, the play button downloads it. A message that cannot be
 * played says "Couldn't download" and offers to try again. [trailing] is the time line, at the end of the lower row.
 */
@Composable
fun VoiceBubble(message: Message, seconds: Double, host: MediaHost?, onDownload: () -> Unit, trailing: @Composable () -> Unit = {}) {
    val state = rememberBubbleState(message.media, host)
    val voice = host?.voice
    val ui by (voice?.state ?: NO_VOICE).collectAsState()
    val mine = ui.messageId == message.id
    val playing = mine && ui.playing
    val failedHere = ui.failedId == message.id
    val totalMs = if (mine && ui.durationMs > 0) ui.durationMs else seconds.roundToInt() * 1000
    val positionMs = if (mine) ui.positionMs else 0
    val downloadingLabel = stringResource(R.string.downloading)
    val colors = appColors()
    val reduce = rememberReduceMotion()
    // The waveform fills smoothly between the player's position updates (read while drawing).
    val fillTarget = if (totalMs > 0) (positionMs.toFloat() / totalMs).coerceIn(0f, 1f) else 0f
    val fill = animateFloatAsState(fillTarget, Motion.standard(reduce), label = "voiceFill")
    Row(Modifier.width(236.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        when {
            state is MediaBubbleState.Downloading -> Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { state.fraction.toFloat() },
                    modifier = Modifier.semantics { contentDescription = downloadingLabel }.size(32.dp),
                )
            }
            state is MediaBubbleState.Failed || failedHere -> Column {
                Text(stringResource(R.string.media_couldnt_download), style = MaterialTheme.typography.bodyMedium)
                // A message that downloaded but would not play is tried again; one that did not download is fetched again.
                TextButton(onClick = { if (failedHere) voice?.toggle(message.id) else onDownload() }) { Text(stringResource(R.string.chat_try_again)) }
            }
            else -> FilledIconButton(
                onClick = { if (state is MediaBubbleState.Ready) voice?.toggle(message.id) else onDownload() },
                modifier = Modifier.size(40.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                // Play and pause turn into each other: scale and fade, quickly.
                AnimatedContent(
                    targetState = playing,
                    transitionSpec = {
                        if (reduce) fadeIn(Motion.quick(true)) togetherWith fadeOut(Motion.exit(true))
                        else (fadeIn(Motion.quick()) + scaleIn(Motion.quick(), initialScale = 0.6f)) togetherWith (fadeOut(Motion.exit()) + scaleOut(Motion.exit(), targetScale = 0.6f))
                    },
                    label = "playPause",
                ) { isPlaying ->
                    Icon(
                        painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                        contentDescription = stringResource(if (isPlaying) R.string.media_pause else R.string.play_voice),
                    )
                }
            }
        }
        if (state !is MediaBubbleState.Failed && !failedHere && state !is MediaBubbleState.Downloading) {
            Column(Modifier.weight(1f)) {
                Waveform(
                    message.id, fill,
                    played = MaterialTheme.colorScheme.primary, rest = colors.bubbleMeta.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth().height(26.dp),
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(voiceClock(if (mine) positionMs else totalMs), style = MaterialTheme.typography.labelMedium, color = colors.bubbleMeta)
                    if (mine && voice != null) {
                        val speedText = if (ui.speed == 1f) "1x" else if (ui.speed == 1.5f) "1.5x" else "2x"
                        val speedLabel = stringResource(R.string.chat_voice_speed, speedText)
                        Surface(
                            onClick = { voice.cycleSpeed() }, shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                            modifier = Modifier.padding(start = 6.dp).semantics { contentDescription = speedLabel },
                        ) {
                            Text(speedText, Modifier.padding(horizontal = 6.dp, vertical = 1.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    trailing()
                }
            }
        }
    }
}

/**
 * A file: a tile with its icon, the name and size, and what can be done with it. Opens with another app when downloaded;
 * shares. [size] is the size as text ("1.2 MB").
 */
@Composable
fun FileBubble(
    message: Message,
    name: String,
    title: String,
    wait: Boolean,
    host: MediaHost?,
    onDownload: () -> Unit,
    size: String? = null,
) {
    val state = rememberBubbleState(message.media, host)
    val ready = state is MediaBubbleState.Ready
    val downloadingLabel = stringResource(R.string.downloading)
    val fractions by (host?.uploads ?: NO_UPLOADS).collectAsState()
    Row(Modifier.width(236.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .then(if (ready) Modifier.messageClickable(role = Role.Button) { host?.onOpenFile?.invoke(message.id, name) } else Modifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(44.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_file), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f)) {
                if (size != null) {
                    Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(size, style = MaterialTheme.typography.labelMedium, color = appColors().bubbleMeta)
                } else {
                    Text(title, style = MaterialTheme.typography.bodyMedium)
                }
                if (state is MediaBubbleState.Failed) {
                    Text(stringResource(R.string.media_couldnt_download), style = MaterialTheme.typography.labelMedium, color = appColors().danger)
                }
            }
        }
        when {
            message.isUploading() -> UploadRing(fractions[message.id] ?: 0.0, onCancel = { host?.onCancelUpload?.invoke(message.id) }, size = 32.dp)
            ready -> IconButton(onClick = { host?.onShareFile?.invoke(message.id, name) }) {
                Icon(painterResource(R.drawable.ic_share), contentDescription = stringResource(R.string.media_share))
            }
            state is MediaBubbleState.Failed -> TextButton(onClick = onDownload) { Text(stringResource(R.string.chat_try_again)) }
            state is MediaBubbleState.Downloading -> CircularProgressIndicator(
                progress = { state.fraction.toFloat() },
                modifier = Modifier.semantics { contentDescription = downloadingLabel }.size(24.dp),
            )
            state is MediaBubbleState.NotDownloaded && wait -> IconButton(onClick = onDownload) {
                Icon(painterResource(R.drawable.ic_download), contentDescription = stringResource(R.string.download))
            }
        }
    }
}

/** The neutral box for a photo or file that is not shown: a download button, progress, "Couldn't download", or nothing yet. */
@Composable
fun MediaPlaceholder(state: MediaBubbleState, wait: Boolean, blurred: Boolean, onDownload: () -> Unit) {
    val downloadingLabel = stringResource(R.string.downloading)
    val needsTap = state is MediaBubbleState.NotDownloaded && wait
    Box(
        Modifier.width(BUBBLE_PHOTO_WIDTH).height(PLACEHOLDER_HEIGHT).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        // Stand-in for the blurred preview; the real image is loaded only after the download.
        if (blurred && needsTap) {
            Box(Modifier.size(96.dp).blur(16.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(12.dp)))
        }
        when {
            state is MediaBubbleState.Failed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.media_couldnt_download), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onDownload) { Text(stringResource(R.string.chat_try_again)) }
            }
            needsTap -> IconButton(onClick = onDownload) {
                Icon(painterResource(R.drawable.ic_download), contentDescription = stringResource(R.string.download))
            }
            state is MediaBubbleState.Downloading -> CircularProgressIndicator(
                progress = { state.fraction.toFloat() },
                modifier = Modifier.semantics { contentDescription = downloadingLabel }.size(32.dp),
            )
        }
    }
}

private sealed interface PhotoLoad {
    data object Loading : PhotoLoad
    /** [videoMs] is the length of the video the picture is a frame of; null for a photo. */
    data class Loaded(val bitmap: Bitmap, val videoMs: Long? = null) : PhotoLoad
    data object Unreadable : PhotoLoad
}

/** A downloaded photo, decoded at the size it is shown, off the main thread, from the cache when it is there. */
@Composable
private fun PhotoImage(message: Message, host: MediaHost?, video: Boolean) {
    // The viewer grows out of this picture: remember where it sits, and hand that over when it is tapped.
    val origin = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    val openPhoto = {
        origin[0]?.takeIf { it.isAttached }?.let { PhotoOrigin.bounds = it.boundsInWindow() }
        host?.onOpenPhoto?.invoke(message.id)
        Unit
    }
    val samplePath = (message.media?.phase as? MediaState.Phase.Local)?.path?.takeIf { it.startsWith(MediaState.SAMPLE_PREFIX) }
    if (samplePath != null) {
        SamplePhoto(
            samplePath.removePrefix(MediaState.SAMPLE_PREFIX), stringResource(R.string.preview_photo),
            Modifier.width(BUBBLE_PHOTO_WIDTH).onPlaced { origin[0] = it }.messageClickable(role = Role.Button) { openPhoto() },
        )
        return
    }
    val density = LocalDensity.current
    val boxWidth = with(density) { BUBBLE_PHOTO_WIDTH.roundToPx() }
    val boxHeight = with(density) { BUBBLE_PHOTO_HEIGHT.roundToPx() }
    val key = "${message.id}/${message.media?.attachmentId}/$boxWidth/$video"
    // Restarts, and so cancels the older load, when the key changes: a stale picture never replaces a newer one.
    val load by produceState<PhotoLoad>(PhotoLoad.Loading, key, host) {
        val cached = host?.photos?.get(key)
        if (cached != null) {
            value = PhotoLoad.Loaded(cached, host.photos.videoLengthMs(key))
            return@produceState
        }
        val opened = host?.opener?.openOrNull(message.id)
        if (opened == null) {
            value = PhotoLoad.Unreadable
            return@produceState
        }
        try {
            val (bitmap, videoMs) = withContext(Dispatchers.IO) { decodeMedia(opened.file, video, boxWidth, boxHeight) }
            if (bitmap == null) {
                value = PhotoLoad.Unreadable
            } else {
                host.photos[key] = bitmap
                if (videoMs != null) host.photos.setVideoLengthMs(key, videoMs)
                value = PhotoLoad.Loaded(bitmap, videoMs)
            }
        } finally {
            withContext(NonCancellable + Dispatchers.IO) { opened.close() }
        }
    }
    val description = stringResource(R.string.preview_photo)
    when (val l = load) {
        is PhotoLoad.Loaded -> {
            val label = if (l.videoMs != null) stringResource(R.string.media_play_video) else description
            Box(
                Modifier
                    .widthIn(max = BUBBLE_PHOTO_WIDTH)
                    .heightIn(max = BUBBLE_PHOTO_HEIGHT)
                    .aspectRatio(l.bitmap.width.toFloat() / l.bitmap.height.toFloat())
                    .onPlaced { origin[0] = it }
                    .messageClickable(role = Role.Button) { openPhoto() },
            ) {
                Image(
                    bitmap = l.bitmap.asImageBitmap(),
                    contentDescription = label,
                    modifier = Modifier.matchParentSize(),
                )
                if (l.videoMs != null) {
                    Icon(
                        painterResource(R.drawable.ic_play), contentDescription = null, tint = Color.White,
                        modifier = Modifier.align(Alignment.Center).size(48.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape).padding(8.dp),
                    )
                    Text(
                        videoClock(l.videoMs), color = Color.White, style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                    )
                }
            }
        }
        PhotoLoad.Loading, PhotoLoad.Unreadable -> Box(
            Modifier.width(BUBBLE_PHOTO_WIDTH).height(PLACEHOLDER_HEIGHT).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_image), contentDescription = description, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A landscape picture drawn from shapes (sky, sun, two hills), for sample data, where there is no photo file. */
@Composable
internal fun SamplePhoto(name: String, description: String, modifier: Modifier = Modifier, aspect: Float? = 4f / 3f) {
    val warm = name == "sunset"
    val skyTop = if (warm) Color(0xFF5B4B8A) else Color(0xFF6FB1E0)
    val skyBottom = if (warm) Color(0xFFF4A261) else Color(0xFFCDE9F6)
    Canvas(
        (if (aspect != null) modifier.aspectRatio(aspect) else modifier).semantics { contentDescription = description },
    ) {
        drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(skyTop, skyBottom)))
        drawCircle(Color(0xFFFFF3C4), radius = size.width * 0.09f, center = androidx.compose.ui.geometry.Offset(size.width * 0.72f, size.height * 0.3f))
        val far = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, size.height * 0.72f)
            quadraticTo(size.width * 0.3f, size.height * 0.45f, size.width * 0.62f, size.height * 0.7f)
            quadraticTo(size.width * 0.85f, size.height * 0.55f, size.width, size.height * 0.68f)
            lineTo(size.width, size.height); lineTo(0f, size.height); close()
        }
        drawPath(far, if (warm) Color(0xFF7A4E7E) else Color(0xFF5FA37A))
        val near = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, size.height * 0.86f)
            quadraticTo(size.width * 0.4f, size.height * 0.68f, size.width, size.height * 0.88f)
            lineTo(size.width, size.height); lineTo(0f, size.height); close()
        }
        drawPath(near, if (warm) Color(0xFF3F2E56) else Color(0xFF2F7D4F))
    }
}
