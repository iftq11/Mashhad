package com.tline.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

/**
 * Two-stage detail, Apple TV style:
 *  Stage 0: the poster/backdrop grows gradually into a large card with
 *           margins around it (not full screen); info/buttons fade in on it.
 *  Stage 1 (OK on the main action, or pressing down): expands fully —
 *           title top-center, blurred/darkened backdrop, seasons & episodes
 *           from the right (series) or the source list (movie).
 *  Up / Back returns to stage 0, Back again exits.
 */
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
    var stage by remember { mutableStateOf(0) }
    var expandedEpisode by remember { mutableStateOf<Episode?>(null) }
    var streams by remember { mutableStateOf<List<StreamItem>>(emptyList()) }
    var streamsLoading by remember { mutableStateOf(false) }
    var streamsRequestedFor by remember { mutableStateOf<String?>(null) }
    var focusedSourceIndex by remember { mutableStateOf(-1) }
    var stage1Area by remember { mutableStateOf("top") }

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
    val seasons = remember(episodes) { episodes.map { it.season }.distinct().sorted() }
    var selectedSeason by remember(item.id) { mutableStateOf(seasons.firstOrNull() ?: 1) }
    LaunchedEffect(seasons) {
        if (selectedSeason !in seasons && seasons.isNotEmpty()) selectedSeason = seasons.first()
    }
    val seasonEpisodes = episodes.filter { it.season == selectedSeason }

    suspend fun loadStreams(videoId: String) {
        if (streamsRequestedFor == videoId) return
        streamsRequestedFor = videoId
        streamsLoading = true
        streams = AddonClient.fetchStreams(addons, item.type, videoId)
        streamsLoading = false
    }

    LaunchedEffect(stage, expandedEpisode) {
        val ep = expandedEpisode
        when {
            ep != null -> loadStreams(ep.id)
            stage == 1 && item.type == "movie" -> loadStreams(item.id)
        }
    }

    // ---- Focus plumbing for stage changes ----
    val stage0Focus = remember { FocusRequester() }
    val stage1Focus = remember { FocusRequester() }
    val expandedFocus = remember { FocusRequester() }
    LaunchedEffect(stage, expandedEpisode) {
        delay(140)
        try {
            when {
                expandedEpisode != null -> expandedFocus.requestFocus()
                stage == 1 -> stage1Focus.requestFocus()
                else -> stage0Focus.requestFocus()
            }
        } catch (e: Exception) { /* target not composed yet; sources panel also self-focuses */ }
    }

    fun collapseEpisode() {
        expandedEpisode = null
        streamsRequestedFor = null
        streams = emptyList()
        focusedSourceIndex = -1
    }

    BackHandler {
        when {
            expandedEpisode != null -> collapseEpisode()
            stage == 1 -> stage = 0
            else -> onBack()
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            Modifier.fillMaxSize().background(Color(0xFF0B0D12))
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when {
                        // Down from the card expands fully (stage 1).
                        stage == 0 && event.key == Key.DirectionDown -> {
                            stage = 1
                            true
                        }
                        // Up from the top of stage 1 returns to the card.
                        // (Inside a source list, only the first source goes up to stage 0;
                        //  with an expanded episode, up is left to normal navigation.)
                        stage == 1 && expandedEpisode == null && event.key == Key.DirectionUp &&
                            (stage1Area == "chips" ||
                                (item.type == "series" && seasons.size <= 1) ||
                                (item.type == "movie" && focusedSourceIndex <= 0)) -> {
                            stage = 0
                            true
                        }
                        else -> false
                    }
                }
        ) {
            AnimatedContent(
                targetState = stage,
                transitionSpec = {
                    (fadeIn(tween(520)) + scaleIn(tween(520), initialScale = 0.94f))
                        .togetherWith(fadeOut(tween(380)) + scaleOut(tween(380), targetScale = 1.04f))
                },
                label = "detailStage"
            ) { currentStage ->
                if (currentStage == 0) {
                    DetailCardStage(
                        item = item,
                        metaLoading = metaLoading,
                        inLibrary = inLibrary,
                        firstFocus = stage0Focus,
                        onMainAction = { stage = 1 },
                        onToggleLibrary = { onToggleLibrary(item) },
                        onBack = onBack
                    )
                } else {
                    DetailExpandedStage(
                        item = item,
                        episodes = seasonEpisodes,
                        seasons = seasons,
                        selectedSeason = selectedSeason,
                        onSelectSeason = { selectedSeason = it },
                        expandedEpisode = expandedEpisode,
                        onExpandEpisode = { expandedEpisode = it },
                        onCollapseEpisode = { collapseEpisode() },
                        streams = streams,
                        streamsLoading = streamsLoading,
                        stage1Focus = stage1Focus,
                        expandedFocus = expandedFocus,
                        onSourceFocused = { focusedSourceIndex = it; stage1Area = "sources" },
                        onAreaFocused = { stage1Area = it },
                        onPlay = { onPlay(it, item) }
                    )
                }
            }
        }
    }
}

