package com.aghabanafshi.vertube

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class VideoCreator(val id: String, val name: String, val avatar: String)
data class VideoItem(
    val id: String,
    val title: String,
    val description: String,
    val thumbnail: String,
    val videoUrl: String,
    val categoryId: String,
    val creator: VideoCreator,
    val duration: Long,
    val views: Long,
    val publishedAt: String,
    val isFeatured: Boolean,
    val isShort: Boolean,
    val visibility: String,
    val tags: List<String>
)
data class VideoCategory(val id: String, val title: String, val order: Int)
data class VideoCatalog(val lastUpdated: String, val categories: List<VideoCategory>, val videos: List<VideoItem>)
data class CatalogState(
    val catalog: VideoCatalog = VideoCatalog("", emptyList(), emptyList()),
    val isLoading: Boolean = true,
    val isOffline: Boolean = false,
    val error: String? = null
)

class VideoRepository(context: Context) {
    private val preferences = context.getSharedPreferences("vertube_catalog_cache", Context.MODE_PRIVATE)

    suspend fun loadCatalog(): Pair<VideoCatalog, Boolean> = withContext(Dispatchers.IO) {
        try {
            val connection = (URL(CATALOG_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 12000
                readTimeout = 15000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-cache")
            }
            val body = try {
                if (connection.responseCode !in 200..299) throw IllegalStateException("HTTP \${connection.responseCode}")
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } finally {
                connection.disconnect()
            }
            val catalog = parseCatalog(body)
            preferences.edit().putString("catalog_json", body).apply()
            catalog to false
        } catch (networkError: Exception) {
            val cached = preferences.getString("catalog_json", null)
                ?: throw IllegalStateException("اتصال برقرار نشد و محتوای ذخیره‌شده‌ای وجود ندارد.")
            parseCatalog(cached) to true
        }
    }

    private fun parseCatalog(source: String): VideoCatalog {
        val root = JSONObject(source)
        val categoryArray = root.optJSONArray("categories") ?: JSONArray()
        val categories = buildList {
            for (index in 0 until categoryArray.length()) {
                val item = categoryArray.optJSONObject(index) ?: continue
                val id = item.optString("id")
                val title = item.optString("title")
                if (id.isNotBlank() && title.isNotBlank()) add(VideoCategory(id, title, item.optInt("order", index)))
            }
        }.sortedBy { it.order }

        val videoArray = root.optJSONArray("videos") ?: JSONArray()
        val videos = buildList {
            for (index in 0 until videoArray.length()) {
                val item = videoArray.optJSONObject(index) ?: continue
                if (item.optString("visibility", "public") != "public") continue
                val id = item.optString("id")
                val title = item.optString("title")
                val videoUrl = item.optString("videoUrl")
                if (id.isBlank() || title.isBlank() || !videoUrl.startsWith("https://")) continue
                val creatorJson = item.optJSONObject("creator") ?: JSONObject()
                val tagsJson = item.optJSONArray("tags") ?: JSONArray()
                val tags = buildList {
                    for (tagIndex in 0 until tagsJson.length()) {
                        val tag = tagsJson.optString(tagIndex)
                        if (tag.isNotBlank()) add(tag)
                    }
                }
                add(
                    VideoItem(
                        id, title, item.optString("description"), item.optString("thumbnail"),
                        videoUrl, item.optString("categoryId"),
                        VideoCreator(
                            creatorJson.optString("id"),
                            creatorJson.optString("name", "سازنده نامشخص"),
                            creatorJson.optString("avatar")
                        ),
                        item.optLong("duration"), item.optLong("views"),
                        item.optString("publishedAt"), item.optBoolean("isFeatured"),
                        item.optBoolean("isShort"), item.optString("visibility", "public"), tags
                    )
                )
            }
        }
        return VideoCatalog(root.optString("lastUpdated"), categories, videos)
    }

    companion object {
        const val CATALOG_URL = "https://dl-360.s3.ir-central1.arvanstorage.ir/latest.json?versionId="
    }
}

class VideoViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = VideoRepository(application)
    private val mutableState = MutableStateFlow(CatalogState())
    val state: StateFlow<CatalogState> = mutableState.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(isLoading = true, error = null)
            try {
                val (catalog, offline) = repository.loadCatalog()
                mutableState.value = CatalogState(catalog, false, offline)
            } catch (error: Exception) {
                mutableState.value = mutableState.value.copy(
                    isLoading = false,
                    error = error.message ?: "دریافت ویدیوها ناموفق بود."
                )
            }
        }
    }
}