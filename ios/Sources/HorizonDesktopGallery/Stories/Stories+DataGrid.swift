#if os(macOS)
import HorizonCore
import HorizonDesktop
import SwiftUI

// DataGrid and List (sections data-grid, data-glide-list).

/// The web's demo test run (`TestRun`, `DEFAULT_RUNS`).
struct DemoTestRun: Identifiable {
    enum Status: String { case passing, failing, running, flaky }
    let id: String
    let name: String
    let status: Status
    let ms: Double
    let owner: String
    let updated: String

    static let all: [DemoTestRun] = [
        DemoTestRun(id: "r1", name: "InvoiceServiceTest", status: .passing, ms: 1240, owner: "Ada Lovelace", updated: "2 min ago"),
        DemoTestRun(id: "r2", name: "PaymentGatewayTest", status: .failing, ms: 3870, owner: "Grace Hopper", updated: "4 min ago"),
        DemoTestRun(id: "r3", name: "LedgerMigrationTest", status: .running, ms: 920, owner: "Alan Turing", updated: "just now"),
        DemoTestRun(id: "r4", name: "AuthTokenRefreshTest", status: .passing, ms: 410, owner: "Edsger Dijkstra", updated: "11 min ago"),
        DemoTestRun(id: "r5", name: "WebhookRetryTest", status: .flaky, ms: 2210, owner: "Barbara Liskov", updated: "18 min ago"),
        DemoTestRun(id: "r6", name: "CurrencyRoundingTest", status: .passing, ms: 160, owner: "Donald Knuth", updated: "26 min ago"),
        DemoTestRun(id: "r7", name: "ReportExportTest", status: .passing, ms: 5120, owner: "Ada Lovelace", updated: "41 min ago"),
        DemoTestRun(id: "r8", name: "RateLimiterTest", status: .failing, ms: 780, owner: "Grace Hopper", updated: "1 h ago"),
        DemoTestRun(id: "r9", name: "SchemaValidationTest", status: .passing, ms: 95, owner: "Alan Turing", updated: "1 h ago"),
        DemoTestRun(id: "r10", name: "CacheEvictionTest", status: .passing, ms: 1480, owner: "Edsger Dijkstra", updated: "2 h ago"),
        DemoTestRun(id: "r11", name: "NotificationQueueTest", status: .flaky, ms: 3340, owner: "Barbara Liskov", updated: "3 h ago"),
        DemoTestRun(id: "r12", name: "AuditTrailTest", status: .passing, ms: 640, owner: "Donald Knuth", updated: "5 h ago"),
    ]

    /// web: formatDuration (`340ms` under a second, `4.2s` from one second up).
    static func duration(_ ms: Double) -> String {
        ms < 1000 ? "\(Int(ms.rounded()))ms" : String(format: "%.1fs", ms / 1000)
    }

    static func tone(_ status: Status) -> HzTone {
        switch status {
        case .passing: return .success
        case .failing: return .danger
        case .running: return .accent
        case .flaky: return .warning
        }
    }

    /// The web's `DEFAULT_COLUMNS`.
    @MainActor static var columns: [HzDataGridColumn<DemoTestRun>] {
        [
            HzDataGridColumn("name", header: "Test", minWidth: 180, sortable: true, mono: true, value: { .text($0.name) }),
            HzDataGridColumn("status", header: "Status", width: 110, sortable: true, value: { .text($0.status.rawValue) }) {
                HzBadge($0.status.rawValue, tone: tone($0.status))
            },
            HzDataGridColumn("ms", header: "Duration", width: 120, align: .right, sortable: true, mono: true,
                             value: { .number($0.ms) }, text: { duration($0.ms) }),
            HzDataGridColumn("owner", header: "Owner", minWidth: 150, sortable: true, value: { .text($0.owner) }) {
                OwnerCell(name: $0.owner)
            },
            HzDataGridColumn("updated", header: "Updated", width: 110, value: { .text($0.updated) }),
        ]
    }
}

/// The owner cell: a 20 avatar and the name 8 apart.
private struct OwnerCell: View {
    let name: String
    @Environment(\.hzDesktopTheme) private var theme

    var body: some View {
        HStack(spacing: T.Space.s8) {
            HzAvatar(name, size: 20)
            Text(name).hzFont(HzDesktopTextStyle(T.Typography.base)).foregroundStyle(theme.colors.fg).lineLimit(1)
        }
    }
}

extension DesktopStories {
    @MainActor static var dataGridStories: [DesktopStory] {
        [
            DesktopStory("data-grid", section: "data-grid", width: 1160, height: 316) {
                CropFrame(\.canvas, pad: 8) {
                    HzDataGrid(columns: DemoTestRun.columns, rows: DemoTestRun.all, defaultSort: HzSortState("ms", .desc),
                               selectable: true, defaultSelection: ["r2", "r5"], resizableColumns: true, maxHeight: 300)
                }
            },
            DesktopStory("data-grid-empty", section: "data-grid", width: 576, height: 114) {
                CropFrame(\.canvas, pad: 8) {
                    HzDataGrid(columns: DemoTestRun.columns, rows: [DemoTestRun](), emptyState: "No test runs yet")
                }
            },
            DesktopStory("list", section: "data-glide-list", width: 1176, height: 248) {
                ThemeBlockFrame {
                    HStack(alignment: .top, spacing: T.Space.s24) {
                        HzTrackList(defaultValue: "kotlin-service", highlighted: "web-console")
                        HzTrackList(items: [
                            HzTrackItem("a", label: "Open project", trailing: "Cmd O"),
                            HzTrackItem("b", label: "Recent", description: "6 items"),
                            HzTrackItem("c", label: "Disabled row", disabled: true),
                            HzTrackItem("billing-api", label: "billing-api", description: "~/work/billing-api"),
                        ], defaultValue: "billing-api", dense: true)
                    }
                }
            },
        ]
    }
}
#endif
