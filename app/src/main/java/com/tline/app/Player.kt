package com.tline.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay

private enum class PlayerPanel { NONE, AUDIO, SUBTITLES, INFO }

private data class TrackOption(
    val label: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val selected: Boolean
)

@Composable
fun PlayerScreen(
    stream: StreamItem,
    item: MetaItem,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(stream.url))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(Unit) {
        onDispose { player.release() }
    }

    var playing by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var panel by remember { mutableStateOf(PlayerPanel.NONE) }
    var tracksVersion by remember { mutableStateOf(0) }
    val panelFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    val audioFocus = remember { FocusRequester() }
    val subsFocus = remember { FocusRequester() }
    val infoFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(120)
        try { playFocus.requestFocus() } catch (e: Exception) { }
    }
    LaunchedEffect(panel) {
        if (panel != PlayerPanel.NONE) {
            delay(120)
            try { panelFocus.requestFocus() } catch (e: Exception) { }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            position = player.currentPosition.coerceAtLeast(0L)
            duration = player.duration.coerceAtLeast(0L)
            playing = player.isPlaying
            delay(500)
        }
    }

    fun trackOptions(type: Int): List<TrackOption> {
        val result = mutableListOf<TrackOption>()
        val groups: List<Tracks.Group> = player.currentTracks.groups
        groups.forEachIndexed { gi, group ->
            if (group.type != type) return@forEachIndexed
            for (ti in 0 until group.length) {
                val format = group.getTrackFormat(ti)
                val label = listOfNotNull(
                    format.label,
                    format.language,
                    format.codecs,
                    if (format.bitrate > 0) "${format.bitrate / 1000}kbps" else null
                ).filter { it.isNotBlank() }.joinToString(" • ")
                    .ifBlank { "مسار ${result.size + 1}" }
                result.add(TrackOption(label, gi, ti, group.isTrackSelected(ti)))
            }
        }
        return result
    }

    fun selectTrack(type: Int, option: TrackOption) {
        val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        val builder = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(type, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(option.trackIndex)))
        player.trackSelectionParameters = builder.build()
        tracksVersion++
    }

    fun disableSubtitles() {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .build()
        tracksVersion++
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = false
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Title
            Column(Modifier.align(Alignment.TopStart).padding(36.dp)) {
                TText(item.name, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                TText(
                    "${stream.addonName}${if (stream.quality.isNotBlank()) " • ${stream.quality}" else ""}",
                    fontSize = 15.sp, color = Color.White.copy(alpha = 0.75f), maxLines = 1
                )
            }

            // Side panel (audio / subtitles / source info)
            if (panel != PlayerPanel.NONE) {
                Column(
                    Modifier.align(Alignment.CenterStart)
                        .padding(start = 36.dp)
                        .width(430.dp)
                        .height(430.dp)
                        .liquidGlass(26.dp, 0.20f)
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (panel) {
                        PlayerPanel.AUDIO -> {
                            TText("الصوت", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            val options = remember(tracksVersion, panel) { trackOptions(C.TRACK_TYPE_AUDIO) }
                            if (options.isEmpty()) {
                                TText("لا توجد مسارات صوت متاحة بعد.", fontSize = 15.sp, color = Color.White.copy(alpha = 0.8f))
                            } else {
                                options.forEachIndexed { optIndex, opt ->
                                    GlassButton(
                                        text = (if (opt.selected) "✓ " else "") + opt.label,
                                        modifier = Modifier.fillMaxWidth()
                                            .then(if (optIndex == 0) Modifier.focusRequester(panelFocus) else Modifier),
                                        selected = opt.selected
                                    ) { selectTrack(C.TRACK_TYPE_AUDIO, opt) }
                                }
                            }
                        }
                        PlayerPanel.SUBTITLES -> {
                            TText("الترجمة", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            val options = remember(tracksVersion, panel) { trackOptions(C.TRACK_TYPE_TEXT) }
                            GlassButton("إيقاف الترجمة", modifier = Modifier.fillMaxWidth()) { disableSubtitles() }
                            if (options.isEmpty()) {
                                TText("لا توجد ترجمات مضمّنة في هذا المصدر.", fontSize = 15.sp, color = Color.White.copy(alpha = 0.8f))
                            } else {
                                options.forEachIndexed { optIndex, opt ->
                                    GlassButton(
                                        text = (if (opt.selected) "✓ " else "") + opt.label,
                                        modifier = Modifier.fillMaxWidth()
                                            .then(if (optIndex == 0) Modifier.focusRequester(panelFocus) else Modifier),
                                        selected = opt.selected
                                    ) { selectTrack(C.TRACK_TYPE_TEXT, opt) }
                                }
                            }
                        }
                        PlayerPanel.INFO -> {
                            TText("تفاصيل المصدر", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            TText("الإضافة: ${stream.addonName}", fontSize = 16.sp, lineHeight = 24.sp)
                            if (stream.name.isNotBlank()) TText("المصدر: ${stream.name}", fontSize = 16.sp, lineHeight = 24.sp)
                            if (stream.title.isNotBlank()) TText(stream.title, fontSize = 15.sp, lineHeight = 23.sp, color = Color.White.copy(alpha = 0.85f))
                            if (stream.quality.isNotBlank()) TText("الجودة: ${stream.quality}", fontSize = 16.sp)
                            TText(
                                "الرابط: ${stream.url.take(90)}${if (stream.url.length > 90) "…" else ""}",
                                fontSize = 13.sp, lineHeight = 20.sp, color = Color.White.copy(alpha = 0.7f)
                            )
                        }
                        PlayerPanel.NONE -> Unit
                    }
                    Spacer(Modifier.height(4.dp))
                    GlassButton("إغلاق", modifier = Modifier.fillMaxWidth().then(if (panel == PlayerPanel.INFO) Modifier.focusRequester(panelFocus) else Modifier)) { panel = PlayerPanel.NONE }
                }
            }

            // Bottom controls: seek bar, and directly under it one row of
            // monochrome glass icons (play/pause, audio, subtitles, !).
            // No back button above the bar (remote Back exits).
            Column(
                Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                        )
                    )
                    .padding(horizontal = 44.dp, vertical = 22.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TText(
                        "${formatTime(position)} / ${formatTime(duration)}",
                        fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1
                    )
                }
                Spacer(Modifier.height(8.dp))
                SeekBar(
                    position = position,
                    duration = duration,
                    onSeekBy = { delta ->
                        val target = (player.currentPosition + delta).coerceIn(0L, duration.coerceAtLeast(0L))
                        player.seekTo(target)
                        position = target
                    },
                    onTogglePlay = {
                        if (player.isPlaying) player.pause() else player.play()
                    }
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerIconButton(
                        icon = if (playing) "❚❚" else "▶",
                        label = if (playing) "إيقاف" else "تشغيل",
                        modifier = Modifier.focusRequester(playFocus)
                    ) {
                        if (player.isPlaying) player.pause() else player.play()
                        playing = player.isPlaying
                    }
                    PlayerIconButton(
                        icon = "♫",
                        label = "الصوت",
                        selected = panel == PlayerPanel.AUDIO,
                        modifier = Modifier.focusRequester(audioFocus)
                    ) {
                        tracksVersion++
                        panel = if (panel == PlayerPanel.AUDIO) PlayerPanel.NONE else PlayerPanel.AUDIO
                    }
                    PlayerIconButton(
                        icon = "CC",
                        label = "الترجمة",
                        selected = panel == PlayerPanel.SUBTITLES,
                        modifier = Modifier.focusRequester(subsFocus)
                    ) {
                        tracksVersion++
                        panel = if (panel == PlayerPanel.SUBTITLES) PlayerPanel.NONE else PlayerPanel.SUBTITLES
                    }
                    PlayerIconButton(
                        icon = "!",
                        label = "تفاصيل المصدر",
                        selected = panel == PlayerPanel.INFO,
                        modifier = Modifier.focusRequester(infoFocus)
                    ) {
                        panel = if (panel == PlayerPanel.INFO) PlayerPanel.NONE else PlayerPanel.INFO
                    }
                }
            }
        }
    }
}


