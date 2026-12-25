package com.pantryflow.client

import io.ktor.http.URLProtocol
import io.ktor.http.Url
import kotlinx.datetime.LocalDate

internal object Validation {
    private val uuid = Regex("[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")
    private val email = Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
    private val decimal = Regex("[0-9]{1,9}(?:\\.[0-9]{1,3})?")
    private val date = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")

    fun server(raw: String): String? {
        val value = raw.trim().trimEnd('/')
        if (!value.startsWith("http://") && !value.startsWith("https://")) return null
        val parsed = runCatching { Url(value) }.getOrNull() ?: return null
        return value.takeIf {
            parsed.host.isNotBlank() && parsed.protocol in listOf(URLProtocol.HTTP, URLProtocol.HTTPS) &&
                parsed.user == null && parsed.password == null && (parsed.encodedPath.isEmpty() || parsed.encodedPath == "/") &&
                parsed.parameters.isEmpty() && parsed.fragment.isEmpty() &&
                '?' !in value && '#' !in value && value.none(Char::isWhitespace)
        }
    }

    fun profileId(value: String) = uuid.matches(value.trim())
    fun email(value: String) = value.trim().length <= 320 && email.matches(value.trim())
    fun quantity(value: String, allowZero: Boolean = false, signed: Boolean = false): String? {
        val text = value.trim().replace(',', '.')
        val magnitude = if (signed && text.firstOrNull() in listOf('+', '-')) text.drop(1) else text
        return text.removePrefix("+").takeIf {
            decimal.matches(magnitude) && (allowZero || magnitude.any { c -> c in '1'..'9' })
        }
    }

    fun date(value: String): LocalDate? {
        val text = value.trim()
        if (!date.matches(text)) return null
        return runCatching { LocalDate.parse(text) }.getOrNull()?.takeIf { it.year in 1..9999 }
    }
}

internal fun RequestFailure.userMessage(): String = when {
    uncertain -> "Не удалось подтвердить результат. Обновите список перед повтором."
    status == 400 -> "Сервер отклонил данные. Проверьте поля и попробуйте снова."
    status == 404 -> "Запись не найдена. Проверьте код или обновите список."
    status == 409 -> "Данные уже изменились или такая запись существует. Обновите список."
    status == 502 || status == 503 || status == 504 -> "Сервис сейчас недоступен. Попробуйте позже."
    code == "UNEXPECTED_RESPONSE" -> "Сервер ответил в неожиданном формате. Проверьте адрес."
    status == null -> "Сервер не ответил. Проверьте адрес, сеть и запущен ли backend."
    else -> "Не удалось выполнить запрос. Попробуйте позже."
}
