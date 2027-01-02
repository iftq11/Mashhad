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

@Composable
fun ScreenScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF151A26), Color(0xFF0B0D12)))
            )
        ) {
            Column(Modifier.fillMaxSize().padding(horizontal = 44.dp, vertical = 32.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TText(title, fontSize = 34.sp, fontWeight = FontWeight.Black)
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

// ---------- Settings ----------

@Composable
fun SettingsScreen(
    settings: SettingsState,
    profile: Profile,
    onSettingsChange: (SettingsState) -> Unit,
    onManageProfiles: () -> Unit,
    onBack: () -> Unit
) {
    ScreenScaffold("الإعدادات", onBack) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(26.dp)) {
            item {
                Row(
                    Modifier.fillMaxWidth().liquidGlass(22.dp, 0.14f).padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProfileAvatar(profile, 52.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        TText(profile.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        TText("هذه الإعدادات خاصة بهذا الملف فقط.", fontSize = 13.sp, color = Color.White.copy(alpha = 0.65f))
                    }
                    GlassButton("تبديل / إدارة الملفات") { onManageProfiles() }
                }
            }
            item {
                SettingsSection("الخط العربي") {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        fontOptions.forEach { option ->
                            Chip(option.label, selected = settings.fontId == option.id) {
                                onSettingsChange(settings.copy(fontId = option.id))
                            }
                        }
                    }
                }
            }
            item {
                SettingsSection("لون إطار العنصر المحدد") {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        borderColorOptions.forEach { (color, label) ->
                            Chip(label, selected = settings.borderColor == color) {
                                onSettingsChange(settings.copy(borderColor = color))
                            }
                        }
                    }
                }
            }
            item {
                SettingsSection("حجم البوستر") {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf(0.8f to "صغير", 1f to "متوسط", 1.2f to "كبير", 1.4f to "كبير جدًا").forEach { (scale, label) ->
                            Chip(label, selected = settings.posterScale == scale) {
                                onSettingsChange(settings.copy(posterScale = scale))
                            }
                        }
                    }
                }
            }
            item {
                SettingsSection("المسافة بين البوسترات") {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf(8 to "ضيقة", 14 to "متوسطة", 22 to "واسعة", 32 to "واسعة جدًا").forEach { (spacing, label) ->
                            Chip(label, selected = settings.posterSpacing == spacing) {
                                onSettingsChange(settings.copy(posterSpacing = spacing))
                            }
                        }
                    }
                }
            }
            item {
                SettingsSection("عدد عناصر كل صف (من ٦ إلى ٢٤)") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        GlassButton("−") {
                            onSettingsChange(settings.copy(rowCount = (settings.rowCount - 1).coerceIn(6, 24)))
                        }
                        TText("${settings.rowCount}", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        GlassButton("+") {
                            onSettingsChange(settings.copy(rowCount = (settings.rowCount + 1).coerceIn(6, 24)))
                        }
                        TText("الافتراضي ١٦", fontSize = 14.sp, color = Color.White.copy(alpha = 0.65f))
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().liquidGlass(22.dp, 0.12f).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        TText(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        content()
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
