package com.tline.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class MenuAction { HOME, SETTINGS, ADDONS, LIBRARY, SEARCH }

@Composable
fun HomeScreen(
    profile: Profile,
    settings: SettingsState,
    rows: List<CatalogRow>,
    loading: Boolean,
    onOpenItem: (MetaItem, List<MetaItem>, Int, PosterOrigin?) -> Unit,
    onMenu: (MenuAction) -> Unit
) {
    // Catalogs start from the right (RTL): first poster is rightmost,
    // moving left continues the row.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        var selected by remember(rows) { mutableStateOf(rows.firstOrNull()?.items?.firstOrNull()) }
        var heroItem by remember(rows) { mutableStateOf(rows.firstOrNull()?.items?.firstOrNull()) }
        // Debounce the hero: during fast D-pad movement the backdrop/info
        // only catch up once focus settles, avoiding image churn per step.
        LaunchedEffect(selected) {
            delay(190)
            heroItem = selected
        }
        var counter by remember { mutableStateOf("") }
        var counterRow by remember { mutableStateOf(-1) }
        var focusedRow by remember { mutableStateOf(0) }
        var focusedIndex by remember { mutableStateOf(0) }
        var menuVisible by remember { mutableStateOf(false) }
        var clock by remember { mutableStateOf("") }
        LaunchedEffect(Unit) {
            val fmt = SimpleDateFormat("HH:mm", Locale.US)
            while (true) {
                clock = fmt.format(Date())
                delay(20000)
            }
        }

        // One focus requester per poster so focus can return to the exact
        // poster after the side menu closes.
        val posterFocus = remember { mutableMapOf<String, FocusRequester>() }
        fun focusFor(row: Int, index: Int): FocusRequester =
            posterFocus.getOrPut("$row-$index") { FocusRequester() }
        val menuFirstFocus = remember { FocusRequester() }

        LaunchedEffect(rows) {
            if (rows.isNotEmpty()) {
                delay(60)
                try { focusFor(0, 0).requestFocus() } catch (e: Exception) { /* not attached yet */ }
            }
        }
        LaunchedEffect(menuVisible) {
            if (menuVisible) {
                delay(120)
                try { menuFirstFocus.requestFocus() } catch (e: Exception) { }
            }
        }

        fun closeMenu() {
            menuVisible = false
        }
        // Return focus to content after closing (separate effect so the
        // poster is composed/focusable again).
        var returnFocusTick by remember { mutableStateOf(0) }
        LaunchedEffect(returnFocusTick) {
            if (returnFocusTick > 0) {
                delay(80)
                try { focusFor(focusedRow, focusedIndex).requestFocus() } catch (e: Exception) { }
            }
        }
        fun closeMenuAndReturn() {
            closeMenu()
            returnFocusTick++
        }

        BackHandler(enabled = menuVisible) { closeMenuAndReturn() }

        Box(
            Modifier.fillMaxSize().background(Color(0xFF0B0D12))
                .onPreviewKeyEvent { event ->
                    // The hidden menu opens ONLY by pressing right while on
                    // the rightmost item of a row (index 0 in RTL).
                    // Pressing up never opens it: the profile icon is not focusable.
                    if (!menuVisible && event.type == KeyEventType.KeyDown &&
                        event.key == Key.DirectionRight && focusedIndex == 0 && rows.isNotEmpty()
                    ) {
                        menuVisible = true
                        true
                    } else {
                        false
                    }
                }
        ) {
            Column(Modifier.fillMaxSize()) {
                // ---- Hero: roughly the top half only, poster row fully visible below ----
                Box(Modifier.fillMaxWidth().height(286.dp)) {
                    Crossfade(targetState = heroItem, animationSpec = tween(380), label = "heroBg") { item ->
                        Box(Modifier.fillMaxSize()) {
                            val bg = item?.background?.ifBlank { item.poster }.orEmpty()
                            if (bg.isNotBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(bg).size(1280, 720).crossfade(150).build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            // Black area behind the title/summary (right side)
                            // melting smoothly into the film image.
                            Box(
                                Modifier.fillMaxSize().background(
                                    Brush.horizontalGradient(
                                        0.0f to Color.Transparent,
                                        0.38f to Color.Transparent,
                                        0.62f to Color.Black.copy(alpha = 0.55f),
                                        0.82f to Color.Black.copy(alpha = 0.92f),
                                        1.0f to Color.Black
                                    )
                                )
                            )
                            // Melt into the page background at the bottom of the hero.
                            Box(
                                Modifier.fillMaxSize().background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Black.copy(alpha = 0.25f),
                                        0.35f to Color.Transparent,
                                        0.82f to Color(0xFF0B0D12).copy(alpha = 0.55f),
                                        1.0f to Color(0xFF0B0D12)
                                    )
                                )
                            )
                        }
                    }

                    // Top bar: profile + clock at the right, logo at the left.
                    // The profile icon is decorative here (NOT focusable), so
                    // navigating up can never open the menu.
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.clip(CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        ) {
                            ProfileAvatar(profile, 44.dp)
                        }
                        Spacer(Modifier.width(14.dp))
                        if (clock.isNotBlank()) {
                            Box(
                                Modifier.liquidGlass(18.dp, 0.14f).padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                TText(clock, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        TText("TLine", fontSize = 24.sp, fontWeight = FontWeight.Black, maxLines = 1)
                    }

                    // Hero info on the black gradient (right side)
                    val item = heroItem
                    if (item != null) {
                        Column(
                            Modifier.width(600.dp)
                                .align(Alignment.BottomStart)
                                .padding(start = 36.dp, end = 24.dp, bottom = 18.dp)
                        ) {
                            if (item.logo.isNotBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(item.logo).size(560, 180).crossfade(120).build(),
                                    contentDescription = item.name,
                                    contentScale = ContentScale.Fit,
                                    alignment = Alignment.CenterStart,
                                    modifier = Modifier.height(56.dp).width(320.dp)
                                )
                            } else {
                                TText(item.name, fontSize = 35.sp, fontWeight = FontWeight.Black, maxLines = 1, lineHeight = 39.sp)
                            }
                            Spacer(Modifier.height(8.dp))
                            val meta = listOf(
                                item.typeAr,
                                item.genres.take(2).joinToString(" • "),
                                item.year.ifBlank { item.releaseInfo },
                                item.runtime
                            ).filter { it.isNotBlank() }.joinToString("  •  ")
                            TText(meta, fontSize = 16.sp, color = Color.White.copy(alpha = 0.92f), maxLines = 1)
                            if (item.imdbRating.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier.clip(RoundedCornerShape(5.dp))
                                            .background(Color(0xFFF5C518))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        TText("IMDb", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Black, maxLines = 1)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    TText(item.imdbRating, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                            if (item.description.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                TText(
                                    item.description,
                                    fontSize = 15.sp,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 2,
                                    lineHeight = 21.sp
                                )
                            }
                        }
                    }
                }

                // ---- Catalog rows (RTL) ----
                if (loading && rows.isEmpty()) {
                    LoadingRow("جارٍ جلب الكتالوجات من الإضافات…")
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        itemsIndexed(rows, key = { _, row -> row.title }) { rowIndex, row ->
                            Column {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 36.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TText(row.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Spacer(Modifier.width(16.dp))
                                    // Decorative only, by explicit request: never focusable/clickable.
                                    Box(
                                        Modifier.width(46.dp).height(5.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(Color(0xFFE5484D))
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    TText("عرض الكل  <", fontSize = 16.sp, color = Color(0xFFFF7A7E), fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Spacer(Modifier.weight(1f))
                                    if (counter.isNotBlank() && counterRow == rowIndex) {
                                        Box(
                                            Modifier.liquidGlass(14.dp, 0.14f)
                                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                        ) {
                                            TText(counter, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 36.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(settings.posterSpacing.dp)
                                ) {
                                    itemsIndexed(row.items, key = { index, item -> "${item.type}:${item.id}:$index" }) { index, item ->
                                        // Non-state holder: updating it during scroll must not recompose.
                                        val originHolder = remember(item.id, index) { arrayOfNulls<PosterOrigin>(1) }
                                        Box(Modifier.focusRequester(focusFor(rowIndex, index))) {
                                            PosterCard(
                                                item = item,
                                                posterWidth = (106 * settings.posterScale).dp,
                                                onFocused = {
                                                    selected = item
                                                    counter = "${index + 1}/${row.items.size}"
                                                    counterRow = rowIndex
                                                    focusedRow = rowIndex
                                                    focusedIndex = index
                                                },
                                                onClick = { onOpenItem(item, row.items, index, originHolder[0]) },
                                                onPosterPositioned = { originHolder[0] = it }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ---- Hidden menu: floating frosted-matte panel at the top-right ----
            // NOTE: in RTL, Alignment.TopStart is the physical right side;
            // TopEnd/CenterEnd would put it on the left (the previous bug).
            AnimatedVisibility(
                visible = menuVisible,
                enter = slideInHorizontally(tween(420)) { it } + fadeIn(tween(420)),
                exit = slideOutHorizontally(tween(320)) { it } + fadeOut(tween(320)),
                modifier = Modifier.align(Alignment.TopStart)
            ) {
                Column(
                    modifier = Modifier
                        .padding(top = 16.dp, start = 16.dp)
                        .width(330.dp)
                        .clip(RoundedCornerShape(30.dp))
                        .background(Color(0xFF3B4048).copy(alpha = 0.94f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(30.dp))
                        .padding(horizontal = 18.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProfileAvatar(profile, 42.dp)
                        Spacer(Modifier.width(10.dp))
                        TText(profile.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Spacer(Modifier.weight(1f))
                        if (clock.isNotBlank()) {
                            TText(clock, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    MenuPill("بحث", "⌕", Modifier, onClose = { closeMenuAndReturn() }) { onMenu(MenuAction.SEARCH) }
                    MenuPill("الرئيسية", "⌂", Modifier.focusRequester(menuFirstFocus), onClose = { closeMenuAndReturn() }) { closeMenuAndReturn() }
                    MenuPill("الإضافات", "🧩", Modifier, onClose = { closeMenuAndReturn() }) { onMenu(MenuAction.ADDONS) }
                    MenuPill("المكتبة", "▦", Modifier, onClose = { closeMenuAndReturn() }) { onMenu(MenuAction.LIBRARY) }
                    MenuPill("الإعدادات", "⚙", Modifier, onClose = { closeMenuAndReturn() }) { onMenu(MenuAction.SETTINGS) }
                }
            }
        }
    }
}

/** Menu item: icon in a circle at the right, focused = white pill, dark text. */
@Composable
private fun MenuPill(
    text: String,
    icon: String,
    modifier: Modifier = Modifier,
    onClose: () -> Unit,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        if (focused) Color.White else Color.Transparent,
        tween(220), label = "menuPillBg"
    )
    val fg by animateColorAsState(
        if (focused) Color(0xFF14161C) else Color.White,
        tween(220), label = "menuPillFg"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(bg)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                    onClose()
                    true
                } else {
                    false
                }
            }
            .onFocusChanged { focused = it.isFocused }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.width(40.dp).height(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (focused) Color(0xFF14161C).copy(alpha = 0.10f)
                        else Color.White.copy(alpha = 0.14f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                TText(icon, color = fg, fontSize = 17.sp, maxLines = 1)
            }
            Spacer(Modifier.width(14.dp))
            TText(
                text,
                color = fg,
                fontSize = 17.sp,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}
