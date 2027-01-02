package com.tline.app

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@Composable
fun ScreenScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF171B22), Color(0xFF0A0C10)))
            )
        ) {
            Column(Modifier.fillMaxSize().padding(horizontal = 44.dp, vertical = 32.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TText(title, fontSize = 30.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.weight(1f))
                    val backFocus = remember { FocusRequester() }
                    LaunchedEffect(Unit) {
                        try { backFocus.requestFocus() } catch (e: Exception) { }
                    }
                    GlassButton("رجوع", modifier = Modifier.focusRequester(backFocus)) { onBack() }
                }
                Spacer(Modifier.height(24.dp))
                content()
            }
        }
    }
}

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { TText(label, fontSize = 15.sp, color = Color.White.copy(alpha = 0.75f)) },
        singleLine = true,
        textStyle = TextStyle(color = Color.White, fontSize = 17.sp, fontFamily = LocalAppFont.current),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = LocalBorderColor.current,
            unfocusedBorderColor = Color.White.copy(alpha = 0.4f),
            focusedContainerColor = Color.White.copy(alpha = 0.08f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.05f),
            cursorColor = Color.White
        ),
        modifier = modifier
    )
}

// ---------- Profiles ----------

@Composable
fun ProfilesScreen(
    profiles: List<Profile>,
    currentProfileId: String?,
    onSelect: (Profile) -> Unit,
    onCreate: (String, Int) -> Unit,
    onDelete: (Profile) -> Unit,
    onBack: () -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var newColor by remember { mutableStateOf(profileColorOptions.first()) }
    ScreenScaffold("ملفات التعريف", onBack) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            item {
                TText(
                    "يمكنك إنشاء حتى ٣ ملفات تعريف منفصلة، ولكل ملف إعداداته ومكتبته وإضافاته الخاصة.",
                    fontSize = 16.sp, color = Color.White.copy(alpha = 0.8f), lineHeight = 24.sp
                )
            }
            items(profiles) { profile ->
                Row(
                    Modifier.fillMaxWidth().liquidGlass(22.dp, 0.14f).padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProfileAvatar(profile, 56.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        TText(profile.name, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        if (profile.id == currentProfileId) {
                            TText("الملف الحالي", fontSize = 13.sp, color = Color.White.copy(alpha = 0.65f))
                        }
                    }
                    GlassButton("اختيار", selected = profile.id == currentProfileId) { onSelect(profile) }
                    if (profiles.size > 1) {
                        Spacer(Modifier.width(12.dp))
                        GlassButton("حذف") { onDelete(profile) }
                    }
                }
            }
            if (profiles.size < 3) {
                item {
                    Column(
                        Modifier.fillMaxWidth().liquidGlass(22.dp, 0.12f).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        TText("ملف تعريف جديد", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppTextField(newName, { newName = it }, "الاسم", Modifier.width(340.dp))
                            Spacer(Modifier.width(20.dp))
                            profileColorOptions.forEach { color ->
                                var focused by remember(color) { mutableStateOf(false) }
                                Box(
                                    Modifier.size(42.dp).clip(CircleShape)
                                        .background(Color(color))
                                        .border(
                                            if (focused || newColor == color) 3.dp else 1.dp,
                                            if (focused) LocalBorderColor.current else Color.White.copy(alpha = 0.5f),
                                            CircleShape
                                        )
                                        .onFocusChanged { focused = it.isFocused }
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) { newColor = color }
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                        }
                        GlassButton("إنشاء الملف") {
                            val name = newName.trim().ifBlank { "ملف ${profiles.size + 1}" }
                            onCreate(name, newColor)
                            newName = ""
                        }
                    }
                }
            } else {
                item {
                    TText("وصلت للحد الأقصى: ٣ ملفات تعريف.", fontSize = 15.sp, color = Color.White.copy(alpha = 0.7f))
                }
            }
        }
    }
}

// ---------- Settings (frosted-matte, premium layout) ----------

