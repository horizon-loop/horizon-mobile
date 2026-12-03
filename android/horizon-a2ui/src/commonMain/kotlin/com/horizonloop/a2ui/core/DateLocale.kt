package com.horizonloop.a2ui.core

// Dates and times as Chromium shows them in `<input type="date">`, `"time"` and `"datetime-local"`, which the web
// renderer's DateTimeInput is: the locale's short patterns (Foundation's `NSDateFormatter` short styles, which
// Chromium's `LocaleMac` reads), every number zero-padded and the year in full (Blink's date-time edit fields):
// `24.12.2026` in de-DE, `12/24/2026, 02:30 PM` in en-US. The data model keeps ISO 8601; [DateLocale.parse] reads
// the shown form or ISO back.
//
// The locale is `HORIZON_LOCALE` (a BCP 47 tag or a POSIX name; what the parity runs pin), else the system's (with
// the user's region settings where the platform has them: `en_US@rg=rozzzz` formats as Romania does).

/** What a DateTimeInput edits. */
public enum class MomentKind {
    Date,
    Time,
    DateTime,
    ;

    public companion object {
        /** The input `enableDate` / `enableTime` ask for (neither: a date). */
        public fun of(enableDate: Boolean, enableTime: Boolean): MomentKind = when {
            enableDate && enableTime -> DateTime
            !enableDate && enableTime -> Time
            else -> Date
        }
    }
}

/**
 * The process's locale tag: `HORIZON_LOCALE` when set and not blank, else the system's (BCP 47 or POSIX/Apple
 * form, region settings included where the platform has them), else `""`.
 */
internal expect fun systemLocaleTag(): String

/**
 * One locale's short patterns (TR35), as macOS 15's `NSDateFormatter` gives them: `glue` joins a date (`{1}`) and a
 * time (`{0}`); `am` and `pm` are its day periods.
 */
private class LocaleRow(
    val tag: String,
    val date: String,
    val time: String,
    val glue: String,
    val am: String,
    val pm: String,
) {
    val language: String = tag.substringBefore('-')
    val region: String = tag.substringAfterLast('-')
}

/**
 * A language's first row is the one its bare tag takes (`de` is `de-DE`), a region's first the one its region
 * settings take (`rg=ch` is `de-CH`). The first row is the fallback.
 */
