package com.horizonloop.desktop.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.horizonloop.desktop.HzAvatar
import com.horizonloop.desktop.HzAvatarStatus
import com.horizonloop.desktop.HzIcons
import com.horizonloop.desktop.HzSidebar
import com.horizonloop.desktop.HzSidebarItem
import com.horizonloop.desktop.HzSidebarMark
import com.horizonloop.desktop.HzSidebarSection
import com.horizonloop.desktop.HzText
import com.horizonloop.desktop.HzTheme
import com.horizonloop.desktop.HzType
import com.horizonloop.desktop.tokens.HzDesktopTokens

/** Web `Sidebar` `DEFAULT_SECTIONS` (the playground's `SIDEBAR_SECTIONS`). */
private val SIDEBAR_SECTIONS = listOf(
    HzSidebarSection(
        "top", null,
        listOf(
            HzSidebarItem("new-chat", "New chat", HzIcons.Plus),
            HzSidebarItem("search", "Search", HzIcons.Search, shortcut = listOf("⌘", "K")),
        ),
    ),
    HzSidebarSection(
        "workspace", "Workspace",
        listOf(
            HzSidebarItem("agents", "Agents", HzIcons.Bot),
            HzSidebarItem("runs", "Runs", HzIcons.Play),
            HzSidebarItem("datasets", "Datasets", HzIcons.Database),
            HzSidebarItem("evals", "Evals", HzIcons.Test),
        ),
    ),
    HzSidebarSection(
        "recents", "Recents",
        listOf(
            HzSidebarItem("chat-flaky", "Fix flaky checkout test"),
            HzSidebarItem("chat-retry", "Explain retry backoff"),
            HzSidebarItem("chat-migration", "Draft schema migration plan"),
            HzSidebarItem("chat-cache", "Review cache invalidation"),
            HzSidebarItem("chat-query", "Profile a slow query"),
            HzSidebarItem("chat-release", "Summarize release notes"),
        ),
    ),
)

private val PROJECTS = listOf(
    HzSidebarSection(
        "p", "Projects",
        listOf(
            HzSidebarItem(
                "projects", "Projects", HzIcons.Folder, defaultOpen = true,
                children = listOf(HzSidebarItem("kotlin-service", "kotlin-service"), HzSidebarItem("web-console", "web-console")),
            ),
            HzSidebarItem("settings", "Settings", HzIcons.Settings, badge = "2"),
        ),
    ),
)

/** `SB_HEADER`: the mark and the workspace name. */
@Composable
private fun Header() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        HzSidebarMark("H")
        HzText("Horizon Loop", weight = HzType.medium, maxLines = 1)
    }
}

/** `SB_FOOTER`: the avatar and the name. */
@Composable
private fun Footer() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        HzAvatar("Ada Lovelace", status = HzAvatarStatus.Online)
        HzText("Ada Lovelace", maxLines = 1)
    }
}

/** The demo's frame: `flex overflow-hidden rounded-hz-card bg-hz-canvas`, 560 high. */
@Composable
private fun Frame(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(HzDesktopTokens.Radius.card)
    Box(Modifier.height(560.dp).clip(shape).background(HzTheme.colors.canvas, shape)) { content() }
}

/** Stories: sidebar (`playground/src/sections/nav.tsx`, `SidebarDemo`). */
val sidebarStories: List<Story>
    get() = listOf(
        Story("sidebar", 1176, 592) {
            ThemeBlockFrame {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.Top) {
                    Frame {
                        HzSidebar(SIDEBAR_SECTIONS, defaultValue = "runs", header = { Header() }, footer = { Footer() })
                    }
                    Frame {
                        HzSidebar(PROJECTS, defaultValue = "kotlin-service", header = { Header() }, footer = { Footer() })
                    }
                    Frame {
                        HzSidebar(
                            SIDEBAR_SECTIONS, defaultValue = "runs", collapsed = true,
                            header = { HzSidebarMark("H") },
                            footer = { HzAvatar("Ada Lovelace", status = HzAvatarStatus.Online) },
                        )
                    }
                }
            }
        },
    )