@Composable
fun SettingsScreen(
    settings: SettingsState,
    profile: Profile,
    onSettingsChange: (SettingsState) -> Unit,
    onManageProfiles: () -> Unit,
    onBack: () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF171B22), Color(0xFF0A0C10)))
            )
        ) {
            // Soft ambient glow, top corner — matte, no shine.
            Box(
                Modifier.align(Alignment.TopStart)
                    .size(520.dp)
                    .background(
                        Brush.radialGradient(
                            listOf(Color.White.copy(alpha = 0.07f), Color.Transparent)
                        )
                    )
            )
            Column(Modifier.fillMaxSize().padding(horizontal = 52.dp, vertical = 30.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        TText("مَشهد", fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.45f), maxLines = 1)
                        TText("الإعدادات", fontSize = 32.sp, fontWeight = FontWeight.Black, maxLines = 1)
                    }
                    Spacer(Modifier.weight(1f))
                    val backFocus = remember { FocusRequester() }
                    LaunchedEffect(Unit) {
                        try { backFocus.requestFocus() } catch (e: Exception) { }
                    }
                    GlassButton("رجوع", modifier = Modifier.focusRequester(backFocus)) { onBack() }
                }
                Spacer(Modifier.height(22.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    item {
                        // Profile hero
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(26.dp))
                                .background(Color(0xFF33373F).copy(alpha = 0.72f))
                                .border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(26.dp))
                                .padding(horizontal = 26.dp, vertical = 20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProfileAvatar(profile, 64.dp)
                            Spacer(Modifier.width(18.dp))
                            Column(Modifier.weight(1f)) {
                                TText(profile.name, fontSize = 23.sp, fontWeight = FontWeight.Black, maxLines = 1)
                                TText(
                                    "هذه الإعدادات خاصة بهذا الملف فقط، وتُحفظ تلقائيًا.",
                                    fontSize = 13.sp, color = Color.White.copy(alpha = 0.6f), maxLines = 1
                                )
                            }
                            GlassButton("تبديل / إدارة الملفات") { onManageProfiles() }
                        }
                    }
                    item {
                        SettingsSection("الخط العربي", "شكل حروف الواجهة") {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                fontOptions.forEach { option ->
                                    Chip(option.label, selected = settings.fontId == option.id) {
                                        onSettingsChange(settings.copy(fontId = option.id))
                                    }
                                }
                            }
                        }
                    }
                    item {
                        SettingsSection("حجم الخط", "حجم نصوص الواجهة كلها") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    listOf(
                                        0.8f to "صغير جدًا", 0.9f to "صغير", 1f to "متوسط",
                                        1.12f to "كبير", 1.25f to "كبير جدًا"
                                    ).forEach { (scale, label) ->
                                        Chip(label, selected = settings.fontScale == scale) {
                                            onSettingsChange(settings.copy(fontScale = scale))
                                        }
                                    }
                                }
                                TText(
                                    "معاينة: فيلم الليلة يبدأ بعد قليل",
                                    fontSize = 17.sp, color = Color.White.copy(alpha = 0.75f), maxLines = 1
                                )
                            }
                        }
                    }
                    item {
                        SettingsSection("لون إطار التحديد", "إطار العنصر الواقف عليه بالريموت") {
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                borderColorOptions.forEach { (color, label) ->
                                    var focused by remember(color) { mutableStateOf(false) }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(
                                            Modifier.size(44.dp).clip(CircleShape)
                                                .background(Color(color))
                                                .border(
                                                    if (focused || settings.borderColor == color) 3.dp else 1.dp,
                                                    if (focused) Color.White else Color.White.copy(alpha = 0.35f),
                                                    CircleShape
                                                )
                                                .onFocusChanged { focused = it.isFocused }
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null
                                                ) { onSettingsChange(settings.copy(borderColor = color)) }
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        TText(
                                            label, fontSize = 12.sp, maxLines = 1,
                                            color = Color.White.copy(
                                                alpha = if (settings.borderColor == color) 1f else 0.6f
                                            ),
                                            fontWeight = if (settings.borderColor == color) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        SettingsSection("حجم البوستر", "حجم بوسترات الكتالوجات") {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                listOf(0.8f to "صغير", 1f to "متوسط", 1.2f to "كبير", 1.4f to "كبير جدًا")
                                    .forEach { (scale, label) ->
                                        Chip(label, selected = settings.posterScale == scale) {
                                            onSettingsChange(settings.copy(posterScale = scale))
                                        }
                                    }
                            }
                        }
                    }
                    item {
                        SettingsSection("المسافة بين البوسترات", "الفراغ بين بوستر وآخر") {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                listOf(8 to "ضيقة", 14 to "متوسطة", 22 to "واسعة", 32 to "واسعة جدًا")
                                    .forEach { (spacing, label) ->
                                        Chip(label, selected = settings.posterSpacing == spacing) {
                                            onSettingsChange(settings.copy(posterSpacing = spacing))
                                        }
                                    }
                            }
                        }
                    }
                    item {
                        SettingsSection("عناصر كل صف", "من ٦ إلى ٢٤، الافتراضي ١٦") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    GlassButton("−") {
                                        onSettingsChange(
                                            settings.copy(rowCount = (settings.rowCount - 1).coerceIn(6, 24))
                                        )
                                    }
                                    TText("${settings.rowCount}", fontSize = 26.sp, fontWeight = FontWeight.Black)
                                    GlassButton("+") {
                                        onSettingsChange(
                                            settings.copy(rowCount = (settings.rowCount + 1).coerceIn(6, 24))
                                        )
                                    }
                                }
                                Box(
                                    Modifier.fillMaxWidth(0.7f).height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color.White.copy(alpha = 0.14f))
                                ) {
                                    Box(
                                        Modifier.fillMaxWidth((settings.rowCount - 6) / 18f)
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(LocalBorderColor.current)
                                    )
                                }
                            }
                        }
                    }
                    item {
                        UpdateSection()
                    }
                }
            }
        }
    }
}

