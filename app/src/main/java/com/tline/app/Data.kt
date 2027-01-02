package com.tline.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

// ---------- Models ----------

data class Profile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val color: Int
)

data class SettingsState(
    val fontId: String = "default",
    val fontScale: Float = 0.9f,
    val borderColor: Int = 0xFFE5484D.toInt(),
    val posterScale: Float = 1f,
    val posterSpacing: Int = 14,
    val rowCount: Int = 16
)

data class CatalogDef(
    val type: String,
    val id: String,
    val name: String,
    val hasSearch: Boolean = false,
    val hasRequiredExtra: Boolean = false
)

data class Addon(
    val manifestUrl: String,
    val name: String,
    val enabled: Boolean = true,
    val catalogs: List<CatalogDef> = emptyList(),
    val resources: List<String> = emptyList(),
    val types: List<String> = emptyList()
) {
    val baseUrl: String
        get() = manifestUrl.removeSuffix("/manifest.json").removeSuffix("manifest.json").trimEnd('/')
}

data class Episode(
    val id: String,
    val title: String,
    val season: Int = 1,
    val episode: Int = 1,
    val thumbnail: String = "",
    val overview: String = "",
    val released: String = "",
    val rating: String = "",
    val runtime: String = ""
)

/** On-screen rectangle (px, root coordinates) of the poster a detail was opened from. */
data class PosterOrigin(val x: Float, val y: Float, val width: Float, val height: Float)

data class MetaItem(
    val id: String,
    val type: String, // movie / series
    val name: String,
    val poster: String = "",
    val background: String = "",
    val logo: String = "",
    val description: String = "",
    val releaseInfo: String = "",
    val year: String = "",
    val imdbRating: String = "",
    val runtime: String = "",
    val genres: List<String> = emptyList(),
    val cast: List<String> = emptyList(),
    val director: List<String> = emptyList(),
    val quality: String = "",
    val videos: List<Episode> = emptyList()
) {
    val typeAr: String get() = if (type == "series") "مسلسل" else "فيلم"
}

data class StreamItem(
    val name: String,
    val title: String,
    val url: String,
    val addonName: String,
    val quality: String = ""
)

data class CatalogRow(
    val title: String,
    val items: List<MetaItem>
)

const val CINEMETA_MANIFEST = "https://v3-cinemeta.strem.io/manifest.json"

fun defaultAddons(): List<Addon> = listOf(
    Addon(
        manifestUrl = CINEMETA_MANIFEST,
        name = "Cinemeta",
        enabled = true,
        catalogs = listOf(
            CatalogDef("movie", "top", "Trending", hasSearch = true),
            CatalogDef("series", "top", "Trending", hasSearch = true)
        ),
        resources = listOf("catalog", "meta"),
        types = listOf("movie", "series")
    )
)

// ---------- Persistence (SharedPreferences + JSON) ----------

object Store {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("tline", Context.MODE_PRIVATE)

