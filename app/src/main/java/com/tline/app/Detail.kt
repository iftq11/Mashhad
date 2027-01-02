package com.tline.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Two-stage detail, Apple TV style.
 *  Entry/exit grow/shrink from the exact poster rectangle in the row.
 *  Stage 0: large card with margins on a plain dark ground (no backdrop
 *           layer behind/around the card). Right/Left at the button-row
 *           edges pages to the neighbouring work in the same row.
 *  Stage 1 (OK on main action, or Down): full expansion, title top-center,
 *           dimmed backdrop, seasons & episodes from the right.
 */
@Composable
fun DetailScreen(
    initialItem: MetaItem,
    rowItems: List<MetaItem>,
    initialIndex: Int,
    origin: PosterOrigin?,
    addons: List<Addon>,
    inLibraryFor: (MetaItem) -> Boolean,
    onCurrentItemChanged: (MetaItem) -> Unit,
    onToggleLibrary: (MetaItem) -> Unit,
    onPlay: (StreamItem, MetaItem) -> Unit,
    onBack: () -> Unit
) {
    var currentIndex by remember { mutableStateOf(initialIndex.coerceIn(0, (rowItems.size - 1).coerceAtLeast(0))) }
    var item by remember { mutableStateOf(initialItem) }
    var pageDirection by remember { mutableStateOf(1) }
    var metaLoading by remember { mutableStateOf(true) }
    var stage by remember { mutableStateOf(0) }
    var expandedEpisode by remember { mutableStateOf<Episode?>(null) }
    var streams by remember { mutableStateOf<List<StreamItem>>(emptyList()) }
    var streamsLoading by remember { mutableStateOf(false) }
    var streamsRequestedFor by remember { mutableStateOf<String?>(null) }
    var focusedSourceIndex by remember { mutableStateOf(-1) }
    var stage1Area by remember { mutableStateOf("top") }
    var focusedButton by remember { mutableStateOf(0) }
    // Stage 0 control model (explicit user request): focus starts on the
    // card itself; Right/Left page between works of the same row. The
    // capsule buttons only become reachable after OK or Down, and Up
    // from the buttons returns to work-to-work navigation.
    var buttonsEnabled by remember { mutableStateOf(false) }
    // Single continuous stage transition (card <-> episodes), driven by
    // one Animatable and read only inside graphicsLayer blocks so frames
    // do not recompose the whole scene.
    val stageAnim = remember { Animatable(0f) }
    var showExpanded by remember { mutableStateOf(false) }
    var cardVisible by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    // Grow-from-poster progress: 0 = exactly at the poster rect, 1 = card.
    val grow = remember { Animatable(0f) }
    var exiting by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(620, easing = FastOutSlowInEasing)) }

    fun exitToPoster() {
        if (exiting) return
        exiting = true
        scope.launch {
            grow.animateTo(0f, tween(460, easing = FastOutSlowInEasing))
            onBack()
        }
    }

    fun pageTo(newIndex: Int) {
        if (newIndex !in rowItems.indices || newIndex == currentIndex) return
        pageDirection = if (newIndex > currentIndex) 1 else -1
        currentIndex = newIndex
        item = rowItems[newIndex]
        expandedEpisode = null
        streams = emptyList()
        streamsRequestedFor = null
        focusedSourceIndex = -1
        buttonsEnabled = false
        onCurrentItemChanged(rowItems[newIndex])
    }

    LaunchedEffect(item.id, item.type) {
        // Let the grow/page motion finish before network + JSON work so it
        // never competes with the animation frames.
        delay(if (grow.value < 1f) 680 else 460)
        metaLoading = true
        val base = rowItems.getOrNull(currentIndex) ?: item
        val full = AddonClient.fetchMeta(addons, base)
        if (full != null && full.id == base.id) {
            item = full
            onCurrentItemChanged(full)
        }
        metaLoading = false
    }

    val episodes = remember(item) {
        if (item.type != "series") emptyList()
        else if (item.videos.isNotEmpty()) item.videos
        else generatedEpisodes(item)
    }
    val seasons = remember(episodes) { episodes.groupBy { it.season }.filterValues { it.isNotEmpty() }.keys.sorted() }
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

    LaunchedEffect(stage, expandedEpisode, item.id) {
        val ep = expandedEpisode
        when {
            ep != null -> loadStreams(ep.id)
            stage == 1 && item.type == "movie" -> loadStreams(item.id)
        }
    }

    val cardFocus = remember { FocusRequester() }
    val stage0Focus = remember { FocusRequester() }
    val stage1Focus = remember { FocusRequester() }
    val expandedFocus = remember { FocusRequester() }

    fun goStage(target: Int) {
        if (target == stage) return
        buttonsEnabled = false
        stage = target
        if (target == 1) showExpanded = true else cardVisible = true
        scope.launch {
            stageAnim.animateTo(
                target.toFloat(),
                tween(680, easing = FastOutSlowInEasing)
            )
            if (target == 0) showExpanded = false else cardVisible = false
        }
    }

    LaunchedEffect(stage, expandedEpisode, currentIndex, buttonsEnabled) {
        delay(if (stage == 1 && expandedEpisode == null) 520 else 140)
        try {
            when {
                expandedEpisode != null -> expandedFocus.requestFocus()
                stage == 1 -> stage1Focus.requestFocus()
                buttonsEnabled -> stage0Focus.requestFocus()
                else -> cardFocus.requestFocus()
            }
        } catch (e: Exception) { }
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
            stage == 1 -> goStage(0)
            else -> exitToPoster()
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            Modifier.fillMaxSize().background(Color(0xFF050607))
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when {
                        // Card navigation mode: Right/Left page between
                        // works of the same row (RTL: Right = previous,
                        // Left = next). Capsules are unreachable here.
                        stage == 0 && !buttonsEnabled &&
                            event.key == Key.DirectionRight && currentIndex > 0 -> {
                            pageTo(currentIndex - 1)
                            true
                        }
                        stage == 0 && !buttonsEnabled &&
                            event.key == Key.DirectionLeft &&
                            currentIndex < rowItems.size - 1 -> {
                            pageTo(currentIndex + 1)
                            true
                        }
                        // OK or Down on the card hands control to the
                        // capsule buttons.
                        stage == 0 && !buttonsEnabled &&
                            (event.key == Key.DirectionCenter ||
                                event.key == Key.Enter ||
                                event.key == Key.NumPadEnter ||
                                event.key == Key.DirectionDown) -> {
                            buttonsEnabled = true
                            true
                        }
                        // Up from the capsules returns to work navigation;
                        // Down from the capsules expands to episodes/sources.
                        stage == 0 && buttonsEnabled &&
                            event.key == Key.DirectionUp -> {
                            buttonsEnabled = false
                            true
                        }
                        stage == 0 && buttonsEnabled &&
                            event.key == Key.DirectionDown -> {
                            buttonsEnabled = false
                            goStage(1)
                            true
                        }
                        stage == 1 && expandedEpisode == null && event.key == Key.DirectionUp &&
                            (stage1Area == "chips" ||
                                (item.type == "series" && seasons.size <= 1) ||
                                (item.type == "movie" && focusedSourceIndex <= 0)) -> {
                            goStage(0)
                            true
                        }
                        else -> false
                    }
                }
        ) {
            // Expanded scene sits underneath and is revealed by the single
            // stage animation; the card slides up and fades as episodes
            // rise. No AnimatedContent crossfade, so screens never overlap.
            if (showExpanded) {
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
                    progress = { stageAnim.value },
                    onSourceFocused = { focusedSourceIndex = it; stage1Area = "sources" },
                    onAreaFocused = { stage1Area = it },
                    onPlay = { onPlay(it, item) }
                )
            }
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val t = stageAnim.value
                    translationY = -size.height * 0.22f * t
                    alpha = (1f - t * 1.6f).coerceIn(0f, 1f)
                }
            ) {
                if (cardVisible) {
                    AnimatedContent(
                        targetState = currentIndex,
                        transitionSpec = {
                            // Clean full-width slide, Apple TV style: the
                            // current card leaves entirely as the neighbour
                            // enters; no fade, so titles never overlap.
                            val dir = pageDirection
                            slideInHorizontally(tween(480, easing = FastOutSlowInEasing)) { full ->
                                if (dir > 0) -full else full
                            } togetherWith slideOutHorizontally(
                                tween(480, easing = FastOutSlowInEasing)
                            ) { full -> if (dir > 0) full else -full }
                        },
                        label = "detailPage"
                    ) { index ->
                        // Only the current card owns the shared focus
                        // requesters; the outgoing card gets throwaway ones
                        // so it can never steal focus mid-slide.
                        val localCardFocus = remember(index) { FocusRequester() }
                        val localButtonFocus = remember(index) { FocusRequester() }
                        DetailCardStage(
                            item = if (index == currentIndex) item else rowItems[index],
                            metaLoading = metaLoading && index == currentIndex,
                            inLibrary = inLibraryFor(rowItems[index]),
                            growValue = { grow.value },
                            origin = if (index == initialIndex) origin else null,
                            prevItem = rowItems.getOrNull(index - 1),
                            nextItem = rowItems.getOrNull(index + 1),
                            cardFocus = if (index == currentIndex) cardFocus else localCardFocus,
                            buttonsEnabled = buttonsEnabled && index == currentIndex,
                            firstFocus = if (index == currentIndex) stage0Focus else localButtonFocus,
                            onButtonFocused = { focusedButton = it },
                            onCardClick = { buttonsEnabled = true },
                            onMainAction = { goStage(1) },
                            onToggleLibrary = { onToggleLibrary(item) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Stage 0 card. [growProgress] 0..1 interpolates the card transform from
 * the poster's exact on-screen rectangle to the card rectangle, so entry
 * grows out of the poster and exit shrinks back into it.
 * No backdrop layer behind/around the card: plain dark ground only.
 */
@Composable
private fun DetailCardStage(
    item: MetaItem,
    metaLoading: Boolean,
    inLibrary: Boolean,
    growValue: () -> Float,
    origin: PosterOrigin?,
    prevItem: MetaItem?,
    nextItem: MetaItem?,
    cardFocus: FocusRequester,
    buttonsEnabled: Boolean,
    firstFocus: FocusRequester,
    onButtonFocused: (Int) -> Unit,
    onCardClick: () -> Unit,
    onMainAction: () -> Unit,
    onToggleLibrary: () -> Unit
) {
    val density = LocalDensity.current
    // growValue is read only inside graphicsLayer blocks below, so each
    // animation frame redraws layers without recomposing the card.

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cardWpx = with(density) { (maxWidth - 112.dp).toPx() }
        val cardHpx = with(density) { (maxHeight - 76.dp).toPx() }
        val screenWpx = with(density) { maxWidth.toPx() }
        val screenHpx = with(density) { maxHeight.toPx() }

        // Neighbour slivers peeking at the physical edges (prev = right in RTL).
        if (prevItem != null) {
            NeighbourSliver(
                prevItem,
                Modifier.align(Alignment.CenterStart).graphicsLayer {
                    alpha = ((growValue() - 0.6f) / 0.4f).coerceIn(0f, 1f)
                }
            )
        }
        if (nextItem != null) {
            NeighbourSliver(
                nextItem,
                Modifier.align(Alignment.CenterEnd).graphicsLayer {
                    alpha = ((growValue() - 0.6f) / 0.4f).coerceIn(0f, 1f)
                }
            )
        }

        Box(
            Modifier.fillMaxSize()
                .padding(horizontal = 56.dp, vertical = 38.dp)
                .focusProperties { canFocus = !buttonsEnabled }
                .focusRequester(cardFocus)
                .focusable()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onCardClick() }
                .graphicsLayer {
                    val p = growValue().coerceIn(0f, 1f)
                    if (origin != null && cardWpx > 0f && cardHpx > 0f) {
                        val startScaleX = (origin.width / cardWpx).coerceIn(0.05f, 1f)
                        val startScaleY = (origin.height / cardHpx).coerceIn(0.05f, 1f)
                        scaleX = startScaleX + (1f - startScaleX) * p
                        scaleY = startScaleY + (1f - startScaleY) * p
                        val originCx = origin.x + origin.width / 2f
                        val originCy = origin.y + origin.height / 2f
                        translationX = (originCx - screenWpx / 2f) * (1f - p)
                        translationY = (originCy - screenHpx / 2f) * (1f - p)
                    } else {
                        val s = 0.92f + 0.08f * p
                        scaleX = s; scaleY = s
                    }
                    alpha = 0.35f + 0.65f * p
                }
                .clip(RoundedCornerShape(26.dp))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(26.dp))
        ) {
            val bg = item.background.ifBlank { item.poster }
            if (bg.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(bg).size(1280, 720).crossfade(0).build(),
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                PosterImage(item, Modifier.fillMaxSize())
            }
            // While growing/shrinking, the poster itself is what travels;
            // it crossfades into the backdrop as the card settles.
            if (item.poster.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(item.poster).size(320, 480).crossfade(0).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                        .graphicsLayer { alpha = (1f - growValue()).coerceIn(0f, 1f) }
                )
            }
            // Darken towards the info side (right, RTL) and the bottom.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        0.0f to Color.Transparent,
                        0.42f to Color.Transparent,
                        0.76f to Color.Black.copy(alpha = 0.52f),
                        1.0f to Color.Black.copy(alpha = 0.88f)
                    )
                )
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.52f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.85f)
                    )
                )
            )

            Row(
                Modifier.fillMaxSize()
                    .padding(horizontal = 42.dp, vertical = 32.dp)
                    .graphicsLayer { alpha = ((growValue() - 0.45f) / 0.55f).coerceIn(0f, 1f) },
                verticalAlignment = Alignment.Bottom
            ) {
                Column(Modifier.width(620.dp)) {
                    if (item.logo.isNotBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(item.logo).size(560, 180).crossfade(0).build(),
                            contentDescription = item.name,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.CenterStart,
                            modifier = Modifier.height(80.dp).width(380.dp)
                        )
                    } else {
                        TText(item.name, fontSize = 46.sp, fontWeight = FontWeight.Black, maxLines = 2, lineHeight = 50.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    val meta = listOf(
                        item.typeAr,
                        item.genres.take(3).joinToString(" • "),
                        item.year.ifBlank { item.releaseInfo }
                    ).filter { it.isNotBlank() }.joinToString("  •  ")
                    TText(meta, fontSize = 15.sp, color = Color.White.copy(alpha = 0.92f), maxLines = 1)
                    if (item.description.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        TText(
                            item.description,
                            fontSize = 15.sp, lineHeight = 22.sp, maxLines = 3,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                    val badges = listOf(
                        item.quality,
                        if (item.imdbRating.isNotBlank()) "IMDb ${item.imdbRating}" else "",
                        item.runtime,
                        item.year.ifBlank { item.releaseInfo }
                    ).filter { it.isNotBlank() }.distinct()
                    if (badges.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            badges.forEach { badge ->
                                Box(
                                    Modifier.clip(RoundedCornerShape(6.dp))
                                        .background(Color.White.copy(alpha = 0.16f))
                                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    TText(badge, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                    if (metaLoading) {
                        Spacer(Modifier.height(6.dp))
                        TText("جارٍ جلب التفاصيل من الإضافات…", fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f))
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        GlassButton(
                            text = buildString {
                                append(if (item.type == "series") "▶  الحلقات" else "▶  المصادر والتشغيل")
                                if (item.runtime.isNotBlank()) append("  •  ${item.runtime}")
                            },
                            modifier = Modifier.width(320.dp)
                                .focusProperties { canFocus = buttonsEnabled }
                                .focusRequester(firstFocus),
                            onFocusChanged = { if (it) onButtonFocused(0) }
                        ) { onMainAction() }
                        GlassButton(
                            if (inLibrary) "✓" else "+",
                            modifier = Modifier.focusProperties { canFocus = buttonsEnabled },
                            onFocusChanged = { if (it) onButtonFocused(1) }
                        ) { onToggleLibrary() }
                        GlassButton(
                            "ℹ",
                            modifier = Modifier.focusProperties { canFocus = buttonsEnabled },
                            onFocusChanged = { if (it) onButtonFocused(2) }
                        ) { onMainAction() }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (item.cast.isNotEmpty() || item.director.isNotEmpty()) {
                    Column(Modifier.width(260.dp)) {
                        if (item.cast.isNotEmpty()) {
                            TText(
                                "بطولة: ${item.cast.take(4).joinToString("، ")}",
                                fontSize = 13.sp, lineHeight = 19.sp,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                        if (item.director.isNotEmpty()) {
                            Spacer(Modifier.height(5.dp))
                            TText(
                                "إخراج: ${item.director.take(2).joinToString("، ")}",
                                fontSize = 13.sp, lineHeight = 19.sp,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }
        }

        // Top edge of the next row peeking from the bottom margin.
        val peek = listOfNotNull(prevItem, nextItem)
        if (peek.isNotEmpty()) {
            Row(
                Modifier.align(Alignment.BottomCenter)
                    .offset(y = 14.dp)
                    .graphicsLayer { alpha = 0.75f * ((growValue() - 0.6f) / 0.4f).coerceIn(0f, 1f) },
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                peek.forEach { neighbour ->
                    Box(
                        Modifier.width(150.dp).height(30.dp)
                            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                    ) {
                        PosterImage(neighbour, Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}

@Composable
private fun NeighbourSliver(item: MetaItem, modifier: Modifier = Modifier) {
    Box(
        modifier.width(34.dp).height(340.dp)
            .clip(RoundedCornerShape(16.dp))
            .graphicsLayer { alpha = 0.55f }
    ) {
        PosterImage(item, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
    }
}

/** Stage 1: full expansion — title top-center, dimmed backdrop, episodes/sources. */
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
    progress: () -> Float,
    onSourceFocused: (Int) -> Unit,
    onAreaFocused: (String) -> Unit,
    onPlay: (StreamItem) -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        val bg = item.background.ifBlank { item.poster }
        if (bg.isNotBlank()) {
            // Muted backdrop without an expensive blur pass: desaturated
            // image under a heavy dark veil, so faces never stay clear
            // behind the episodes. Same cached size as the card backdrop.
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(bg).size(1280, 720).crossfade(0).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = ColorFilter.colorMatrix(
                    ColorMatrix().apply { setToSaturation(0.25f) }
                ),
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    val t = progress()
                    alpha = t
                    val sc = 1.10f - 0.04f * t
                    scaleX = sc; scaleY = sc
                }
            )
        }
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = progress() }
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.78f),
                            Color(0xFF0B0D12).copy(alpha = 0.90f),
                            Color(0xFF0B0D12).copy(alpha = 0.98f)
                        )
                    )
                )
        )
        // Soft glow behind the title.
        Box(
            Modifier.align(Alignment.TopCenter)
                .width(560.dp).height(190.dp)
                .graphicsLayer { alpha = progress() }
                .background(
                    Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.16f), Color.Transparent)
                    )
                )
        )

        Column(
            Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 26.dp)
                .graphicsLayer {
                    val t = progress()
                    translationY = size.height * 0.10f * (1f - t)
                    alpha = ((t - 0.35f) / 0.65f).coerceIn(0f, 1f)
                }
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (item.logo.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(item.logo).size(560, 180).crossfade(0).build(),
                        contentDescription = item.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.height(56.dp).width(340.dp)
                    )
                } else {
                    TText(
                        item.name,
                        fontSize = 36.sp, fontWeight = FontWeight.Black,
                        maxLines = 1, textAlign = TextAlign.Center
                    )
                }
            }
            Spacer(Modifier.height(18.dp))

            if (item.type == "movie") {
                TText("مصادر الإضافات", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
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
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TText(seasonLabel(selectedSeason), fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        if (seasons.size > 1) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.onFocusChanged { if (it.hasFocus) onAreaFocused("chips") }
                            ) {
                                seasons.forEachIndexed { index, season ->
                                    GlassButton(
                                        seasonLabel(season),
                                        selected = season == selectedSeason,
                                        modifier = if (index == 0) Modifier.focusRequester(stage1Focus) else Modifier
                                    ) { onSelectSeason(season) }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.onFocusChanged { if (it.hasFocus) onAreaFocused("episodes") }
                    ) {
                        itemsIndexed(episodes, key = { _, ep -> ep.id }) { index, ep ->
                            Box(
                                if (seasons.size <= 1 && index == 0) Modifier.focusRequester(stage1Focus)
                                else Modifier
                            ) {
                                EpisodeCard(episode = ep, item = item) { onExpandEpisode(ep) }
                            }
                        }
                    }
                } else {
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(tween(440)) + scaleIn(tween(440), initialScale = 0.9f),
                        exit = fadeOut(tween(280)) + scaleOut(tween(280), targetScale = 0.94f)
                    ) {
                        Column(
                            Modifier.fillMaxWidth()
                                .liquidGlass(24.dp, 0.10f).padding(20.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.width(290.dp).height(163.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                ) {
                                    if (expanded.thumbnail.isNotBlank()) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(LocalContext.current)
                                                .data(expanded.thumbnail).size(640, 360).crossfade(120).build(),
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
                                        "${seasonLabel(expanded.season)} • الحلقة ${expanded.episode}",
                                        fontSize = 14.sp, color = Color.White.copy(alpha = 0.7f)
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    TText(
                                        expanded.title.ifBlank { "الحلقة ${expanded.episode}" },
                                        fontSize = 27.sp, fontWeight = FontWeight.Bold, maxLines = 2
                                    )
                                    if (expanded.overview.isNotBlank()) {
                                        Spacer(Modifier.height(7.dp))
                                        TText(
                                            expanded.overview,
                                            fontSize = 15.sp, lineHeight = 22.sp, maxLines = 3,
                                            color = Color.White.copy(alpha = 0.88f)
                                        )
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    GlassButton(
                                        "عرض كل الحلقات",
                                        modifier = Modifier.focusRequester(expandedFocus)
                                    ) { onCollapseEpisode() }
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            TText("مصادر الإضافات", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(10.dp))
                            SourcesPanel(
                                streams = streams,
                                loading = streamsLoading,
                                autoFocusFirst = true,
                                onSourceFocused = onSourceFocused,
                                modifier = Modifier.fillMaxWidth().height(140.dp),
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
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, tween(220), label = "epScale")
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.width(300.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(if (focused) Color(0xFF3B4048).copy(alpha = 0.88f) else Color.Transparent)
            .border(
                if (focused) 2.dp else 1.dp,
                if (focused) Color.White.copy(alpha = 0.55f) else Color.Transparent,
                shape
            )
            .padding(10.dp)
    ) {
        Box(
            Modifier.width(280.dp).height(158.dp)
                .clip(RoundedCornerShape(12.dp))
                .onFocusChanged { focused = it.isFocused }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onClick() }
        ) {
            if (episode.thumbnail.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(episode.thumbnail).size(560, 320).crossfade(120).build(),
                    contentDescription = episode.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                PosterImage(item, Modifier.fillMaxSize())
            }
            val duration = episode.runtime.ifBlank { item.runtime }
            if (duration.isNotBlank()) {
                Box(
                    Modifier.align(Alignment.BottomStart).padding(8.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    TText(duration, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(9.dp))
        TText(
            "الحلقة ${episode.episode}" +
                if (episode.title.isNotBlank()) " • ${episode.title}" else "",
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1
        )
        if (episode.overview.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            TText(
                episode.overview,
                fontSize = 12.sp, lineHeight = 17.sp, maxLines = 2,
                color = Color.White.copy(alpha = 0.68f)
            )
        }
        val metaLine = listOf(
            episode.released,
            if (episode.rating.isNotBlank()) "★ ${episode.rating}" else ""
        ).filter { it.isNotBlank() }.joinToString("  •  ")
        if (metaLine.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            TText(metaLine, fontSize = 12.sp, color = Color.White.copy(alpha = 0.55f), maxLines = 1)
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

private fun seasonLabel(season: Int): String =
    if (season == 0) "حلقات خاصة" else "الموسم $season"
