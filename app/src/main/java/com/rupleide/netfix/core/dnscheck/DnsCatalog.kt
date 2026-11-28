package com.rupleide.netfix.core.dnscheck

import android.content.Context
import com.rupleide.netfix.core.compat.CompatFeature
import com.rupleide.netfix.core.compat.CompatibilityManager
import com.rupleide.netfix.core.debug.AppDebugManager as Log
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

data class DnsCatalogContent(val revision: Int, val presets: List<TunnelDnsPreset>)

object DnsCatalog {
    private const val TAG = "DnsCatalog"
    const val SCHEMA = 1
    const val PUBLIC_KEY = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE7Svi6r+f641Vxy90bbwg5+lseukwB0SmFXJ21UOFT0lhyc+3NaWXn6GBRYOLYe+Sq/XstSAxA0wYkeCYe3YMTQ=="
    val SOURCES = listOf(
        "https://cdn.jsdelivr.net/gh/rupleide/NetFixMobile@main/dns-presets.json",
        "https://raw.githubusercontent.com/rupleide/NetFixMobile/main/dns-presets.json"
    )
    private const val PREFS = "dns_catalog"
    private const val KEY_ENVELOPE = "envelope"
    private const val KEY_REVISION = "revision"
    private const val KEY_CHECKED_AT = "checked_at"
    private const val KEY_UPDATED_AT = "updated_at"
    private const val CHECK_EVERY_MS = 24L * 60 * 60 * 1000
    private const val TIMEOUT_MS = 8_000
    private const val MAX_BYTES = 65_536
    private const val MAX_PRESETS = 30
    private val hostname = Regex("""^(?=.{4,253}$)([a-zA-Z0-9-]{1,63}\.)+[a-zA-Z]{2,63}$""")

    val builtIn = listOf(
        TunnelDnsPreset("WLRus", "dns.wlrus.cfd", ai = true),
        TunnelDnsPreset("Bezmezhau", "dns.bezmezhau.com", ai = true),
        TunnelDnsPreset("Comss", "dns.comss.one", ai = true),
        TunnelDnsPreset("GeoHide", "dns.geohide.ru", ai = true),
        TunnelDnsPreset("Dagami", "dns.dagami.ru", ai = true),
        TunnelDnsPreset("Quad9 9.9.9.9", "9.9.9.9"),
        TunnelDnsPreset("Яндекс 77.88.8.8", "77.88.8.8")
    )

    @Volatile private var appContext: Context? = null
    @Volatile private var remote: DnsCatalogContent? = null

    val presets: List<TunnelDnsPreset>
        get() {
            val context = appContext ?: return builtIn
            if (!CompatibilityManager.availableInBehavior(prefsOf(context), CompatFeature.DnsCatalogRemote)) return builtIn
            return remote?.presets ?: builtIn
        }

    val revision: Int get() = remote?.revision ?: 0

    fun updatedAt(context: Context): Long = store(context.applicationContext).getLong(KEY_UPDATED_AT, 0L)

