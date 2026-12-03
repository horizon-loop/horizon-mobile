package com.horizonloop.a2ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.horizonloop.a2ui.core.A2uiData
import com.horizonloop.a2ui.core.A2uiJson
import com.horizonloop.a2ui.core.asArray
import com.horizonloop.a2ui.core.asObject
import com.horizonloop.a2ui.core.asString
import kotlinx.serialization.json.JsonObject

/**
 * Icon outlines from `icons.json` (written by tools/a2ui-icons.py, shared with the Swift renderer): Lucide SVG path
 * data in a 24x24 viewBox for the Basic Catalog `Icon` names (`basic`) and the HorizonUI icon names the HorizonUI
 * components' `icon` props take (`horizon`, e.g. `GitBranch`). Drawn like the kits' own icons (round caps and joins,
 * [strokeWidth]: Horizon Mobile's 1.75 by default); tint them with the kit's icon composable.
 */
public object A2uiIcons {
    private val table: JsonObject by lazy { A2uiJson.parse(A2uiData.ICONS).asObject ?: JsonObject(emptyMap()) }
    private val vectors = HashMap<String, ImageVector>()

    /** The Basic Catalog names. */
    public val basicNames: Set<String> get() = table["basic"].asObject?.keys.orEmpty()

    /** The HorizonUI names. */
    public val horizonNames: Set<String> get() = table["horizon"].asObject?.keys.orEmpty()

    /** A Basic Catalog name, else a HorizonUI name (`GitBranch` or `gitBranch`); null when neither knows it. */
    public fun named(name: String, strokeWidth: Float = 1.75f): ImageVector? {
        val paths = paths(name) ?: return null
        return vectors.getOrPut("$name@$strokeWidth") { vector(paths, strokeWidth) }
    }

    /** [named], falling back to the Basic Catalog's `help` question mark. */
    public fun namedOrHelp(name: String, strokeWidth: Float = 1.75f): ImageVector =
        named(name, strokeWidth) ?: named("help", strokeWidth)!!

    /** Raw SVG path data (the Basic Catalog `Icon.svgPath`). */
    public fun svg(path: String, strokeWidth: Float = 1.75f): ImageVector =
        vectors.getOrPut("svg:$path@$strokeWidth") { vector(listOf(path), strokeWidth) }

    /** The SVG path data of [named]'s icon (a kit's own icon type is built from them); null when unknown. */
    internal fun paths(name: String): List<String>? {
        val basic = table["basic"].asObject
        val horizon = table["horizon"].asObject
        val array = basic?.get(name).asArray ?: horizon?.get(name).asArray
            ?: horizon?.get(name.replaceFirstChar { it.uppercase() }).asArray
            ?: return null
        return array.mapNotNull { it.asString }
    }

    private fun vector(paths: List<String>, strokeWidth: Float): ImageVector =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .apply {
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
            }
            .build()
}