private val ROWS: List<LocaleRow> = listOf(
    LocaleRow("en-US", "M/d/yy", "h:mm a", "{1}, {0}", "AM", "PM"),
    LocaleRow("en-GB", "dd/MM/y", "HH:mm", "{1}, {0}", "am", "pm"),
    LocaleRow("en-CA", "y-MM-dd", "h:mm a", "{1}, {0}", "AM", "PM"),
    LocaleRow("en-AU", "d/M/y", "h:mm a", "{1}, {0}", "am", "pm"),
    LocaleRow("en-IN", "dd/MM/yy", "h:mm a", "{1}, {0}", "AM", "PM"),
    LocaleRow("en-IE", "dd/MM/y", "HH:mm", "{1}, {0}", "a.m.", "p.m."),
    LocaleRow("en-NZ", "dd/MM/y", "h:mm a", "{1}, {0}", "AM", "PM"),
    LocaleRow("en-ZA", "y/MM/dd", "HH:mm", "{1}, {0}", "AM", "PM"),
    LocaleRow("de-DE", "dd.MM.yy", "HH:mm", "{1}, {0}", "AM", "PM"),
    LocaleRow("de-CH", "dd.MM.yy", "HH:mm", "{1}, {0}", "AM", "PM"),
    LocaleRow("de-AT", "dd.MM.yy", "HH:mm", "{1}, {0}", "AM", "PM"),
    LocaleRow("fr-FR", "dd/MM/y", "HH:mm", "{1} {0}", "AM", "PM"),
    LocaleRow("fr-CA", "y-MM-dd", "HH:mm", "{1} {0}", "a.m.", "p.m."),
    LocaleRow("fr-CH", "dd.MM.yy", "HH:mm", "{1} {0}", "AM", "PM"),
    LocaleRow("nl-NL", "dd-MM-y", "HH:mm", "{1}, {0}", "AM", "PM"),
    LocaleRow("nl-BE", "d/MM/y", "HH:mm", "{1}, {0}", "AM", "PM"),
    LocaleRow("fr-BE", "d/MM/yy", "HH:mm", "{1} {0}", "AM", "PM"),
    LocaleRow("it-IT", "dd/MM/yy", "HH:mm", "{1}, {0}", "AM", "PM"),
    LocaleRow("it-CH", "dd.MM.yy", "HH:mm", "{1}, {0}", "AM", "PM"),
    LocaleRow("es-ES", "d/M/yy", "H:mm", "{1}, {0}", "a.\u00a0m.", "p.\u00a0m."),
    LocaleRow("es-MX", "dd/MM/yy", "h:mm a", "{1}, {0}", "a.m.", "p.m."),
    LocaleRow("es-US", "M/d/yy", "h:mm a", "{1}, {0}", "a.m.", "p.m."),
    LocaleRow("pt-BR", "dd/MM/y", "HH:mm", "{1}, {0}", "AM", "PM"),
    LocaleRow("pt-PT", "dd/MM/yy", "HH:mm", "{1}, {0}", "AM", "PM"),
    LocaleRow("ro-RO", "dd.MM.y", "HH:mm", "{1}, {0}", "a.m.", "p.m."),
    LocaleRow("pl-PL", "d.MM.y", "HH:mm", "{1}, {0}", "AM", "PM"),
    LocaleRow("cs-CZ", "dd.MM.y", "H:mm", "{1} {0}", "dop.", "odp."),
    LocaleRow("sk-SK", "d.M.y", "H:mm", "{1} {0}", "AM", "PM"),
    LocaleRow("hu-HU", "y. MM. dd.", "H:mm", "{1} {0}", "de.", "du."),
    LocaleRow("sl-SI", "d. M. yy", "HH:mm", "{1}, {0}", "dop.", "pop."),
    LocaleRow("hr-HR", "dd.MM.y.", "HH:mm", "{1} {0}", "AM", "PM"),
    LocaleRow("sr-RS", "d. M. y.", "HH:mm", "{1} {0}", "AM", "PM"),
    LocaleRow("bg-BG", "d.MM.yy 'г'.", "H:mm", "{1}, {0}", "AM", "PM"),
    LocaleRow("sv-SE", "y-MM-dd", "HH:mm", "{1} {0}", "fm", "em"),
    LocaleRow("da-DK", "dd.MM.y", "HH.mm", "{1}, {0}", "AM", "PM"),
    LocaleRow("nb-NO", "dd.MM.y", "HH:mm", "{1}, {0}", "am", "pm"),
    LocaleRow("fi-FI", "d.M.y", "H.mm", "{1} 'klo' {0}", "ap.", "ip."),
    LocaleRow("et-EE", "dd.MM.yy", "HH:mm", "{1}, {0}", "AM", "PM"),
    LocaleRow("lv-LV", "dd.MM.yy", "HH:mm", "{1} {0}", "priekšp.", "pēcp."),
    LocaleRow("lt-LT", "y-MM-dd", "HH:mm", "{1} {0}", "priešpiet", "popiet"),
    LocaleRow("el-GR", "d/M/yy", "h:mm a", "{1}, {0}", "πμ", "μμ"),
    LocaleRow("tr-TR", "d.MM.y", "HH:mm", "{1} {0}", "ÖÖ", "ÖS"),
    LocaleRow("ru-RU", "dd.MM.y", "HH:mm", "{1}, {0}", "AM", "PM"),
    LocaleRow("uk-UA", "dd.MM.yy", "HH:mm", "{1}, {0}", "дп", "пп"),
    LocaleRow("he-IL", "d.M.y", "H:mm", "{1}, {0}", "לפ׳", "אח׳"),
    LocaleRow("ja-JP", "y/MM/dd", "H:mm", "{1} {0}", "午前", "午後"),
    LocaleRow("zh-CN", "y/M/d", "HH:mm", "{1} {0}", "上午", "下午"),
    LocaleRow("ko-KR", "y. M. d.", "a h:mm", "{1} {0}", "오전", "오후"),
    LocaleRow("id-ID", "dd/MM/yy", "HH.mm", "{1}, {0}", "AM", "PM"),
    LocaleRow("vi-VN", "d/M/yy", "HH:mm", "{0} {1}", "SA", "CH"),
)

