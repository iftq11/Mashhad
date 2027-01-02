package com.tline.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

@Composable
fun DetailScreen(
    initialItem: MetaItem,
    addons: List<Addon>,
    inLibrary: Boolean,
    onToggleLibrary: (MetaItem) -> Unit,
    onPlay: (StreamItem, MetaItem) -> Unit,
    onBack: () -> Unit
) {
    var item by remember(initialItem.id) { mutableStateOf(initialItem) }
    var metaLoading by remember { mutableStateOf(true) }
    var showSources by remember { mutableStateOf(false) }
    var expandedEpisode by remember { mutableStateOf<Episode?>(null) }
    var streams by remember { mutableStateOf<List<StreamItem>>(emptyList()) }
    var streamsLoading by remember { mutableStateOf(false) }
    var streamsRequestedFor by remember { mutableStateOf<String?>(null) }

    // Smooth gradual zoom-in of the backdrop/poster when entering (Apple TV style)
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val enterScale by animateFloatAsState(if (entered) 1f else 1.14f, tween(750), label = "detailZoom")
    val enterAlpha by animateFloatAsState(if (entered) 1f else 0.35f, tween(750), label = "detailFade")

    LaunchedEffect(initialItem.id) {
        metaLoading = true
        val full = AddonClient.fetchMeta(addons, initialItem)
        if (full != null) item = full
        metaLoading = false
    }

    val episodes = remember(item) {
        if (item.type != "series") emptyList()
        else if (item.videos.isNotEmpty()) item.videos
        else generatedEpisodes(item)
    }

    suspend fun loadStreams(videoId: String) {
        if (streamsRequestedFor == videoId) return
        streamsRequestedFor = videoId
        streamsLoading = true
        streams = AddonClient.fetchStreams(addons, item.type, videoId)
        streamsLoading = false
    }

    LaunchedEffect(showSources, expandedEpisode) {
        val ep = expandedEpisode
        when {
            ep != null -> loadStreams(ep.id)
            showSources && item.type == "movie" -> loadStreams(item.id)
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(Modifier.fillMaxSize().background(Color(0xFF0B0D12))) {
            val bg = item.background.ifBlank { item.poster }
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    scaleX = enterScale; scaleY = enterScale; alpha = enterAlpha
                }
            ) {
                if (bg.isNotBlank()) {
                    AsyncImage(
                        model = bg,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    PosterImage(item, Modifier.fillMaxSize())
                }
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color(0xFF0B0D12).copy(alpha = 0.45f), Color(0xFF0B0D12).copy(alpha = 0.92f))
                    )
                )
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Transparent, Color(0xFF0B0D12).copy(alpha = 0.96f))
                    )
                )
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 44.dp, vertical = 34.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                        // Info on the right (RTL start)
                        Column(Modifier.width(640.dp)) {
                            if (item.logo.isNotBlank()) {
                                AsyncImage(
                                    model = item.logo,
                                    contentDescription = item.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.height(104.dp).width(430.dp)
                                )
                            } else {
                                TText(item.name, fontSize = 56.sp, fontWeight = FontWeight.Black, maxLines = 2, lineHeight = 60.sp)
                            }
                            Spacer(Modifier.height(12.dp))
                            val meta = listOf(
                                item.typeAr,
                                item.genres.take(3).joinToString(" • "),
                                item.year.ifBlank { item.releaseInfo },
                                item.runtime,
                                if (item.imdbRating.isNotBlank()) "IMDb ${item.imdbRating}" else ""
                            ).filter { it.isNotBlank() }.joinToString("  •  ")
                            TText(meta, fontSize = 17.sp, color = Color.White.copy(alpha = 0.92f))
                            if (item.description.isNotBlank()) {
                                Spacer(Modifier.height(12.dp))
                                TText(item.description, fontSize = 17.sp, lineHeight = 26.sp, maxLines = 4, color = Color.White.copy(alpha = 0.9f))
                            }
                            if (metaLoading) {
                                Spacer(Modifier.height(8.dp))
                                TText("جارٍ جلب التفاصيل من الإضافات…", fontSize = 14.sp, color = Color.White.copy(alpha = 0.6f))
                            }
                            Spacer(Modifier.height(20.dp))
                            val firstActionFocus = remember { FocusRequester() }
                            LaunchedEffect(Unit) {
                                try { firstActionFocus.requestFocus() } catch (e: Exception) { }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                if (item.type == "movie") {
                                    GlassButton(
                                        if (showSources) "إخفاء المصادر" else "▶  المصادر والتشغيل",
                                        modifier = Modifier.focusRequester(firstActionFocus)
                                    ) {
                                        showSources = !showSources
                                    }
                                }
                                GlassButton(
                                    if (inLibrary) "✓ في المكتبة" else "+ أضف للمكتبة",
                                    modifier = if (item.type == "series") Modifier.focusRequester(firstActionFocus) else Modifier
                                ) {
                                    onToggleLibrary(item)
                                }
                                GlassButton("رجوع") { onBack() }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        // Cast on the left
                        if (item.cast.isNotEmpty() || item.director.isNotEmpty()) {
                            Column(Modifier.width(300.dp)) {
                                if (item.cast.isNotEmpty()) {
                                    TText(
                                        "بطولة: ${item.cast.take(4).joinToString("، ")}",
                                        fontSize = 15.sp, lineHeight = 22.sp,
                                        color = Color.White.copy(alpha = 0.88f)
                                    )
                                }
                                if (item.director.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    TText(
                                        "إخراج: ${item.director.take(2).joinToString("، ")}",
                                        fontSize = 15.sp, lineHeight = 22.sp,
                                        color = Color.White.copy(alpha = 0.88f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Movie sources
                if (item.type == "movie" && showSources) {
                    item {
                        SourcesPanel(
                            streams = streams,
                            loading = streamsLoading,
                            onPlay = { onPlay(it, item) }
                        )
                    }
                }

                // Series episodes
                if (item.type == "series") {
                    item {
                        TText("الحلقات", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    }
                    item {
                        val expanded = expandedEpisode
                        if (expanded == null) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                items(episodes) { ep ->
                                    EpisodeCard(episode = ep, item = item) {
                                        expandedEpisode = ep
                                    }
                                }
                            }
                        } else {
                            // Chosen episode grows, the rest disappear
                            AnimatedVisibility(
                                visible = true,
                                enter = fadeIn(tween(450)) + scaleIn(tween(450), initialScale = 0.86f),
                                exit = fadeOut(tween(300)) + scaleOut(tween(300), targetScale = 0.9f)
                            ) {
                                Column(
                                    Modifier.fillMaxWidth().liquidGlass(26.dp, 0.16f).padding(22.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            Modifier.width(300.dp).height(170.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                        ) {
                                            if (expanded.thumbnail.isNotBlank()) {
                                                AsyncImage(
                                                    model = expanded.thumbnail,
                                                    contentDescription = expanded.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                PosterImage(item, Modifier.fillMaxSize())
                                            }
                                        }
                                        Spacer(Modifier.width(22.dp))
                                        Column(Modifier.weight(1f)) {
                                            TText(
                                                "الموسم ${expanded.season} • الحلقة ${expanded.episode}",
                                                fontSize = 15.sp, color = Color.White.copy(alpha = 0.7f)
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            TText(
                                                expanded.title.ifBlank { "الحلقة ${expanded.episode}" },
                                                fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 2
                                            )
                                            if (expanded.overview.isNotBlank()) {
                                                Spacer(Modifier.height(8.dp))
                                                TText(expanded.overview, fontSize = 16.sp, lineHeight = 24.sp, maxLines = 3, color = Color.White.copy(alpha = 0.88f))
                                            }
                                            Spacer(Modifier.height(14.dp))
                                            GlassButton("عرض كل الحلقات") {
                                                expandedEpisode = null
                                                streamsRequestedFor = null
                                                streams = emptyList()
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(20.dp))
                                    TText("مصادر الإضافات", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(12.dp))
                                    SourcesPanel(
                                        streams = streams,
                                        loading = streamsLoading,
                                        onPlay = { onPlay(it, item) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeCard(episode: Episode, item: MetaItem, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, tween(260), label = "epScale")
    Column(Modifier.width(250.dp)) {
        Box(
            Modifier.width(250.dp).height(142.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(
                    if (focused) 3.dp else 1.dp,
                    if (focused) LocalBorderColor.current else Color.White.copy(alpha = 0.2f),
                    RoundedCornerShape(14.dp)
                )
                .onFocusChanged { focused = it.isFocused }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onClick() }
        ) {
            if (episode.thumbnail.isNotBlank()) {
                AsyncImage(
                    model = episode.thumbnail,
                    contentDescription = episode.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                PosterImage(item, Modifier.fillMaxSize())
            }
            Box(
                Modifier.align(Alignment.BottomStart).padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            ) {
                TText("ح ${episode.episode}", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        Spacer(Modifier.height(8.dp))
        TText(
            episode.title.ifBlank { "الحلقة ${episode.episode}" },
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1
        )
        TText("الموسم ${episode.season}", fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f), maxLines = 1)
    }
}

@Composable
fun SourcesPanel(
    streams: List<StreamItem>,
    loading: Boolean,
    onPlay: (StreamItem) -> Unit
) {
    Column(
        Modifier.fillMaxWidth().liquidGlass(24.dp, 0.14f).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when {
            loading -> TText("جارٍ البحث عن مصادر في الإضافات…", fontSize = 17.sp)
            streams.isEmpty() -> {
                TText("لا توجد مصادر تشغيل بعد.", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                TText(
                    "إضافة Cinemeta الافتراضية توفر البيانات والكتالوجات فقط. أضف إضافة بث متوافقة مع Stremio من شاشة الإضافات (رابط manifest) وستظهر مصادرها هنا.",
                    fontSize = 15.sp, lineHeight = 23.sp, color = Color.White.copy(alpha = 0.8f)
                )
            }
            else -> {
                streams.take(30).forEach { stream ->
                    GlassButton(
                        text = buildString {
                            append("▶  ")
                            append(stream.addonName)
                            if (stream.quality.isNotBlank()) append("  •  ${stream.quality}")
                            val detail = stream.title.ifBlank { stream.name }
                            if (detail.isNotBlank()) append("  •  ${detail.take(70)}")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { onPlay(stream) }
                }
            }
        }
    }
}
