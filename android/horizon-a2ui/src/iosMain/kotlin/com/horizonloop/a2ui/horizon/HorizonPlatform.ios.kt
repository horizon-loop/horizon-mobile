package com.horizonloop.a2ui.horizon

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.UniformTypeIdentifiers.UTType
import platform.UniformTypeIdentifiers.UTTypeItem
import platform.darwin.NSObject

// iOS pieces of the HorizonUI views: the sheet window (a full-screen dialog without a scrim) and FileDrop's
// UIDocumentPickerViewController.

@Composable
internal actual fun MobileSheetWindow(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, usePlatformInsets = false, scrimColor = Color.Transparent),
        content = content,
    )
}

@Composable
internal actual fun rememberDocumentPicker(
    accept: String?,
    multiple: Boolean,
    onPicked: (List<Map<String, Any?>>) -> Unit,
): () -> Unit {
    val latest by rememberUpdatedState(onPicked)
    // The picker holds its delegate weakly: the remembered delegate outlives the presentation.
    val delegate = remember { PickerDelegate() }
    delegate.onPicked = { latest(it) }
    return {
        val picker = UIDocumentPickerViewController(forOpeningContentTypes = contentTypes(accept), asCopy = true)
        picker.allowsMultipleSelection = multiple
        picker.delegate = delegate
        topController()?.presentViewController(picker, animated = true, completion = null)
    }
}

private class PickerDelegate : NSObject(), UIDocumentPickerDelegateProtocol {
    var onPicked: (List<Map<String, Any?>>) -> Unit = {}

    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
        val files = didPickDocumentsAtURLs.mapNotNull { (it as? NSURL)?.let(::describe) }
        if (files.isNotEmpty()) onPicked(files)
    }
}

/** `accept` (".png", "image/" wildcards, MIME types, comma-separated) as content types; any item when empty. */
private fun contentTypes(accept: String?): List<UTType> {
    val types = accept.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.mapNotNull { entry ->
        when {
            entry.startsWith(".") -> UTType.typeWithFilenameExtension(entry.drop(1).lowercase())
            entry.endsWith("/*") -> UTType.typeWithIdentifier("public.${entry.dropLast(2)}")
            else -> UTType.typeWithMIMEType(entry)
        }
    }
    return types.ifEmpty { listOf(UTTypeItem) }
}

@OptIn(ExperimentalForeignApi::class)
private fun describe(url: NSURL): Map<String, Any?> {
    val name = url.lastPathComponent ?: "file"
    val size = url.path?.let { NSFileManager.defaultManager.attributesOfItemAtPath(it, null) }
        ?.get(NSFileSize)?.let { (it as? NSNumber)?.longLongValue } ?: 0L
    val type = url.pathExtension?.let { UTType.typeWithFilenameExtension(it)?.preferredMIMEType } ?: "application/octet-stream"
    return mapOf("name" to name, "size" to size, "type" to type)
}

private fun topController(): UIViewController? {
    var controller = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (controller?.presentedViewController != null) controller = controller.presentedViewController
    return controller
}
