package com.rupleide.netfix.core.help

enum class AiState { Closed, CountryRefused, Passed }

data class AiVerdict(val service: String, val state: AiState, val basis: String) {
    val short: String
        get() = when (state) {
            AiState.Closed -> "Не открывается"
            AiState.CountryRefused -> "Не подходит страна"
            AiState.Passed -> "Открывается"
        }

    val line: String
        get() = when (state) {
            AiState.Closed -> "$service: сайт не открывается. $basis"
            AiState.CountryRefused -> "$service: сайт открыт, но страна не подходит. $basis"
            AiState.Passed -> "$service: запрос прошёл. $basis"
        }
}

object AiCheck {
    const val CHATGPT = "ChatGPT"
    const val GEMINI = "Gemini"
    const val GROK = "Grok"
    const val CLAUDE = "Claude"
    val services = listOf(CHATGPT, GEMINI, GROK, CLAUDE)

    private const val TRACE_PATH = "/cdn-cgi/trace"
    private const val OPENAI_API = "api.openai.com"

    fun judge(service: String, verdicts: Map<String, HostVerdict>): AiVerdict? {
        if (service !in services || verdicts.isEmpty()) return null
        val refused = verdicts.filterValues { it == HostVerdict.RegionBlocked }.keys
        val closed = verdicts.filterValues { it == HostVerdict.Blocked }.keys
        val state = when {
            refused.isNotEmpty() -> AiState.CountryRefused
            closed.isNotEmpty() -> AiState.Closed
            else -> AiState.Passed
        }
        val basis = when (state) {
            AiState.CountryRefused -> refusalBasis(service, refused)
            AiState.Closed -> "Нет ответа от ${closed.joinToString(", ") { it.substringBefore('/') }}."
            AiState.Passed -> passedBasis(service, verdicts.keys)
        }
        return AiVerdict(service, state, basis)
    }

    private fun refusalBasis(service: String, refused: Set<String>): String = when {
        service == CHATGPT && refused.any { it.startsWith(OPENAI_API) } -> "Так ответил сервер OpenAI."
        refused.any { it.endsWith(TRACE_PATH) } -> "Страну видно по адресу, с которого пришёл запрос."
        service == GEMINI -> "Google отвечает по вашей стране, этот DNS её не меняет."
        else -> "Так ответил сам сайт."
    }

    private fun passedBasis(service: String, hosts: Set<String>): String = when {
        service == GEMINI -> "Страну Google проверяет в самом приложении."
        service == GROK -> "Страну отсюда не видно, проверьте в приложении."
        service == CHATGPT && hosts.any { it.startsWith(OPENAI_API) } ->
            "Страна подходит: это видно по адресу запроса и ответу сервера OpenAI. Проверка шла без входа в аккаунт."
        hosts.any { it.endsWith(TRACE_PATH) } -> "Страна подходит: это видно по адресу запроса. Проверка шла без входа в аккаунт."
        else -> "Проверка шла без входа в аккаунт."
    }
}
