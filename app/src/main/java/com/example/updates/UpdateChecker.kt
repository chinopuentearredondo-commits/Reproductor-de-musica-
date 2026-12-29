package com.example.updates

import android.content.Context
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val notes: String,
    val releaseUrl: String,
    val publishedAt: String? = null,
)

sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data object UpToDate : UpdateStatus
    data class UpdateAvailable(val info: UpdateInfo) : UpdateStatus
    data class Error(val message: String) : UpdateStatus
}

data class UpdateUiState(
    val installedVersionName: String = BuildConfig.VERSION_NAME,
    val installedVersionCode: Int = BuildConfig.VERSION_CODE,
    val githubRepo: String = BuildConfig.GITHUB_REPO.ifBlank { UpdateChecker.DEFAULT_GITHUB_REPO },
    val autoCheckEnabled: Boolean = true,
    val lastCheckMs: Long = 0L,
    val status: UpdateStatus = UpdateStatus.Idle,
    val releasesHistory: List<UpdateInfo> = emptyList(),
    val isLoadingHistory: Boolean = false,
    val historyFromCache: Boolean = false,
    val historyError: String? = null,
)

class UpdateRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadGithubRepo(): String {
        val saved = prefs.getString(KEY_GITHUB_REPO, null)?.trim()
        if (!saved.isNullOrBlank()) return saved
        return BuildConfig.GITHUB_REPO.trim().ifBlank { UpdateChecker.DEFAULT_GITHUB_REPO }
    }

    fun saveGithubRepo(repo: String) {
        prefs.edit().putString(KEY_GITHUB_REPO, repo.trim()).apply()
    }

    fun loadAutoCheckEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_CHECK, true)

    fun saveAutoCheckEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_CHECK, enabled).apply()
    }

    fun loadLastCheckMs(): Long = prefs.getLong(KEY_LAST_CHECK_MS, 0L)

    fun saveLastResult(info: UpdateInfo?, checkedAtMs: Long) {
        val editor = prefs.edit().putLong(KEY_LAST_CHECK_MS, checkedAtMs)
        if (info != null) {
            editor
                .putString(KEY_CACHED_TAG, info.tagName)
                .putString(KEY_CACHED_VERSION, info.versionName)
                .putString(KEY_CACHED_TITLE, info.title)
                .putString(KEY_CACHED_NOTES, info.notes)
                .putString(KEY_CACHED_URL, info.releaseUrl)
                .putString(KEY_CACHED_DATE, info.publishedAt.orEmpty())
        } else {
            editor
                .remove(KEY_CACHED_TAG)
                .remove(KEY_CACHED_VERSION)
                .remove(KEY_CACHED_TITLE)
                .remove(KEY_CACHED_NOTES)
                .remove(KEY_CACHED_URL)
                .remove(KEY_CACHED_DATE)
        }
        editor.apply()
    }

    fun loadCachedRelease(): UpdateInfo? {
        val tag = prefs.getString(KEY_CACHED_TAG, null)?.takeIf { it.isNotBlank() } ?: return null
        val url = prefs.getString(KEY_CACHED_URL, null)?.takeIf { UpdateChecker.isSafeGitHubUrl(it) } ?: return null
        val version = prefs.getString(KEY_CACHED_VERSION, null).orEmpty().ifBlank { UpdateChecker.normalizeVersion(tag) }
        val title = prefs.getString(KEY_CACHED_TITLE, null).orEmpty().ifBlank { "Music 3000 $tag" }
        val notes = prefs.getString(KEY_CACHED_NOTES, null).orEmpty()
        val date = prefs.getString(KEY_CACHED_DATE, null)?.takeIf { it.isNotBlank() }
        return UpdateInfo(
            tagName = tag,
            versionName = version,
            title = title,
            notes = notes,
            releaseUrl = url,
            publishedAt = date,
        )
    }

    fun saveReleasesHistory(releases: List<UpdateInfo>) {
        val arr = JSONArray()
        for (item in releases.take(MAX_CACHED_RELEASES)) {
            val obj = JSONObject().apply {
                put("tag", item.tagName)
                put("version", item.versionName)
                put("title", item.title)
                put("notes", item.notes)
                put("url", item.releaseUrl)
                put("date", item.publishedAt.orEmpty())
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_CACHED_HISTORY_JSON, arr.toString()).apply()
    }

    fun loadCachedReleasesHistory(): List<UpdateInfo> {
        val raw = prefs.getString(KEY_CACHED_HISTORY_JSON, null)?.takeIf { it.isNotBlank() }
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val result = ArrayList<UpdateInfo>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val tag = obj.optString("tag").takeIf { it.isNotBlank() } ?: continue
                val url = obj.optString("url").takeIf { UpdateChecker.isSafeGitHubUrl(it) } ?: continue
                val version = obj.optString("version").ifBlank { UpdateChecker.normalizeVersion(tag) }
                val title = obj.optString("title").ifBlank { "Music 3000 $tag" }
                val notes = obj.optString("notes").orEmpty()
                val date = obj.optString("date").takeIf { it.isNotBlank() }
                result.add(
                    UpdateInfo(
                        tagName = tag,
                        versionName = version,
                        title = title,
                        notes = notes,
                        releaseUrl = url,
                        publishedAt = date,
                    ),
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    fun clearCachedReleasesHistory() {
        prefs.edit().remove(KEY_CACHED_HISTORY_JSON).apply()
    }

    companion object {
        private const val PREFS_NAME = "sonora_update_prefs"
        private const val KEY_GITHUB_REPO = "github_repo"
        private const val KEY_AUTO_CHECK = "auto_check_enabled"
        private const val KEY_LAST_CHECK_MS = "last_check_ms"
        private const val KEY_CACHED_TAG = "cached_tag"
        private const val KEY_CACHED_VERSION = "cached_version"
        private const val KEY_CACHED_TITLE = "cached_title"
        private const val KEY_CACHED_NOTES = "cached_notes"
        private const val KEY_CACHED_URL = "cached_url"
        private const val KEY_CACHED_DATE = "cached_date"
        private const val KEY_CACHED_HISTORY_JSON = "cached_releases_history_json"
        private const val MAX_CACHED_RELEASES = 25
    }
}

sealed class UpdateCheckResult {
    data class Success(val info: UpdateInfo) : UpdateCheckResult()
    data class Failure(val message: String) : UpdateCheckResult()
}

sealed class UpdateHistoryResult {
    data class Success(val releases: List<UpdateInfo>) : UpdateHistoryResult()
    data class Failure(val message: String) : UpdateHistoryResult()
}

object UpdateChecker {

    const val DEFAULT_GITHUB_REPO = "chinopuentearredondo-commits/Reproductor-de-musica-"
    private val REPO_REGEX = Regex("""^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$""")
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 10_000

    fun isValidGithubRepo(raw: String): Boolean = REPO_REGEX.matches(raw.trim())

    fun cleanRepoInput(raw: String): String {
        val trimmed = raw.trim()
        val withoutHost = trimmed
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .trim('/')
        val parts = withoutHost.split('/')
        return if (parts.size >= 2) "${parts[0]}/${parts[1].removeSuffix(".git")}" else withoutHost
    }

    fun isSafeGitHubUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return url.startsWith("https://github.com/", ignoreCase = true)
    }

    fun normalizeVersion(tag: String): String {
        return tag.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()
    }

    /**
     * Returns > 0 if [remoteTag] is newer than [currentVersion], 0 if equal, < 0 if older.
     */
    fun compareVersions(remoteTag: String, currentVersion: String): Int {
        val remoteParts = normalizeVersion(remoteTag)
            .split('.')
            .mapNotNull { it.toIntOrNull() }
        val currentParts = normalizeVersion(currentVersion)
            .split('.')
            .mapNotNull { it.toIntOrNull() }
        if (remoteParts.isEmpty() || currentParts.isEmpty()) return 0
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r.compareTo(c)
        }
        return 0
    }

    private fun parseReleaseObject(json: JSONObject, repo: String): UpdateInfo? {
        if (json.optBoolean("draft", false)) return null
        val tag = json.optString("tag_name").takeIf { it.isNotBlank() } ?: return null
        val htmlUrl = json.optString("html_url")
            .takeIf { isSafeGitHubUrl(it) }
            ?: "https://github.com/$repo/releases"
        val title = json.optString("name").ifBlank { "Music 3000 $tag" }
        val notes = json.optString("body").trim().take(2000)
        val publishedAt = json.optString("published_at").takeIf { it.isNotBlank() }?.take(10)
        return UpdateInfo(
            tagName = tag,
            versionName = normalizeVersion(tag),
            title = title,
            notes = notes,
            releaseUrl = htmlUrl,
            publishedAt = publishedAt,
        )
    }

    suspend fun fetchLatestRelease(repoRaw: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        val repo = cleanRepoInput(repoRaw)
        if (!isValidGithubRepo(repo)) {
            return@withContext UpdateCheckResult.Failure(
                "Escribe el repositorio con formato usuario/repositorio.",
            )
        }
        var conn: HttpURLConnection? = null
        try {
            val endpoint = "https://api.github.com/repos/$repo/releases/latest"
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Music3000-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
            }.orEmpty()
            if (code == 404) {
                return@withContext UpdateCheckResult.Failure(
                    "No se encontró un Release publicado en $repo.",
                )
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Failure(
                    "GitHub respondió con error ($code). Intenta más tarde.",
                )
            }
            val json = JSONObject(body)
            val parsed = parseReleaseObject(json, repo)
                ?: return@withContext UpdateCheckResult.Failure("El último lanzamiento no tiene etiqueta de versión.")
            UpdateCheckResult.Success(parsed)
        } catch (_: Exception) {
            UpdateCheckResult.Failure("No se pudo conectar con GitHub. Revisa tu conexión a internet.")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun fetchReleasesHistory(repoRaw: String, perPage: Int = 15): UpdateHistoryResult = withContext(Dispatchers.IO) {
        val repo = cleanRepoInput(repoRaw)
        if (!isValidGithubRepo(repo)) {
            return@withContext UpdateHistoryResult.Failure(
                "Configura un repositorio válido (usuario/repositorio).",
            )
        }
        var conn: HttpURLConnection? = null
        try {
            val safeLimit = perPage.coerceIn(1, 25)
            val endpoint = "https://api.github.com/repos/$repo/releases?per_page=$safeLimit"
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Music3000-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
            }.orEmpty()
            if (code == 404) {
                return@withContext UpdateHistoryResult.Failure(
                    "No se encontró historial de lanzamientos en $repo.",
                )
            }
            if (code !in 200..299) {
                return@withContext UpdateHistoryResult.Failure(
                    "No se pudo cargar el historial ($code).",
                )
            }
            val arr = JSONArray(body)
            val list = ArrayList<UpdateInfo>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                parseReleaseObject(obj, repo)?.let { list.add(it) }
            }
            UpdateHistoryResult.Success(list)
        } catch (_: Exception) {
            UpdateHistoryResult.Failure("Sin conexión. Mostrando cambios guardados en el dispositivo.")
        } finally {
            conn?.disconnect()
        }
    }
}
