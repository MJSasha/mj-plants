package dev.mjplants

internal fun String.hasRussian() = any { it in 'А'..'я' || it == 'Ё' || it == 'ё' }

private val literal = Regex(
    """https?://\S+|\b\w+_\w+\b|[+−-]?\d[\d.,]*(?:\s*[-–—/]\s*\d[\d.,]*)*(?:\s*(?:%|°\s*[CFС]|(?:mm|cm|m|ft|in|inches|ml|l|kg|g|lux|lx|C|F|ppm|pH|см|мм|м|лк)\b))?"""
)

// Keep the original characters instead of relying on the model to reproduce special tokens.
internal suspend fun translateProse(
    text: String, latin: String, toEnglish: Boolean, translate: suspend (String) -> String,
): String {
    val protected = buildList {
        if (latin.isNotBlank()) add(Regex.escape(latin))
        add(literal.pattern)
        if (toEnglish) add("[a-z]+")
    }.joinToString("|").toRegex(RegexOption.IGNORE_CASE)
    val result = StringBuilder()
    var pos = 0
    suspend fun prose(end: Int) {
        val part = text.substring(pos, end)
        val body = part.trim()
        if (body.any(Char::isLetter)) {
            val start = part.indexOf(body)
            result.append(part.replaceRange(start, start + body.length, translate(body)))
        } else result.append(part)
    }
    for (match in protected.findAll(text)) {
        prose(match.range.first)
        result.append(match.value)
        pos = match.range.last + 1
    }
    prose(text.length)
    return result.toString()
}