/** Stage 0: large card with margins; backdrop grows in gradually, info fades in after. */
@Composable
private fun DetailCardStage(
    item: MetaItem,
    metaLoading: Boolean,
    inLibrary: Boolean,
    firstFocus: FocusRequester,
    onMainAction: () -> Unit,
    onToggleLibrary: () -> Unit,
    onBack: () -> Unit
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val cardScale by animateFloatAsState(if (entered) 1f else 0.82f, tween(720), label = "cardGrow")
    val cardAlpha by animateFloatAsState(if (entered) 1f else 0.25f, tween(720), label = "cardFade")
    val infoAlpha by animateFloatAsState(
        if (entered) 1f else 0f,
        tween(620, delayMillis = 340),
        label = "infoFade"
    )

    Box(Modifier.fillMaxSize()) {
        // Faint surroundings peeking around the card.
        val bg = item.background.ifBlank { item.poster }
        if (bg.isNotBlank()) {
            AsyncImage(
                model = bg,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
                    .blur(28.dp)
                    .graphicsLayer { alpha = 0.35f }
            )
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))

        // The card itself: margins on every side, never full screen here.
        Box(
            Modifier.fillMaxSize()
                .padding(horizontal = 56.dp, vertical = 38.dp)
                .graphicsLayer {
                    scaleX = cardScale; scaleY = cardScale; alpha = cardAlpha
                }
                .clip(RoundedCornerShape(28.dp))
                .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(28.dp))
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
            // Darken towards the info side (right, RTL) and the bottom.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        0.0f to Color.Transparent,
                        0.45f to Color.Transparent,
                        0.78f to Color.Black.copy(alpha = 0.55f),
                        1.0f to Color.Black.copy(alpha = 0.88f)
                    )
                )
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.55f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.82f)
                    )
                )
            )

            Row(
                Modifier.fillMaxSize()
                    .padding(horizontal = 44.dp, vertical = 36.dp)
                    .graphicsLayer { alpha = infoAlpha },
                verticalAlignment = Alignment.Bottom
            ) {
                Column(Modifier.width(640.dp)) {
                    if (item.logo.isNotBlank()) {
                        AsyncImage(
                            model = item.logo,
                            contentDescription = item.name,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.CenterStart,
                            modifier = Modifier.height(92.dp).width(400.dp)
                        )
                    } else {
                        TText(item.name, fontSize = 52.sp, fontWeight = FontWeight.Black, maxLines = 2, lineHeight = 56.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    val meta = listOf(
                        item.typeAr,
                        item.genres.take(3).joinToString(" • "),
                        item.year.ifBlank { item.releaseInfo },
                        item.runtime,
                        if (item.imdbRating.isNotBlank()) "IMDb ${item.imdbRating}" else ""
                    ).filter { it.isNotBlank() }.joinToString("  •  ")
                    TText(meta, fontSize = 16.sp, color = Color.White.copy(alpha = 0.92f), maxLines = 1)
                    if (item.description.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        TText(
                            item.description,
                            fontSize = 16.sp, lineHeight = 24.sp, maxLines = 3,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                    if (metaLoading) {
                        Spacer(Modifier.height(6.dp))
                        TText("جارٍ جلب التفاصيل من الإضافات…", fontSize = 13.sp, color = Color.White.copy(alpha = 0.6f))
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        GlassButton(
                            if (item.type == "series") "▶  الحلقات" else "▶  المصادر والتشغيل",
                            modifier = Modifier.focusRequester(firstFocus)
                        ) { onMainAction() }
                        GlassButton(if (inLibrary) "✓ في المكتبة" else "+ أضف للمكتبة") { onToggleLibrary() }
                        GlassButton("رجوع") { onBack() }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (item.cast.isNotEmpty() || item.director.isNotEmpty()) {
                    Column(Modifier.width(280.dp)) {
                        if (item.cast.isNotEmpty()) {
                            TText(
                                "بطولة: ${item.cast.take(4).joinToString("، ")}",
                                fontSize = 14.sp, lineHeight = 21.sp,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                        if (item.director.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            TText(
                                "إخراج: ${item.director.take(2).joinToString("، ")}",
                                fontSize = 14.sp, lineHeight = 21.sp,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Stage 1: full expansion — title top-center, blurred backdrop, episodes/sources. */
@Composable
private fun DetailExpandedStage(
    item: MetaItem,
    episodes: List<Episode>,
    seasons: List<Int>,
    selectedSeason: Int,
    onSelectSeason: (Int) -> Unit,
    expandedEpisode: Episode?,
    onExpandEpisode: (Episode) -> Unit,
    onCollapseEpisode: () -> Unit,
    streams: List<StreamItem>,
    streamsLoading: Boolean,
    stage1Focus: FocusRequester,
    expandedFocus: FocusRequester,
    onSourceFocused: (Int) -> Unit,
    onAreaFocused: (String) -> Unit,
    onPlay: (StreamItem) -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        val bg = item.background.ifBlank { item.poster }
        if (bg.isNotBlank()) {
            AsyncImage(
                model = bg,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(26.dp)
            )
        } else {
            PosterImage(item, Modifier.fillMaxSize())
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(
                        Color.Black.copy(alpha = 0.45f),
                        Color(0xFF0B0D12).copy(alpha = 0.72f),
                        Color(0xFF0B0D12).copy(alpha = 0.94f)
                    )
                )
            )
        )

        Column(
            Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 30.dp)
        ) {
            // Title top-center, like the video.
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (item.logo.isNotBlank()) {
                    AsyncImage(
                        model = item.logo,
                        contentDescription = item.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.height(64.dp).width(380.dp)
                    )
                } else {
                    TText(
                        item.name,
                        fontSize = 42.sp, fontWeight = FontWeight.Black,
                        maxLines = 1, textAlign = TextAlign.Center
                    )
                }
            }
            Spacer(Modifier.height(22.dp))

            if (item.type == "movie") {
                TText("مصادر الإضافات", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(14.dp))
                SourcesPanel(
                    streams = streams,
                    loading = streamsLoading,
                    autoFocusFirst = true,
                    firstFocus = stage1Focus,
                    onSourceFocused = onSourceFocused,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    onPlay = onPlay
                )
            } else {
                val expanded = expandedEpisode
                if (expanded == null) {
                    // Season chips from the right.
                    if (seasons.size > 1) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.onFocusChanged { if (it.hasFocus) onAreaFocused("chips") }
                        ) {
                            seasons.forEachIndexed { index, season ->
                                GlassButton(
                                    "الموسم $season",
                                    selected = season == selectedSeason,
                                    modifier = if (index == 0) Modifier.focusRequester(stage1Focus) else Modifier
                                ) { onSelectSeason(season) }
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                    }
                    TText("الحلقات", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(14.dp))
                    // Episodes from the right (RTL LazyRow).
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        modifier = Modifier.onFocusChanged { if (it.hasFocus) onAreaFocused("episodes") }
                    ) {
                        itemsIndexed(episodes) { index, ep ->
                            Box(
                                if (seasons.size <= 1 && index == 0) Modifier.focusRequester(stage1Focus)
                                else Modifier
                            ) {
                                EpisodeCard(episode = ep, item = item) { onExpandEpisode(ep) }
                            }
                        }
                    }
                } else {
                    // Chosen episode grows, the rest disappear, sources inside it.
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(tween(480)) + scaleIn(tween(480), initialScale = 0.88f),
                        exit = fadeOut(tween(300)) + scaleOut(tween(300), targetScale = 0.92f)
                    ) {
                        Column(
                            Modifier.fillMaxWidth()
                                .liquidGlass(26.dp, 0.16f).padding(22.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.width(300.dp).height(169.dp)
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
                                Spacer(Modifier.width(24.dp))
                                Column(Modifier.weight(1f)) {
                                    TText(
                                        "الموسم ${expanded.season} • الحلقة ${expanded.episode}",
                                        fontSize = 15.sp, color = Color.White.copy(alpha = 0.7f)
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    TText(
                                        expanded.title.ifBlank { "الحلقة ${expanded.episode}" },
                                        fontSize = 30.sp, fontWeight = FontWeight.Bold, maxLines = 2
                                    )
                                    if (expanded.overview.isNotBlank()) {
                                        Spacer(Modifier.height(8.dp))
                                        TText(
                                            expanded.overview,
                                            fontSize = 16.sp, lineHeight = 24.sp, maxLines = 3,
                                            color = Color.White.copy(alpha = 0.88f)
                                        )
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    GlassButton(
                                        "عرض كل الحلقات",
                                        modifier = Modifier.focusRequester(expandedFocus)
                                    ) { onCollapseEpisode() }
                                }
                            }
                            Spacer(Modifier.height(20.dp))
                            TText("مصادر الإضافات", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(12.dp))
                            SourcesPanel(
                                streams = streams,
                                loading = streamsLoading,
                                autoFocusFirst = true,
                                onSourceFocused = onSourceFocused,
                                modifier = Modifier.fillMaxWidth().height(148.dp),
                                onPlay = onPlay
                            )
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
    val scale by animateFloatAsState(if (focused) 1.07f else 1f, tween(260), label = "epScale")
    Column(Modifier.width(264.dp)) {
        Box(
            Modifier.width(264.dp).height(150.dp)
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
        if (episode.overview.isNotBlank()) {
            TText(
                episode.overview,
                fontSize = 12.sp, lineHeight = 17.sp, maxLines = 2,
                color = Color.White.copy(alpha = 0.65f)
            )
        }
    }
}

@Composable
fun SourcesPanel(
    streams: List<StreamItem>,
    loading: Boolean,
    modifier: Modifier = Modifier,
    autoFocusFirst: Boolean = false,
    firstFocus: FocusRequester? = null,
    onSourceFocused: (Int) -> Unit = {},
    onPlay: (StreamItem) -> Unit
) {
    val internalFirst = remember { FocusRequester() }
    val firstRequester = firstFocus ?: internalFirst
    // Move focus onto the first source as soon as sources arrive, so the
    // remote can actually choose one (previously focus stayed on the
    // removed episode card and sources were unreachable).
    LaunchedEffect(streams, loading, autoFocusFirst) {
        if (autoFocusFirst && !loading && streams.isNotEmpty()) {
            delay(90)
            try { firstRequester.requestFocus() } catch (e: Exception) { }
        }
    }
    Column(
        modifier.liquidGlass(24.dp, 0.14f).padding(20.dp)
            .verticalScroll(rememberScrollState()),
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
                streams.take(30).forEachIndexed { index, stream ->
                    GlassButton(
                        text = buildString {
                            append("▶  ")
                            append(stream.addonName)
                            if (stream.quality.isNotBlank()) append("  •  ${stream.quality}")
                            val detail = stream.title.ifBlank { stream.name }
                            if (detail.isNotBlank()) append("  •  ${detail.take(70)}")
                        },
                        modifier = Modifier.fillMaxWidth()
                            .then(if (index == 0) Modifier.focusRequester(firstRequester) else Modifier),
                        onFocusChanged = { if (it) onSourceFocused(index) }
                    ) { onPlay(stream) }
                }
            }
        }
    }
}
