package com.horizonloop.a2ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.horizonloop.mobile.tokens.HzTokens
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Icon outlines from `icons.json` (written by tools/a2ui-icons.py, shared with the Swift renderer): Lucide SVG path
 * data in a 24x24 viewBox for the Basic Catalog `Icon` names (`basic`) and the HorizonUI icon names the HorizonUI
 * components' `icon` props take (`horizon`, e.g. `GitBranch`). Drawn like Horizon Mobile's own icons (stroke 1.75,
 * round caps and joins; tint them with `HzIcon`).
 */
public object A2uiIcons {
    private val table: JSONObject by lazy {
        val json = A2uiIcons::class.java.getResourceAsStream("/com/horizonloop/a2ui/icons.json")
            ?.use { it.readBytes().decodeToString() }
            ?: error("horizon-a2ui: com/horizonloop/a2ui/icons.json is missing from the jar")
        JSONObject(json)
    }
    private val vectors = ConcurrentHashMap<String, ImageVector>()

    /** The Basic Catalog names. */
    public val basicNames: Set<String> get() = table.getJSONObject("basic").keys().asSequence().toSet()

    /** A Basic Catalog name, else a HorizonUI name (`GitBranch` or `gitBranch`); null when neither knows it. */
    public fun named(name: String): ImageVector? {
        val paths = paths(name) ?: return null
        return vectors.getOrPut(name) { vector(paths) }
    }

    /** [named], falling back to the Basic Catalog's `help` question mark. */
    public fun namedOrHelp(name: String): ImageVector = named(name) ?: named("help")!!

    /** Raw SVG path data (the Basic Catalog `Icon.svgPath`). */
    public fun svg(path: String): ImageVector = vectors.getOrPut("svg:$path") { vector(listOf(path)) }

    private fun paths(name: String): List<String>? {
        val basic = table.getJSONObject("basic")
        val horizon = table.getJSONObject("horizon")
        val array = basic.optJSONArray(name) ?: horizon.optJSONArray(name)
            ?: horizon.optJSONArray(name.replaceFirstChar { it.uppercase() })
            ?: return null
        return array.strings()
    }

    private fun vector(paths: List<String>): ImageVector =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .apply {
                for (d in paths) {
                    addPath(
                        pathData = addPathNodes(d),
                        fill = null,
                        stroke = SolidColor(Color.Black),
                        strokeLineWidth = HzTokens.Size.strokeWidth,
                        strokeLineCap = StrokeCap.Round,
                        strokeLineJoin = StrokeJoin.Round,
                    )
                }
            }
            .build()
}
