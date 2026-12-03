package com.horizonloop.a2ui.core

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** The error categories of the A2UI SDKs (`A2uiParseError`, `A2uiValidationError`, ...). */
public enum class ErrorKind {
    /** Malformed JSON or a message that is not an A2UI envelope. */
    Parse,

    /** A message that names an unknown component or property, misses a required field, or breaks a catalog rule. */
    Validation,

    /** Surface lifecycle faults: duplicate `createSurface`, updates to an unknown surface, duplicate ids. */
    Integrity,

    /** Component graph cycles or nesting past the depth limit. */
    Recursion,

    /** A catalog that cannot be found or resolved. */
    Catalog,

    /** An invalid JSON Pointer or a write the data model refuses. */
    Data,

    /** A template or function call that does not parse or cannot be evaluated. */
    Expression,

    /** A renderer function that ran and failed. */
    Execution,
}

/** Wire codes sent to the agent in `error` and `rendererFunctionResponse.error`. */
public object ErrorCode {
    public const val VALIDATION_FAILED: String = "VALIDATION_FAILED"
    public const val INTEGRITY_ERROR: String = "INTEGRITY_ERROR"
    public const val CATALOG_NOT_FOUND: String = "CATALOG_NOT_FOUND"
    public const val EXPRESSION_ERROR: String = "EXPRESSION_ERROR"
    public const val EXECUTION_ERROR: String = "EXECUTION_ERROR"
    public const val INVALID_FUNCTION_CALL: String = "INVALID_FUNCTION_CALL"
    public const val UNALLOWED_PARENT: String = "UNALLOWED_PARENT"
    public const val UNALLOWED_CHILD: String = "UNALLOWED_CHILD"
    public const val INVALID_ACTION: String = "INVALID_ACTION"
    public const val DATA_ERROR: String = "DATA_ERROR"
    public const val RECURSION_LIMIT_EXCEEDED: String = "RECURSION_LIMIT_EXCEEDED"
}

/**
 * An A2UI error: a category ([kind], for the host and tests) and the wire [code] the renderer reports to the agent
 * in an `error` message. Thrown by the engine where the Rust original returns `Err`; the public processor and session
 * methods catch it and return it.
 */
public class A2uiError(
    public val kind: ErrorKind,
    message: String,
    /** Wire code (see [ErrorCode]). */
    public val code: String = defaultCode(kind),
    public val surfaceId: String? = null,
    /** JSON Pointer into the offending message (`/components/0/text`). */
    public val path: String? = null,
    public val functionCallId: String? = null,
) : Exception(message) {
    override val message: String get() = super.message ?: ""

    private fun copy(
        code: String = this.code,
        surfaceId: String? = this.surfaceId,
        path: String? = this.path,
        functionCallId: String? = this.functionCallId,
    ): A2uiError = A2uiError(kind, message, code, surfaceId, path, functionCallId)

    public fun withCode(code: String): A2uiError = copy(code = code)

    /** Sets the surface unless one is set. */
    public fun withSurface(surfaceId: String): A2uiError = copy(surfaceId = this.surfaceId ?: surfaceId)

    /** Sets the path unless one is set. */
    public fun withPath(path: String): A2uiError = copy(path = this.path ?: path)

    public fun withCall(functionCallId: String): A2uiError = copy(functionCallId = functionCallId)

    /**
     * The `error` payload of a renderer-to-agent message: `{code, functionCallId? | surfaceId?, path?, message}`.
     * `surfaceId` and `functionCallId` are mutually exclusive on the wire; the call id wins.
     */
    public fun toWire(): JsonObject {
        val error = LinkedHashMap<String, kotlinx.serialization.json.JsonElement>()
        error["code"] = JsonPrimitive(code)
        if (functionCallId != null) error["functionCallId"] = JsonPrimitive(functionCallId)
        else if (surfaceId != null) error["surfaceId"] = JsonPrimitive(surfaceId)
        if (path != null) error["path"] = JsonPrimitive(path)
        error["message"] = JsonPrimitive(message)
        return JsonObject(error)
    }

    override fun toString(): String = "$kind ($code): $message"

    override fun equals(other: Any?): Boolean = other is A2uiError && other.kind == kind && other.code == code &&
        other.message == message && other.surfaceId == surfaceId && other.path == path &&
        other.functionCallId == functionCallId

    override fun hashCode(): Int = (kind.hashCode() * 31 + code.hashCode()) * 31 + message.hashCode()

    public companion object {
        public fun defaultCode(kind: ErrorKind): String = when (kind) {
            ErrorKind.Integrity -> ErrorCode.INTEGRITY_ERROR
            ErrorKind.Recursion -> ErrorCode.RECURSION_LIMIT_EXCEEDED
            ErrorKind.Catalog -> ErrorCode.CATALOG_NOT_FOUND
            ErrorKind.Data -> ErrorCode.DATA_ERROR
            ErrorKind.Expression -> ErrorCode.EXPRESSION_ERROR
            ErrorKind.Execution -> ErrorCode.EXECUTION_ERROR
            ErrorKind.Parse, ErrorKind.Validation -> ErrorCode.VALIDATION_FAILED
        }

        public fun parse(message: String): A2uiError = A2uiError(ErrorKind.Parse, message)
        public fun validation(message: String): A2uiError = A2uiError(ErrorKind.Validation, message)
        public fun integrity(message: String): A2uiError = A2uiError(ErrorKind.Integrity, message)
        public fun recursion(message: String): A2uiError = A2uiError(ErrorKind.Recursion, message)
        public fun catalog(message: String): A2uiError = A2uiError(ErrorKind.Catalog, message)
        public fun data(message: String): A2uiError = A2uiError(ErrorKind.Data, message)
        public fun expression(message: String): A2uiError = A2uiError(ErrorKind.Expression, message)
        public fun execution(message: String): A2uiError = A2uiError(ErrorKind.Execution, message)
    }
}
