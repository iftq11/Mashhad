package com.tline.app

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.layout.ContentScale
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

enum class MenuAction { SETTINGS, ADDONS, LIBRARY, SEARCH }

@Composable
fun HomeScreen(
    profile: Profile,
    settings: SettingsState,
    rows: List<CatalogRow>,
    loading: Boolean,
    onOpenItem: (MetaItem) -> Unit,
    onMenu: (MenuAction) -> Unit
) {
    // Rows run left-to-right like the reference photo; Arabic text inside stays Arabic.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        var selected by remember(rows) { mutableStateOf(rows.firstOrNull()?.items?.firstOrNull()) }
        var counter by remember { mutableStateOf("") }
        var counterRow by remember { mutableStateOf(-1) }
        var menuVisible by remember { mutableStateOf(false) }
        var clock by remember { mutableStateOf("") }
        LaunchedEffect(Unit) {
            val fmt = SimpleDateFormat("HH:mm", Locale.US)
            while (true) {
                clock = fmt.format(Date())
                delay(20000)
            }
        }
        val firstFocus = remember { FocusRequester() }
        LaunchedEffect(rows) {
            if (rows.isNotEmpty()) {
                try { firstFocus.requestFocus() } catch (e: Exception) { /* not attached yet */ }
            }
        }

        Box(Modifier.fillMaxSize().background(Color(0xFF0B0D12))) {
            // Hero background follows the focused item
            Crossfade(targetState = selected, animationSpec = tween(650), label = "heroBg") { item ->
                Box(Modifier.fillMaxSize()) {
                    val bg = item?.background?.ifBlank { item.poster }.orEmpty()
                    if (bg.isNotBlank()) {
                        AsyncImage(
                            model = bg,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF0B0D12).copy(alpha = 0.94f), Color.Transparent, Color.Transparent)
                            )
                        )
                    )
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xFF0B0D12).copy(alpha = 0.55f), Color(0xFF0B0D12))
                            )
                        )
                    )
                }
            }

            Column(Modifier.fillMaxSize()) {
                // Top bar: logo left, clock + profile right
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TText("TLine", fontSize = 26.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.weight(1f))
                    if (clock.isNotBlank()) {
                        Box(
                            Modifier.liquidGlass(18.dp, 0.14f).padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            TText(clock, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        Spacer(Modifier.width(14.dp))
                    }
                    // Profile icon: reaching it reveals the hidden glass menu below it
                    var profileFocused by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(
                                if (profileFocused) 3.dp else 1.dp,
                                if (profileFocused) LocalBorderColor.current else Color.White.copy(alpha = 0.35f),
                                CircleShape
                            )
                            .onFocusChanged {
                                profileFocused = it.isFocused
                                if (it.isFocused) menuVisible = true
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { menuVisible = true }
                    ) {
                        ProfileAvatar(profile, 48.dp)
                    }
                }

                // Hero info (left, like the photo)
                Box(Modifier.fillMaxWidth().height(198.dp).padding(horizontal = 36.dp)) {
                    val item = selected
                    if (item != null) {
                        Column(Modifier.width(620.dp).align(Alignment.CenterStart)) {
                            if (item.logo.isNotBlank()) {
                                AsyncImage(
                                    model = item.logo,
                                    contentDescription = item.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.height(62.dp).width(340.dp)
                                )
                            } else {
                                TText(item.name, fontSize = 42.sp, fontWeight = FontWeight.Black, maxLines = 1, lineHeight = 46.sp)
                            }
                            Spacer(Modifier.height(10.dp))
                            val meta = listOf(
                                item.typeAr,
                                item.genres.take(2).joinToString(" • "),
                                item.year.ifBlank { item.releaseInfo },
                                item.runtime
                            ).filter { it.isNotBlank() }.joinToString("  •  ")
                            TText(meta, fontSize = 17.sp, color = Color.White.copy(alpha = 0.92f), maxLines = 1)
                            if (item.imdbRating.isNotBlank()) {
                                Spacer(Modifier.height(7.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier.clip(RoundedCornerShape(5.dp))
                                            .background(Color(0xFFF5C518))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        TText("IMDb", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Black, maxLines = 1)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    TText(item.imdbRating, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                            if (item.description.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                TText(
                                    item.description,
                                    fontSize = 16.sp,
                                    color = Color.White.copy(alpha = 0.88f),
                                    maxLines = 2,
                                    lineHeight = 22.sp
                                )
                            }
                        }
                    }
                }

                if (loading && rows.isEmpty()) {
                    LoadingRow("جارٍ جلب الكتالوجات من الإضافات…")
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(26.dp)
                    ) {
                        itemsIndexed(rows) { rowIndex, row ->
                            Column {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 36.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TText(row.title, fontSize = 23.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Spacer(Modifier.width(16.dp))
                                    // Decorative only, by explicit request: never focusable/clickable.
                                    Box(
                                        Modifier.width(46.dp).height(5.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(Color(0xFFE5484D))
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    TText("عرض الكل  >", fontSize = 17.sp, color = Color(0xFFFF7A7E), fontWeight = FontWeight.SemiBold, maxLines = 1)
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
                                Spacer(Modifier.height(14.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 36.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(settings.posterSpacing.dp)
                                ) {
                                    itemsIndexed(row.items) { index, item ->
                                        Box(
                                            if (rowIndex == 0 && index == 0) Modifier.focusRequester(firstFocus) else Modifier
                                        ) {
                                            PosterCard(
                                                item = item,
                                                posterWidth = (128 * settings.posterScale).dp,
                                                onFocused = {
                                                    selected = item
                                                    counter = "${index + 1}/${row.items.size}"
                                                    counterRow = rowIndex
                                                    menuVisible = false
                                                },
                                                onClick = { onOpenItem(item) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Hidden Liquid Glass menu under the profile icon
            if (menuVisible) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 84.dp, end = 30.dp)
                        .width(248.dp)
                        .liquidGlass(24.dp, 0.18f)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProfileAvatar(profile, 40.dp)
                        Spacer(Modifier.width(12.dp))
                        TText(profile.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Spacer(Modifier.height(2.dp))
                    GlassButton("الإعدادات", icon = "⚙", modifier = Modifier.fillMaxWidth()) { onMenu(MenuAction.SETTINGS) }
                    GlassButton("الإضافات", icon = "🧩", modifier = Modifier.fillMaxWidth()) { onMenu(MenuAction.ADDONS) }
                    GlassButton("المكتبة", icon = "▦", modifier = Modifier.fillMaxWidth()) { onMenu(MenuAction.LIBRARY) }
                    GlassButton("البحث", icon = "⌕", modifier = Modifier.fillMaxWidth()) { onMenu(MenuAction.SEARCH) }
                }
            }
        }
    }
}
