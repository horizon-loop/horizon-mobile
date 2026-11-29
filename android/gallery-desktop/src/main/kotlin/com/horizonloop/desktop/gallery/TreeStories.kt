package com.horizonloop.desktop.gallery

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.horizonloop.desktop.HzFileKind
import com.horizonloop.desktop.HzTree
import com.horizonloop.desktop.HzTreeNode
import com.horizonloop.desktop.HzTreeStatus

private const val P = "kotlin-service/src/main/kotlin/com/horizonloop/billing"

/** Web `Tree` `DEFAULT_NODES` (also the shell's Files panel). */
internal val DEFAULT_NODES = listOf(
    HzTreeNode(
        "kotlin-service", "kotlin-service", HzFileKind.Module,
        children = listOf(
            HzTreeNode(
                "kotlin-service/src", "src", HzFileKind.Folder,
                children = listOf(
                    HzTreeNode(
                        "kotlin-service/src/main", "main", HzFileKind.Folder,
                        children = listOf(
                            HzTreeNode(
                                "kotlin-service/src/main/kotlin", "kotlin", HzFileKind.SourceFolder,
                                children = listOf(
                                    HzTreeNode("$P/Application.kt", "Application.kt", HzFileKind.Kotlin),
                                    HzTreeNode("$P/InvoiceService.kt", "InvoiceService.kt", HzFileKind.Kotlin, status = HzTreeStatus.Modified),
                                    HzTreeNode("$P/PaymentGateway.kt", "PaymentGateway.kt", HzFileKind.Kotlin, status = HzTreeStatus.Added),
                                    HzTreeNode("$P/LegacyClient.kt", "LegacyClient.kt", HzFileKind.Kotlin, status = HzTreeStatus.Deleted),
                                ),
                            ),
                            HzTreeNode(
                                "kotlin-service/src/main/resources", "resources", HzFileKind.Resources,
                                children = listOf(
                                    HzTreeNode("kotlin-service/src/main/resources/application.yaml", "application.yaml", HzFileKind.Yaml),
                                ),
                            ),
                        ),
                    ),
                    HzTreeNode(
                        "kotlin-service/src/test", "test", HzFileKind.TestFolder,
                        children = listOf(
                            HzTreeNode("kotlin-service/src/test/InvoiceServiceTest.kt", "InvoiceServiceTest.kt", HzFileKind.Kotlin, status = HzTreeStatus.Conflict),
                        ),
                    ),
                ),
            ),
            HzTreeNode(
                "kotlin-service/build", "build", HzFileKind.Folder, status = HzTreeStatus.Ignored,
                children = listOf(HzTreeNode("kotlin-service/build/classes", "classes", HzFileKind.Folder)),
            ),
            HzTreeNode("kotlin-service/build.config", "build.config", HzFileKind.Config),
            HzTreeNode("kotlin-service/README.md", "README.md", HzFileKind.Md),
        ),
    ),
)

internal val DEFAULT_EXPANDED = setOf(
    "kotlin-service", "kotlin-service/src", "kotlin-service/src/main", "kotlin-service/src/main/kotlin", "kotlin-service/src/main/resources",
)

/** Web `Tree` `DEFAULT_SELECTED`. */
internal const val DEFAULT_SELECTED = "$P/InvoiceService.kt"

/** The playground's `TREE_NODES` (data section). */
private val TREE_NODES = listOf(
    HzTreeNode(
        "app", "app", HzFileKind.Module,
        children = listOf(
            HzTreeNode(
                "app/src", "src", HzFileKind.Folder,
                children = listOf(
                    HzTreeNode("app/src/Main.kt", "Main.kt", HzFileKind.Kotlin, status = HzTreeStatus.Modified, meta = "M"),
                    HzTreeNode("app/src/Router.kt", "Router.kt", HzFileKind.Kotlin, status = HzTreeStatus.Added, meta = "A"),
                    HzTreeNode("app/src/Old.kt", "Old.kt", HzFileKind.Kotlin, status = HzTreeStatus.Deleted, meta = "D"),
                    HzTreeNode("app/src/Merge.kt", "Merge.kt", HzFileKind.Kotlin, status = HzTreeStatus.Conflict, meta = "C"),
                    HzTreeNode("app/src/locked.kt", "locked.kt", HzFileKind.Kotlin, disabled = true),
                ),
            ),
            HzTreeNode("app/dist", "dist", HzFileKind.Folder, status = HzTreeStatus.Ignored),
            HzTreeNode("app/README.md", "README.md", HzFileKind.Md),
        ),
    ),
)

/** A column of the demo's `grid grid-cols-3 gap-6` in the 1144 wide block: (1144 − 48) / 3. */
private val COLUMN = (1096f / 3f).dp

/** Stories: tree, tree-vcs (`playground/src/sections/data.tsx`, `Trees`). */
val treeStories: List<Story>
    get() = listOf(
        Story("tree", 382, 392) {
            PickFrame(8.dp, { it.canvas }) {
                HzTree(
                    DEFAULT_NODES, Modifier.width(COLUMN).target(),
                    defaultExpanded = DEFAULT_EXPANDED, defaultSelected = "$P/InvoiceService.kt",
                )
            }
        },
        Story("tree-vcs", 382, 262) {
            PickFrame(8.dp, { it.canvas }) {
                HzTree(
                    TREE_NODES, Modifier.width(COLUMN).target(),
                    defaultExpanded = setOf("app", "app/src"), defaultSelected = "app/src/Main.kt",
                    highlighted = "app/src/Router.kt", label = "VCS",
                )
            }
        },
    )
