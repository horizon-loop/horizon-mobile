package com.horizonloop.desktop.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.horizonloop.desktop.HzAvatar
import com.horizonloop.desktop.HzAvatarSize
import com.horizonloop.desktop.HzBadge
import com.horizonloop.desktop.HzColumn
import com.horizonloop.desktop.HzColumnAlign
import com.horizonloop.desktop.HzDataGrid
import com.horizonloop.desktop.HzSort
import com.horizonloop.desktop.HzStatusPill
import com.horizonloop.desktop.HzStatusPillStatus
import com.horizonloop.desktop.HzText
import com.horizonloop.desktop.HzTheme
import com.horizonloop.desktop.HzTone
import com.horizonloop.desktop.HzTrackItem
import com.horizonloop.desktop.HzTrackList
import com.horizonloop.desktop.hzFormatDuration
import com.horizonloop.desktop.rememberHzDataGridState

/** Web `TestRun` (`data/DataGrid.tsx`). */
class TestRun(val id: String, val name: String, val status: String, val ms: Long, val owner: String, val updated: String)

/** Web `DEFAULT_RUNS`. */
val RUNS = listOf(
    TestRun("r1", "InvoiceServiceTest", "passing", 1240, "Ada Lovelace", "2 min ago"),
    TestRun("r2", "PaymentGatewayTest", "failing", 3870, "Grace Hopper", "4 min ago"),
    TestRun("r3", "LedgerMigrationTest", "running", 920, "Alan Turing", "just now"),
    TestRun("r4", "AuthTokenRefreshTest", "passing", 410, "Edsger Dijkstra", "11 min ago"),
    TestRun("r5", "WebhookRetryTest", "flaky", 2210, "Barbara Liskov", "18 min ago"),
    TestRun("r6", "CurrencyRoundingTest", "passing", 160, "Donald Knuth", "26 min ago"),
    TestRun("r7", "ReportExportTest", "passing", 5120, "Ada Lovelace", "41 min ago"),
    TestRun("r8", "RateLimiterTest", "failing", 780, "Grace Hopper", "1 h ago"),
    TestRun("r9", "SchemaValidationTest", "passing", 95, "Alan Turing", "1 h ago"),
    TestRun("r10", "CacheEvictionTest", "passing", 1480, "Edsger Dijkstra", "2 h ago"),
    TestRun("r11", "NotificationQueueTest", "flaky", 3340, "Barbara Liskov", "3 h ago"),
    TestRun("r12", "AuditTrailTest", "passing", 640, "Donald Knuth", "5 h ago"),
)

private val STATUS_TONE = mapOf("passing" to HzTone.Success, "failing" to HzTone.Danger, "running" to HzTone.Accent, "flaky" to HzTone.Warning)

/** Web `DEFAULT_COLUMNS`. */
val RUN_COLUMNS: List<HzColumn<TestRun>> = listOf(
    HzColumn("name", "Test", sortable = true, mono = true, minWidth = 180.dp, value = { it.name }),
    HzColumn("status", "Status", sortable = true, width = 110.dp, value = { it.status }, render = { HzBadge(it.status, tone = STATUS_TONE.getValue(it.status)) }),
    HzColumn("ms", "Duration", sortable = true, align = HzColumnAlign.End, mono = true, width = 120.dp, value = { it.ms }, render = {
        HzText(hzFormatDuration(it.ms), step = com.horizonloop.desktop.HzType.sm, mono = true, tabular = true, maxLines = 1)
    }),
    HzColumn("owner", "Owner", sortable = true, minWidth = 150.dp, value = { it.owner }, render = { Owner(it.owner) }),
    HzColumn("updated", "Updated", width = 110.dp, value = { it.updated }),
)

/** A person cell: a 20 avatar 8 before the name. */
@Composable
fun Owner(name: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        HzAvatar(name, size = HzAvatarSize.S20)
        HzText(name, maxLines = 1)
    }
}

/** Web `TrackList` `DEFAULT_ITEMS`. */
private val TRACKS = listOf(
    HzTrackItem("kotlin-service", "kotlin-service", "~/work/kotlin-service"),
    HzTrackItem("web-console", "web-console", "~/work/web-console"),
    HzTrackItem("billing-api", "billing-api", "~/work/billing-api"),
    HzTrackItem("data-pipeline", "data-pipeline", "~/work/data/pipeline"),
    HzTrackItem("design-system", "design-system", "~/dev/design-system"),
    HzTrackItem("infra", "infra", "~/work/infra"),
)

/** Stories: data grid and track list (`playground/src/sections/data.tsx`, `Grids` and `GlideLists`). */
val dataStories: List<Story>
    get() = listOf(
        Story("data-grid", 1160, 316) {
            Box(Modifier.fillMaxSize().background(HzTheme.colors.canvas).padding(8.dp)) {
                HzDataGrid(
                    RUNS, RUN_COLUMNS, { it.id }, Modifier.width(1144.dp),
                    state = rememberHzDataGridState(HzSort("ms", descending = true), setOf("r2", "r5")),
                    selectable = true, resizableColumns = true, maxHeight = 300.dp, label = "Test runs",
                )
            }
        },
        Story("data-grid-empty", 576, 114) {
            Box(Modifier.fillMaxSize().background(HzTheme.colors.canvas).padding(8.dp)) {
                HzDataGrid(emptyList(), RUN_COLUMNS, { it.id }, Modifier.width(560.dp), emptyText = "No test runs yet")
            }
        },
        Story("status-pill", 1002, 50) {
            Box(Modifier.fillMaxSize().background(HzTheme.colors.canvas).padding(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HzStatusPill(HzStatusPillStatus.Ok, label = "Synced")
                    HzStatusPill(HzStatusPillStatus.Syncing, label = "Offline", detail = "4 queued")
                    HzStatusPill(HzStatusPillStatus.Warning, label = "Slow network")
                    HzStatusPill(HzStatusPillStatus.Error, label = "Sync error")
                    HzStatusPill(HzStatusPillStatus.Ai, label = "Apollo", detail = "acting")
                    HzStatusPill(HzStatusPillStatus.Idle, label = "Idle")
                }
            }
        },
        Story("list", 1176, 248) {
            ThemeBlockFrame {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    HzTrackList(TRACKS, Modifier.weight(1f), defaultValue = "kotlin-service", highlighted = "web-console")
                    HzTrackList(
                        listOf(
                            HzTrackItem("a", "Open project", trailing = "Cmd O"),
                            HzTrackItem("b", "Recent", "6 items"),
                            HzTrackItem("c", "Disabled row", disabled = true),
                            HzTrackItem("billing-api", "billing-api", "~/work/billing-api"),
                        ),
                        Modifier.weight(1f), defaultValue = "billing-api", dense = true,
                    )
                }
            }
        },
    )
