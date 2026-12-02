package com.horizonloop.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A HorizonUI icon: Lucide outline paths on its 24-unit grid, stroked with round caps and joins. The web draws every
 * icon at stroke 1.6 (scaled with the icon, Lucide's `absoluteStrokeWidth={false}`), 16px by default.
 */
@Immutable
class HzIcon(val name: String, val paths: List<String>) {
    /** The vector at [strokeWidth] (24-unit grid). */
    fun vector(strokeWidth: Float = STROKE): ImageVector =
        if (strokeWidth == STROKE) default else build(strokeWidth)

    private val default: ImageVector by lazy { build(STROKE) }

    private fun build(strokeWidth: Float): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            for (d in paths) {
                addPath(
                    pathData = addPathNodes(d),
                    fill = null,
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = strokeWidth,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    override fun toString() = "HzIcon($name)"

    companion object {
        /** The web's stroke (`Icons.*` default `strokeWidth` 1.6 on the 24 grid). */
        const val STROKE = 1.6f
    }
}

/**
 * The icon size a container gives its icons (web `[&_svg]:size-*` on buttons, keys and rows); 16 by default, the
 * web `Icons.*` default.
 */
val LocalHzIconSize = compositionLocalOf { 16.dp }

/** Draws [icon] at [size] (default: the container's [LocalHzIconSize]) in [color] (default: the content colour). */
@Composable
fun HzIcon(
    icon: HzIcon,
    modifier: Modifier = Modifier,
    size: Dp = LocalHzIconSize.current,
    color: Color = LocalHzContentColor.current,
    strokeWidth: Float = HzIcon.STROKE,
) {
    Image(
        painter = rememberVectorPainter(icon.vector(strokeWidth)),
        contentDescription = null,
        modifier = modifier.size(size),
        colorFilter = ColorFilter.tint(color),
    )
}

private fun icon(name: String, vararg paths: String) = HzIcon(name, paths.toList())

/**
 * The web library's `Icons` (`horizon-ui/src/icons/index.ts`), same names, with the path data of the Lucide icon each
 * one wraps (lucide-react 1.49.0, ISC). Circles, ellipses, rects, lines and polylines are written as equivalent paths.
 */
object HzIcons {
    /** Lucide `chevron-right`. */
    val ChevronRight: HzIcon = icon("ChevronRight", "m9 18 6-6-6-6")
    /** Lucide `chevron-down`. */
    val ChevronDown: HzIcon = icon("ChevronDown", "m6 9 6 6 6-6")
    /** Lucide `chevron-up`. */
    val ChevronUp: HzIcon = icon("ChevronUp", "m18 15-6-6-6 6")
    /** Lucide `chevron-left`. */
    val ChevronLeft: HzIcon = icon("ChevronLeft", "m15 18-6-6 6-6")
    /** Lucide `chevrons-up-down`. */
    val ChevronsUpDown: HzIcon = icon("ChevronsUpDown", "m7 15 5 5 5-5", "m7 9 5-5 5 5")
    /** Lucide `arrow-right`. */
    val ArrowRight: HzIcon = icon("ArrowRight", "M5 12h14", "m12 5 7 7-7 7")
    /** Lucide `arrow-left`. */
    val ArrowLeft: HzIcon = icon("ArrowLeft", "m12 19-7-7 7-7", "M19 12H5")
    /** Lucide `arrow-up`. */
    val ArrowUp: HzIcon = icon("ArrowUp", "m5 12 7-7 7 7", "M12 19V5")
    /** Lucide `arrow-down`. */
    val ArrowDown: HzIcon = icon("ArrowDown", "M12 5v14", "m19 12-7 7-7-7")
    /** Lucide `arrow-up-right`. */
    val ArrowUpRight: HzIcon = icon("ArrowUpRight", "M7 7h10v10", "M7 17 17 7")
    /** Lucide `menu`. */
    val Menu: HzIcon = icon("Menu", "M4 5h16", "M4 12h16", "M4 19h16")
    /** Lucide `panel-left`. */
    val PanelLeft: HzIcon = icon("PanelLeft", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z", "M9 3v18")
    /** Lucide `panel-right`. */
    val PanelRight: HzIcon = icon("PanelRight", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z", "M15 3v18")
    /** Lucide `panel-bottom`. */
    val PanelBottom: HzIcon = icon("PanelBottom", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z", "M3 15h18")
    /** Lucide `layout-dashboard`. */
    val Layout: HzIcon = icon("Layout", "M4 3h5a1 1 0 0 1 1 1v7a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-7a1 1 0 0 1 1 -1z", "M15 3h5a1 1 0 0 1 1 1v3a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-3a1 1 0 0 1 1 -1z", "M15 12h5a1 1 0 0 1 1 1v7a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-7a1 1 0 0 1 1 -1z", "M4 16h5a1 1 0 0 1 1 1v3a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-3a1 1 0 0 1 1 -1z")
    /** Lucide `layout-grid`. */
    val Grid: HzIcon = icon("Grid", "M4 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z", "M15 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z", "M15 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z", "M4 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z")
    /** Lucide `list`. */
    val List: HzIcon = icon("List", "M3 5h.01", "M3 12h.01", "M3 19h.01", "M8 5h13", "M8 12h13", "M8 19h13")
    /** Lucide `list-tree`. */
    val Tree: HzIcon = icon("Tree", "M8 5h13", "M13 12h8", "M13 19h8", "M3 10a2 2 0 0 0 2 2h3", "M3 5v12a2 2 0 0 0 2 2h3")
    /** Lucide `folder-tree`. */
    val FolderTree: HzIcon = icon("FolderTree", "M20 10a1 1 0 0 0 1-1V6a1 1 0 0 0-1-1h-2.5a1 1 0 0 1-.8-.4l-.9-1.2A1 1 0 0 0 15 3h-2a1 1 0 0 0-1 1v5a1 1 0 0 0 1 1Z", "M20 21a1 1 0 0 0 1-1v-3a1 1 0 0 0-1-1h-2.9a1 1 0 0 1-.88-.55l-.42-.85a1 1 0 0 0-.92-.6H13a1 1 0 0 0-1 1v5a1 1 0 0 0 1 1Z", "M3 5a2 2 0 0 0 2 2h3", "M3 3v13a2 2 0 0 0 2 2h3")
    /** Lucide `plus`. */
    val Plus: HzIcon = icon("Plus", "M5 12h14", "M12 5v14")
    /** Lucide `minus`. */
    val Minus: HzIcon = icon("Minus", "M5 12h14")
    /** Lucide `x`. */
    val Close: HzIcon = icon("Close", "M18 6 6 18", "m6 6 12 12")
    /** Lucide `check`. */
    val Check: HzIcon = icon("Check", "M20 6 9 17l-5-5")
    /** Lucide `search`. */
    val Search: HzIcon = icon("Search", "m21 21-4.34-4.34", "M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0z")
    /** Lucide `list-filter`. */
    val Filter: HzIcon = icon("Filter", "M2 5h20", "M6 12h12", "M9 19h6")
    /** Lucide `arrow-up-narrow-wide`. */
    val SortAsc: HzIcon = icon("SortAsc", "m3 8 4-4 4 4", "M7 4v16", "M11 12h4", "M11 16h7", "M11 20h10")
    /** Lucide `arrow-down-wide-narrow`. */
    val SortDesc: HzIcon = icon("SortDesc", "m3 16 4 4 4-4", "M7 20V4", "M11 4h10", "M11 8h7", "M11 12h4")
    /** Lucide `rotate-cw`. */
    val Refresh: HzIcon = icon("Refresh", "M21 12a9 9 0 1 1-9-9c2.52 0 4.93 1 6.74 2.74L21 8", "M21 3v5h-5")
    /** Lucide `undo-2`. */
    val Undo: HzIcon = icon("Undo", "M9 14 4 9l5-5", "M4 9h10.5a5.5 5.5 0 0 1 5.5 5.5a5.5 5.5 0 0 1-5.5 5.5H11")
    /** Lucide `redo-2`. */
    val Redo: HzIcon = icon("Redo", "m15 14 5-5-5-5", "M20 9H9.5A5.5 5.5 0 0 0 4 14.5A5.5 5.5 0 0 0 9.5 20H13")
    /** Lucide `copy`. */
    val Copy: HzIcon = icon("Copy", "M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z", "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2")
    /** Lucide `copy-plus`. */
    val CopyPlus: HzIcon = icon("CopyPlus", "M15 12L15 18", "M12 15L18 15", "M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z", "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2")
    /** Lucide `clipboard`. */
    val Clipboard: HzIcon = icon("Clipboard", "M9 2h6a1 1 0 0 1 1 1v2a1 1 0 0 1 -1 1h-6a1 1 0 0 1 -1 -1v-2a1 1 0 0 1 1 -1z", "M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2")
    /** Lucide `scissors`. */
    val Cut: HzIcon = icon("Cut", "M3 6a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "M8.12 8.12 12 12", "M20 4 8.12 15.88", "M3 18a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "M14.8 14.8 20 20")
    /** Lucide `trash`. */
    val Trash: HzIcon = icon("Trash", "M10 11v6", "M14 11v6", "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6", "M3 6h18", "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2")
    /** Lucide `pencil`. */
    val Edit: HzIcon = icon("Edit", "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z", "m15 5 4 4")
    /** Lucide `pen-line`. */
    val PenLine: HzIcon = icon("PenLine", "M13 21h8", "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z")
    /** Lucide `save`. */
    val Save: HzIcon = icon("Save", "M15.2 3a2 2 0 0 1 1.4.6l3.8 3.8a2 2 0 0 1 .6 1.4V19a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", "M17 21v-7a1 1 0 0 0-1-1H8a1 1 0 0 0-1 1v7", "M7 3v4a1 1 0 0 0 1 1h7")
    /** Lucide `download`. */
    val Download: HzIcon = icon("Download", "M12 15V3", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4", "m7 10 5 5 5-5")
    /** Lucide `upload`. */
    val Upload: HzIcon = icon("Upload", "M12 3v12", "m17 8-5-5-5 5", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4")
    /** Lucide `share`. */
    val Share: HzIcon = icon("Share", "M12 2v13", "m16 6-4-4-4 4", "M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8")
    /** Lucide `link`. */
    val Link: HzIcon = icon("Link", "M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71", "M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71")
    /** Lucide `external-link`. */
    val ExternalLink: HzIcon = icon("ExternalLink", "M15 3h6v6", "M10 14 21 3", "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6")
    /** Lucide `ellipsis`. */
    val MoreHorizontal: HzIcon = icon("MoreHorizontal", "M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M18 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M4 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z")
    /** Lucide `ellipsis-vertical`. */
    val MoreVertical: HzIcon = icon("MoreVertical", "M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M11 5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M11 19a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z")
    /** Lucide `settings`. */
    val Settings: HzIcon = icon("Settings", "M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319-1.915", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
    /** Lucide `sliders-horizontal`. */
    val Sliders: HzIcon = icon("Sliders", "M10 5H3", "M12 19H3", "M14 3v4", "M16 17v4", "M21 12h-9", "M21 19h-5", "M21 5h-7", "M8 10v4", "M8 12H3")
    /** Lucide `pin`. */
    val Pin: HzIcon = icon("Pin", "M12 17v5", "M9 10.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-.76a2 2 0 0 0-1.11-1.79l-1.78-.9A2 2 0 0 1 15 10.76V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H8a2 2 0 0 0 0 4 1 1 0 0 1 1 1z")
    /** Lucide `pin-off`. */
    val PinOff: HzIcon = icon("PinOff", "M12 17v5", "M15 9.34V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H7.89", "m2 2 20 20", "M9 9v1.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h11")
    /** Lucide `eye`. */
    val Eye: HzIcon = icon("Eye", "M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
    /** Lucide `eye-off`. */
    val EyeOff: HzIcon = icon("EyeOff", "M10.733 5.076a10.744 10.744 0 0 1 11.205 6.575 1 1 0 0 1 0 .696 10.747 10.747 0 0 1-1.444 2.49", "M14.084 14.158a3 3 0 0 1-4.242-4.242", "M17.479 17.499a10.75 10.75 0 0 1-15.417-5.151 1 1 0 0 1 0-.696 10.75 10.75 0 0 1 4.446-5.143", "m2 2 20 20")
    /** Lucide `lock`. */
    val Lock: HzIcon = icon("Lock", "M5 11h14a2 2 0 0 1 2 2v7a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-7a2 2 0 0 1 2 -2z", "M7 11V7a5 5 0 0 1 10 0v4")
    /** Lucide `lock-open`. */
    val Unlock: HzIcon = icon("Unlock", "M5 11h14a2 2 0 0 1 2 2v7a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-7a2 2 0 0 1 2 -2z", "M7 11V7a5 5 0 0 1 9.9-1")
    /** Lucide `maximize-2`. */
    val Maximize: HzIcon = icon("Maximize", "M15 3h6v6", "m21 3-7 7", "m3 21 7-7", "M9 21H3v-6")
    /** Lucide `minimize-2`. */
    val Minimize: HzIcon = icon("Minimize", "m14 10 7-7", "M20 10h-6V4", "m3 21 7-7", "M4 14h6v6")
    /** Lucide `chevrons-up-down`. */
    val Expand: HzIcon = icon("Expand", "m7 15 5 5 5-5", "m7 9 5-5 5 5")
    /** Lucide `chevrons-down-up`. */
    val Collapse: HzIcon = icon("Collapse", "m7 20 5-5 5 5", "m7 4 5 5 5-5")
    /** Lucide `locate-fixed`. */
    val Locate: HzIcon = icon("Locate", "M2 12L5 12", "M19 12L22 12", "M12 2L12 5", "M12 19L12 22", "M5 12a7 7 0 1 0 14 0a7 7 0 1 0 -14 0z", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
    /** Lucide `grip-vertical`. */
    val Drag: HzIcon = icon("Drag", "M8 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M8 5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M8 19a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M14 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M14 5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M14 19a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z")
    /** Lucide `scan`. */
    val Scan: HzIcon = icon("Scan", "M3 7V5a2 2 0 0 1 2-2h2", "M17 3h2a2 2 0 0 1 2 2v2", "M21 17v2a2 2 0 0 1-2 2h-2", "M7 21H5a2 2 0 0 1-2-2v-2")
    /** Lucide `zoom-in`. */
    val ZoomIn: HzIcon = icon("ZoomIn", "M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0z", "M21 21L16.65 16.65", "M11 8L11 14", "M8 11L14 11")
    /** Lucide `zoom-out`. */
    val ZoomOut: HzIcon = icon("ZoomOut", "M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0z", "M21 21L16.65 16.65", "M8 11L14 11")
    /** Lucide `mouse-pointer-2`. */
    val Pointer: HzIcon = icon("Pointer", "M4.037 4.688a.495.495 0 0 1 .651-.651l16 6.5a.5.5 0 0 1-.063.947l-6.124 1.58a2 2 0 0 0-1.438 1.435l-1.579 6.126a.5.5 0 0 1-.947.063z")
    /** Lucide `type`. */
    val Type: HzIcon = icon("Type", "M12 4v16", "M4 7V5a1 1 0 0 1 1-1h14a1 1 0 0 1 1 1v2", "M9 20h6")
    /** Lucide `sticky-note`. */
    val StickyNote: HzIcon = icon("StickyNote", "M21 9a2.4 2.4 0 0 0-.706-1.706l-3.588-3.588A2.4 2.4 0 0 0 15 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2z", "M15 3v5a1 1 0 0 0 1 1h5")
    /** Lucide `image`. */
    val Image: HzIcon = icon("Image", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z", "M7 9a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z", "m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21")
    /** Lucide `play`. */
    val Play: HzIcon = icon("Play", "M5 5a2 2 0 0 1 3.008-1.728l11.997 6.998a2 2 0 0 1 .003 3.458l-12 7A2 2 0 0 1 5 19z")
    /** Lucide `pause`. */
    val Pause: HzIcon = icon("Pause", "M15 3h3a1 1 0 0 1 1 1v16a1 1 0 0 1 -1 1h-3a1 1 0 0 1 -1 -1v-16a1 1 0 0 1 1 -1z", "M6 3h3a1 1 0 0 1 1 1v16a1 1 0 0 1 -1 1h-3a1 1 0 0 1 -1 -1v-16a1 1 0 0 1 1 -1z")
    /** Lucide `square`. */
    val Stop: HzIcon = icon("Stop", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z")
    /** Lucide `bug`. */
    val Debug: HzIcon = icon("Debug", "M12 20v-9", "M14 7a4 4 0 0 1 4 4v3a6 6 0 0 1-12 0v-3a4 4 0 0 1 4-4z", "M14.12 3.88 16 2", "M21 21a4 4 0 0 0-3.81-4", "M21 5a4 4 0 0 1-3.55 3.97", "M22 13h-4", "M3 21a4 4 0 0 1 3.81-4", "M3 5a4 4 0 0 0 3.55 3.97", "M6 13H2", "m8 2 1.88 1.88", "M9 7.13V6a3 3 0 1 1 6 0v1.13")
    /** Lucide `rotate-ccw`. */
    val Rerun: HzIcon = icon("Rerun", "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5")
    /** Lucide `redo-dot`. */
    val StepOver: HzIcon = icon("StepOver", "M11 17a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M21 7v6h-6", "M3 17a9 9 0 0 1 9-9 9 9 0 0 1 6 2.3l3 2.7")
    /** Lucide `arrow-down-to-dot`. */
    val StepInto: HzIcon = icon("StepInto", "M12 2v14", "m19 9-7 7-7-7", "M11 21a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z")
    /** Lucide `arrow-up-from-dot`. */
    val StepOut: HzIcon = icon("StepOut", "m5 9 7-7 7 7", "M12 16V2", "M11 21a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z")
    /** Lucide `circle-dot`. */
    val Breakpoint: HzIcon = icon("Breakpoint", "M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z")
    /** Lucide `square-terminal`. */
    val Terminal: HzIcon = icon("Terminal", "m7 11 2-2-2-2", "M11 13h4", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z")
    /** Lucide `hammer`. */
    val Build: HzIcon = icon("Build", "m15 12-9.373 9.373a1 1 0 0 1-3.001-3L12 9", "m18 15 4-4", "m21.5 11.5-1.914-1.914A2 2 0 0 1 19 8.172v-.344a2 2 0 0 0-.586-1.414l-1.657-1.657A6 6 0 0 0 12.516 3H9l1.243 1.243A6 6 0 0 1 12 8.485V10l2 2h1.172a2 2 0 0 1 1.414.586L18.5 14.5")
    /** Lucide `rocket`. */
    val Rocket: HzIcon = icon("Rocket", "M12 15v5s3.03-.55 4-2c1.08-1.62 0-5 0-5", "M4.5 16.5c-1.5 1.26-2 5-2 5s3.74-.5 5-2c.71-.84.7-2.13-.09-2.91a2.18 2.18 0 0 0-2.91-.09", "M9 12a22 22 0 0 1 2-3.95A12.88 12.88 0 0 1 22 2c0 2.72-.78 7.5-6 11a22.4 22.4 0 0 1-4 2z", "M9 12H4s.55-3.03 2-4c1.62-1.08 5 .05 5 .05")
    /** Lucide `flask-conical`. */
    val Test: HzIcon = icon("Test", "M14 2v6a2 2 0 0 0 .245.96l5.51 10.08A2 2 0 0 1 18 22H6a2 2 0 0 1-1.755-2.96l5.51-10.08A2 2 0 0 0 10 8V2", "M6.453 15h11.094", "M8.5 2h7")
    /** Lucide `shield-check`. */
    val Coverage: HzIcon = icon("Coverage", "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z", "m9 12 2 2 4-4")
    /** Lucide `activity`. */
    val Profiler: HzIcon = icon("Profiler", "M22 12h-2.48a2 2 0 0 0-1.93 1.46l-2.35 8.36a.25.25 0 0 1-.48 0L9.24 2.18a.25.25 0 0 0-.48 0l-2.35 8.36A2 2 0 0 1 4.49 12H2")
    /** Lucide `file`. */
    val File: HzIcon = icon("File", "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z", "M14 2v5a1 1 0 0 0 1 1h5")
    /** Lucide `file-text`. */
    val FileText: HzIcon = icon("FileText", "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z", "M14 2v5a1 1 0 0 0 1 1h5", "M10 9H8", "M16 13H8", "M16 17H8")
    /** Lucide `file-code-corner`. */
    val FileCode: HzIcon = icon("FileCode", "M4 12.15V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.706.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2h-3.35", "M14 2v5a1 1 0 0 0 1 1h5", "m5 16-3 3 3 3", "m9 22 3-3-3-3")
    /** Lucide `folder`. */
    val Folder: HzIcon = icon("Folder", "M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z")
    /** Lucide `folder-open`. */
    val FolderOpen: HzIcon = icon("FolderOpen", "m6 14 1.5-2.9A2 2 0 0 1 9.24 10H20a2 2 0 0 1 1.94 2.5l-1.54 6a2 2 0 0 1-1.95 1.5H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h3.9a2 2 0 0 1 1.69.9l.81 1.2a2 2 0 0 0 1.67.9H18a2 2 0 0 1 2 2v2")
    /** Lucide `package`. */
    val Package: HzIcon = icon("Package", "M11 21.73a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73z", "M12 22V12", "M3.29 7 L12 12 L20.71 7", "m7.5 4.27 9 5.15")
    /** Lucide `git-branch`. */
    val GitBranch: HzIcon = icon("GitBranch", "M15 6a9 9 0 0 0-9 9V3", "M15 6a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "M3 18a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
    /** Lucide `git-commit-horizontal`. */
    val GitCommit: HzIcon = icon("GitCommit", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "M3 12L9 12", "M15 12L21 12")
    /** Lucide `git-merge`. */
    val GitMerge: HzIcon = icon("GitMerge", "M15 18a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "M3 6a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "M6 21V9a9 9 0 0 0 9 9")
    /** Lucide `git-pull-request`. */
    val GitPullRequest: HzIcon = icon("GitPullRequest", "M15 18a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "M3 6a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "M13 6h3a2 2 0 0 1 2 2v7", "M6 9L6 21")
    /** Lucide `diff`. */
    val Diff: HzIcon = icon("Diff", "M12 3v14", "M5 10h14", "M5 21h14")
    /** Lucide `rotate-ccw-clock`. */
    val History: HzIcon = icon("History", "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5", "M12 7v5l4 2")
    /** Lucide `database`. */
    val Database: HzIcon = icon("Database", "M3 5a9 3 0 1 0 18 0a9 3 0 1 0 -18 0z", "M3 5V19A9 3 0 0 0 21 19V5", "M3 12A9 3 0 0 0 21 12")
    /** Lucide `table-2`. */
    val Table: HzIcon = icon("Table", "M3 9h18", "M9 3v18", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z")
    /** Lucide `server`. */
    val Server: HzIcon = icon("Server", "M4 2h16a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2z", "M4 14h16a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2z", "M6 6L6.01 6", "M6 18L6.01 18")
    /** Lucide `cloud`. */
    val Cloud: HzIcon = icon("Cloud", "M17.5 19H9a7 7 0 1 1 6.71-9h1.79a4.5 4.5 0 1 1 0 9Z")
    /** Lucide `globe`. */
    val Globe: HzIcon = icon("Globe", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20", "M2 12h20")
    /** Lucide `webhook`. */
    val Api: HzIcon = icon("Api", "M18 16.98h-5.99c-1.1 0-1.95.94-2.48 1.9A4 4 0 0 1 2 17c.01-.7.2-1.4.57-2", "m6 17 3.13-5.78c.53-.97.1-2.18-.5-3.1a4 4 0 1 1 6.89-4.06", "m12 6 3.13 5.73C15.66 12.7 16.9 13 18 13a4 4 0 0 1 0 8")
    /** Lucide `key-round`. */
    val Key: HzIcon = icon("Key", "M2.586 17.414A2 2 0 0 0 2 18.828V21a1 1 0 0 0 1 1h3a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h1a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h.172a2 2 0 0 0 1.414-.586l.814-.814a6.5 6.5 0 1 0-4-4z", "M16 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z")
    /** Lucide `info`. */
    val Info: HzIcon = icon("Info", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M12 16v-4", "M12 8h.01")
    /** Lucide `triangle-alert`. */
    val Warning: HzIcon = icon("Warning", "m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3", "M12 9v4", "M12 17h.01")
    /** Lucide `circle-alert`. */
    val Error: HzIcon = icon("Error", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M12 8L12 12", "M12 16L12.01 16")
    /** Lucide `circle-check`. */
    val Success: HzIcon = icon("Success", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "m16 9-5.5 5.5L8 12")
    /** Lucide `circle-question-mark`. */
    val Help: HzIcon = icon("Help", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3", "M12 17h.01")
    /** Lucide `bell`. */
    val Bell: HzIcon = icon("Bell", "M10.268 21a2 2 0 0 0 3.464 0", "M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326")
    /** Lucide `bell-off`. */
    val BellOff: HzIcon = icon("BellOff", "M10.268 21a2 2 0 0 0 3.464 0", "M17 17H4a1 1 0 0 1-.74-1.673C4.59 13.956 6 12.499 6 8a6 6 0 0 1 .258-1.742", "m2 2 20 20", "M8.668 3.01A6 6 0 0 1 18 8c0 2.687.77 4.653 1.707 6.05")
    /** Lucide `circle`. */
    val Circle: HzIcon = icon("Circle", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z")
    /** Lucide `clock`. */
    val Clock: HzIcon = icon("Clock", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M12 6v6l4 2")
    /** Lucide `loader-circle`. */
    val Loader: HzIcon = icon("Loader", "M21 12a9 9 0 1 1-6.219-8.56")
    /** Lucide `ban`. */
    val Ban: HzIcon = icon("Ban", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M4.929 4.929 19.07 19.071")
    /** Lucide `shield`. */
    val Shield: HzIcon = icon("Shield", "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z")
    /** Lucide `shield-check`. */
    val ShieldCheck: HzIcon = icon("ShieldCheck", "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z", "m9 12 2 2 4-4")
    /** Lucide `flag`. */
    val Flag: HzIcon = icon("Flag", "M4 22V4a1 1 0 0 1 .4-.8A6 6 0 0 1 8 2c3 0 5 2 7.333 2q2 0 3.067-.8A1 1 0 0 1 20 4v10a1 1 0 0 1-.4.8A6 6 0 0 1 16 16c-3 0-5-2-8-2a6 6 0 0 0-4 1.528")
    /** Lucide `star`. */
    val Star: HzIcon = icon("Star", "M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.123 2.123 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.736 3.638a2.123 2.123 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.122 2.122 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.122 2.122 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.122 2.122 0 0 0 1.597-1.16z")
    /** Lucide `bookmark`. */
    val Bookmark: HzIcon = icon("Bookmark", "M17 3a2 2 0 0 1 2 2v15a1 1 0 0 1-1.496.868l-4.512-2.578a2 2 0 0 0-1.984 0l-4.512 2.578A1 1 0 0 1 5 20V5a2 2 0 0 1 2-2z")
    /** Lucide `tag`. */
    val Tag: HzIcon = icon("Tag", "M12.586 2.586A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704a2.426 2.426 0 0 0 3.42 0l6.58-6.58a2.426 2.426 0 0 0 0-3.42z", "M7 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z")
    /** Lucide `inbox`. */
    val Inbox: HzIcon = icon("Inbox", "M22 12 L16 12 L14 15 L10 15 L8 12 L2 12", "M5.45 5.11 2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11z")
    /** Lucide `refresh-cw`. */
    val Synced: HzIcon = icon("Synced", "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8", "M21 3v5h-5", "M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16", "M8 16H3v5")
    /** Lucide `cloud-off`. */
    val Offline: HzIcon = icon("Offline", "M10.94 5.274A7 7 0 0 1 15.71 10h1.79a4.5 4.5 0 0 1 4.222 6.057", "M18.796 18.81A4.5 4.5 0 0 1 17.5 19H9A7 7 0 0 1 5.79 5.78", "m2 2 20 20")
    /** Lucide `user`. */
    val User: HzIcon = icon("User", "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2", "M8 7a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z")
    /** Lucide `users`. */
    val Users: HzIcon = icon("Users", "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2", "M16 3.128a4 4 0 0 1 0 7.744", "M22 21v-2a4 4 0 0 0-3-3.87", "M5 7a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z")
    /** Lucide `bot`. */
    val Bot: HzIcon = icon("Bot", "M12 8V4H8", "M6 8h12a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-12a2 2 0 0 1 -2 -2v-8a2 2 0 0 1 2 -2z", "M2 14h2", "M20 14h2", "M15 13v2", "M9 13v2")
    /** Lucide `message-square`. */
    val Chat: HzIcon = icon("Chat", "M22 17a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 21.286V5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2z")
    /** Lucide `send`. */
    val Send: HzIcon = icon("Send", "M14.536 21.686a.5.5 0 0 0 .937-.024l6.5-19a.496.496 0 0 0-.635-.635l-19 6.5a.5.5 0 0 0-.024.937l7.93 3.18a2 2 0 0 1 1.112 1.11z", "m21.854 2.147-10.94 10.939")
    /** Lucide `mic`. */
    val Mic: HzIcon = icon("Mic", "M12 19v3", "M19 10v2a7 7 0 0 1-14 0v-2", "M12 2h0a3 3 0 0 1 3 3v7a3 3 0 0 1 -3 3h0a3 3 0 0 1 -3 -3v-7a3 3 0 0 1 3 -3z")
    /** Lucide `paperclip`. */
    val Paperclip: HzIcon = icon("Paperclip", "m16 6-8.414 8.586a2 2 0 0 0 2.829 2.829l8.414-8.586a4 4 0 1 0-5.657-5.657l-8.379 8.551a6 6 0 1 0 8.485 8.485l8.379-8.551")
    /** Lucide `at-sign`. */
    val At: HzIcon = icon("At", "M8 12a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z", "M16 8v5a3 3 0 0 0 6 0v-1a10 10 0 1 0-4 8")
    /** Lucide `hash`. */
    val Hash: HzIcon = icon("Hash", "M4 9L20 9", "M4 15L20 15", "M10 3L8 21", "M16 3L14 21")
    /** Lucide `square-slash`. */
    val Slash: HzIcon = icon("Slash", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z", "M9 15L15 9")
    /** Lucide `command`. */
    val Command: HzIcon = icon("Command", "M15 6v12a3 3 0 1 0 3-3H6a3 3 0 1 0 3 3V6a3 3 0 1 0-3 3h12a3 3 0 1 0-3-3")
    /** Lucide `keyboard`. */
    val Keyboard: HzIcon = icon("Keyboard", "M10 8h.01", "M12 12h.01", "M14 8h.01", "M16 12h.01", "M18 8h.01", "M6 8h.01", "M7 16h10", "M8 12h.01", "M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-12a2 2 0 0 1 2 -2z")
    /** Lucide `mail`. */
    val Mail: HzIcon = icon("Mail", "m22 7-8.991 5.727a2 2 0 0 1-2.009 0L2 7", "M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-12a2 2 0 0 1 2 -2z")
    /** Lucide `sparkle`. */
    val Sparkle: HzIcon = icon("Sparkle", "M11.017 2.814a1 1 0 0 1 1.966 0l1.051 5.558a2 2 0 0 0 1.594 1.594l5.558 1.051a1 1 0 0 1 0 1.966l-5.558 1.051a2 2 0 0 0-1.594 1.594l-1.051 5.558a1 1 0 0 1-1.966 0l-1.051-5.558a2 2 0 0 0-1.594-1.594l-5.558-1.051a1 1 0 0 1 0-1.966l5.558-1.051a2 2 0 0 0 1.594-1.594z")
    /** Lucide `sparkles`. */
    val Sparkles: HzIcon = icon("Sparkles", "M11.017 2.814a1 1 0 0 1 1.966 0l1.051 5.558a2 2 0 0 0 1.594 1.594l5.558 1.051a1 1 0 0 1 0 1.966l-5.558 1.051a2 2 0 0 0-1.594 1.594l-1.051 5.558a1 1 0 0 1-1.966 0l-1.051-5.558a2 2 0 0 0-1.594-1.594l-5.558-1.051a1 1 0 0 1 0-1.966l5.558-1.051a2 2 0 0 0 1.594-1.594z", "M20 2v4", "M22 4h-4", "M2 20a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z")
    /** Lucide `wand-sparkles`. */
    val Wand: HzIcon = icon("Wand", "m21.64 3.64-1.28-1.28a1.21 1.21 0 0 0-1.72 0L2.36 18.64a1.21 1.21 0 0 0 0 1.72l1.28 1.28a1.2 1.2 0 0 0 1.72 0L21.64 5.36a1.2 1.2 0 0 0 0-1.72", "m14 7 3 3", "M5 6v4", "M19 14v4", "M10 2v2", "M7 8H3", "M21 16h-4", "M11 3H9")
    /** Lucide `brain`. */
    val Brain: HzIcon = icon("Brain", "M12 18V5", "M15 13a4.17 4.17 0 0 1-3-4 4.17 4.17 0 0 1-3 4", "M17.598 6.5A3 3 0 1 0 12 5a3 3 0 1 0-5.598 1.5", "M17.997 5.125a4 4 0 0 1 2.526 5.77", "M18 18a4 4 0 0 0 2-7.464", "M19.967 17.483A4 4 0 1 1 12 18a4 4 0 1 1-7.967-.517", "M6 18a4 4 0 0 1-2-7.464", "M6.003 5.125a4 4 0 0 0-2.526 5.77")
    /** Lucide `lightbulb`. */
    val Lightbulb: HzIcon = icon("Lightbulb", "M15 14c.2-1 .7-1.7 1.5-2.5 1-.9 1.5-2.2 1.5-3.5A6 6 0 0 0 6 8c0 1 .2 2.2 1.5 3.5.7.7 1.3 1.5 1.5 2.5", "M9 18h6", "M10 22h4")
    /** Lucide `zap`. */
    val Zap: HzIcon = icon("Zap", "M15.914 4a1.5 1.5 0 00-2.474-1.561l-9 9A1.5 1.5 0 005.5 14h4.002a.5.5 0 01.471.666L8.086 20a1.5 1.5 0 002.475 1.56l9-9A1.5 1.5 0 0018.5 10h-3.997a.5.5 0 01-.472-.667z")
    /** Lucide `bot-message-square`. */
    val Agent: HzIcon = icon("Agent", "M12 6V2H8", "M15 11v2", "M2 12h2", "M20 12h2", "M20 16a2 2 0 0 1-2 2H8.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 4 20.286V8a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2z", "M9 11v2")
    /** Lucide `wrench`. */
    val Tool: HzIcon = icon("Tool", "M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.106-3.105c.32-.322.863-.22.983.218a6 6 0 0 1-8.259 7.057l-7.91 7.91a1 1 0 0 1-2.999-3l7.91-7.91a6 6 0 0 1 7.057-8.259c.438.12.54.662.219.984z")
    /** Lucide `thumbs-up`. */
    val ThumbsUp: HzIcon = icon("ThumbsUp", "M15 5.88 14 10h5.83a2 2 0 0 1 1.92 2.56l-2.33 8A2 2 0 0 1 17.5 22H4a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2h2.76a2 2 0 0 0 1.79-1.11L12 2a3.13 3.13 0 0 1 3 3.88Z", "M7 10v12")
    /** Lucide `thumbs-down`. */
    val ThumbsDown: HzIcon = icon("ThumbsDown", "M9 18.12 10 14H4.17a2 2 0 0 1-1.92-2.56l2.33-8A2 2 0 0 1 6.5 2H20a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-2.76a2 2 0 0 0-1.79 1.11L12 22a3.13 3.13 0 0 1-3-3.88Z", "M17 14V2")
    /** Lucide `plug`. */
    val Plug: HzIcon = icon("Plug", "M12 22v-5", "M15 8V2", "M17 8a1 1 0 0 1 1 1v4a4 4 0 0 1-4 4h-4a4 4 0 0 1-4-4V9a1 1 0 0 1 1-1z", "M9 8V2")
    /** Lucide `cpu`. */
    val Cpu: HzIcon = icon("Cpu", "M12 20v2", "M12 2v2", "M17 20v2", "M17 2v2", "M2 12h2", "M2 17h2", "M2 7h2", "M20 12h2", "M20 17h2", "M20 7h2", "M7 20v2", "M7 2v2", "M6 4h12a2 2 0 0 1 2 2v12a2 2 0 0 1 -2 2h-12a2 2 0 0 1 -2 -2v-12a2 2 0 0 1 2 -2z", "M9 8h6a1 1 0 0 1 1 1v6a1 1 0 0 1 -1 1h-6a1 1 0 0 1 -1 -1v-6a1 1 0 0 1 1 -1z")
    /** Lucide `coins`. */
    val Token: HzIcon = icon("Token", "M13.744 17.736a6 6 0 1 1-7.48-7.48", "M15 6h1v4", "m6.134 14.768.866-.5 2 3.464", "M10 8a6 6 0 1 0 12 0a6 6 0 1 0 -12 0z")
    /** Lucide `layers`. */
    val Context: HzIcon = icon("Context", "M12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83z", "M2 12a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 12", "M2 17a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 17")
    /** Lucide `brain-circuit`. */
    val Thinking: HzIcon = icon("Thinking", "M12 5a3 3 0 1 0-5.997.125 4 4 0 0 0-2.526 5.77 4 4 0 0 0 .556 6.588A4 4 0 1 0 12 18Z", "M9 13a4.5 4.5 0 0 0 3-4", "M6.003 5.125A3 3 0 0 0 6.401 6.5", "M3.477 10.896a4 4 0 0 1 .585-.396", "M6 18a4 4 0 0 1-1.967-.516", "M12 13h4", "M12 18h6a2 2 0 0 1 2 2v1", "M12 8h8", "M16 8V5a2 2 0 0 1 2-2", "M15.5 13a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", "M17.5 3a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", "M19.5 21a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", "M19.5 8a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z")
    /** Lucide `sun`. */
    val Sun: HzIcon = icon("Sun", "M8 12a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z", "M12 2v2", "M12 20v2", "m4.93 4.93 1.41 1.41", "m17.66 17.66 1.41 1.41", "M2 12h2", "M20 12h2", "m6.34 17.66-1.41 1.41", "m19.07 4.93-1.41 1.41")
    /** Lucide `moon`. */
    val Moon: HzIcon = icon("Moon", "M20.985 12.486a9 9 0 1 1-9.473-9.472c.405-.022.617.46.402.803a6 6 0 0 0 8.268 8.268c.344-.215.825-.004.803.401")
    /** Lucide `monitor`. */
    val Monitor: HzIcon = icon("Monitor", "M4 3h16a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z", "M8 21L16 21", "M12 17L12 21")
    /** Lucide `palette`. */
    val Palette: HzIcon = icon("Palette", "M12 22a1 1 0 0 1 0-20 10 9 0 0 1 10 9 5 5 0 0 1-5 5h-2.25a1.75 1.75 0 0 0-1.4 2.8l.3.4a1.75 1.75 0 0 1-1.4 2.8z", "M13 6.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", "M17 10.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", "M6 12.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", "M8 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z")
    /** Lucide `chart-line`. */
    val Chart: HzIcon = icon("Chart", "M3 3v16a2 2 0 0 0 2 2h16", "m19 9-5 5-4-4-3 3")
    /** Lucide `chart-column`. */
    val BarChart: HzIcon = icon("BarChart", "M3 3v16a2 2 0 0 0 2 2h16", "M18 17V9", "M13 17V5", "M8 17v-3")
    /** Lucide `chart-pie`. */
    val PieChart: HzIcon = icon("PieChart", "M21 12c.552 0 1.005-.449.95-.998a10 10 0 0 0-8.953-8.951c-.55-.055-.998.398-.998.95v8a1 1 0 0 0 1 1z", "M21.21 15.89A10 10 0 1 1 8 2.83")
    /** Lucide `layers`. */
    val Layers: HzIcon = icon("Layers", "M12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83z", "M2 12a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 12", "M2 17a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 17")
    /** Lucide `box`. */
    val Box: HzIcon = icon("Box", "M21 8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16Z", "m3.3 7 8.7 5 8.7-5", "M12 22V12")
    /** Lucide `puzzle`. */
    val Puzzle: HzIcon = icon("Puzzle", "M15.39 4.39a1 1 0 0 0 1.68-.474 2.5 2.5 0 1 1 3.014 3.015 1 1 0 0 0-.474 1.68l1.683 1.682a2.414 2.414 0 0 1 0 3.414L19.61 15.39a1 1 0 0 1-1.68-.474 2.5 2.5 0 1 0-3.014 3.015 1 1 0 0 1 .474 1.68l-1.683 1.682a2.414 2.414 0 0 1-3.414 0L8.61 19.61a1 1 0 0 0-1.68.474 2.5 2.5 0 1 1-3.014-3.015 1 1 0 0 0 .474-1.68l-1.683-1.682a2.414 2.414 0 0 1 0-3.414L4.39 8.61a1 1 0 0 1 1.68.474 2.5 2.5 0 1 0 3.014-3.015 1 1 0 0 1-.474-1.68l1.683-1.682a2.414 2.414 0 0 1 3.414 0z")
    /** Lucide `target`. */
    val Target: HzIcon = icon("Target", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M6 12a6 6 0 1 0 12 0a6 6 0 1 0 -12 0z", "M10 12a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z")
    /** Lucide `compass`. */
    val Compass: HzIcon = icon("Compass", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "m16.24 7.76-1.804 5.411a2 2 0 0 1-1.265 1.265L7.76 16.24l1.804-5.411a2 2 0 0 1 1.265-1.265z")
    /** Lucide `calendar`. */
    val Calendar: HzIcon = icon("Calendar", "M8 2v3", "M16 2v3", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z", "M3 9h18")
    /** Lucide `house`. */
    val Home: HzIcon = icon("Home", "M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8", "M3 10a2 2 0 0 1 .709-1.528l7-6a2 2 0 0 1 2.582 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z")
    /** Lucide `log-out`. */
    val LogOut: HzIcon = icon("LogOut", "m16 17 5-5-5-5", "M21 12H9", "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4")
    /** Lucide `minus`. */
    val WindowMinimize: HzIcon = icon("WindowMinimize", "M5 12h14")
    /** Lucide `square`. */
    val WindowMaximize: HzIcon = icon("WindowMaximize", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z")
    /** Lucide `x`. */
    val WindowClose: HzIcon = icon("WindowClose", "M18 6 6 18", "m6 6 12 12")
    /** Lucide `group`. */
    val Group: HzIcon = icon("Group", "M3 7V5c0-1.1.9-2 2-2h2", "M17 3h2c1.1 0 2 .9 2 2v2", "M21 17v2c0 1.1-.9 2-2 2h-2", "M7 21H5c-1.1 0-2-.9-2-2v-2", "M8 7h5a1 1 0 0 1 1 1v3a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-3a1 1 0 0 1 1 -1z", "M11 12h5a1 1 0 0 1 1 1v3a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-3a1 1 0 0 1 1 -1z")
    /** Lucide `ungroup`. */
    val Ungroup: HzIcon = icon("Ungroup", "M13 14h6a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-6a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2z", "M5 3h6a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-6a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2z")
    /** Lucide `text-cursor-input`. */
    val TextCursor: HzIcon = icon("TextCursor", "M12 20h-1a2 2 0 0 1-2-2 2 2 0 0 1-2 2H6", "M13 8h7a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2h-7", "M5 16H4a2 2 0 0 1-2-2v-4a2 2 0 0 1 2-2h1", "M6 4h1a2 2 0 0 1 2 2 2 2 0 0 1 2-2h1", "M9 6v12")
    /** Lucide `list-checks`. */
    val ListChecks: HzIcon = icon("ListChecks", "M13 5h8", "M13 12h8", "M13 19h8", "m3 17 2 2 4-4", "m3 7 2 2 4-4")
    /** Lucide `radio`. */
    val Broadcast: HzIcon = icon("Broadcast", "M16.247 7.761a6 6 0 0 1 0 8.478", "M19.075 4.933a10 10 0 0 1 0 14.134", "M4.925 19.067a10 10 0 0 1 0-14.134", "M7.753 16.239a6 6 0 0 1 0-8.478", "M10 12a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z")
    /** Lucide `reply`. */
    val Reply: HzIcon = icon("Reply", "M20 18v-2a4 4 0 0 0-4-4H4", "m9 17-5-5 5-5")
    /** Lucide `corner-down-right`. */
    val CornerDownRight: HzIcon = icon("CornerDownRight", "m15 10 5 5-5 5", "M4 4v7a4 4 0 0 0 4 4h12")
}
