package com.tline.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest

val LocalAppFont = compositionLocalOf<FontFamily> { FontFamily.Default }
val LocalBorderColor = compositionLocalOf { Color(0xFFE5484D) }
val LocalFontScale = compositionLocalOf { 0.9f }

data class FontOption(val id: String, val label: String, val family: FontFamily)

// System font families only: no binary font files in the project and no
// runtime downloads, so the build and first launch can never fail on fonts.
// Arabic glyphs fall back to the platform Arabic font automatically.
val fontOptions = listOf(
    FontOption("default", "الافتراضي", FontFamily.Default),
    FontOption("sans", "عصري", FontFamily.SansSerif),
    FontOption("serif", "كلاسيكي", FontFamily.Serif),
    FontOption("cursive", "مزخرف", FontFamily.Cursive),
    FontOption("mono", "تقني", FontFamily.Monospace)
)

fun fontFor(id: String): FontFamily =
    fontOptions.firstOrNull { it.id == id }?.family ?: FontFamily.Default

val borderColorOptions = listOf(
    0xFFE5484D.toInt() to "أحمر",
    0xFF4DA3FF.toInt() to "أزرق",
    0xFF35C759.toInt() to "أخضر",
    0xFFFFC24D.toInt() to "ذهبي",
    0xFFB388FF.toInt() to "بنفسجي",
    0xFFFFFFFF.toInt() to "أبيض"
)

val profileColorOptions = listOf(
    0xFFE5484D.toInt(), 0xFF4DA3FF.toInt(), 0xFF35C759.toInt(),
    0xFFFFC24D.toInt(), 0xFFB388FF.toInt(), 0xFF26C6DA.toInt()
)

@Composable
fun TText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    fontSize: TextUnit = 16.sp,
    fontWeight: FontWeight = FontWeight.Normal,
    maxLines: Int = Int.MAX_VALUE,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = fontSize * LocalFontScale.current,
        fontWeight = fontWeight,
        fontFamily = LocalAppFont.current,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = textAlign,
        lineHeight = if (lineHeight == TextUnit.Unspecified) lineHeight else lineHeight * LocalFontScale.current
    )
}

/** Frosted matte glass: calm grey translucent surface, almost no shine, faint rim. */
fun Modifier.liquidGlass(corner: Dp = 20.dp, alpha: Float = 0.16f): Modifier {
    val shape = RoundedCornerShape(corner)
    return this
        .clip(shape)
        .background(Color(0xFF33373F).copy(alpha = 0.62f + alpha))
        .border(1.dp, Color.White.copy(alpha = 0.13f), shape)
}

/**
 * Apple TV style option button: near-black pill, white text; focused it
 * turns white with dark text and grows slightly. Single-glyph labels
 * (+, ✓, ℹ, −) become dark circles, like the reference.
 */
@Composable
fun GlassButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: String = "",
    selected: Boolean = false,
    onFocusChanged: (Boolean) -> Unit = {},
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, tween(200), label = "btnScale")
    val bg by animateColorAsState(
        when {
            focused -> Color.White
            selected -> Color.White.copy(alpha = 0.88f)
            else -> Color.Black.copy(alpha = 0.78f)
        },
        tween(200), label = "btnBg"
    )
    val fg by animateColorAsState(
        if (focused || selected) Color(0xFF101216) else Color.White,
        tween(200), label = "btnFg"
    )
    val circular = icon.isBlank() && text.trim().length <= 2
    val shape = if (circular) CircleShape else RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(if (circular) Modifier.size(52.dp) else Modifier)
            .clip(shape)
            .background(bg)
            .border(
                1.dp,
                if (focused) Color.White else Color.White.copy(alpha = 0.22f),
                shape
            )
            .onFocusChanged { focused = it.isFocused; onFocusChanged(it.isFocused) }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .then(
                if (circular) Modifier
                else Modifier.padding(horizontal = 26.dp, vertical = 13.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        TText(
            text = if (icon.isBlank()) text else "$icon  $text",
            color = fg,
            fontSize = if (circular) 19.sp else 16.sp,
            fontWeight = if (focused || selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun Chip(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    GlassButton(text = text, modifier = modifier, selected = selected, onClick = onClick)
}

private val posterGradients = listOf(
    listOf(Color(0xFF3A4A6B), Color(0xFF141A26)),
    listOf(Color(0xFF6B3A4A), Color(0xFF26141A)),
    listOf(Color(0xFF3A6B57), Color(0xFF12261C)),
    listOf(Color(0xFF6B5A3A), Color(0xFF26200F)),
    listOf(Color(0xFF533A6B), Color(0xFF1C1226)),
    listOf(Color(0xFF3A5F6B), Color(0xFF0F2026))
)

@Composable
fun PosterImage(item: MetaItem, modifier: Modifier = Modifier) {
    Box(modifier = modifier.background(Brush.verticalGradient(posterGradients[kotlin.math.abs(item.id.hashCode()) % posterGradients.size]))) {
        if (item.poster.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(item.poster).size(320, 480).crossfade(120).build(),
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            TText(
                text = item.name,
                modifier = Modifier.align(Alignment.Center).padding(10.dp),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 3
            )
        }
    }
}

@Composable
fun PosterCard(
    item: MetaItem,
    posterWidth: Dp,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onPosterPositioned: (PosterOrigin) -> Unit = {}
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, tween(180), label = "posterScale")
    val borderW by animateDpAsState(if (focused) 3.dp else 1.dp, tween(180), label = "posterBorder")
    val borderColor by animateColorAsState(
        if (focused) LocalBorderColor.current else Color.White.copy(alpha = 0.18f),
        tween(180), label = "posterBorderColor"
    )
    val shape = RoundedCornerShape(14.dp)
    Column(modifier = Modifier.width(posterWidth)) {
        Box(
            modifier = Modifier
                .width(posterWidth)
                .height(posterWidth * 1.5f)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(shape)
                .border(borderW, borderColor, shape)
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInRoot()
                    onPosterPositioned(
                        PosterOrigin(
                            pos.x, pos.y,
                            coords.size.width.toFloat(),
                            coords.size.height.toFloat()
                        )
                    )
                }
                .onFocusChanged {
                    focused = it.isFocused
                    if (it.isFocused) onFocused()
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onClick() }
        ) {
            PosterImage(item, Modifier.fillMaxSize())
            // glass reflection
            Box(
                Modifier.fillMaxSize().background(
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.04f), Color.Transparent, Color.Transparent)
                    )
                )
            )
            if (item.quality.isNotBlank()) {
                Box(
                    Modifier.align(Alignment.TopCenter).padding(top = 7.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color.White.copy(alpha = 0.88f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    TText(item.quality, color = Color(0xFF14161C), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            if (item.imdbRating.isNotBlank()) {
                TText(
                    text = "★ ${item.imdbRating}",
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 7.dp),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        TText(item.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        val sub = (listOf(item.typeAr) + item.genres.take(2)).joinToString(" • ")
        TText(sub, fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f), maxLines = 1)
    }
}

@Composable
fun ProfileAvatar(profile: Profile, size: Dp = 46.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(profile.color).copy(alpha = 0.92f))
            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        TText(
            text = profile.name.trim().firstOrNull()?.toString() ?: "؟",
            fontSize = (size.value * 0.45f).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun LoadingRow(text: String = "جارٍ التحميل…") {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        TText(text, fontSize = 20.sp, color = Color.White.copy(alpha = 0.85f))
    }
}
