package com.horizonloop.a2ui.horizon

import androidx.a2ui.compose.runtime.A2uiComponentScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.horizonloop.a2ui.HzProps

// The HorizonUI catalog components drawn with Horizon Mobile (ported from the iOS phone renderer). The phone kit is
// small, so most of them are composed from its primitives in the phone's language (rows, flat cards, tinted tags,
// pills); `horizonSubstitutes` names what stands in for each.

internal typealias HorizonView = @Composable A2uiComponentScope.(props: HzProps, modifier: Modifier) -> Unit

private fun view(content: HorizonView): HorizonView = content

internal val horizonViews: Map<String, HorizonView> = mapOf(
    // Layout and actions
    "Tray" to view { p, m -> Tray(p, m) },
    "IconButton" to view { p, m -> IconButton(p, m) },
    "ButtonGroup" to view { p, m -> ButtonGroup(p, m) },
    "SegmentedControl" to view { p, m -> SegmentedControl(p, m) },
    "Link" to view { p, m -> Link(p, m) },
    "FormField" to view { p, m -> FormField(p, m) },
    // Inputs
    "TextArea" to view { p, m -> TextArea(p, m) },
    "NumberField" to view { p, m -> NumberField(p, m) },
    "RadioGroup" to view { p, m -> RadioGroup(p, m) },
    "Switch" to view { p, m -> SwitchRow(p, m) },
    "Select" to view { p, m -> Select(p, m) },
    "TagInput" to view { p, m -> TagInput(p, m) },
    "FileDrop" to view { p, m -> FileDrop(p, m) },
    // Labels, people, metrics, data
    "Badge" to view { p, m -> Badge(p, m) },
    "Tag" to view { p, m -> Tag(p, m) },
    "ResourceChip" to view { p, m -> ResourceChip(p, m) },
    "Avatar" to view { p, m -> Avatar(p, m) },
    "AvatarStack" to view { p, m -> AvatarStack(p, m) },
    "StatusPill" to view { p, m -> StatusPill(p, m) },
    "DeltaPill" to view { p, m -> DeltaPill(p, m) },
    "Stat" to view { p, m -> Stat(p, m) },
    "Sparkline" to view { p, m -> Sparkline(p, m) },
    "PropertyGrid" to view { p, m -> PropertyGrid(p, m) },
    "Timeline" to view { p, m -> Timeline(p, m) },
    "Tree" to view { p, m -> Tree(p, m) },
    "ResourceTable" to view { p, m -> ResourceTable(p, m) },
    "DataGrid" to view { p, m -> DataGrid(p, m) },
    // Feedback, disclosure, content
    "Banner" to view { p, m -> Banner(p, m) },
    "InlineAlert" to view { p, m -> InlineAlert(p, m) },
    "ProgressBar" to view { p, m -> ProgressBar(p, m) },
    "ProgressSteps" to view { p, m -> ProgressSteps(p, m) },
    "EmptyState" to view { p, m -> EmptyState(p, m) },
    "ErrorCard" to view { p, m -> ErrorCard(p, m) },
    "Accordion" to view { p, m -> Accordion(p, m) },
    "Stepper" to view { p, m -> Stepper(p, m) },
    "Markdown" to view { p, m -> Markdown(p, m) },
    "CodeBlock" to view { p, m -> CodeBlock(p, m) },
    // Agent work
    "ToolRun" to view { p, m -> ToolRun(p, m) },
    "PlanChecklist" to view { p, m -> PlanChecklist(p, m) },
    "PermissionPrompt" to view { p, m -> PermissionPrompt(p, m) },
    "DiffReview" to view { p, m -> DiffReview(p, m) },
    "DecisionCard" to view { p, m -> DecisionCard(p, m) },
    "AgentStatus" to view { p, m -> AgentStatus(p, m) },
    "TokenUsage" to view { p, m -> TokenUsage(p, m) },
    "WorkflowGraph" to view { p, m -> WorkflowGraph(p, m) },
    "InsightCarousel" to view { p, m -> InsightCarousel(p, m) },
    "Blueprint" to view { p, m -> Blueprint(p, m) },
    "Question" to view { p, m -> Question(p, m) },
    "ReviewFinding" to view { p, m -> ReviewFinding(p, m) },
)

