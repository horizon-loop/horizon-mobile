package com.horizonloop.a2ui.desktop

import com.horizonloop.a2ui.A2uiIcons
import com.horizonloop.desktop.HzIcon

private val icons = HashMap<String, HzIcon?>()

/**
 * A HorizonUI icon name (`GitBranch` or `gitBranch`) or a Basic Catalog name as a Horizon Desktop [HzIcon], from the
 * A2UI icon table (`icons.json`, the web library's own outlines), for every desktop view and the kit composables that
 * take an `HzIcon`; null when the table has no such name. Built once per name.
 */
internal fun a2uiHzIcon(name: String?): HzIcon? {
    val trimmed = name?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return icons.getOrPut(trimmed) { A2uiIcons.paths(trimmed)?.let { HzIcon(trimmed, it) } }
}