    fun loadProfiles(ctx: Context): List<Profile> {
        val raw = prefs(ctx).getString("profiles", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Profile(o.optString("id"), o.optString("name"), o.optInt("color", 0xFFE5484D.toInt()))
            }.filter { it.id.isNotBlank() }
        } catch (e: Exception) { emptyList() }
    }

    fun saveProfiles(ctx: Context, profiles: List<Profile>) {
        val arr = JSONArray()
        profiles.forEach {
            arr.put(JSONObject().put("id", it.id).put("name", it.name).put("color", it.color))
        }
        prefs(ctx).edit().putString("profiles", arr.toString()).apply()
    }

    fun loadCurrentProfileId(ctx: Context): String? = prefs(ctx).getString("currentProfile", null)
    fun saveCurrentProfileId(ctx: Context, id: String) {
        prefs(ctx).edit().putString("currentProfile", id).apply()
    }

    fun deleteProfileData(ctx: Context, profileId: String) {
        prefs(ctx).edit()
            .remove("p_${profileId}_settings")
            .remove("p_${profileId}_addons")
            .remove("p_${profileId}_library")
            .apply()
    }

    fun loadSettings(ctx: Context, profileId: String): SettingsState {
        val raw = prefs(ctx).getString("p_${profileId}_settings", null) ?: return SettingsState()
        return try {
            val o = JSONObject(raw)
            SettingsState(
                fontId = o.optString("fontId", "default"),
                fontScale = o.optDouble("fontScale", 0.9).toFloat().coerceIn(0.75f, 1.3f),
                borderColor = o.optInt("borderColor", 0xFFE5484D.toInt()),
                posterScale = o.optDouble("posterScale", 1.0).toFloat().coerceIn(0.7f, 1.5f),
                posterSpacing = o.optInt("posterSpacing", 14).coerceIn(4, 40),
                rowCount = o.optInt("rowCount", 16).coerceIn(6, 24)
            )
        } catch (e: Exception) { SettingsState() }
    }

    fun saveSettings(ctx: Context, profileId: String, s: SettingsState) {
        val o = JSONObject()
            .put("fontId", s.fontId)
            .put("fontScale", s.fontScale.toDouble())
            .put("borderColor", s.borderColor)
            .put("posterScale", s.posterScale.toDouble())
            .put("posterSpacing", s.posterSpacing)
            .put("rowCount", s.rowCount)
        prefs(ctx).edit().putString("p_${profileId}_settings", o.toString()).apply()
    }

    fun loadAddons(ctx: Context, profileId: String): List<Addon> {
        val raw = prefs(ctx).getString("p_${profileId}_addons", null) ?: return defaultAddons()
        return try {
            val arr = JSONArray(raw)
            val list = (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Addon(
                    manifestUrl = o.optString("manifestUrl"),
                    name = o.optString("name"),
                    enabled = o.optBoolean("enabled", true)
                )
            }.filter { it.manifestUrl.isNotBlank() }
            if (list.isEmpty()) defaultAddons() else list
        } catch (e: Exception) { defaultAddons() }
    }

    fun saveAddons(ctx: Context, profileId: String, addons: List<Addon>) {
        val arr = JSONArray()
        addons.forEach {
            arr.put(
                JSONObject()
                    .put("manifestUrl", it.manifestUrl)
                    .put("name", it.name)
                    .put("enabled", it.enabled)
            )
        }
        prefs(ctx).edit().putString("p_${profileId}_addons", arr.toString()).apply()
    }

    fun loadLibrary(ctx: Context, profileId: String): List<MetaItem> {
        val raw = prefs(ctx).getString("p_${profileId}_library", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { parseMeta(arr.getJSONObject(it)) }
        } catch (e: Exception) { emptyList() }
    }

    fun saveLibrary(ctx: Context, profileId: String, items: List<MetaItem>) {
        val arr = JSONArray()
        items.forEach { arr.put(metaToJson(it)) }
        prefs(ctx).edit().putString("p_${profileId}_library", arr.toString()).apply()
    }
}

fun metaToJson(m: MetaItem): JSONObject = JSONObject()
    .put("id", m.id).put("type", m.type).put("name", m.name)
    .put("poster", m.poster).put("background", m.background).put("logo", m.logo)
    .put("description", m.description).put("releaseInfo", m.releaseInfo)
    .put("year", m.year).put("imdbRating", m.imdbRating).put("runtime", m.runtime)
    .put("genres", JSONArray(m.genres)).put("cast", JSONArray(m.cast))
    .put("director", JSONArray(m.director)).put("quality", m.quality)

private fun jsonStringList(o: JSONObject, key: String): List<String> {
    val arr = o.optJSONArray(key) ?: return emptyList()
    return (0 until arr.length()).mapNotNull {
        val v = arr.opt(it)
        when (v) {
            is String -> v.takeIf { s -> s.isNotBlank() }
            is JSONObject -> v.optString("name").takeIf { s -> s.isNotBlank() }
            else -> null
        }
    }
}