/** Two-column matte section: label/description at the right, controls beside it. */
@Composable
private fun SettingsSection(title: String, desc: String, content: @Composable () -> Unit) {
    var hasFocus by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF2B2F36).copy(alpha = if (hasFocus) 0.92f else 0.66f))
            .border(
                1.dp,
                Color.White.copy(alpha = if (hasFocus) 0.32f else 0.11f),
                RoundedCornerShape(24.dp)
            )
            .onFocusChanged { hasFocus = it.hasFocus }
            .padding(horizontal = 26.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.width(230.dp)) {
            TText(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            TText(desc, fontSize = 12.sp, lineHeight = 17.sp, color = Color.White.copy(alpha = 0.55f))
        }
        Spacer(Modifier.width(28.dp))
        Box(Modifier.weight(1f)) { content() }
    }
}

// ---------- Addons ----------

@Composable
fun AddonsScreen(
    addons: List<Addon>,
    onAddonsChange: (List<Addon>) -> Unit,
    onBack: () -> Unit
) {
    var url by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    ScreenScaffold("الإضافات", onBack) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                Column(
                    Modifier.fillMaxWidth().liquidGlass(22.dp, 0.12f).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    TText("إضافة جديدة", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    TText(
                        "الصق رابط manifest.json لأي إضافة متوافقة مع Stremio. إضافة Cinemeta الافتراضية توفر الكتالوجات والبيانات فقط؛ للتشغيل تحتاج إضافة بث.",
                        fontSize = 15.sp, lineHeight = 23.sp, color = Color.White.copy(alpha = 0.8f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppTextField(url, { url = it }, "رابط manifest.json", Modifier.weight(1f))
                        Spacer(Modifier.width(14.dp))
                        GlassButton(if (busy) "جارٍ الإضافة…" else "إضافة") {
                            val rawUrl = url.trim().trimEnd('/')
                            val clean = if (rawUrl.endsWith("manifest.json")) rawUrl else "$rawUrl/manifest.json"
                            if (clean.isBlank() || busy) return@GlassButton
                            if (addons.any { it.manifestUrl == clean }) {
                                message = "هذه الإضافة موجودة بالفعل."
                                return@GlassButton
                            }
                            busy = true
                            message = ""
                            scope.launch {
                                val addon = AddonClient.fetchManifest(clean)
                                busy = false
                                if (addon == null) {
                                    message = "تعذّر جلب الإضافة. تأكد من الرابط والاتصال."
                                } else {
                                    onAddonsChange(addons + addon)
                                    url = ""
                                    message = "تمت إضافة ${addon.name} بنجاح."
                                }
                            }
                        }
                    }
                    if (message.isNotBlank()) {
                        TText(message, fontSize = 15.sp, color = Color.White.copy(alpha = 0.85f))
                    }
                }
            }
            items(addons) { addon ->
                Row(
                    Modifier.fillMaxWidth().liquidGlass(22.dp, 0.14f).padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        TText(addon.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        TText(addon.manifestUrl, fontSize = 13.sp, color = Color.White.copy(alpha = 0.6f), maxLines = 1)
                        val caps = buildList {
                            if (addon.catalogs.isNotEmpty()) add("كتالوجات: ${addon.catalogs.size}")
                            if ("stream" in addon.resources) add("مصادر بث")
                            if ("meta" in addon.resources) add("بيانات")
                        }.joinToString(" • ")
                        if (caps.isNotBlank()) {
                            TText(caps, fontSize = 13.sp, color = Color.White.copy(alpha = 0.65f))
                        }
                    }
                    Switch(
                        checked = addon.enabled,
                        onCheckedChange = { enabled ->
                            onAddonsChange(addons.map {
                                if (it.manifestUrl == addon.manifestUrl) it.copy(enabled = enabled) else it
                            })
                        }
                    )
                    Spacer(Modifier.width(14.dp))
                    GlassButton("حذف") {
                        onAddonsChange(addons.filter { it.manifestUrl != addon.manifestUrl })
                    }
                }
            }
        }
    }
}

