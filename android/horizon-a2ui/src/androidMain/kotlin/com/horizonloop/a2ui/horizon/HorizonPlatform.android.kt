package com.horizonloop.a2ui.horizon

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

// Android pieces of the HorizonUI views: the sheet window (a full-screen dialog without the window dim) and
// FileDrop's system document picker.

@Composable
internal actual fun MobileSheetWindow(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }
        content()
    }
}

@Composable
internal actual fun rememberDocumentPicker(
    accept: String?,
    multiple: Boolean,
    onPicked: (List<Map<String, Any?>>) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val latest by rememberUpdatedState(onPicked)
    val picked: (List<Uri>) -> Unit = { uris -> if (uris.isNotEmpty()) latest(uris.map { describe(context, it) }) }
    val pickMany = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), picked)
    val pickOne = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> picked(listOfNotNull(uri)) }
    val types = mimeTypes(accept)
    return { if (multiple) pickMany.launch(types) else pickOne.launch(types) }
}

/** `accept` (".png", "image/" wildcards, "application/pdf", comma-separated) as MIME types; anything when empty. */
private fun mimeTypes(accept: String?): Array<String> {
    val types = accept.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.mapNotNull { entry ->
        if (entry.startsWith(".")) MimeTypeMap.getSingleton().getMimeTypeFromExtension(entry.drop(1).lowercase()) else entry
    }
    return if (types.isEmpty()) arrayOf("*/*") else types.distinct().toTypedArray()
}

private fun describe(context: Context, uri: Uri): Map<String, Any?> {
    var name = uri.lastPathSegment ?: "file"
    var size = 0L
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.let { name = it }
                    if (!cursor.isNull(1)) size = cursor.getLong(1)
                }
            }
    }
    val type = context.contentResolver.getType(uri) ?: "application/octet-stream"
    return mapOf("name" to name, "size" to size, "type" to type)
}
