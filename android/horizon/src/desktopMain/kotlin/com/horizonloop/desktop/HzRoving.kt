package com.horizonloop.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

/**
 * Roving focus for a group of controls (web Radix `RovingFocusGroup`: toolbars, segmented controls): the group is
 * one Tab stop (the last focused item, else the first enabled one), arrow keys move between its items (looping),
 * Home and End jump to the ends. [vertical] groups also take Up and Down; horizontal ones take both pairs, as Radix
 * does without an orientation.
 */
@Stable
class HzRovingFocus(private val loop: Boolean = true) {
    internal class Item(val requester: FocusRequester) {
        var enabled by mutableStateOf(true)
    }

    internal val items = mutableListOf<Item>()
    private var active by mutableStateOf<Item?>(null)

    private fun tabStop(): Item? = active?.takeIf { it.enabled && it in items } ?: items.firstOrNull { it.enabled }

    internal fun canFocus(item: Item) = item.enabled && tabStop() === item

    internal fun focused(item: Item) {
        active = item
    }

    internal fun move(from: Item, key: Key): Boolean {
        val enabled = items.filter { it.enabled }
        if (enabled.isEmpty()) return false
        val i = enabled.indexOf(from).coerceAtLeast(0)
        val target = when (key) {
            Key.DirectionRight, Key.DirectionDown -> enabled.getOrNull(i + 1) ?: if (loop) enabled.first() else return true
            Key.DirectionLeft, Key.DirectionUp -> enabled.getOrNull(i - 1) ?: if (loop) enabled.last() else return true
            Key.MoveHome -> enabled.first()
            Key.MoveEnd -> enabled.last()
            else -> return false
        }
        active = target
        target.requester.requestFocus()
        return true
    }
}

/** Makes this control an item of [roving] (place it before the control's `clickable`/`focusable`). */
@Composable
fun Modifier.hzRovingItem(roving: HzRovingFocus?, enabled: Boolean = true): Modifier {
    if (roving == null) return this
    val item = remember(roving) { HzRovingFocus.Item(FocusRequester()) }
    item.enabled = enabled
    DisposableEffect(roving, item) {
        roving.items += item
        onDispose { roving.items -= item }
    }
    return this
        .focusRequester(item.requester)
        .focusProperties { canFocus = roving.canFocus(item) }
        .onFocusChanged { if (it.isFocused) roving.focused(item) }
        .onPreviewKeyEvent { e -> e.type == KeyEventType.KeyDown && roving.move(item, e.key) }
}
