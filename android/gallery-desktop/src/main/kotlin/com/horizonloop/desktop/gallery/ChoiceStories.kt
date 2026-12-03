package com.horizonloop.desktop.gallery

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.horizonloop.desktop.HzCheckbox
import com.horizonloop.desktop.HzControlState
import com.horizonloop.desktop.HzOrientation
import com.horizonloop.desktop.HzRadioGroup
import com.horizonloop.desktop.HzRadioOption
import com.horizonloop.desktop.HzSlider
import com.horizonloop.desktop.HzSliderTone
import com.horizonloop.desktop.HzSwitch
import com.horizonloop.desktop.HzSwitchSize
import com.horizonloop.desktop.hzSliderFormat

/** A checkbox owning its value, like the web's uncontrolled `defaultChecked`. */
@Composable
private fun Check(
    label: String,
    checked: Boolean = false,
    indeterminate: Boolean = false,
    description: String? = null,
    enabled: Boolean = true,
    state: HzControlState? = null,
) {
    var on by remember { mutableStateOf(checked) }
    var mixed by remember { mutableStateOf(indeterminate) }
    HzCheckbox(
        on, { on = it; mixed = false },
        label = label, description = description, indeterminate = mixed, enabled = enabled, state = state,
    )
}

/** A switch owning its value (web `defaultChecked`). */
@Composable
private fun Toggle(label: String, checked: Boolean = false, size: HzSwitchSize = HzSwitchSize.Md, enabled: Boolean = true) {
    var on by remember { mutableStateOf(checked) }
    HzSwitch(on, { on = it }, label = label, size = size, enabled = enabled)
}

/** A radio group owning its value (web `defaultValue`). */
@Composable
private fun Radios(
    label: String,
    options: List<HzRadioOption>,
    value: String,
    orientation: HzOrientation = HzOrientation.Vertical,
    enabled: Boolean = true,
) {
    var current by remember { mutableStateOf(value) }
    HzRadioGroup(options, current, { current = it }, orientation = orientation, enabled = enabled, contentDescription = label)
}

/** A slider owning its values (web `defaultValue`); the playground's demo value is 0.7 on 0..2. */
@Composable
private fun Slide(
    label: String,
    value: List<Float> = listOf(0.7f),
    min: Float = 0f,
    max: Float = 2f,
    step: Float = 0.1f,
    integer: Boolean = false,
    marks: List<Float> = emptyList(),
    tone: HzSliderTone = HzSliderTone.Accent,
    enabled: Boolean = true,
    state: HzControlState? = null,
) {
    var current by remember { mutableStateOf(value) }
    HzSlider(
        current, { current = it }, min = min, max = max, step = step, marks = marks, tone = tone, enabled = enabled,
        state = state, contentDescription = label,
        format = if (integer) ({ it.toInt().toString() }) else ::hzSliderFormat,
    )
}

/** Stories: checkbox, radio group, switch, slider (`playground/src/sections/inputs.tsx`: Checks, Radios, Switches, Sliders). */
val choiceStories: List<Story>
    get() = listOf(
        Story("checkbox", 392, 348) {
            SpecimenFrame("Checkbox") {
                Stack(12.dp) {
                    Check("Optimize imports on the fly")
                    Check("Format on save", checked = true, description = "Runs the formatter before every commit")
                    Check("Select all modules", indeterminate = true)
                    Check("Hover", state = HzControlState.Hover)
                    Check("Focused", checked = true, state = HzControlState.Focused)
                    Check("Pressed", state = HzControlState.Pressed)
                    Check("Disabled", enabled = false)
                    Check("Disabled checked", checked = true, enabled = false)
                }
            }
        },
        Story("radio-group", 392, 348) {
            SpecimenFrame("RadioGroup") {
                Stack(16.dp) {
                    Radios(
                        "Merge strategy",
                        listOf(
                            HzRadioOption("merge", "Merge", "Keep every commit and add a merge commit"),
                            HzRadioOption("rebase", "Rebase", "Replay commits on top of the target branch"),
                            HzRadioOption("squash", "Squash and merge", "Combine all commits into one"),
                        ),
                        "merge",
                    )
                    Radios(
                        "Layout",
                        listOf(HzRadioOption("a", "Tabs"), HzRadioOption("b", "Split"), HzRadioOption("c", "Stacked", enabled = false)),
                        "b", HzOrientation.Horizontal,
                    )
                    Radios(
                        "States",
                        listOf(
                            HzRadioOption("a", "Focused", state = HzControlState.Focused),
                            HzRadioOption("b", "Hover", state = HzControlState.Hover),
                            HzRadioOption("c", "Pressed", state = HzControlState.Pressed),
                        ),
                        "a", HzOrientation.Horizontal,
                    )
                    Radios("Disabled", listOf(HzRadioOption("merge", "Merge"), HzRadioOption("rebase", "Rebase")), "merge", enabled = false)
                }
            }
        },
        Story("switch", 392, 348) {
            SpecimenFrame("Switch") {
                Stack(12.dp) {
                    Toggle("Auto-save")
                    Toggle("Power save mode", checked = true)
                    Toggle("Compact", checked = true, size = HzSwitchSize.Sm)
                    Toggle("Compact off", size = HzSwitchSize.Sm)
                    Toggle("Disabled", enabled = false)
                    Toggle("Disabled on", checked = true, enabled = false)
                }
            }
        },
        Story("slider", 392, 310) {
            SpecimenFrame("Slider") {
                Stack(24.dp) {
                    Slide("Temperature")
                    Slide("Range", listOf(20f, 80f), 0f, 100f, 1f, integer = true)
                    Slide("Tone", listOf(1.2f), tone = HzSliderTone.Ai)
                    Slide("Steps", listOf(50f), 0f, 100f, 25f, integer = true, marks = listOf(0f, 25f, 50f, 75f, 100f))
                    Box(Modifier.padding(top = 24.dp)) { Slide("Pressed", state = HzControlState.Pressed) }
                    Slide("Disabled", enabled = false)
                }
            }
        },
    )
