package com.rupleide.netfix.core.update

import com.rupleide.netfix.core.dpibypass.launchIntentWithLeanback
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rupleide.netfix.core.debug.AppDebugManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object UpdateManager {

    private const val NETFIX_REPO = "rupleide/NetFixMobile"
    private const val SMART_TUBE_REPO = "yuliskov/SmartTube"
    private const val SMART_TUBE_FALLBACK_URL = "https://github.com/yuliskov/SmartTube/releases/download/31.94/SmartTube_stable_31.94_universal.apk"
    private const val NODPITUBE_REPO = "commensal/NoDpiTube"
    private const val NODPITUBE_FALLBACK_URL = "https://github.com/commensal/NoDpiTube/releases/download/v32.80/NoDpiTube-v32.80-universal.apk"
    private const val BROWSER_USER_AGENT = "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"

    class UpdateInfo(
        val version: String,
        val downloadUrl: String,
        val description: String
    )

    private class LatestRelease(
        val tag: String,
        val apkUrl: String,
        val description: String
    )

    suspend fun checkUpdate(context: Context): UpdateInfo? {
        return withContext(Dispatchers.IO) {
            try {
                val isNetFixApk: (String) -> Boolean = { it.endsWith(".apk") }
                val release = fetchLatestReleaseViaWeb(NETFIX_REPO, isNetFixApk)
                    ?: fetchLatestReleaseViaApi(NETFIX_REPO, isNetFixApk)
                    ?: return@withContext null

                val currentVersion = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"

                if (isNewerVersion(currentVersion, release.tag)) {
                    UpdateInfo(release.tag, release.apkUrl, release.description)
                } else {
                    forgetDownload(context, UPDATE_FILE)
                    null
                }
            } catch (e: Exception) {
                null
            }
        }
    }

    private fun fetchLatestReleaseViaWeb(repo: String, isWantedApk: (String) -> Boolean): LatestRelease? {
        return try {
            val tag = resolveLatestTag(repo) ?: return null
            val assetsHtml = readText(
                "https://github.com/$repo/releases/expanded_assets/$tag",
                BROWSER_USER_AGENT
            ) ?: return null
            val apkPaths = Regex("""href="(/[^"]+/releases/download/[^"]+\.apk)"""", RegexOption.IGNORE_CASE)
                .findAll(assetsHtml)
                .map { it.groupValues[1] }
                .toList()
            val apkPath = apkPaths.firstOrNull { isWantedApk(it.substringAfterLast('/')) } ?: return null
            LatestRelease(tag, "https://github.com$apkPath", "")
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveLatestTag(repo: String): String? {
        val latestUrl = "https://github.com/$repo/releases/latest"
        for (method in listOf("HEAD", "GET")) {
            val connection = URL(latestUrl).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = method
                connection.instanceFollowRedirects = false
                connection.setRequestProperty("User-Agent", BROWSER_USER_AGENT)
                connection.connectTimeout = 8000
                connection.readTimeout = 8000
                val location = connection.getHeaderField("Location") ?: continue
                val tagMarker = "/tag/"
                val tagStart = location.lastIndexOf(tagMarker)
                if (tagStart >= 0) {
                    val tag = location.substring(tagStart + tagMarker.length).trim().trimEnd('/')
                    if (tag.isNotEmpty()) return Uri.decode(tag)
                }
            } catch (_: Exception) {
            } finally {
                connection.disconnect()
            }
        }
        return null
    }

    private fun fetchLatestReleaseViaApi(repo: String, isWantedApk: (String) -> Boolean): LatestRelease? {
        return try {
            val connection = URL("https://api.github.com/repos/$repo/releases/latest").openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/vnd.github.v3+json")
            connection.setRequestProperty("User-Agent", "NetFixMobile")
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            if (connection.responseCode != 200) return null

            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(response)
            val tagName = json.optString("tag_name", "")
            val body = json.optString("body", "")
            val assets = json.optJSONArray("assets") ?: return null

            var downloadUrl = ""
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (isWantedApk(asset.optString("name", ""))) {
                    downloadUrl = asset.optString("browser_download_url", "")
                    break
                }
            }

            if (tagName.isEmpty() || downloadUrl.isEmpty()) null else LatestRelease(tagName, downloadUrl, body)
        } catch (_: Exception) {
            null
        }
    }

    private fun readText(url: String, userAgent: String): String? {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.setRequestProperty("User-Agent", userAgent)
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            if (connection.responseCode != 200) null
            else connection.inputStream.bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun isNewerVersion(current: String, latest: String): Boolean {
        val currentClean = current.replace("v", "").split(".")
        val latestClean = latest.replace("v", "").split(".")
        val maxLength = maxOf(currentClean.size, latestClean.size)
        for (i in 0 until maxLength) {
            val currVal = currentClean.getOrNull(i)?.toIntOrNull() ?: 0
            val lateVal = latestClean.getOrNull(i)?.toIntOrNull() ?: 0
            if (lateVal > currVal) return true
            if (currVal > lateVal) return false
        }
        return false
    }

    suspend fun getSmartTubeLatestUrl(): String {
        return withContext(Dispatchers.IO) {
            val isUniversalStableApk: (String) -> Boolean = { it.contains("_stable_") && it.endsWith("_universal.apk") }
            val release = fetchLatestReleaseViaWeb(SMART_TUBE_REPO, isUniversalStableApk)
                ?: fetchLatestReleaseViaApi(SMART_TUBE_REPO, isUniversalStableApk)
            release?.apkUrl ?: SMART_TUBE_FALLBACK_URL
        }
    }

    suspend fun getNoDpiTubeLatestUrl(): String {
        return withContext(Dispatchers.IO) {
            val isUniversalApk: (String) -> Boolean = { it.contains("NoDpiTube") && it.endsWith("-universal.apk") }
            val release = fetchLatestReleaseViaWeb(NODPITUBE_REPO, isUniversalApk)
                ?: fetchLatestReleaseViaApi(NODPITUBE_REPO, isUniversalApk)
            release?.apkUrl ?: NODPITUBE_FALLBACK_URL
        }
    }

    private const val APK_MIME = "application/vnd.android.package-archive"
    private const val DOWNLOAD_ID_PREFIX = "apk_download_id_"
    private const val DOWNLOAD_URL_PREFIX = "apk_download_url_"
    private const val DOWNLOAD_NAME_PREFIX = "apk_download_name_"
    const val UPDATE_FILE = "update.apk"

    var updateProblem by mutableStateOf<UpdateFileProblem?>(null)

    val backgroundScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Main)
    private val downloadLocks = java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.sync.Mutex>()
    private const val STALL_TIMEOUT_MS = 45_000L

    private fun stallText(state: DownloadState): String = when (state.reason) {
        DownloadManager.PAUSED_WAITING_FOR_NETWORK -> "Нет сети. Загрузка продолжится сама, когда сеть появится"
        DownloadManager.PAUSED_QUEUED_FOR_WIFI -> "Загрузка ждёт Wi-Fi. Подключитесь к Wi-Fi или попробуйте снова"
        DownloadManager.PAUSED_WAITING_TO_RETRY -> "Связь оборвалась, загрузчик повторит сам. Нажмите кнопку ещё раз позже"
        else -> "Загрузка зависла. Проверьте интернет и нажмите кнопку ещё раз"
    }

    private fun openInBrowser(context: Context, url: String): Boolean = runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess

    fun downloadLaterInBackground(context: Context, appName: String, fileName: String, latestUrl: suspend () -> String) {
        val app = context.applicationContext
        backgroundScope.launch {
            val url = runCatching { latestUrl() }.getOrNull() ?: return@launch
            runCatching {
                downloadAndInstallApk(app, url, fileName, onProgress = {}, onError = {}, openWhenDone = false)
            }
            val ready = withContext(Dispatchers.IO) { runCatching { isApkReady(app, fileName, url) }.getOrDefault(false) }
            if (ready) {
                com.rupleide.netfix.data.appBannerGlobal = com.rupleide.netfix.data.AppBanner(
                    "$appName скачан",
                    "Установите его кнопкой $appName на главном экране NetFix",
                    8000L
                )
            }
        }
    }

    suspend fun downloadAndInstallApk(
        context: Context,
        downloadUrl: String,
        fileName: String,
        onProgress: (Float) -> Unit,
        onError: (String) -> Unit,
        openWhenDone: Boolean = true
    ) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(app.packageName + "_preferences", Context.MODE_PRIVATE)
        val shownName = apkNameFromUrl(downloadUrl) ?: ("NetFix-" + fileName)
        withContext(Dispatchers.IO) {
            try {
                if (fileName == UPDATE_FILE) withContext(Dispatchers.Main) { updateProblem = null }
                val manager = app.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                if (manager == null) {
                    withContext(Dispatchers.Main) {
                        onError("Загрузчик Android недоступен")
                        openInBrowser(app, downloadUrl)
                    }
                    return@withContext
                }
                val lock = downloadLocks.getOrPut(fileName) { kotlinx.coroutines.sync.Mutex() }
                val previousId = prefs.getLong(DOWNLOAD_ID_PREFIX + fileName, -1L)
                val previous = if (prefs.getString(DOWNLOAD_URL_PREFIX + fileName, null) == downloadUrl) {
                    queryDownload(manager, previousId)
                } else null
                if (previous?.status == DownloadManager.STATUS_SUCCESSFUL && fileStillThere(manager, previousId)) {
                    if (rejectBadFile(app, manager, previousId, fileName, onError)) return@withContext
                    withContext(Dispatchers.Main) {
                        onProgress(1f)
                        if (openWhenDone) openDownloadsToInstall(app, previous.localName ?: shownName, downloadUrl, alreadyDownloaded = true)
                    }
                    return@withContext
                }
                val id = lock.withLock {
                    val current = if (prefs.getString(DOWNLOAD_URL_PREFIX + fileName, null) == downloadUrl) {
                        prefs.getLong(DOWNLOAD_ID_PREFIX + fileName, -1L).takeIf { queryDownload(manager, it)?.status in ACTIVE_STATUSES }
                    } else null
                    current ?: run {
                    val previousId = prefs.getLong(DOWNLOAD_ID_PREFIX + fileName, -1L)
                    if (previousId >= 0) runCatching { manager.remove(previousId) }
                    prefs.getString(DOWNLOAD_NAME_PREFIX + fileName, null)?.let { deleteOwnCopies(app, it) }
                    deleteOwnCopies(app, "NetFix-" + fileName)
                    deleteOwnCopies(app, shownName)
                    val request = DownloadManager.Request(Uri.parse(downloadUrl))
                        .setTitle(shownName)
                        .setDescription(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "Нажмите, чтобы установить" else "Установите через файловый менеджер")
                        .setMimeType(APK_MIME)
                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, shownName)
                    } else {
                        request.setDestinationInExternalFilesDir(app, Environment.DIRECTORY_DOWNLOADS, shownName)
                    }
                    manager.enqueue(request).also {
                        prefs.edit()
                            .putLong(DOWNLOAD_ID_PREFIX + fileName, it)
                            .putString(DOWNLOAD_URL_PREFIX + fileName, downloadUrl)
                            .putString(DOWNLOAD_NAME_PREFIX + fileName, shownName)
                            .commit()
                    }
                    }
                }
                if (id < 0) {
                    withContext(Dispatchers.Main) {
                        onError("Загрузчик Android не принял файл")
                        openInBrowser(app, downloadUrl)
                    }
                    return@withContext
                }

                var lastDone = -1L
                var stalledSince = System.currentTimeMillis()
                while (true) {
                    delay(200)
                    val state = queryDownload(manager, id)
                    if (state == null) {
                        withContext(Dispatchers.Main) { onError("Загрузка отменена. Попробуйте снова") }
                        return@withContext
                    }
                    if (state.total > 0) {
                        val progress = state.done.toFloat() / state.total.toFloat()
                        withContext(Dispatchers.Main) { onProgress(progress) }
                    }
                    if (state.done != lastDone) {
                        lastDone = state.done
                        stalledSince = System.currentTimeMillis()
                    } else if (state.status != DownloadManager.STATUS_SUCCESSFUL &&
                        System.currentTimeMillis() - stalledSince > STALL_TIMEOUT_MS
                    ) {
                        withContext(Dispatchers.Main) { onError(stallText(state)) }
                        return@withContext
                    }
                    when (state.status) {
                        DownloadManager.STATUS_SUCCESSFUL -> {
                            withContext(Dispatchers.Main) { onProgress(1f) }
                            if (rejectBadFile(app, manager, id, fileName, onError)) return@withContext
                            if (openWhenDone) {
                                delay(500)
                                withContext(Dispatchers.Main) {
                                    openDownloadsToInstall(app, state.localName ?: shownName, downloadUrl, alreadyDownloaded = false)
                                }
                            }
                            return@withContext
                        }
                        DownloadManager.STATUS_FAILED -> {
                            withContext(Dispatchers.Main) { onError(failureText(state.reason)) }
                            return@withContext
                        }
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onError(e.message ?: "Не удалось скачать")
                }
            }
        }
    }

    private suspend fun rejectBadFile(
        context: Context,
        manager: DownloadManager,
        id: Long,
        fileName: String,
        onError: (String) -> Unit
    ): Boolean {
        val problem = inspectDownload(context, manager, id, fileName) ?: return false
        AppDebugManager.log("Скачанный файл $fileName не подходит: ${problem.name}")
        if (problem.damaged) forgetDownload(context, fileName)
        withContext(Dispatchers.Main) {
            onError(problem.message)
            if (fileName == UPDATE_FILE) updateProblem = problem
        }
        return true
    }

    private fun inspectDownload(context: Context, manager: DownloadManager, id: Long, fileName: String): UpdateFileProblem? {
        var copy: File? = null
        return try {
            val target = File.createTempFile("apk_check", ".apk", context.cacheDir)
            copy = target
            ParcelFileDescriptor.AutoCloseInputStream(manager.openDownloadedFile(id)).use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            UpdateFileCheck.inspect(context, target, queryDownload(manager, id)?.total ?: -1L, compareWithInstalled = fileName == UPDATE_FILE)
        } catch (e: Exception) {
            AppDebugManager.log("Не удалось проверить скачанный файл $fileName: ${e.message}")
            null
        } finally {
            copy?.delete()
        }
    }

    private class DownloadState(val status: Int, val done: Long, val total: Long, val reason: Int, val localName: String?)

    private fun deleteOwnCopies(context: Context, shownName: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val base = shownName.removeSuffix(".apk")
        val resolver = context.contentResolver
        val collection = android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI
        runCatching {
            resolver.query(
                collection,
                arrayOf(android.provider.MediaStore.MediaColumns._ID, android.provider.MediaStore.MediaColumns.DISPLAY_NAME),
                "${android.provider.MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?",
                arrayOf("$base%.apk"),
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(1) ?: continue
                    if (name != shownName && !Regex(Regex.escape(base) + "-\\d+\\.apk").matches(name)) continue
                    val uri = android.content.ContentUris.withAppendedId(collection, cursor.getLong(0))
                    runCatching { resolver.delete(uri, null, null) }
                }
            }
        }
    }

    private val ACTIVE_STATUSES = setOf(DownloadManager.STATUS_PENDING, DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PAUSED)

    private val TV_FILE_MANAGERS = listOf(
        "com.lonelycatgames.Xplore",
        "com.cxinventor.file.explorer",
        "com.mobisystems.fileman",
        "com.marginsite.filemanager",
        "com.mixplorer",
        "com.mixplorer.silver",
        "nextapp.fx",
        "com.ghisler.android.TotalCommander",
        "com.alphainventor.filemanager",
        "pl.solidexplorer2",
        "com.estrongs.android.pop",
        "com.google.android.apps.nbu.files",
        "com.xiaomi.mitv.mediaexplorer",
        "com.droidlogic.FileBrower",
        "com.droidlogic.FileBrowser"
    )

    private fun downloadFolderText(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "папке Download" else "папке Android/data/com.rupleide.netfix/files/Download"

    private fun failureText(reason: Int): String = when (reason) {
        DownloadManager.ERROR_INSUFFICIENT_SPACE -> "Мало места на устройстве. Освободите место и попробуйте снова"
        DownloadManager.ERROR_HTTP_DATA_ERROR, DownloadManager.ERROR_CANNOT_RESUME -> "Оборвалась связь. Попробуйте снова"
        DownloadManager.ERROR_DEVICE_NOT_FOUND -> "Нет доступа к памяти устройства"
        DownloadManager.ERROR_FILE_ALREADY_EXISTS -> "Файл уже есть в загрузках. Удалите его и попробуйте снова"
        else -> "Не удалось скачать (код $reason)"
    }

    private fun queryDownload(manager: DownloadManager, id: Long): DownloadState? {
        if (id < 0) return null
        return runCatching {
            manager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                DownloadState(
                    status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),
                    done = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                    total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)),
                    reason = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)),
                    localName = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
                        ?.let { Uri.parse(it).lastPathSegment }
                        ?.substringAfterLast('/')
                        ?.takeIf { it.endsWith(".apk") }
                )
            }
        }.getOrNull()
    }

    private fun fileStillThere(manager: DownloadManager, id: Long): Boolean =
        runCatching { manager.openDownloadedFile(id).use { it.statSize > 0 } }.getOrDefault(false)

    fun isApkReady(context: Context, fileName: String, downloadUrl: String): Boolean {
        val prefs = context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE)
        if (prefs.getString(DOWNLOAD_URL_PREFIX + fileName, null) != downloadUrl) return false
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val id = prefs.getLong(DOWNLOAD_ID_PREFIX + fileName, -1L)
        return queryDownload(manager, id)?.status == DownloadManager.STATUS_SUCCESSFUL && fileStillThere(manager, id)
    }

    fun forgetDownload(context: Context, fileName: String) {
        val prefs = context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE)
        val id = prefs.getLong(DOWNLOAD_ID_PREFIX + fileName, -1L)
        if (id < 0) return
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        runCatching { manager.remove(id) }
        prefs.getString(DOWNLOAD_NAME_PREFIX + fileName, null)?.let { deleteOwnCopies(context, it) }
        prefs.edit()
            .remove(DOWNLOAD_ID_PREFIX + fileName)
            .remove(DOWNLOAD_URL_PREFIX + fileName)
            .remove(DOWNLOAD_NAME_PREFIX + fileName)
            .apply()
    }

    private val apkNamePattern = Regex("[A-Za-z0-9._-]{1,100}\\.apk")

    fun apkNameFromUrl(url: String): String? =
        runCatching { Uri.decode(Uri.parse(url).lastPathSegment.orEmpty()) }.getOrNull()
            ?.takeIf { apkNamePattern.matches(it) }

    private class InstallRoute(val intent: Intent, val hint: String)

    private suspend fun openDownloadsToInstall(context: Context, fileName: String, downloadUrl: String, alreadyDownloaded: Boolean) {
        val pm = context.packageManager
        val isTv = pm.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)
        val legacy = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
        val folder = downloadFolderText().removePrefix("папке ")
        val routes = mutableListOf<InstallRoute>()
        if (isTv || legacy) {
            TV_FILE_MANAGERS.forEach { packageName ->
                val launch = pm.launchIntentWithLeanback(packageName) ?: return@forEach
                val name = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString() }.getOrNull() ?: "проводник"
                routes += InstallRoute(launch, "Откроется $name. Зайдите в $folder и нажмите на $fileName")
            }
        }
        if (legacy) {
            val browser = Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl))
            if (browser.resolveActivity(pm) != null) {
                routes += InstallRoute(browser, "Откроется браузер. Он скачает файл и предложит установить")
            }
        }
        val downloads = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)
        if (downloads.resolveActivity(pm) != null) {
            routes += InstallRoute(downloads, "Нажмите на $fileName, чтобы установить")
        }
        val title = if (alreadyDownloaded) "Файл уже скачан" else "Файл скачан"
        val manualText = "$fileName лежит в ${downloadFolderText()}. Откройте его файловым менеджером, чтобы установить"
        if (routes.isEmpty()) {
            com.rupleide.netfix.data.appBannerGlobal = com.rupleide.netfix.data.AppBanner(title, manualText, 15000L)
            return
        }
        if (isTv) {
            com.rupleide.netfix.data.appBannerGlobal = com.rupleide.netfix.data.AppBanner(title, routes.first().hint, 5000L)
            delay(4000)
        }
        val opened = routes.firstOrNull { route ->
            runCatching { context.startActivity(route.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        }
        if (opened != null) {
            android.widget.Toast.makeText(context, opened.hint, android.widget.Toast.LENGTH_LONG).show()
        } else {
            com.rupleide.netfix.data.appBannerGlobal = com.rupleide.netfix.data.AppBanner(title, manualText, 15000L)
        }
    }

    fun isAutoUpdateEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE)
        return prefs.getBoolean("auto_update_enabled", true)
    }

    fun setAutoUpdateEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("auto_update_enabled", enabled).apply()
    }

    fun isSmartTubeInstalled(context: Context): Boolean {
        val pm = context.packageManager
        return try {
            pm.getPackageInfo("org.smarttube.stable", 0)
            true
        } catch (e: Exception) {
            try {
                pm.getPackageInfo("org.smarttube.beta", 0)
                true
            } catch (e2: Exception) {
                false
            }
        }
    }

    fun openSmartTube(context: Context) {
        val pm = context.packageManager
        val intent = pm.launchIntentWithLeanback("org.smarttube.stable")
            ?: pm.launchIntentWithLeanback("org.smarttube.beta")
        if (intent != null) {
            try { context.startActivity(intent) } catch (_: Exception) {}
        }
    }
}