/** How a locale shows dates and times in Chromium's inputs. Equal when the patterns and day periods are. */
public class DateLocale private constructor(
    private val date: String,
    private val time: String,
    private val glue: String,
    private val am: String,
    private val pm: String,
) {
    override fun equals(other: Any?): Boolean = other is DateLocale &&
        date == other.date && time == other.time && glue == other.glue && am == other.am && pm == other.pm

    override fun hashCode(): Int = listOf(date, time, glue, am, pm).hashCode()

    override fun toString(): String = "DateLocale(date=$date, time=$time, glue=$glue, am=$am, pm=$pm)"

    public companion object {
        private val SYSTEM: DateLocale by lazy { forTag(systemLocaleTag()) }

        /** The process's locale: `HORIZON_LOCALE`, else the system's (read once). */
        public fun system(): DateLocale = SYSTEM

        /**
         * [tag]'s patterns: BCP 47 (`de-DE`, `en-US-u-rg-rozzzz`) or POSIX/Apple (`de_DE.UTF-8`, `en_US@rg=rozzzz`).
         * The date and time patterns follow the region (its region settings, else the tag's own region when the
         * table has no row for the pair, as `en-RO` formats as Romania does on macOS); the glue and day periods the
         * language. An unknown language is en-US's.
         */
        public fun forTag(tag: String): DateLocale {
            val parsed = LocaleTag.parse(tag)
            val language = ROWS.firstOrNull { it.language == parsed.language }
            val exact = parsed.region?.let { region -> find(parsed.language, region) }
            val speaker = exact ?: language ?: ROWS[0]
            val formatRegion = parsed.formatRegion ?: parsed.region?.takeIf { exact == null }
            val formats = formatRegion?.let { region -> ROWS.firstOrNull { it.region == region } } ?: speaker
            return DateLocale(formats.date, formats.time, speaker.glue, speaker.am, speaker.pm)
        }
    }

    /**
     * [iso] (`2026-12-24`, `14:30`, `2026-12-24T14:30`, seconds optional) as the input shows it; null when it is not
     * a moment of that kind. Seconds show when they are not zero.
     */
    public fun format(kind: MomentKind, iso: String): String? {
        val moment = LocalMoment.iso(kind, iso) ?: return null
        val out = StringBuilder()
        for (token in tokens(kind, moment.second != 0)) {
            when (token) {
                is PatternToken.Text -> out.append(token.text)
                is PatternToken.FieldOf -> out.append(
                    when (token.field) {
                        PatternField.Year -> pad(moment.year, 4)
                        PatternField.Month -> pad(moment.month, 2)
                        PatternField.Day -> pad(moment.day, 2)
                        PatternField.Hour24 -> pad(moment.hour, 2)
                        PatternField.Hour12 -> pad(if (moment.hour % 12 == 0) 12 else moment.hour % 12, 2)
                        PatternField.Minute -> pad(moment.minute, 2)
                        PatternField.Second -> pad(moment.second, 2)
                        PatternField.DayPeriod -> if (moment.hour < 12) am else pm
                    },
                )
            }
        }
        return out.toString()
    }

    /**
     * What the user typed as the data model's ISO 8601 (`2026-12-24`, `14:30`, `2026-12-24T14:30`): the shown form
     * (any separators, numbers in the pattern's order, 1–2 digits but a 4-digit year, the day period in any case or
     * left out for a 24-hour time) or ISO. Null when it is neither.
     */
    public fun parse(kind: MomentKind, text: String): String? {
        val trimmed = text.trimWhiteSpace()
        return (LocalMoment.iso(kind, trimmed) ?: read(kind, trimmed))?.toIso(kind)
    }

    /** The empty input's text, as Chromium's: `dd.mm.yyyy`, `--:-- --`. */
    public fun placeholder(kind: MomentKind): String {
        val period = maxOf(scalarCount(am), scalarCount(pm))
        val out = StringBuilder()
        for (token in tokens(kind, false)) {
            when (token) {
                is PatternToken.Text -> out.append(token.text)
                is PatternToken.FieldOf -> out.append(
                    when (token.field) {
                        PatternField.Year -> "yyyy"
                        PatternField.Month -> "mm"
                        PatternField.Day -> "dd"
                        PatternField.DayPeriod -> "-".repeat(period)
                        else -> "--"
                    },
                )
            }
        }
        return out.toString()
    }

    private fun pattern(kind: MomentKind): String = when (kind) {
        MomentKind.Date -> date
        MomentKind.Time -> time
        MomentKind.DateTime -> glue.replace("{1}", date).replace("{0}", time)
    }

    /**
     * The pattern's fields and literal text; with [seconds], a seconds field after the minutes, set off as the
     * minutes are from the hours (Chromium's medium time).
     */
    private fun tokens(kind: MomentKind, seconds: Boolean): List<PatternToken> {
        val tokens = tokens(pattern(kind)).toMutableList()
        val minute = tokens.indexOf(PatternToken.FieldOf(PatternField.Minute))
        if (seconds && minute >= 0) {
            val separator = (tokens.getOrNull(minute - 1) as? PatternToken.Text)?.text ?: ":"
            tokens.addAll(minute + 1, listOf(PatternToken.Text(separator), PatternToken.FieldOf(PatternField.Second)))
        }
        return tokens
    }

    private fun read(kind: MomentKind, text: String): LocalMoment? {
        val tokens = tokens(kind, false)
        var rest = text.lowercase()
        var pm: Boolean? = null
        if (PatternToken.FieldOf(PatternField.DayPeriod) in tokens) {
            for ((symbol, isPm) in listOf(this.pm to true, am to false)) {
                val lower = symbol.lowercase()
                val at = rest.indexOf(lower)
                if (at >= 0) {
                    rest = rest.replaceRange(at, at + lower.length, " ")
                    pm = isPm
                    break
                }
            }
        }
        // A pattern's words (`klo`, `г`) are separators too.
        for (token in tokens) {
            if (token !is PatternToken.Text) continue
            for (word in words(token.text)) {
                val lower = word.lowercase()
                val at = rest.indexOf(lower)
                if (at >= 0) rest = rest.replaceRange(at, at + lower.length, " ")
            }
        }
        val numbers = digitRuns(rest)
        if (hasNonDigitAlphanumeric(rest)) return null
        val fields = tokens.mapNotNull { token ->
            (token as? PatternToken.FieldOf)?.field?.takeIf { it != PatternField.DayPeriod }
        }
        val seconds = kind != MomentKind.Date && numbers.size == fields.size + 1
        if (numbers.size != fields.size && !seconds) return null
        var year = 1970
        var month = 1
        var day = 1
        var hour = 0
        var minute = 0
        var second = 0
        val order = if (seconds) fields + PatternField.Second else fields
        for ((field, number) in order.zip(numbers)) {
            if ((field == PatternField.Year && number.length != 4) || (field != PatternField.Year && number.length > 2)) return null
            val value = number.toInt()
            when (field) {
                PatternField.Year -> year = value
                PatternField.Month -> month = value
                PatternField.Day -> day = value
                PatternField.Hour24 -> hour = value
                PatternField.Hour12 -> hour = when {
                    pm == null -> value
                    value in 1..12 -> value % 12 + if (pm == true) 12 else 0
                    else -> return null
                }
                PatternField.Minute -> minute = value
                PatternField.Second -> second = value
                PatternField.DayPeriod -> {}
            }
        }
        // Range and calendar checks: through ISO.
        return LocalMoment.iso(kind, LocalMoment(year, month, day, hour, minute, second).toIso(kind))
    }
}

