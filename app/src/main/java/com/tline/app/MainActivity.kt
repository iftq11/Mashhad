package com.tline.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

private enum class Screen { PROFILES, HOME, DETAIL, PLAYER, SETTINGS, ADDONS, LIBRARY, SEARCH }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val ctx = applicationContext

            var profiles by remember { mutableStateOf(Store.loadProfiles(ctx)) }
            var currentProfile by remember {
                val savedId = Store.loadCurrentProfileId(ctx)
                mutableStateOf(profiles.firstOrNull { it.id == savedId } ?: profiles.firstOrNull())
            }
            var settings by remember {
                mutableStateOf(currentProfile?.let { Store.loadSettings(ctx, it.id) } ?: SettingsState())
            }
            var addons by remember {
                mutableStateOf(currentProfile?.let { Store.loadAddons(ctx, it.id) } ?: defaultAddons())
            }
            var library by remember {
                mutableStateOf(currentProfile?.let { Store.loadLibrary(ctx, it.id) } ?: emptyList())
            }
            var screen by remember {
                mutableStateOf(if (profiles.isEmpty()) Screen.PROFILES else Screen.HOME)
            }
            var detailItem by remember { mutableStateOf<MetaItem?>(null) }
            var detailRow by remember { mutableStateOf<List<MetaItem>>(emptyList()) }
            var detailIndex by remember { mutableStateOf(0) }
            var detailOrigin by remember { mutableStateOf<PosterOrigin?>(null) }
            var playerStream by remember { mutableStateOf<StreamItem?>(null) }
            var rows by remember { mutableStateOf<List<CatalogRow>>(emptyList()) }
            var rowsLoading by remember { mutableStateOf(false) }

            fun switchProfile(profile: Profile) {
                currentProfile = profile
                Store.saveCurrentProfileId(ctx, profile.id)
                settings = Store.loadSettings(ctx, profile.id)
                addons = Store.loadAddons(ctx, profile.id)
                library = Store.loadLibrary(ctx, profile.id)
                rows = emptyList()
                screen = Screen.HOME
            }

            // Load catalog rows from enabled addons (Stremio protocol)
            val addonsKey = addons.joinToString("|") { "${it.manifestUrl}:${it.enabled}" }
            LaunchedEffect(currentProfile?.id, addonsKey, settings.rowCount) {
                val profile = currentProfile ?: return@LaunchedEffect
                rowsLoading = true
                // Refresh manifests so catalogs/resources are known
                val refreshed = addons.map { addon ->
                    if (!addon.enabled) addon
                    else AddonClient.fetchManifest(addon.manifestUrl, addon.enabled) ?: addon
                }
                if (refreshed != addons) {
                    addons = refreshed
                    Store.saveAddons(ctx, profile.id, refreshed)
                }
                val built = mutableListOf<CatalogRow>()
                for (addon in refreshed.filter { it.enabled }) {
                    val catalogs = addon.catalogs
                        .filter { !it.hasRequiredExtra }
                        .sortedBy { if (it.id == "top") 0 else 1 }
                    for (catalog in catalogs) {
                        if (built.size >= 8) break
                        val items = AddonClient.fetchCatalog(addon, catalog)
                            .take(settings.rowCount)
                        if (items.isNotEmpty()) {
                            val typeAr = if (catalog.type == "series") "مسلسل" else "فيلم"
                            built.add(CatalogRow("${catalog.name} - $typeAr", items))
                        }
                    }
                    if (built.size >= 8) break
                }
                rows = if (built.isNotEmpty()) built else fallbackRows().map {
                    it.copy(items = it.items.take(settings.rowCount))
                }
                rowsLoading = false
            }

            MaterialTheme(colorScheme = darkColorScheme()) {
                CompositionLocalProvider(
                    LocalAppFont provides fontFor(settings.fontId),
                    LocalBorderColor provides Color(settings.borderColor),
                    LocalFontScale provides settings.fontScale
                ) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF0B0D12))) {
                        val profile = currentProfile
                        when (screen) {
                            Screen.PROFILES -> {
                                BackHandler(enabled = profiles.isNotEmpty()) { screen = Screen.HOME }
                                ProfilesScreen(
                                    profiles = profiles,
                                    currentProfileId = currentProfile?.id,
                                    onSelect = { switchProfile(it) },
                                    onCreate = { name, color ->
                                        if (profiles.size < 3) {
                                            val created = Profile(name = name, color = color)
                                            profiles = profiles + created
                                            Store.saveProfiles(ctx, profiles)
                                            switchProfile(created)
                                        }
                                    },
                                    onDelete = { target ->
                                        profiles = profiles.filter { it.id != target.id }
                                        Store.saveProfiles(ctx, profiles)
                                        Store.deleteProfileData(ctx, target.id)
                                        if (currentProfile?.id == target.id) {
                                            val next = profiles.firstOrNull()
                                            if (next != null) switchProfile(next)
                                            else {
                                                currentProfile = null
                                                screen = Screen.PROFILES
                                            }
                                        }
                                    },
                                    onBack = { if (profiles.isNotEmpty()) screen = Screen.HOME }
                                )
                            }
                            Screen.HOME -> {
                                if (profile != null) {
                                    HomeScreen(
                                        profile = profile,
                                        settings = settings,
                                        rows = rows,
                                        loading = rowsLoading,
                                        onOpenItem = { item, rowItems, index, origin ->
                                            detailItem = item
                                            detailRow = rowItems
                                            detailIndex = index
                                            detailOrigin = origin
                                            screen = Screen.DETAIL
                                        },
                                        onMenu = { action ->
                                            screen = when (action) {
                                                MenuAction.HOME -> Screen.HOME
                                                MenuAction.SETTINGS -> Screen.SETTINGS
                                                MenuAction.ADDONS -> Screen.ADDONS
                                                MenuAction.LIBRARY -> Screen.LIBRARY
                                                MenuAction.SEARCH -> Screen.SEARCH
                                            }
                                        }
                                    )
                                }
                            }
                            Screen.DETAIL -> {
                                BackHandler { screen = Screen.HOME }
                                val item = detailItem
                                if (item != null) {
                                    DetailScreen(
                                        initialItem = item,
                                        rowItems = detailRow.ifEmpty { listOf(item) },
                                        initialIndex = detailIndex,
                                        origin = detailOrigin,
                                        addons = addons,
                                        inLibraryFor = { target ->
                                            library.any { it.id == target.id && it.type == target.type }
                                        },
                                        onCurrentItemChanged = { detailItem = it },
                                        onToggleLibrary = { target ->
                                            val exists = library.any { it.id == target.id && it.type == target.type }
                                            library = if (exists) {
                                                library.filter { !(it.id == target.id && it.type == target.type) }
                                            } else {
                                                library + target
                                            }
                                            currentProfile?.let { Store.saveLibrary(ctx, it.id, library) }
                                        },
                                        onPlay = { stream, playingItem ->
                                            playerStream = stream
                                            detailItem = playingItem
                                            screen = Screen.PLAYER
                                        },
                                        onBack = { screen = Screen.HOME }
                                    )
                                }
                            }
                            Screen.PLAYER -> {
                                BackHandler { screen = Screen.DETAIL }
                                val stream = playerStream
                                val item = detailItem
                                if (stream != null && item != null) {
                                    PlayerScreen(
                                        stream = stream,
                                        item = item,
                                        onBack = { screen = Screen.DETAIL }
                                    )
                                }
                            }
                            Screen.SETTINGS -> {
                                BackHandler { screen = Screen.HOME }
                                if (profile != null) {
                                    SettingsScreen(
                                        settings = settings,
                                        profile = profile,
                                        onSettingsChange = { updated ->
                                            settings = updated
                                            Store.saveSettings(ctx, profile.id, updated)
                                        },
                                        onManageProfiles = { screen = Screen.PROFILES },
                                        onBack = { screen = Screen.HOME }
                                    )
                                }
                            }
                            Screen.ADDONS -> {
                                BackHandler { screen = Screen.HOME }
                                AddonsScreen(
                                    addons = addons,
                                    onAddonsChange = { updated ->
                                        addons = updated
                                        currentProfile?.let { Store.saveAddons(ctx, it.id, updated) }
                                    },
                                    onBack = { screen = Screen.HOME }
                                )
                            }
                            Screen.LIBRARY -> {
                                BackHandler { screen = Screen.HOME }
                                LibraryScreen(
                                    library = library,
                                    settings = settings,
                                    onOpenItem = {
                                        detailItem = it
                                        detailRow = listOf(it)
                                        detailIndex = 0
                                        detailOrigin = null
                                        screen = Screen.DETAIL
                                    },
                                    onRemove = { target ->
                                        library = library.filter { !(it.id == target.id && it.type == target.type) }
                                        currentProfile?.let { Store.saveLibrary(ctx, it.id, library) }
                                    },
                                    onBack = { screen = Screen.HOME }
                                )
                            }
                            Screen.SEARCH -> {
                                BackHandler { screen = Screen.HOME }
                                SearchScreen(
                                    addons = addons,
                                    loadedItems = rows.flatMap { it.items },
                                    settings = settings,
                                    onOpenItem = {
                                        detailItem = it
                                        detailRow = listOf(it)
                                        detailIndex = 0
                                        detailOrigin = null
                                        screen = Screen.DETAIL
                                    },
                                    onBack = { screen = Screen.HOME }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
