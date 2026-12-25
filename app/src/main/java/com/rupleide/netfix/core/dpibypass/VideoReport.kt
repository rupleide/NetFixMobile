package com.rupleide.netfix.core.dpibypass

import org.json.JSONObject

enum class VideoState { Unknown, Failed, Partial, Loaded }

data class VideoReport(
    val state: VideoState,
    val speedKbps: Long = 0,
    val firstByteMs: Long = -1,
    val coverOk: Boolean? = null,
    val steadySeconds: Int = 0,
    val stoppedAtSecond: Int? = null,
    val reason: String? = null
) {
    val blocked: Boolean get() = state == VideoState.Failed || stoppedAtSecond != null

    val rank: Int
        get() = when {
            state == VideoState.Failed -> 0
            stoppedAtSecond != null -> 1
            state == VideoState.Unknown -> 2
            state == VideoState.Partial -> 3
            else -> 4
        }

    val shortText: String
        get() = when {
            state == VideoState.Unknown -> "Видео не проверено"
            state == VideoState.Failed -> "Видео не идёт"
            stoppedAtSecond != null -> "Видео встало на ${maxOf(stoppedAtSecond, 1)} с"
            state == VideoState.Partial -> "Видео с задержкой"
            else -> "Видео идёт"
        }

    val detailText: String
        get() = buildList {
            add(shortText)
            if (!blocked && steadySeconds > 0) add("$steadySeconds с без остановок")
            if (!blocked && speedKbps > 0) add("$speedKbps КБ/с")
            if (coverOk == false) add("обложки не грузятся")
        }.joinToString(", ")

    fun worseOf(other: VideoReport): VideoReport {
        if (other.state == VideoState.Unknown) return this
        if (state == VideoState.Unknown) return other
        val base = if (other.rank < rank) other else this
        return base.copy(
            speedKbps = minOf(speedKbps, other.speedKbps),
            coverOk = if (coverOk == true || other.coverOk == true) true else base.coverOk
        )
    }

    fun asStream(): StreamProbeResult? = when (state) {
        VideoState.Unknown -> null
        VideoState.Failed -> StreamProbeResult.failed(reason ?: "видео не загрузилось")
        else -> StreamProbeResult(true, firstByteMs, speedKbps, StreamChunkProbe.CHUNK_BYTES, null, viaFallback = state == VideoState.Partial)
    }

    fun toJson(): JSONObject = JSONObject()
        .put("state", state.name)
        .put("speed", speedKbps)
        .put("firstByte", firstByteMs)
        .put("steady", steadySeconds)
        .apply {
            coverOk?.let { put("cover", it) }
            stoppedAtSecond?.let { put("stopped", it) }
            reason?.let { put("reason", it) }
        }

    companion object {
        fun fromJson(json: JSONObject?): VideoReport? {
            val state = VideoState.entries.firstOrNull { it.name == json?.optString("state") } ?: return null
            json!!
            return VideoReport(
                state = state,
                speedKbps = json.optLong("speed"),
                firstByteMs = json.optLong("firstByte", -1),
                coverOk = if (json.has("cover")) json.optBoolean("cover") else null,
                steadySeconds = json.optInt("steady"),
                stoppedAtSecond = if (json.has("stopped")) json.optInt("stopped") else null,
                reason = if (json.has("reason")) json.optString("reason") else null
            )
        }

        fun refusedByServer(result: StreamProbeResult): Boolean = result.failure?.startsWith("HTTP 4") == true

        fun of(primary: StreamProbeResult, backup: StreamProbeResult?, coverOk: Boolean?): VideoReport = when {
            primary.loaded -> VideoReport(VideoState.Loaded, primary.speedKbps, primary.firstByteMs, coverOk)
            backup?.loaded == true -> VideoReport(VideoState.Partial, backup.speedKbps, backup.firstByteMs, coverOk, reason = primary.failure)
            refusedByServer(primary) -> VideoReport(VideoState.Unknown, coverOk = coverOk, reason = primary.failure)
            else -> VideoReport(VideoState.Failed, coverOk = coverOk, reason = primary.failure)
        }
    }
}