    private fun prefsOf(context: Context) = context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE)

    private fun store(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(context: Context) {
        val app = context.applicationContext
        appContext = app
        val envelope = store(app).getString(KEY_ENVELOPE, null) ?: return
        remote = open(envelope, PUBLIC_KEY)
    }

    fun refreshIfStale(context: Context) {
        val app = context.applicationContext
        if (appContext == null) load(app)
        if (!CompatibilityManager.dnsCatalogRemoteEnabled(prefsOf(app))) return
        val checkedAt = store(app).getLong(KEY_CHECKED_AT, 0L)
        if (System.currentTimeMillis() - checkedAt in 0 until CHECK_EVERY_MS) return
        refresh(app)
    }

    enum class RefreshResult { Updated, Same, Failed }

    fun refreshNow(context: Context): RefreshResult {
        val before = revision
        if (!refresh(context)) return RefreshResult.Failed
        return if (revision > before) RefreshResult.Updated else RefreshResult.Same
    }

    @Synchronized
    fun refresh(context: Context): Boolean {
        val app = context.applicationContext
        if (appContext == null) load(app)
        val known = store(app).getInt(KEY_REVISION, 0)
        var best: Pair<String, DnsCatalogContent>? = null
        var bestSource = ""
        for (source in SOURCES) {
            val envelope = download(source) ?: continue
            val content = open(envelope, PUBLIC_KEY)
            if (content == null) {
                Log.w(TAG, "Список DNS с $source не прошёл проверку подписи")
                continue
            }
            if (best == null || content.revision > best.second.revision) {
                best = envelope to content
                bestSource = source.substringAfter("://").substringBefore('/')
            }
        }
        val (envelope, content) = best ?: run {
            Log.w(TAG, "Список DNS не загрузился, оставляю ${if (remote != null) "версию $revision" else "встроенный"}")
            return false
        }
        if (content.revision < known) {
            Log.w(TAG, "Список DNS на зеркалах старее сохранённого: ${content.revision} < $known")
            store(app).edit().putLong(KEY_CHECKED_AT, System.currentTimeMillis()).apply()
            return true
        }
        val now = System.currentTimeMillis()
        store(app).edit()
            .putString(KEY_ENVELOPE, envelope)
            .putInt(KEY_REVISION, content.revision)
            .putLong(KEY_CHECKED_AT, now)
            .apply { if (content.revision > known || remote == null) putLong(KEY_UPDATED_AT, now) }
            .commit()
        remote = content
        Log.i(TAG, "Список DNS: версия ${content.revision}, ${content.presets.size} шт. ($bestSource)")
        return true
    }

    private val envelopeShape = Regex("""^\s*\{\s*"payload"\s*:\s*"([A-Za-z0-9+/=]{4,})"\s*,\s*"signature"\s*:\s*"([A-Za-z0-9+/=]{8,})"\s*\}\s*$""")

    fun open(envelope: String, publicKey: String): DnsCatalogContent? = try {
        val match = if (envelope.length > MAX_BYTES * 2) null else envelopeShape.matchEntire(envelope)
        if (match == null) null else {
            val payload = Base64.getDecoder().decode(match.groupValues[1])
            val signature = Base64.getDecoder().decode(match.groupValues[2])
            if (payload.isEmpty() || payload.size > MAX_BYTES || signature.size !in 8..72 || !verify(payload, signature, publicKey)) null
            else parse(String(payload, Charsets.UTF_8))
        }
    } catch (_: Exception) {
        null
    }

    fun verify(payload: ByteArray, signature: ByteArray, publicKey: String): Boolean = try {
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(publicKey)))
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(key)
            update(payload)
            verify(signature)
        }
    } catch (_: Exception) {
        false
    }

    fun parse(payload: String): DnsCatalogContent? {
        val root = JSONObject(payload)
        if (root.optInt("schemaVersion", -1) != SCHEMA) return null
        val revision = root.optInt("revision", -1).takeIf { it > 0 } ?: return null
        val items = root.optJSONArray("presets") ?: return null
        val presets = (0 until items.length()).mapNotNull { index ->
            val item = items.optJSONObject(index) ?: return@mapNotNull null
            val name = item.optString("name").trim()
            val address = item.optString("address").trim()
            val validAddress = CompatibilityManager.isIpLiteral(address) || hostname.matches(address)
            if (name.isEmpty() || name.length > 40 || !validAddress) return@mapNotNull null
            TunnelDnsPreset(name, address, ai = item.optBoolean("ai", false))
        }.distinctBy { it.name }.take(MAX_PRESETS)
        if (presets.isEmpty()) return null
        return DnsCatalogContent(revision, presets)
    }

    private fun download(source: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(source).openConnection(Proxy.NO_PROXY) as HttpURLConnection
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.useCaches = false
            if (connection.responseCode !in 200..299) return null
            val bytes = connection.inputStream.use { input ->
                val buffer = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                while (true) {
                    val read = input.read(chunk)
                    if (read < 0) break
                    buffer.write(chunk, 0, read)
                    if (buffer.size() > MAX_BYTES * 2) return null
                }
                buffer.toByteArray()
            }
            String(bytes, Charsets.UTF_8)
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}