/** The region and language a locale name gives. */
private class LocaleTag(
    val language: String,
    val region: String?,
    /** The region settings (`rg`): Apple's `@rg=rozzzz`, BCP 47's `-u-rg-rozzzz`. */
    val formatRegion: String?,
) {
    companion object {
        fun parse(text: String): LocaleTag {
            val trimmed = text.trimWhiteSpace()
            val at = trimmed.indexOf('@')
            val base = (if (at < 0) trimmed else trimmed.substring(0, at)).substringBefore('.')
            val keywords = if (at < 0) "" else trimmed.substring(at + 1)
            val subtags = base.split('-', '_').filter { it.isNotEmpty() }
            val language = subtags.firstOrNull().orEmpty().asciiLower()
            var region: String? = null
            var formatRegion: String? = null
            // After a singleton (`u`, `x`): extensions, where only `u`'s `rg` counts.
            var extension: Boolean? = null
            var rg = false
            for (subtag in subtags.drop(1)) {
                if (utf8Length(subtag) == 1) {
                    extension = subtag == "u" || subtag == "U"
                    continue
                }
                when {
                    extension == true && rg -> {
                        formatRegion = rgRegion(subtag)
                        rg = false
                    }
                    extension == true -> rg = subtag.asciiLower() == "rg"
                    extension == false -> {}
                    region == null &&
                        ((subtag.length == 2 && subtag.all { it.isAsciiLetter() }) ||
                            (subtag.length == 3 && subtag.all { it in '0'..'9' })) -> region = subtag.asciiUpper()
                }
            }
            for (keyword in keywords.split(';')) {
                val eq = keyword.indexOf('=')
                if (eq >= 0 && keyword.substring(0, eq).trimWhiteSpace().asciiLower() == "rg") {
                    formatRegion = rgRegion(keyword.substring(eq + 1).trimWhiteSpace())
                }
            }
            return LocaleTag(language, region, formatRegion)
        }
    }
}

