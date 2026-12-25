package com.rupleide.netfix.core.help

import com.rupleide.netfix.core.compat.CompatibilityManager

data class HostGroups(
    val main: List<String>,
    val media: List<String> = emptyList(),
    val mediaClosed: String = "",
    val mediaPartly: String = "",
    val notChecked: String? = null
) {
    val all: List<String> get() = (main + media).distinct()
}

object HelpAppHosts {
    const val TWITCH = "tv.twitch.android.app"
    const val SMART_TWITCH = "com.fgl27.twitch"
    const val GOOGLE_ASSISTANT = "com.google.android.apps.googleassistant"
    const val GROK = "ai.x.grok"
    const val CLAUDE = "com.anthropic.claude"
    const val MINI_APPS_LABEL = "Сайт мини-приложений Telegram"

    private val twitch = HostGroups(
        main = listOf("www.twitch.tv", "gql.twitch.tv"),
        media = listOf("usher.ttvnw.net", "euc11.playlist.ttvnw.net"),
        mediaClosed = "видеосерверы не отвечают",
        mediaPartly = "часть видеосерверов не отвечает"
    )

    val apps: Map<String, HostGroups> = mapOf(
        "com.instagram.android" to HostGroups(
            main = listOf("www.instagram.com", "i.instagram.com", "static.cdninstagram.com"),
            media = listOf("scontent.cdninstagram.com"),
            mediaClosed = "адрес фото и видео не отвечает"
        ),
        "com.instagram.barcelona" to HostGroups(
            main = listOf("www.threads.net", "i.instagram.com"),
            media = listOf("scontent.cdninstagram.com"),
            mediaClosed = "адрес фото и видео не отвечает"
        ),
        "com.whatsapp" to HostGroups(
            main = listOf("www.whatsapp.com", "web.whatsapp.com", "v.whatsapp.net"),
            media = listOf("mmg.whatsapp.net"),
            mediaClosed = "адрес фото и видео не отвечает",
            notChecked = "звонки не проверялись"
        ),
        "com.twitter.android" to HostGroups(listOf("x.com", "api.x.com", "abs.twimg.com")),
        "com.openai.chatgpt" to HostGroups(listOf("chatgpt.com/cdn-cgi/trace", "cdn.oaistatic.com")),
        CompatibilityManager.GEMINI_PACKAGE to HostGroups(listOf("gemini.google.com")),
        GROK to HostGroups(listOf("grok.com", "accounts.x.ai")),
        CLAUDE to HostGroups(listOf("claude.ai/cdn-cgi/trace", "api.anthropic.com")),
        "com.spotify.music" to HostGroups(listOf("open.spotify.com", "spclient.wg.spotify.com")),
        "com.facebook.katana" to HostGroups(listOf("www.facebook.com", "graph.facebook.com")),
        "com.facebook.orca" to HostGroups(listOf("www.messenger.com", "graph.facebook.com")),
        HelpPlanner.DISCORD_PACKAGE to HostGroups(listOf("discord.com", "gateway.discord.gg", "cdn.discordapp.com")),
        TWITCH to twitch,
        SMART_TWITCH to twitch,
        "com.reddit.frontpage" to HostGroups(listOf("www.reddit.com", "gql.reddit.com")),
        "org.thoughtcrime.securesms" to HostGroups(listOf("chat.signal.org")),
        "com.viber.voip" to HostGroups(listOf("www.viber.com")),
        "com.linkedin.android" to HostGroups(listOf("www.linkedin.com")),
        "com.pinterest" to HostGroups(listOf("www.pinterest.com"))
    )

    val telegramMiniApps = HostGroups(
        listOf("telegram.org/js/telegram-web-app.js", "webappinternal.telegram.org/botfather", "web.telegram.org")
    )

    private val discordMedia = setOf("cdn.discordapp.com", "media.discordapp.net")

    fun groupsFor(symptom: HelpSymptom, packageName: String?, detail: HelpDetail?): HostGroups? = when (symptom) {
        HelpSymptom.TelegramApps -> telegramMiniApps.takeIf { detail == HelpDetail.TelegramMiniApps }
        else -> packageName?.let { apps[it] }
    }

    fun targetFor(symptom: HelpSymptom, packageName: String): String =
        if (symptom == HelpSymptom.OtherApp && (packageName == CompatibilityManager.GOOGLE_APP_PACKAGE || packageName == GOOGLE_ASSISTANT)) {
            CompatibilityManager.GEMINI_PACKAGE
        } else {
            packageName
        }

    fun describe(label: String, groups: HostGroups, passed: Map<String, Boolean>): String? {
        val main = groups.main.mapNotNull { passed[it] }
        val media = groups.media.mapNotNull { passed[it] }
        if (main.isEmpty() || (media.isEmpty() && groups.notChecked == null)) return null
        val tail = groups.notChecked?.let { ", $it" }.orEmpty()
        val mediaFails = media.isNotEmpty() && media.none { it }
        return when {
            (main + media).all { it } -> if (groups.notChecked != null) "$label открывается$tail" else null
            main.all { it } && mediaFails -> "$label открывается, но ${groups.mediaClosed}$tail"
            main.all { it } -> "$label открывается, но ${groups.mediaPartly.ifEmpty { groups.mediaClosed }}$tail"
            (main + media).none { it } -> "$label закрыт, не открылся ни один адрес"
            else -> null
        }
    }

    private val aiServices = mapOf(
        "com.openai.chatgpt" to AiCheck.CHATGPT,
        CompatibilityManager.GEMINI_PACKAGE to AiCheck.GEMINI,
        GROK to AiCheck.GROK,
        CLAUDE to AiCheck.CLAUDE
    )

    fun describeAi(packageName: String?, passed: Map<String, Boolean>): String? {
        val service = aiServices[packageName] ?: return null
        if (passed.isEmpty() || passed.values.any { !it }) return null
        val verdict = AiCheck.judge(service, passed.mapValues { HostVerdict.Ok }) ?: return null
        return "$service отвечает. ${verdict.basis.trimEnd('.')}"
    }

    fun describeDiscord(passed: Map<String, Boolean>): String? {
        val media = passed.filterKeys { it in discordMedia }.values
        val main = passed.filterKeys { it !in discordMedia }.values
        return when {
            passed.isEmpty() -> null
            passed.values.all { it } -> "Чаты Discord работают, звонки не проверялись"
            main.all { it } && media.isNotEmpty() -> "Чаты Discord работают, картинки грузятся не все, звонки не проверялись"
            else -> null
        }
    }

    fun describeTv(youtube: Collection<String>, smartTube: Collection<String>, passed: Map<String, Boolean>): String {
        fun part(name: String, hosts: Collection<String>) = "$name ${hosts.count { passed[it] == true }} из ${hosts.size}"
        return listOfNotNull(part("YouTube", youtube), smartTube.takeIf { it.isNotEmpty() }?.let { part("SmartTube", it) }).joinToString(", ")
    }
}