fun parseMeta(o: JSONObject): MetaItem {
    val videosArr = o.optJSONArray("videos")
    val videos = if (videosArr == null) emptyList() else (0 until videosArr.length()).map {
        val v = videosArr.getJSONObject(it)
        Episode(
            id = v.optString("id"),
            title = v.optString("title", v.optString("name")),
            season = v.optInt("season", 1),
            episode = v.optInt("episode", v.optInt("number", it + 1)),
            thumbnail = v.optString("thumbnail"),
            overview = v.optString("overview", v.optString("description")),
            released = v.optString("released").substringBefore("T"),
            rating = v.opt("rating")?.toString()?.takeIf { it != "null" } ?: "",
            runtime = v.optString("runtime")
        )
    }.filter { it.id.isNotBlank() }
    val ratingRaw = o.opt("imdbRating")?.toString().orEmpty()
    return MetaItem(
        id = o.optString("id"),
        type = o.optString("type", "movie"),
        name = o.optString("name"),
        poster = o.optString("poster"),
        background = o.optString("background"),
        logo = o.optString("logo"),
        description = o.optString("description"),
        releaseInfo = o.optString("releaseInfo"),
        year = o.opt("year")?.toString().orEmpty(),
        imdbRating = if (ratingRaw == "null") "" else ratingRaw,
        runtime = o.optString("runtime"),
        genres = jsonStringList(o, "genres"),
        cast = jsonStringList(o, "cast"),
        director = jsonStringList(o, "director"),
        videos = videos
    )
}

// ---------- Stremio addon client ----------

object AddonClient {

    private suspend fun getJson(url: String): JSONObject? = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 12000
                readTimeout = 15000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "TLine/0.1 AndroidTV")
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode !in 200..299) return@withContext null
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
            JSONObject(text)
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun enc(s: String): String =
        URLEncoder.encode(s, "UTF-8").replace("+", "%20").replace("%3A", ":")

    /** Fetch and parse a manifest. Returns null on failure. Keeps [enabled] from caller. */
    suspend fun fetchManifest(manifestUrl: String, enabled: Boolean = true): Addon? {
        val o = getJson(manifestUrl) ?: return null
        val catalogsArr = o.optJSONArray("catalogs")
        val catalogs = if (catalogsArr == null) emptyList() else (0 until catalogsArr.length()).mapNotNull {
            val c = catalogsArr.optJSONObject(it) ?: return@mapNotNull null
            val extraArr = c.optJSONArray("extra")
            var hasSearch = false
            var hasRequired = false
            if (extraArr != null) {
                for (i in 0 until extraArr.length()) {
                    val e = extraArr.optJSONObject(i) ?: continue
                    if (e.optString("name") == "search") hasSearch = true
                    if (e.optBoolean("isRequired", false)) hasRequired = true
                }
            }
            CatalogDef(
                type = c.optString("type"),
                id = c.optString("id"),
                name = c.optString("name", c.optString("id")),
                hasSearch = hasSearch,
                hasRequiredExtra = hasRequired
            )
        }.filter { it.type.isNotBlank() && it.id.isNotBlank() }

        val resources = jsonStringList(o, "resources")
        val types = jsonStringList(o, "types")
        return Addon(
            manifestUrl = manifestUrl,
            name = o.optString("name", "إضافة"),
            enabled = enabled,
            catalogs = catalogs,
            resources = resources,
            types = types
        )
    }

    suspend fun fetchCatalog(addon: Addon, catalog: CatalogDef, search: String? = null): List<MetaItem> {
        val url = if (search.isNullOrBlank()) {
            "${addon.baseUrl}/catalog/${catalog.type}/${catalog.id}.json"
        } else {
            "${addon.baseUrl}/catalog/${catalog.type}/${catalog.id}/search=${enc(search)}.json"
        }
        val o = getJson(url) ?: return emptyList()
        val metas = o.optJSONArray("metas") ?: return emptyList()
        return (0 until metas.length()).mapNotNull {
            val m = metas.optJSONObject(it) ?: return@mapNotNull null
            parseMeta(m).takeIf { item -> item.id.isNotBlank() && item.name.isNotBlank() }
        }
    }

    suspend fun fetchMeta(addons: List<Addon>, item: MetaItem): MetaItem? {
        for (addon in addons.filter { it.enabled }) {
            if (addon.resources.isNotEmpty() && "meta" !in addon.resources) continue
            val o = getJson("${addon.baseUrl}/meta/${item.type}/${enc(item.id)}.json") ?: continue
            val metaObj = o.optJSONObject("meta") ?: continue
            val parsed = parseMeta(metaObj)
            if (parsed.id.isNotBlank()) {
                return parsed.copy(
                    poster = parsed.poster.ifBlank { item.poster },
                    background = parsed.background.ifBlank { item.background },
                    logo = parsed.logo.ifBlank { item.logo }
                )
            }
        }
        return null
    }

    suspend fun fetchStreams(addons: List<Addon>, type: String, videoId: String): List<StreamItem> {
        val result = mutableListOf<StreamItem>()
        for (addon in addons.filter { it.enabled }) {
            if (addon.resources.isNotEmpty() && "stream" !in addon.resources) continue
            val o = getJson("${addon.baseUrl}/stream/$type/${enc(videoId)}.json") ?: continue
            val arr = o.optJSONArray("streams") ?: continue
            for (i in 0 until arr.length()) {
                val s = arr.optJSONObject(i) ?: continue
                val url = s.optString("url")
                if (url.isBlank()) continue // torrent/infoHash streams are not playable directly
                val name = s.optString("name", addon.name)
                val title = s.optString("title", s.optString("description"))
                result.add(
                    StreamItem(
                        name = name,
                        title = title,
                        url = url,
                        addonName = addon.name,
                        quality = detectQuality("$name $title")
                    )
                )
            }
        }
        return result
    }

    private fun detectQuality(text: String): String {
        val t = text.lowercase()
        return when {
            "2160" in t || "4k" in t -> "4K"
            "1080" in t -> "1080p"
            "720" in t -> "720p"
            "480" in t -> "480p"
            "hdr" in t -> "HDR"
            else -> ""
        }
    }
}