// ---------- Library ----------

@Composable
fun LibraryScreen(
    library: List<MetaItem>,
    settings: SettingsState,
    onOpenItem: (MetaItem) -> Unit,
    onRemove: (MetaItem) -> Unit,
    onBack: () -> Unit
) {
    ScreenScaffold("المكتبة", onBack) {
        if (library.isEmpty()) {
            TText(
                "مكتبتك فارغة. افتح أي فيلم أو مسلسل واضغط «أضف للمكتبة».",
                fontSize = 18.sp, color = Color.White.copy(alpha = 0.8f)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive((140 * settings.posterScale).dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(settings.posterSpacing.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                items(library) { item ->
                    Column {
                        PosterCard(
                            item = item,
                            posterWidth = (128 * settings.posterScale).dp,
                            onFocused = {},
                            onClick = { onOpenItem(item) }
                        )
                        Spacer(Modifier.height(8.dp))
                        GlassButton("حذف من المكتبة") { onRemove(item) }
                    }
                }
            }
        }
    }
}

// ---------- Search ----------

@Composable
fun SearchScreen(
    addons: List<Addon>,
    loadedItems: List<MetaItem>,
    settings: SettingsState,
    onOpenItem: (MetaItem) -> Unit,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<MetaItem>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun runSearch() {
        val q = query.trim()
        if (q.isBlank() || searching) return
        searching = true
        searched = true
        scope.launch {
            val found = mutableListOf<MetaItem>()
            for (addon in addons.filter { it.enabled }) {
                for (catalog in addon.catalogs.filter { it.hasSearch }) {
                    found += AddonClient.fetchCatalog(addon, catalog, search = q)
                }
            }
            val deduped = found.distinctBy { "${it.type}:${it.id}" }
            results = if (deduped.isNotEmpty()) deduped else loadedItems.filter {
                it.name.contains(q, ignoreCase = true)
            }
            searching = false
        }
    }

    ScreenScaffold("البحث", onBack) {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppTextField(query, { query = it }, "ابحث عن فيلم أو مسلسل", Modifier.weight(1f))
                Spacer(Modifier.width(14.dp))
                GlassButton(if (searching) "جارٍ البحث…" else "بحث") { runSearch() }
            }
            when {
                searching -> TText("جارٍ البحث في كتالوجات الإضافات…", fontSize = 17.sp)
                searched && results.isEmpty() ->
                    TText("لا توجد نتائج مطابقة.", fontSize = 17.sp, color = Color.White.copy(alpha = 0.8f))
                results.isNotEmpty() -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive((140 * settings.posterScale).dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(settings.posterSpacing.dp),
                        verticalArrangement = Arrangement.spacedBy(22.dp)
                    ) {
                        items(results) { item ->
                            PosterCard(
                                item = item,
                                posterWidth = (128 * settings.posterScale).dp,
                                onFocused = {},
                                onClick = { onOpenItem(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}


// ---------- In-app update from GitHub Releases (iftq11/Mashhad, tag "latest") ----------

private data class ReleaseAsset(
    val downloadUrl: String,
    val updatedAt: String,
    val updatedAtMillis: Long,
    val sizeBytes: Long
)

private fun parseGithubDate(value: String): Long {
    return try {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        fmt.parse(value)?.time ?: 0L
    } catch (e: Exception) {
        0L
    }
}

private fun formatReleaseDate(millis: Long): String {
    if (millis <= 0L) return ""
    return SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(java.util.Date(millis))
}

private suspend fun fetchLatestReleaseAsset(): ReleaseAsset = withContext(Dispatchers.IO) {
    val conn = URL("https://api.github.com/repos/iftq11/Mashhad/releases/latest")
        .openConnection() as HttpURLConnection
    conn.connectTimeout = 15000
    conn.readTimeout = 15000
    conn.setRequestProperty("Accept", "application/vnd.github+json")
    conn.setRequestProperty("User-Agent", "Mashhad-AndroidTV")
    try {
        if (conn.responseCode !in 200..299) {
            throw IllegalStateException("GitHub HTTP ${conn.responseCode}")
        }
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val assets = JSONObject(body).optJSONArray("assets")
            ?: throw IllegalStateException("لا توجد ملفات في أحدث إصدار")
        var found: ReleaseAsset? = null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            if (asset.optString("name") == "app-debug.apk") {
                val updatedAt = asset.optString("updated_at")
                found = ReleaseAsset(
                    downloadUrl = asset.optString("browser_download_url"),
                    updatedAt = updatedAt,
                    updatedAtMillis = parseGithubDate(updatedAt),
                    sizeBytes = asset.optLong("size", 0L)
                )
                break
            }
        }
        found ?: throw IllegalStateException("لم يُعثر على app-debug.apk في أحدث إصدار")
    } finally {
        conn.disconnect()
    }
}

private fun installedUpdateTime(context: Context): Long {
    return try {
        val info = if (Build.VERSION.SDK_INT >= 33) {
            context.packageManager.getPackageInfo(
                context.packageName,
                android.content.pm.PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        info.lastUpdateTime
    } catch (e: Exception) {
        0L
    }
}

@Composable
private fun UpdateSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("اضغط «التحقق من التحديث» لمعرفة إن كانت هناك نسخة أحدث.") }
    var asset by remember { mutableStateOf<ReleaseAsset?>(null) }
    var busy by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(-1) }

    fun describe(a: ReleaseAsset): String {
        val date = formatReleaseDate(a.updatedAtMillis)
        val sizeMb = if (a.sizeBytes > 0) String.format(Locale.US, "%.1f", a.sizeBytes / 1048576.0) else "؟"
        return "تاريخ الإصدار: $date • الحجم: $sizeMb MB"
    }

    fun evaluate(a: ReleaseAsset) {
        val prefs = context.getSharedPreferences("tline_update", Context.MODE_PRIVATE)
        val stored = prefs.getString("asset_updated_at", "") ?: ""
        val installedAt = installedUpdateTime(context)
        val upToDate = stored == a.updatedAt ||
            (a.updatedAtMillis > 0 && installedAt > 0 && a.updatedAtMillis <= installedAt + 60_000L)
        status = if (upToDate) {
            "أنت على أحدث نسخة ✓\n${describe(a)}"
        } else {
            "يوجد تحديث جديد متاح.\n${describe(a)}"
        }
    }

    fun check() {
        if (busy || downloading) return
        busy = true
        progress = -1
        status = "جارٍ التحقق من التحديث…"
        scope.launch {
            try {
                val a = fetchLatestReleaseAsset()
                asset = a
                evaluate(a)
            } catch (e: Exception) {
                status = "تعذّر التحقق من التحديث. تأكد من الاتصال بالإنترنت وحاول مرة أخرى."
            } finally {
                busy = false
            }
        }
    }

    fun installApk(file: File) {
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            status = "اسمح لـ مَشهد بتثبيت التطبيقات من الشاشة التي ستفتح، ثم ارجع واضغط «تنزيل وتثبيت» مرة أخرى."
            try {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(settingsIntent)
            } catch (e: Exception) {
                status = "تعذّر فتح إعدادات السماح بالتثبيت. فعّل «تثبيت التطبيقات غير المعروفة» لـ مَشهد من إعدادات التلفاز."
            }
            return
        }
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            status = "بدأ التثبيت. أكمل الخطوات على الشاشة."
        } catch (e: Exception) {
            status = "تعذّر فتح مثبّت الحزم. جرّب مرة أخرى."
        }
    }

    fun downloadAndInstall() {
        if (busy || downloading) return
        downloading = true
        progress = 0
        status = "جارٍ تنزيل أحدث نسخة…"
        scope.launch {
            try {
                val a = asset ?: fetchLatestReleaseAsset().also { asset = it }
                val file = withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "updates")
                    if (!dir.exists()) dir.mkdirs()
                    val out = File(dir, "app-debug.apk")
                    val conn = URL(a.downloadUrl).openConnection() as HttpURLConnection
                    conn.connectTimeout = 20000
                    conn.readTimeout = 30000
                    conn.setRequestProperty("User-Agent", "Mashhad-AndroidTV")
                    try {
                        if (conn.responseCode !in 200..299) {
                            throw IllegalStateException("HTTP ${conn.responseCode}")
                        }
                        val total = if (a.sizeBytes > 0) a.sizeBytes else conn.contentLengthLong
                        conn.inputStream.use { input ->
                            out.outputStream().use { output ->
                                val buffer = ByteArray(64 * 1024)
                                var done = 0L
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read < 0) break
                                    output.write(buffer, 0, read)
                                    done += read
                                    if (total > 0) {
                                        val pct = ((done * 100) / total).toInt().coerceIn(0, 100)
                                        withContext(Dispatchers.Main) { progress = pct }
                                    }
                                }
                            }
                        }
                    } finally {
                        conn.disconnect()
                    }
                    out
                }
                progress = 100
                context.getSharedPreferences("tline_update", Context.MODE_PRIVATE)
                    .edit()
                    .putString("asset_updated_at", a.updatedAt)
                    .putLong("asset_size", a.sizeBytes)
                    .apply()
                status = "اكتمل التنزيل. ${describe(a)}"
                installApk(file)
            } catch (e: Exception) {
                status = "فشل التنزيل. تأكد من الاتصال بالإنترنت وحاول مرة أخرى."
            } finally {
                downloading = false
            }
        }
    }

    SettingsSection("تحديث التطبيق", "التحقق والتثبيت من داخل التطبيق") {
        TText(status, fontSize = 16.sp, lineHeight = 24.sp, color = Color.White.copy(alpha = 0.9f))
        if (downloading || progress in 0..100) {
            if (progress >= 0) {
                Box(
                    Modifier.fillMaxWidth().height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White.copy(alpha = 0.18f))
                ) {
                    Box(
                        Modifier.fillMaxWidth(progress / 100f).height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(LocalBorderColor.current)
                    )
                }
                TText(
                    if (downloading) "جارٍ التنزيل… $progress٪" else "اكتمل التنزيل ١٠٠٪",
                    fontSize = 15.sp,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            GlassButton(if (busy) "جارٍ التحقق…" else "التحقق من التحديث") { check() }
            GlassButton(if (downloading) "جارٍ التنزيل…" else "تنزيل وتثبيت أحدث نسخة") { downloadAndInstall() }
        }
    }
}
