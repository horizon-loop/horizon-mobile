package com.horizonloop.a2ui.core

import kotlinx.serialization.json.JsonElement

/** Where an expression is evaluated: the data context path and the indices of the enclosing list templates. */
public data class Scope(val path: String, val indices: List<Int>) {
    /** The scope of item [index] of the list at [listPath] (an absolute pointer). */
    public fun item(listPath: String, index: Int): Scope =
        Scope("${listPath.trimEnd('/')}/$index", indices + index)

    public companion object {
        public val Root: Scope = Scope("/", emptyList())
    }
}

/** Why an expression is evaluated. Only actions carry user activation. */
public enum class Mode {
    /** A component property. */
    Binding,

    /** A check rule condition. */
    Check,

    /** An action the user triggered. */
    Action,
}

/** A side effect a local function asked for; the host performs it (the session opens URLs). */
public sealed class Effect {
    public data class OpenUrl(val url: String) : Effect()

    /** A local function's write to the data model, applied when its action finishes. */
    public data class Write(val surfaceId: String, val path: String, val value: JsonElement) : Effect()
}