internal val horizonSubstitutes: Map<String, String> = mapOf(
    "Tray" to "the kit's raised tray recipe (HzTheme.depths.tray) around the children (Horizon Mobile's trays are the tab bar, composer and action bar)",
    "IconButton" to "HzIconButton's 44dp circle drawn with a HorizonUI icon name (HzIconButton takes an ImageVector)",
    "ButtonGroup" to "buttons in a row; attached: inside the HzSegmented sunken pill well",
    "Link" to "accent underlined text with a 44dp target (no Horizon Mobile link)",
    "FormField" to "the field frame of the basic inputs: footnote label, the input, a caption hint or tinted validation line",
    "TextArea" to "the HzField sunken r14 well with a multi-line field",
    "NumberField" to "a sunken HzField well with the number between 44dp − / + keys (the phone stepper, no stacked chevrons)",
    "RadioGroup" to "an HzListGroup-style group of HzRows with a check on the choice (vertical), HzChips (horizontal)",
    "Switch" to "a 56dp row with HzSwitch; the whole row toggles it",
    "Select" to "a sunken field that opens an HzSheet with the options as HzRows (no Horizon Mobile picker)",
    "TagInput" to "removable 36dp chips and a field in a sunken well, suggestions as HzChips",
    "FileDrop" to "a dashed r16 zone with a large lead tile and a Choose files button opening the system document picker (no drag and drop on the phone)",
    "Badge" to "HzTag metrics (24dp tinted pill) with solid and outline variants and an optional icon",
    "Tag" to "HzTag with a categorical dot (tone colours stand in for cat-1…8); removable: a 36dp chip with a remove key",
    "ResourceChip" to "a 36dp hover chip with a categorical monogram tile (avatarUrl not loaded: no image loader)",
    "Avatar" to "a circle with initials on the AI gradient, bot glyph, status dot (src not loaded: no image loader)",
    "AvatarStack" to "overlapping avatar circles ringed in the background colour and a +N chip",
    "StatusPill" to "HzTag with the status dot (the busy arc while syncing), label and mono detail",
    "DeltaPill" to "the value in mono and the change as a tinted HzTag",
    "Stat" to "the components card's metric layout (footnote label, title value, caption delta) with a sparkline, flat",
    "Sparkline" to "a 1.75dp line (and fading area) in the tone colour",
    "PropertyGrid" to "HzListGroup rows of muted key and trailing value, grouped under HzSectionLabels",
    "Timeline" to "status marks on a 1dp hairline rail with title, mono time and description",
    "Tree" to "44dp indented rows with folder chevrons and file icons in a flat card",
    "ResourceTable" to "HzListGroup of HzRows: status-tinted lead tile, name, mono type · updated · size, status tag",
    "DataGrid" to "HzListGroup of HzRows (first column as title, the rest as the subtitle, a right-aligned column trailing), sort chips, check boxes for selection (no columns on a phone)",
    "Banner" to "a tinted r16 strip with the tone icon, the action and a 44dp close key",
    "InlineAlert" to "a tinted r14 callout with the tone icon",
    "ProgressBar" to "a sunken capsule track with the tone fill",
    "ProgressSteps" to "status marks joined by connectors (a rail when vertical)",
    "EmptyState" to "the large lead tile, title and description centred, actions below",
    "ErrorCard" to "HzCard with a risk lead tile, a disclosure for the stack in a sunken well, small Retry / Report / Copy buttons",
    "Accordion" to "HzRows with chevrons in a flat card group opening their content",
    "Stepper" to "numbered dots on a connector, the step title and child, Back / Next full-width buttons",
    "Markdown" to "the basic Text's Markdown blocks plus HzCodeBlock fences and tables as row groups",
    "CodeBlock" to "HzCodeBlock (diff variant: HzDiffLine) with small Copy / Insert / Apply buttons below",
    "ToolRun" to "the session screen's tool row: lead tile, title over the mono call, status tag and duration, chevron disclosure",
    "PlanChecklist" to "HzListGroup rows with status marks (check circle, busy arc, ring, cross); capsules: HzTags",
    "PermissionPrompt" to "the approve sheet as a flat card: large risk tile, title, command in a dark code well, Always allow switch row, Allow once (primary) over Deny (ghost)",
    "DiffReview" to "the review screen's file cards: file header row, HzDiffHunk + numbered HzDiffLines, Accept / Reject bars; unified view only",
    "AgentStatus" to "the session screen's agent header: AI tile, name, state tag, detail, mono model · elapsed",
    "TokenUsage" to "cost in title type, a budget bar, mono token totals and a sparkline",
    "WorkflowGraph" to "the nodes as HzRows in flow order joined by connectors with edge labels (no canvas on a phone)",
    "InsightCarousel" to "flat metric cards a page at a time with 44dp previous / next keys and page dots",
)
