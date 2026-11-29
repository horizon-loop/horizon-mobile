package com.horizonloop.mobile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.semantics.Role
import com.horizonloop.mobile.tokens.HzTokens
import kotlinx.coroutines.launch

/**
 * Horizon press feedback, used instead of ripples: the pressed element scales to 0.97 and, when [shape] is known,
 * takes the `press` tint over its shape. [HzTheme] provides `HzPress()` (scale only) as the default indication.
 */
class HzPress(private val shape: Shape? = null) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = HzPressNode(interactionSource, shape)
    override fun equals(other: Any?): Boolean = other is HzPress && other.shape == shape
    override fun hashCode(): Int = shape.hashCode()
}

private class HzPressNode(
    private val source: InteractionSource,
    private val shape: Shape?,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private val progress = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            var presses = 0
            source.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> presses++
                    is PressInteraction.Release, is PressInteraction.Cancel -> presses = (presses - 1).coerceAtLeast(0)
                    else -> return@collect
                }
                val target = if (presses > 0) 1f else 0f
                launch { progress.animateTo(target, tween(HzTokens.Motion.fastMs)) }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val p = progress.value
        if (p == 0f) {
            drawContent()
            return
        }
        scale(1f - (1f - HzTokens.Motion.pressScale) * p) {
            this@draw.drawContent()
            if (shape != null) {
                val tint = currentValueOf(LocalHzColors).press
                drawOutline(shape.createOutline(size, layoutDirection, this), tint.copy(alpha = tint.alpha * p))
            }
        }
    }
}

/** [clickable] with Horizon press feedback on [shape]. */
fun Modifier.hzClickable(
    shape: Shape?,
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onClickLabel: String? = null,
    onClick: () -> Unit,
): Modifier = clickable(
    interactionSource = null,
    indication = HzPress(shape),
    enabled = enabled,
    onClickLabel = onClickLabel,
    role = role,
    onClick = onClick,
)

/** [toggleable] with Horizon press feedback on [shape]. */
fun Modifier.hzToggleable(
    value: Boolean,
    shape: Shape?,
    enabled: Boolean = true,
    role: Role? = Role.Switch,
    onValueChange: (Boolean) -> Unit,
): Modifier = toggleable(
    value = value,
    interactionSource = null,
    indication = HzPress(shape),
    enabled = enabled,
    role = role,
    onValueChange = onValueChange,
)

/** [selectable] with Horizon press feedback on [shape]. */
fun Modifier.hzSelectable(
    selected: Boolean,
    shape: Shape?,
    role: Role? = Role.Tab,
    onClick: () -> Unit,
): Modifier = selectable(
    selected = selected,
    interactionSource = null,
    indication = HzPress(shape),
    role = role,
    onClick = onClick,
)