/** `rozzzz` is `RO`. */
private fun rgRegion(value: String): String? {
    if (value.length < 2) return null
    val region = value.substring(0, 2)
    return if (region.all { it.isAsciiLetter() }) region.asciiUpper() else null
}

private fun find(language: String, region: String): LocaleRow? =
    ROWS.firstOrNull { it.language == language && it.region == region }

private enum class PatternField { Year, Month, Day, Hour24, Hour12, Minute, Second, DayPeriod }

private sealed class PatternToken {
    data class FieldOf(val field: PatternField) : PatternToken()
    data class Text(val text: String) : PatternToken()
}

/**
 * TR35 pattern letters as fields (a run of one letter is one field; letters a short date or time does not use are
 * dropped), quoted text (`'klo'`, `''` a quote) and other characters as text.
 */
private fun tokens(pattern: String): List<PatternToken> {
    val tokens = ArrayList<PatternToken>()
    fun push(c: Char) {
        val last = tokens.lastOrNull()
        if (last is PatternToken.Text) {
            tokens[tokens.size - 1] = PatternToken.Text(last.text + c)
        } else {
            tokens.add(PatternToken.Text(c.toString()))
        }
    }
    var i = 0
    while (i < pattern.length) {
        val c = pattern[i++]
        if (c == '\'') {
            if (i < pattern.length && pattern[i] == '\'') {
                i++
                push('\'')
                continue
            }
            while (i < pattern.length) {
                val quoted = pattern[i++]
                if (quoted != '\'') {
                    push(quoted)
                } else if (i < pattern.length && pattern[i] == '\'') {
                    i++
                    push('\'')
                } else {
                    break
                }
            }
        } else if (c.isAsciiLetter()) {
            while (i < pattern.length && pattern[i] == c) i++
            val field = when (c) {
                'y', 'Y', 'u' -> PatternField.Year
                'M', 'L' -> PatternField.Month
                'd' -> PatternField.Day
                'H', 'k' -> PatternField.Hour24
                'h', 'K' -> PatternField.Hour12
                'm' -> PatternField.Minute
                's' -> PatternField.Second
                'a', 'b', 'B' -> PatternField.DayPeriod
                else -> continue
            }
            tokens.add(PatternToken.FieldOf(field))
        } else {
            push(c)
        }
    }
    return tokens
}

/** A local date and time, as the inputs hold it. */
private class LocalMoment(
    val year: Int,
    val month: Int,
    val day: Int,
    val hour: Int,
    val minute: Int,
    val second: Int,
) {
    fun toIso(kind: MomentKind): String {
        val date = "${pad(year, 4)}-${pad(month, 2)}-${pad(day, 2)}"
        var time = "${pad(hour, 2)}:${pad(minute, 2)}"
        if (second != 0) time += ":${pad(second, 2)}"
        return when (kind) {
            MomentKind.Date -> date
            MomentKind.Time -> time
            MomentKind.DateTime -> "${date}T$time"
        }
    }

    companion object {
        /**
         * The HTML input's value format for [kind]: `YYYY-MM-DD`, `HH:MM[:SS[.fff]]`, both joined by `T` (or a
         * space). No offset: these are local moments.
         */
        fun iso(kind: MomentKind, text: String): LocalMoment? {
            fun clock(time: String): DateTime? =
                if (time.all { it in '0'..'9' || it == ':' || it == '.' }) DateTime.parse("1970-01-01T$time") else null
            fun date(date: String): DateTime? = if (utf8Length(date) == 10) DateTime.parse(date) else null
            val day: DateTime
            val time: DateTime?
            when (kind) {
                MomentKind.Date -> {
                    day = date(text) ?: return null
                    time = null
                }
                MomentKind.Time -> {
                    day = clock(text) ?: return null
                    time = day
                }
                MomentKind.DateTime -> {
                    val at = text.indexOfFirst { it == 'T' || it == 't' || it == ' ' }
                    if (at < 0) return null
                    day = date(text.substring(0, at)) ?: return null
                    time = clock(text.substring(at + 1)) ?: return null
                }
            }
            // Rust's `u32::try_from(year)`; a parsed year has four digits.
            if (day.year < 0) return null
            return LocalMoment(
                day.year.toInt(),
                day.month,
                day.day,
                time?.hour ?: 0,
                time?.minute ?: 0,
                time?.second ?: 0,
            )
        }
    }
}

