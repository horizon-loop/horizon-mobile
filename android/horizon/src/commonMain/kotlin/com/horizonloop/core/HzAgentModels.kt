package com.horizonloop.core

/*
 * The data of the agent components (web `ai/Question.tsx`, `ai/ReviewFinding.tsx`, `ai/thread.tsx`), shared by the
 * desktop (`com.horizonloop.desktop`) and phone (`com.horizonloop.mobile`) builds, with the rules both draw from.
 * Contract: horizon-ui `a2ui/components/agent-components.md`.
 */

/** One message in a Question's or a ReviewFinding's thread (web `ThreadReply`). [agent]: the avatar is the AI mark. */
data class HzThreadReply(
    val author: String,
    val text: String,
    val meta: String? = null,
    val agent: Boolean = false,
    val id: String? = null,
)

/** [text] split at its `inline code` spans (web `InlineText`): runs of (text, isCode), backticks dropped. */
fun hzInlineCode(text: String): List<Pair<String, Boolean>> {
    val runs = ArrayList<Pair<String, Boolean>>()
    var at = 0
    for (m in INLINE_CODE.findAll(text)) {
        if (m.range.first > at) runs += text.substring(at, m.range.first) to false
        runs += m.value.substring(1, m.value.length - 1) to true
        at = m.range.last + 1
    }
    if (at < text.length) runs += text.substring(at) to false
    return runs
}

private val INLINE_CODE = Regex("`[^`]+`")

/** A thread reply's avatar letter: the author's first letter, upper case. */
internal fun HzThreadReply.initial(): String = author.trim().take(1).uppercase()

// region Question

/** Web `QuestionOption.effort`, with its footnote text. */
enum class HzEffort(val text: String) { Low("Low effort"), Medium("Medium effort"), High("High effort") }

/**
 * One answer of a Question (web `QuestionOption`): [description] shows beside the label while the row is closed and
 * above the trade-offs once open; [pros] and [cons] are the Gains and Costs; [recommended] stars it; [detail] is a
 * footnote after the effort (`inline code` allowed).
 */
data class HzQuestionOption(
    val id: String,
    val label: String,
    val description: String? = null,
    val pros: List<String> = emptyList(),
    val cons: List<String> = emptyList(),
    val recommended: Boolean = false,
    val effort: HzEffort? = null,
    val detail: String? = null,
) {
    /** Whether the row opens (it has a chevron). */
    val hasDetails: Boolean get() = description != null || pros.isNotEmpty() || cons.isNotEmpty() || effort != null || detail != null

    /** The open row's footnote: "Low effort · detail". */
    val footnote: String? get() = listOfNotNull(effort?.text, detail).joinToString(" · ").ifEmpty { null }
}

/** Web `QuestionStatus`: `Sending` shows Send busy, `Answered` collapses the question to its answer. */
enum class HzQuestionStatus { Open, Sending, Answered }

/** The reserved answer ids of a Question's value. */
object HzQuestionAnswer {
    /** The Other row (its text is the question's `otherText`). */
    const val Other = "other"

    /** Tell me more: the agent explains before the user picks. */
    const val More = "more"
}

/** The value after picking [id] (web `Question.pick`): single mode replaces it, multiple toggles it (More alone). */
internal fun hzQuestionPick(value: List<String>, id: String, multiple: Boolean): List<String> = when {
    !multiple || id == HzQuestionAnswer.More -> if (multiple && id in value) emptyList() else listOf(id)
    id in value -> value - id
    else -> value.filter { it != HzQuestionAnswer.More } + id
}

/** The value after typing into Other: typing picks it. */
internal fun hzQuestionTypeOther(value: List<String>, text: String, multiple: Boolean): List<String> = when {
    text.isEmpty() || HzQuestionAnswer.Other in value -> value
    multiple -> value.filter { it != HzQuestionAnswer.More } + HzQuestionAnswer.Other
    else -> listOf(HzQuestionAnswer.Other)
}

/** Whether Send may send: something picked, and Other has text when it is picked. */
internal fun hzQuestionReady(value: List<String>, other: String): Boolean =
    value.isNotEmpty() && (HzQuestionAnswer.Other !in value || other.isNotBlank())