// ---------- Offline fallback data (so the UI is never empty) ----------

fun fallbackRows(): List<CatalogRow> {
    val movieNames = listOf(
        "ديجر", "سبايدر-مان: يوم جديد", "الأوديسة", "فوكد إن لو",
        "إبينزر", "الجندي الشبح", "ألعاب الجوع: شروق الشمس", "حفّار",
        "الذئاب", "المدينة الصامتة", "آخر الليل", "طريق العودة",
        "الظل الطويل", "نبض المدينة", "الرحلة الأخيرة", "باب الشمس"
    )
    val seriesNames = listOf(
        "المشهد", "ليالي المدينة", "الخط الأخير", "بيت الأسرار",
        "العدّ التنازلي", "وجوه الغياب", "المنعطف", "حكايات الحي",
        "الساعة صفر", "الملف المفتوح", "أرض بعيدة", "الوعد",
        "ظلال الماضي", "النفق", "الجزيرة", "القرار"
    )
    fun make(names: List<String>, type: String): List<MetaItem> =
        names.mapIndexed { i, n ->
            MetaItem(
                id = "fallback-$type-$i",
                type = type,
                name = n,
                description = "بيانات تجريبية تظهر عند تعذّر الاتصال بالإضافات. أضف إضافة من شاشة الإضافات لعرض الكتالوجات الحقيقية.",
                releaseInfo = "${2026 - (i % 5)}",
                year = "${2026 - (i % 5)}",
                imdbRating = "%.1f".format(6.5 + (i % 20) * 0.1),
                runtime = if (type == "movie") "${1 + i % 2}h${10 + i * 3 % 50}min" else "",
                genres = listOf(if (i % 2 == 0) "دراما" else "حركة", if (i % 3 == 0) "كوميديا" else "تشويق"),
                quality = listOf("1080p", "HDR", "4K", "720p")[i % 4]
            )
        }
    return listOf(
        CatalogRow("Trending - فيلم", make(movieNames, "movie")),
        CatalogRow("Trending - مسلسل", make(seriesNames, "series"))
    )
}

fun generatedEpisodes(item: MetaItem): List<Episode> =
    (1..8).map { ep ->
        Episode(
            id = "${item.id}:1:$ep",
            title = "الحلقة $ep",
            season = 1,
            episode = ep,
            thumbnail = item.background,
            overview = "حلقة تجريبية — ستظهر الحلقات الحقيقية عند توفرها من الإضافة."
        )
    }