/**
 * Monochrome glass icon pill: icon only when idle; when focused the pill
 * smoothly expands and its label fades in beside the icon.
 */
@Composable
private fun PlayerIconButton(
    icon: String,
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        when {
            focused -> Color.White
            selected -> Color.White.copy(alpha = 0.88f)
            else -> Color.Black.copy(alpha = 0.78f)
        },
        tween(280), label = "playerIconBg"
    )
    val fg by animateColorAsState(
        if (focused || selected) Color(0xFF101216) else Color.White,
        tween(280), label = "playerIconFg"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, Color.White.copy(alpha = if (focused) 0.95f else 0.22f), RoundedCornerShape(999.dp))
            .onFocusChanged { focused = it.isFocused }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .padding(horizontal = 18.dp, vertical = 11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TText(icon, color = fg, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            AnimatedVisibility(
                visible = focused,
                enter = expandHorizontally(tween(320)) + fadeIn(tween(320)),
                exit = shrinkHorizontally(tween(240)) + fadeOut(tween(200))
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(10.dp))
                    TText(label, color = fg, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SeekBar(
    position: Long,
    duration: Long,
    onSeekBy: (Long) -> Unit,
    onTogglePlay: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val fraction = if (duration > 0) (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
    Box(
        Modifier.fillMaxWidth().height(30.dp)
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> { onSeekBy(10_000L); true }   // RTL: left = forward
                    Key.DirectionRight -> { onSeekBy(-10_000L); true }
                    Key.DirectionCenter, Key.Enter -> { onTogglePlay(); true }
                    else -> false
                }
            }
            .focusable()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onTogglePlay() },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            Modifier.fillMaxWidth().height(if (focused) 10.dp else 6.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Color.White.copy(alpha = 0.28f))
                .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(5.dp))
        )
        Box(
            Modifier.fillMaxWidth(fraction).height(if (focused) 10.dp else 6.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(LocalBorderColor.current)
        )
    }
}

private fun formatTime(ms: Long): String {
    if (ms <= 0) return "0:00"
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
