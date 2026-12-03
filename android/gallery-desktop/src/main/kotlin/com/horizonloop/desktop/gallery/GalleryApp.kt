package com.horizonloop.desktop.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.horizonloop.desktop.HzDesktopFonts
import com.horizonloop.desktop.HzTheme
import com.horizonloop.desktop.HzTitleBar
import com.horizonloop.desktop.LocalHzWindowControls
import com.horizonloop.desktop.hzDepth
import com.horizonloop.desktop.tokens.HzDesktopColors
import com.horizonloop.desktop.tokens.HzDesktopGradients
import com.horizonloop.desktop.tokens.HzDesktopShadows
import com.horizonloop.desktop.tokens.HzDesktopTokens
import com.horizonloop.desktop.tokens.HzTextStep

/** Default window size in dp; screenshots render this at 2x. */
const val GALLERY_WIDTH = 1280
const val GALLERY_HEIGHT = 800

/**
 * Sidebar pages; [id] names the page screenshot (`<id>-<theme>.png`; component pages are `page-*`, apart from the
 * story ids). Component pages list the web playground [stories] of their family, each also shot on its own at the
 * reference size.
 */
enum class GalleryPage(
    val id: String,
    val title: String,
    val section: String,
    val stories: () -> List<Story> = { emptyList() },
) {
    Colours("tokens-colours", "Colour", "Tokens"),
    Depth("tokens-depth", "Depth", "Tokens"),
    Type("tokens-type", "Type", "Tokens"),
    Metrics("tokens-metrics", "Radius, space, size", "Tokens"),
    Surfaces("page-surfaces", "Surface, Tray, Well", "Foundations", { surfaceStories }),
    Buttons("page-buttons", "Button, IconButton", "Actions", { buttonStories }),
    Toolbar("page-toolbar", "Toolbar, Key", "Actions", { toolbarStories }),
    Groups("page-groups", "Split, group, toggle, segmented", "Actions", { groupStories }),
    Fields("page-fields", "TextField, Select", "Inputs", { fieldStories }),
    Choice("page-choice", "Checkbox, Radio, Switch, Slider", "Inputs", { choiceStories }),
    Menus("page-menus", "Menu, ContextMenu, Tooltip", "Overlays", { menuStories }),
    Overlays("page-overlays", "Popover, Dialog", "Overlays", { overlayStories }),
    Tabs("page-tabs", "Tabs", "Navigation", { tabsStories }),
    Sidebar("page-sidebar", "Sidebar", "Navigation", { sidebarStories }),
    Tree("page-tree", "Tree", "Navigation", { treeStories }),
    Shell("page-shell", "App frame, title bar, docks", "Shell", { shellStories }),
    Data("page-data", "DataGrid, TrackList", "Data", { dataStories }),
    Ai("page-ai", "Chat, composer, tools, code, diff review, approval", "AI", { aiStories + codeStories }),
    Agent("page-agent", "Blueprint, question, review, decision", "AI", { agentStories }),
    Screens("page-screens", "IDE, dashboard, settings", "Screens", { screenStories }),
}

/** The desktop token set for one theme. */
@Immutable
class GalleryTheme(val dark: Boolean) {
    val colors: HzDesktopColors = if (dark) HzDesktopTokens.Color.dark else HzDesktopTokens.Color.light
    val shadows: HzDesktopShadows = if (dark) HzDesktopTokens.Depth.dark else HzDesktopTokens.Depth.light
    val gradients: HzDesktopGradients = if (dark) HzDesktopTokens.Gradient.dark else HzDesktopTokens.Gradient.light
}

val LocalGallery = staticCompositionLocalOf { GalleryTheme(dark = false) }

/**
 * The gallery: sidebar of pages and the page. In an [com.horizonloop.desktop.HzWindow] (the app) a title bar row runs
 * across the top: the window's own chrome (macOS traffic lights over the full-size content; drawn window buttons,
 * drag area and resize edges elsewhere). Shots render without a window, so without it.
 */