/** The footer's status line. */
internal fun hzQuestionStatusLine(status: HzQuestionStatus, value: List<String>, multiple: Boolean): String {
    val count = value.count { it != HzQuestionAnswer.More }
    return when {
        status == HzQuestionStatus.Sending -> "Sending…"
        HzQuestionAnswer.More in value -> "Tell me more · not sent yet"
        count == 0 -> "Nothing picked yet"
        multiple -> "$count picked"
        else -> "$count picked · not sent yet"
    }
}

/** The answered badge's text: the picked labels, the Other text, "Tell me more". */
internal fun hzQuestionAnswerText(options: List<HzQuestionOption>, value: List<String>, other: String): String =
    (options.filter { it.id in value }.map { it.label } +
        listOfNotNull(other.trim().takeIf { HzQuestionAnswer.Other in value && it.isNotEmpty() }) +
        listOfNotNull("Tell me more".takeIf { HzQuestionAnswer.More in value })).joinToString(", ")

/** The option that starts open: the first picked (or, with nothing picked, recommended) option with details; none in multiple mode. */
internal fun hzQuestionFirstOpen(options: List<HzQuestionOption>, value: List<String>, multiple: Boolean): String? =
    if (multiple) null else options.firstOrNull { (it.id in value || (value.isEmpty() && it.recommended)) && it.hasDetails }?.id

// endregion

// region ReviewFinding

/** Web `FindingSeverity`, with its badge label. */
enum class HzFindingSeverity(val label: String) { Blocker("Blocker"), Major("Major"), Minor("Minor"), Nit("Nit") }

/** Web `FindingStatus`: `Applying` shows Apply fix busy; resolved and dismissed findings are settled (collapsed). */
enum class HzFindingStatus {
    Open, Applying, Resolved, Dismissed;

    val settled: Boolean get() = this == Resolved || this == Dismissed
}

/**
 * One code review finding (web `Finding`): flagged lines [line]–[endLine] of [file]; [code] is the excerpt starting at
 * [codeStart] (default [line]); [fix] the suggested fix as unified diff lines ("+", "-", " ") from [fixStart] (default
 * [codeStart]); [resolution] shows on a settled finding.
 */
data class HzFinding(
    val id: String,
    val severity: HzFindingSeverity,
    val title: String,
    val file: String,
    val line: Int,
    val endLine: Int? = null,
    val reviewer: String? = null,
    val category: String? = null,
    val code: String? = null,
    val codeStart: Int? = null,
    val reasoning: String? = null,
    val fix: List<String> = emptyList(),
    val fixStart: Int? = null,
    val status: HzFindingStatus = HzFindingStatus.Open,
    val resolution: String? = null,
    val replies: List<HzThreadReply> = emptyList(),
)

/** The file's name without its directories. */
internal val HzFinding.baseName: String get() = file.substring(file.lastIndexOf('/') + 1)

/** "43–45" or "43". */
internal val HzFinding.span: String get() = if (endLine != null && endLine != line) "$line–$endLine" else "$line"

/** "Found by Reviewer · correctness". */
internal val HzFinding.foundBy: String
    get() = listOfNotNull(reviewer?.let { "Found by $it" }, category).joinToString(" · ")

/** The file extension, lower case ("ts"). */
internal val HzFinding.extension: String get() = file.substring(file.lastIndexOf('.') + 1).lowercase()

/** One row of a suggested fix: its text without the sign, the sign (`+`, `-` or none), and its old / new numbers. */
internal data class HzFixRow(val text: String, val sign: Char?, val oldNo: Int?, val newNo: Int?)

/** The fix's rows, numbered on both sides from [HzFinding.fixStart]. */
internal fun HzFinding.fixRows(): List<HzFixRow> {
    var o = fixStart ?: codeStart ?: line
    var n = o
    return fix.map { raw ->
        val sign = raw.firstOrNull()?.takeIf { it == '+' || it == '-' }
        val text = if (sign != null || raw.startsWith(" ")) raw.drop(1) else raw
        when (sign) {
            '+' -> HzFixRow(text, sign, null, n++)
            '-' -> HzFixRow(text, sign, o++, null)
            else -> HzFixRow(text, null, o++, n++)
        }
    }
}

// endregion