private fun pad(value: Int, width: Int): String = value.toString().padStart(width, '0')

/** The non-empty runs of ASCII digits in [text]. */
private fun digitRuns(text: String): List<String> {
    val runs = ArrayList<String>()
    var start = -1
    for (i in 0..text.length) {
        val digit = i < text.length && text[i] in '0'..'9'
        if (digit && start < 0) start = i
        if (!digit && start >= 0) {
            runs.add(text.substring(start, i))
            start = -1
        }
    }
    return runs
}

private fun Char.isAsciiLetter(): Boolean = this in 'a'..'z' || this in 'A'..'Z'

private fun String.asciiLower(): String = buildString(length) {
    for (c in this@asciiLower) append(if (c in 'A'..'Z') c + 32 else c)
}

private fun String.asciiUpper(): String = buildString(length) {
    for (c in this@asciiUpper) append(if (c in 'a'..'z') c - 32 else c)
}

/** Rust's `str::len`: the UTF-8 byte count. */
private fun utf8Length(text: String): Int {
    var bytes = 0
    var i = 0
    while (i < text.length) {
        val c = text[i]
        bytes += when {
            c.code < 0x80 -> 1
            c.code < 0x800 -> 2
            c.isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate() -> { i++; 4 }
            else -> 3
        }
        i++
    }
    return bytes
}

/** Unicode scalar values in [text] (Rust's `chars().count()`). */
private fun scalarCount(text: String): Int = codePoints(text).count()

private fun codePoints(text: String): Sequence<Int> = sequence {
    var i = 0
    while (i < text.length) {
        val c = text[i]
        if (c.isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate()) {
            yield(0x10000 + ((c.code - 0xD800) shl 10) + (text[i + 1].code - 0xDC00))
            i += 2
        } else {
            yield(c.code)
            i++
        }
    }
}

/** The runs of alphabetic characters in [text] (Rust's `split(|c| !c.is_alphabetic())`, empty runs dropped). */
private fun words(text: String): List<String> {
    val words = ArrayList<String>()
    val word = StringBuilder()
    for (cp in codePoints(text)) {
        if (isAlphabetic(cp)) {
            appendCodePoint(word, cp)
        } else if (word.isNotEmpty()) {
            words.add(word.toString())
            word.clear()
        }
    }
    if (word.isNotEmpty()) words.add(word.toString())
    return words
}

private fun appendCodePoint(out: StringBuilder, cp: Int) {
    if (cp < 0x10000) {
        out.append(cp.toChar())
    } else {
        out.append((0xD800 + ((cp - 0x10000) shr 10)).toChar())
        out.append((0xDC00 + ((cp - 0x10000) and 0x3FF)).toChar())
    }
}

/** Rust's `c.is_alphanumeric() && !c.is_ascii_digit()` for some character of [text]. */
private fun hasNonDigitAlphanumeric(text: String): Boolean = codePoints(text).any { cp ->
    cp !in '0'.code..'9'.code && (isAlphabetic(cp) || isNumeric(cp))
}

/**
 * Unicode `Alphabetic` (Rust's `char::is_alphabetic`), from the general category: letters, letter numbers and
 * spacing marks in the BMP; outside it, the letter-holding blocks (historic scripts, mathematical alphanumerics,
 * CJK extensions) count, symbol and emoji planes do not.
 */
private fun isAlphabetic(cp: Int): Boolean {
    if (cp >= 0x10000) {
        return cp in 0x10000..0x1BCFF || cp in 0x1D400..0x1D7FF || cp in 0x1E000..0x1EFFF || cp in 0x20000..0x3FFFF
    }
    return when (cp.toChar().category) {
        CharCategory.UPPERCASE_LETTER, CharCategory.LOWERCASE_LETTER, CharCategory.TITLECASE_LETTER,
        CharCategory.MODIFIER_LETTER, CharCategory.OTHER_LETTER, CharCategory.LETTER_NUMBER,
        CharCategory.COMBINING_SPACING_MARK,
        -> true
        else -> false
    }
}

/** Unicode `Numeric` (`Nd`, `Nl`, `No`) for BMP characters. */
private fun isNumeric(cp: Int): Boolean = cp < 0x10000 && when (cp.toChar().category) {
    CharCategory.DECIMAL_DIGIT_NUMBER, CharCategory.LETTER_NUMBER, CharCategory.OTHER_NUMBER -> true
    else -> false
}