@Composable
fun GalleryApp(initialPage: GalleryPage = GalleryPage.Colours, initialDark: Boolean = false) {
    var page by remember { mutableStateOf(initialPage) }
    var dark by remember { mutableStateOf(initialDark) }
    val theme = remember(dark) { GalleryTheme(dark) }
    val window = LocalHzWindowControls.current
    CompositionLocalProvider(LocalGallery provides theme) {
        HzTheme(dark = dark) {
            Column(Modifier.fillMaxSize().background(theme.colors.canvas)) {
                if (window != null) HzTitleBar(actions = {})
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    Sidebar(page, { page = it }, dark, { dark = it })
                    Box(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                        when (page) {
                            GalleryPage.Colours -> ColoursPage()
                            GalleryPage.Depth -> DepthPage()
                            GalleryPage.Type -> TypePage()
                            GalleryPage.Metrics -> MetricsPage()
                            else -> StoriesPage(page.title, "Web playground stories at their reference size.", page.stories())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Sidebar(page: GalleryPage, onPage: (GalleryPage) -> Unit, dark: Boolean, onDark: (Boolean) -> Unit) {
    val c = LocalGallery.current.colors
    val space = HzDesktopTokens.Space
    Column(
        Modifier.width(232.dp).fillMaxHeight().background(c.panel)
            .drawBehind { drawLine(c.line, Offset(size.width - 0.5f, 0f), Offset(size.width - 0.5f, size.height), 1f) }
            .padding(space.s8),
    ) {
        Column(Modifier.padding(horizontal = space.s8, vertical = space.s12)) {
            Text("Horizon Desktop", HzDesktopTokens.Type.md, weight = HzDesktopTokens.Type.Weight.semibold)
            Text("HorizonUI 1.1 · web density", HzDesktopTokens.Type.xs, color = c.fgMuted)
        }
        for ((section, pages) in GalleryPage.entries.groupBy { it.section }) {
            Caps(section, Modifier.padding(start = space.s8, top = space.s12, bottom = space.s4))
            for (p in pages) SidebarItem(p.title, p == page) { onPage(p) }
        }
        Spacer(Modifier.weight(1f))
        ThemeSwitch(dark, onDark)
    }
}

@Composable
private fun SidebarItem(title: String, selected: Boolean, onClick: () -> Unit) {
    val c = LocalGallery.current.colors
    val shape = RoundedCornerShape(HzDesktopTokens.Radius.control)
    Box(
        Modifier.fillMaxWidth().height(HzDesktopTokens.Size.row)
            .background(if (selected) c.selected else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .semantics { this.selected = selected; role = Role.Tab }
            .padding(horizontal = HzDesktopTokens.Space.s8),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            title, HzDesktopTokens.Type.sm,
            color = if (selected) c.fg else c.fgMuted,
            weight = if (selected) HzDesktopTokens.Type.Weight.medium else HzDesktopTokens.Type.Weight.regular,
        )
    }
}

/** Light / Dark on a well track; the selected half is the raised key thumb. */
@Composable
private fun ThemeSwitch(dark: Boolean, onDark: (Boolean) -> Unit) {
    val t = LocalGallery.current
    val pad = HzDesktopTokens.Space.s2
    val track = HzDesktopTokens.Radius.control
    Row(
        Modifier.fillMaxWidth().height(HzDesktopTokens.Size.controlMd)
            .hzDepth(t.shadows.well, RoundedCornerShape(track), t.colors.well)
            .padding(pad),
    ) {
        for ((label, value) in listOf("Light" to false, "Dark" to true)) {
            val on = value == dark
            val thumb = RoundedCornerShape(track - pad)
            Box(
                Modifier.weight(1f).fillMaxHeight()
                    .then(if (on) Modifier.hzDepth(t.shadows.key, thumb, t.gradients.key) else Modifier)
                    .clickable { onDark(value) }
                    .semantics { selected = on; role = Role.Tab },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, HzDesktopTokens.Type.sm, color = if (on) t.colors.fg else t.colors.fgMuted,
                    weight = HzDesktopTokens.Type.Weight.medium,
                )
            }
        }
    }
}

/** A page: title, one-line description, then sections. */
@Composable
fun Page(title: String, description: String, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalGallery.current.colors
    Column(
        Modifier.fillMaxWidth().padding(HzDesktopTokens.Space.s32),
        verticalArrangement = Arrangement.spacedBy(HzDesktopTokens.Space.s24),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(HzDesktopTokens.Space.s4)) {
            Text(title, HzDesktopTokens.Type.xl, weight = HzDesktopTokens.Type.Weight.semibold)
            Text(description, HzDesktopTokens.Type.sm, color = c.fgMuted)
        }
        content()
    }
}

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(HzDesktopTokens.Space.s12)) {
        Caps(title)
        content()
    }
}

/** `hz-caps` section label: xs mono, uppercase, caps weight and tracking, subtle. */
@Composable
fun Caps(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(), HzDesktopTokens.Type.xs, modifier,
        color = LocalGallery.current.colors.fgSubtle,
        weight = HzDesktopTokens.Type.Weight.caps,
        mono = true,
        tracking = HzDesktopTokens.Type.Tracking.caps,
    )
}

/** Text on a desktop type step: Inter (or JetBrains Mono), CSS half-leading, the web's root font features. */
@Composable
fun Text(
    text: String,
    step: HzTextStep,
    modifier: Modifier = Modifier,
    color: Color = LocalGallery.current.colors.fg,
    weight: FontWeight = HzDesktopTokens.Type.Weight.regular,
    mono: Boolean = false,
    tracking: TextUnit = TextUnit.Unspecified,
) {
    BasicText(
        text, modifier,
        style = TextStyle(
            color = color,
            fontSize = step.size,
            lineHeight = step.lineHeight,
            fontWeight = weight,
            fontFamily = if (mono) HzDesktopFonts.jetBrainsMono else HzDesktopFonts.inter,
            fontFeatureSettings = if (mono) null else HzDesktopTokens.Type.fontFeatureSettings,
            letterSpacing = tracking,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
