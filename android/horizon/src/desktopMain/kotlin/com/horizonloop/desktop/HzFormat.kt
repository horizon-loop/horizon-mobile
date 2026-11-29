package com.horizonloop.desktop

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/** Web `formatDuration`: `340ms` under a second, `4.2s` from one second up. */
fun hzFormatDuration(ms: Long): String =
    if (ms < 1000) "${ms}ms" else "${fixed(ms / 1000.0, 1)}s"

/** Web `formatTokens`: 840, 1.2k, 84.2k, 200k, 1.24M. */
fun hzFormatTokens(n: Long): String {
    if (abs(n) < 1000) return n.toString()
    val k = BigDecimal(n / 1000.0).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros()
    if (k.abs() < BigDecimal(1000)) return "${k.toPlainString()}k"
    return "${BigDecimal(n / 1_000_000.0).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()}M"
}

/** JavaScript `Number.prototype.toFixed`: [digits] decimals, halves away from zero. */
internal fun fixed(v: Double, digits: Int): String = BigDecimal(v).setScale(digits, RoundingMode.HALF_UP).toPlainString()

/** Web `mmss` of AgentStatus: whole seconds as `MM:SS`. */
fun hzFormatClock(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%02d:%02d".format(s / 60, s % 60)
}
