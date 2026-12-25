package com.rupleide.netfix.ui.components

import com.rupleide.netfix.core.dpibypass.WarpState

enum class UsualWay { Off, Checking, Unchecked, Works, Partly, NoVideo, Fails }

enum class RouteAction(val label: String) {
    Reconnect("Подключить снова"),
    Helper("Открыть помощник")
}

class RouteFacts(
    val scanned: Boolean = true,
    val discordChecked: Boolean = true,
    val cloudflareFailed: Boolean = false,
    val videoFromBackupOnly: Boolean = false
)

class RouteStatus(val tone: NfHeroTone, val title: String, val subtitle: String, val action: RouteAction? = null)

fun usualWay(running: Boolean, checking: Boolean, checked: Boolean, working: Boolean, opened: Int, videoBlocked: Boolean): UsualWay = when {
    checking -> UsualWay.Checking
    !running -> UsualWay.Off
    !checked -> UsualWay.Unchecked
    working -> UsualWay.Works
    opened <= 0 -> UsualWay.Fails
    videoBlocked -> UsualWay.NoVideo
    else -> UsualWay.Partly
}

private fun silentStatus(usual: UsualWay, facts: RouteFacts): RouteStatus {
    val title = "Cloudflare не отвечает"
    return when {
        !facts.scanned -> RouteStatus(NfHeroTone.Warn, title, "Попробуйте снова или выберите «Обычный способ»", RouteAction.Reconnect)
        usual == UsualWay.Fails || usual == UsualWay.NoVideo -> RouteStatus(NfHeroTone.Warn, title, "Обычный способ тоже не помог", RouteAction.Helper)
        usual == UsualWay.Unchecked -> RouteStatus(NfHeroTone.Warn, title, "Включён обычный способ, но в этой сети он не проверен", RouteAction.Reconnect)
        else -> RouteStatus(NfHeroTone.Warn, title, "Пока работает обычный способ", RouteAction.Reconnect)
    }
}

private fun nextStep(facts: RouteFacts): String =
    if (facts.cloudflareFailed) "Cloudflare не подключился. Нажмите внизу «Если ничего не помогло»" else "Нажмите «Cloudflare». Подбор ждать не нужно"

fun routeStatus(state: WarpState, usual: UsualWay, facts: RouteFacts = RouteFacts()): RouteStatus = when (state) {
    WarpState.Working -> RouteStatus(
        NfHeroTone.Good,
        "Cloudflare работает",
        when {
            !facts.scanned -> "YouTube идёт через него. Если Discord не откроется, поможет «Помощник»"
            facts.discordChecked -> "YouTube идёт через него, Discord обычным способом"
            else -> "YouTube идёт через него"
        }
    )
    WarpState.Waiting -> RouteStatus(NfHeroTone.Calm, "Cloudflare выбран", "Осталось включить NetFix")
    WarpState.Connecting -> RouteStatus(NfHeroTone.Busy, "Подключаемся…", "YouTube пойдёт через Cloudflare")
    WarpState.Silent -> silentStatus(usual, facts)
    WarpState.Off -> when (usual) {
        UsualWay.Off -> RouteStatus(NfHeroTone.Calm, "Обычный способ выбран", "Осталось включить NetFix")
        UsualWay.Checking -> RouteStatus(NfHeroTone.Busy, "Проверяем способы", "Результат появится ниже")
        UsualWay.Unchecked -> RouteStatus(NfHeroTone.Calm, "Обычный способ включён", "В этой сети не проверен. Нажмите «Проверить»")
        UsualWay.Works -> RouteStatus(
            NfHeroTone.Good,
            "Обычный способ работает",
            when {
                facts.videoFromBackupOnly -> "Если ролики не играют, нажмите «Cloudflare»"
                facts.discordChecked -> "Открывает YouTube и Discord"
                else -> "Открывает YouTube"
            }
        )
        UsualWay.Partly -> RouteStatus(NfHeroTone.Warn, "Работает частично", "Открываются не все сайты. Нажмите «Сменить»")
        UsualWay.NoVideo -> RouteStatus(NfHeroTone.Warn, "Видео не идёт", nextStep(facts))
        UsualWay.Fails -> RouteStatus(NfHeroTone.Bad, "Обычный способ не работает", nextStep(facts))
    }
}
