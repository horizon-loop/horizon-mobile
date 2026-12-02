import A2UICore
import A2UISwiftUI
import Foundation
import JSONSchema
import SwiftUI

// What the HorizonMobile and HorizonDesktop component views share: reading resolved A2UI nodes (options, tabs,
// selections, icon sources) and the Modal trigger plumbing. No drawing here.

/// One `ChoicePicker` option.
struct A2UIOption: Identifiable, Equatable {
    let label: String
    let value: String
    var id: String { value }
}

/// One `Tabs` entry: its title and the node it shows.
struct A2UITab: Identifiable {
    let index: Int
    let title: String
    let child: Node?
    var id: Int { index }
}

@MainActor
extension Node {
    /// A string property that may be a literal or a data binding (inside resolved arrays and dictionaries).
    static func resolvedString(_ value: (any Resolved)?) -> String? {
        (value as? String) ?? (value as? DataBinding<String>)?.value
    }

    /// The `ChoicePicker` options (literal strings or `{label, value}` objects, possibly bound).
    var a2uiOptions: [A2UIOption] {
        if let array = array(for: "options") {
            return array.enumerated().compactMap { index, element in
                if let string = element as? String { return A2UIOption(label: string, value: string) }
                guard let dictionary = element as? ResolvedDictionary else { return nil }
                let value = Node.resolvedString(dictionary["value"]) ?? "\(index)"
                return A2UIOption(label: Node.resolvedString(dictionary["label"]) ?? value, value: value)
            }
        }
        return jsonValue(for: "options")?.arrayValue?.enumerated().map { index, item in
            if let string = item.stringValue { return A2UIOption(label: string, value: string) }
            let value = item["value"]?.stringValue ?? "\(index)"
            return A2UIOption(label: item["label"]?.stringValue ?? value, value: value)
        } ?? []
    }

    /// The `Tabs` entries.
    var a2uiTabs: [A2UITab] {
        if let array = array(for: "tabs") {
            return array.enumerated().map { index, element in
                let dictionary = element as? ResolvedDictionary
                let child = (dictionary?["child"] as? Node)
                    ?? allChildNodes.first { $0.id == (dictionary?["child"] as? String ?? "") }
                return A2UITab(index: index, title: Node.resolvedString(dictionary?["title"]) ?? "Tab \(index + 1)",
                               child: child)
            }
        }
        return jsonValue(for: "tabs")?.arrayValue?.enumerated().map { index, item in
            let childID = item["child"]?.stringValue ?? ""
            return A2UITab(index: index, title: item["title"]?.stringValue ?? "Tab \(index + 1)",
                           child: allChildNodes.first { $0.id == childID })
        } ?? []
    }

    /// The first failing check's message, shown under inputs.
    var a2uiErrorMessage: String? { validationErrors.first }

    /// `Button` and other actions: runs the bound action (a user gesture) if the node is valid. `attaching` goes to
    /// the outbound action's `metadata.extensions.horizonui` (the HorizonUI catalog's convention for item actions:
    /// a node's `nodeId`, a row's `rowId`, ...).
    func a2uiPerform(_ key: String = "action", attaching: [String: JSONValue] = [:]) {
        guard isValid, let action = action(for: key, userActivation: true) else { return }
        if attaching.isEmpty {
            action()
        } else {
            try? action(metadata: ["extensions": .object(["horizonui": .object(.init(uniqueKeysWithValues: attaching.sorted { $0.key < $1.key }))])])
        }
    }

    /// Whether `key` holds an action (the components show the control that fires it only then).
    func a2uiHasAction(_ key: String) -> Bool { properties[key] is ResolvedAction }

    /// Any property as JSON: literals, resolved lists and objects, and bound values (lists, objects, scalars).
    func a2uiJSON(_ key: String) -> JSONValue? { Node.json(properties[key]) }

    static func json(_ value: (any Resolved)?) -> JSONValue? {
        switch value {
        case let json as JSONValue: return json
        case let string as String: return .string(string)
        case let bool as Bool: return .boolean(bool)
        case let int as Int: return .integer(int)
        case let double as Double: return .number(double)
        case let array as ResolvedArray: return .array(array.elements.map { json($0) ?? .null })
        case let dictionary as ResolvedDictionary:
            return .object(.init(uniqueKeysWithValues: dictionary.storage.sorted { $0.key < $1.key }
                .map { ($0.key, json($0.value) ?? .null) }))
        case let binding as DataBinding<JSONValue>: return binding.value
        case let binding as DataBinding<String>: return binding.value.map(JSONValue.string)
        case let binding as DataBinding<Double>: return binding.value.map(JSONValue.number)
        case let binding as DataBinding<Bool>: return binding.value.map(JSONValue.boolean)
        case let binding as DataBinding<[String]>: return binding.value.map { .array($0.map(JSONValue.string)) }
        default: return nil
        }
    }

    /// Writes `value` to the data model path `key` is bound to; false when `key` is a literal (nothing to write).
    @discardableResult
    func a2uiWrite(_ key: String, _ value: JSONValue) -> Bool {
        switch properties[key] {
        case let binding as DataBinding<JSONValue>: binding.set(value)
        case let binding as DataBinding<String>: value.stringValue.map(binding.set)
        case let binding as DataBinding<Double>: value.doubleValue.map(binding.set)
        case let binding as DataBinding<Bool>: value.boolValue.map(binding.set)
        case let binding as DataBinding<[String]>: value.arrayValue.map { binding.set($0.compactMap(\.stringValue)) }
        default: return false
        }
        return true
    }

    /// A `weight` (CSS flex-grow) set on a `Row` / `Column` child.
    var a2uiWeight: Double? { double(for: "weight") ?? int(for: "weight").map(Double.init) }
}

/// The selected values of a `ChoicePicker`: the bound `value` (a string list, or one string), else local state.
@MainActor
struct A2UIChoiceSelection {
    let node: Node
    let fallback: Binding<[String]>

    var isExclusive: Bool { (node.string(for: "variant") ?? "mutuallyExclusive") == "mutuallyExclusive" }

    var values: [String] {
        if let list = node.dataBinding(for: "value") as DataBinding<[String]>? { return list.value ?? fallback.wrappedValue }
        if let one = node.dataBinding(for: "value") as DataBinding<String>? {
            if let value = one.value, !value.isEmpty { return [value] }
            return fallback.wrappedValue
        }
        if let value = node.string(for: "value"), !value.isEmpty { return [value] }
        return fallback.wrappedValue
    }

    func isSelected(_ value: String) -> Bool { values.contains(value) }

    /// Selects `value` (exclusive pickers) or toggles it (multiple selection).
    func toggle(_ value: String) {
        var next = values
        if isExclusive {
            next = [value]
        } else if let index = next.firstIndex(of: value) {
            next.remove(at: index)
        } else {
            next.append(value)
        }
        write(next)
    }

    func write(_ next: [String]) {
        if let list = node.dataBinding(for: "value") as DataBinding<[String]>? {
            list.set(next)
        } else if let one = node.dataBinding(for: "value") as DataBinding<String>? {
            one.set(next.first ?? "")
        } else {
            fallback.wrappedValue = next
        }
    }
}

/// What an `Icon` draws: a Basic Catalog name (Lucide outline from `icons.json`) or raw SVG path data.
enum A2UIIconSource: Equatable {
    case named(String)
    case svg(String)
    case none

    @MainActor
    init(node: Node) {
        if let dictionary = node.dictionary(for: "name"),
           let path = Node.resolvedString(dictionary["svgPath"] ?? dictionary["path"]), !path.isEmpty {
            self = .svg(path)
        } else if let path = node.string(for: "svgPath"), !path.isEmpty {
            self = .svg(path)
        } else if let name = node.string(for: "name")?.trimmingCharacters(in: .whitespacesAndNewlines),
                  !name.isEmpty {
            self = name.first == "M" || name.first == "m" ? .svg(name) : .named(name)
        } else if let json = node.jsonValue(for: "name"),
                  let path = (json["svgPath"] ?? json["path"])?.stringValue, !path.isEmpty {
            self = .svg(path)
        } else {
            self = .none
        }
    }
}

// MARK: - Modal triggers

/// Opens the enclosing `Modal`, or nil outside a Modal's trigger. A `Button` in the trigger opens it after its
/// own action; any other trigger opens it on tap.
struct A2UIModalOpenKey: EnvironmentKey {
    static let defaultValue: (@MainActor () -> Void)? = nil
}

/// Set by a `Button` that opens the enclosing Modal itself, so the Modal adds no tap gesture of its own.
struct A2UIModalOpenHandledKey: PreferenceKey {
    static let defaultValue = false
    static func reduce(value: inout Bool, nextValue: () -> Bool) { value = value || nextValue() }
}

extension EnvironmentValues {
    var a2uiModalOpen: (@MainActor () -> Void)? {
        get { self[A2UIModalOpenKey.self] }
        set { self[A2UIModalOpenKey.self] = newValue }
    }
}

/// The trigger of a `Modal`: renders `trigger` with the open action in the environment and opens on tap when no
/// button inside handles it.
struct A2UIModalTrigger: View {
    let trigger: Node
    let open: @MainActor () -> Void
    @State private var handledByButton = false

    var body: some View {
        ComponentNodeView(node: trigger)
            .environment(\.a2uiModalOpen, open)
            .onPreferenceChange(A2UIModalOpenHandledKey.self) { handled in
                MainActor.assumeIsolated { handledByButton = handled }
            }
            .modifier(TapToOpen(isEnabled: !handledByButton, open: open))
            .transformPreference(A2UIModalOpenHandledKey.self) { $0 = false }
    }

    private struct TapToOpen: ViewModifier {
        let isEnabled: Bool
        let open: @MainActor () -> Void

        func body(content: Content) -> some View {
            if isEnabled {
                content
                    .contentShape(Rectangle())
                    .simultaneousGesture(TapGesture().onEnded { open() })
                    .accessibilityAddTraits(.isButton)
                    .accessibilityAction { open() }
            } else {
                content
            }
        }
    }
}

// MARK: - Markdown

/// The block structure of a `Text` value (A2UI 1.0 writes headings as Markdown `#` markers): headings, list items
/// and paragraphs, each with inline Markdown kept for `AttributedString`.
enum A2UIMarkdownBlock: Equatable {
    case heading(level: Int, text: String)
    case bullet(String)
    case numbered(String, String)
    case paragraph(String)

    static func parse(_ source: String) -> [A2UIMarkdownBlock] {
        var blocks: [A2UIMarkdownBlock] = []
        var paragraph: [String] = []
        func flush() {
            if !paragraph.isEmpty { blocks.append(.paragraph(paragraph.joined(separator: "\n"))) }
            paragraph = []
        }
        for rawLine in source.components(separatedBy: "\n") {
            let line = rawLine.trimmingCharacters(in: .whitespaces)
            if line.isEmpty { flush(); continue }
            let hashes = line.prefix(while: { $0 == "#" }).count
            if (1...5).contains(hashes), line.dropFirst(hashes).first == " " {
                flush()
                blocks.append(.heading(level: hashes, text: String(line.dropFirst(hashes + 1))))
            } else if line.hasPrefix("- ") || line.hasPrefix("* ") {
                flush()
                blocks.append(.bullet(String(line.dropFirst(2))))
            } else if let dot = line.firstIndex(of: "."), line[..<dot].allSatisfy(\.isNumber), !line[..<dot].isEmpty,
                      line[line.index(after: dot)...].first == " " {
                flush()
                blocks.append(.numbered(String(line[..<dot]), String(line[line.index(dot, offsetBy: 2)...])))
            } else {
                paragraph.append(line)
            }
        }
        flush()
        return blocks
    }

    /// Inline Markdown (bold, italic, code, links) as an attributed string; plain text if it does not parse.
    static func inline(_ text: String) -> AttributedString {
        (try? AttributedString(markdown: text, options: .init(interpretedSyntax: .inlineOnlyPreservingWhitespace)))
            ?? AttributedString(text)
    }
}

// MARK: - DateTimeInput values

/// `DateTimeInput` values are ISO 8601 strings: `yyyy-MM-dd` (date), `HH:mm` (time) or a full date-time.
enum A2UIDateValue {
    private static func formatter(_ format: String) -> DateFormatter {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.calendar = Calendar(identifier: .gregorian)
        formatter.dateFormat = format
        return formatter
    }

    static func parse(_ value: String?) -> Date? {
        guard let value, !value.isEmpty else { return nil }
        if let date = ISO8601DateFormatter().date(from: value) { return date }
        for format in ["yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm", "yyyy-MM-dd", "HH:mm:ss", "HH:mm"] {
            if let date = formatter(format).date(from: value) { return date }
        }
        return nil
    }

    static func format(_ date: Date, enableDate: Bool, enableTime: Bool) -> String {
        switch (enableDate, enableTime) {
        case (true, false): return formatter("yyyy-MM-dd").string(from: date)
        case (false, true): return formatter("HH:mm").string(from: date)
        default: return formatter("yyyy-MM-dd'T'HH:mm:ss").string(from: date)
        }
    }
}

@MainActor
extension Node {
    /// The `DateTimeInput` value as a `Date` binding that writes the ISO string back to the data model.
    func a2uiDateBinding(fallback: Binding<Date>) -> Binding<Date> {
        let enableDate = bool(for: "enableDate") ?? false
        let enableTime = bool(for: "enableTime") ?? false
        return Binding(
            get: { A2UIDateValue.parse(self.string(for: "value")) ?? fallback.wrappedValue },
            set: { date in
                fallback.wrappedValue = date
                (self.dataBinding(for: "value") as DataBinding<String>?)?
                    .set(A2UIDateValue.format(date, enableDate: enableDate || !enableTime, enableTime: enableTime))
            })
    }

    /// The `Slider` range and step (`steps` intervals between `min` and `max`).
    var a2uiSliderRange: (range: ClosedRange<Double>, step: Double?) {
        let low = double(for: "min") ?? 0
        let high = max(double(for: "max") ?? 100, low)
        guard let steps = int(for: "steps"), steps > 0, high > low else { return (low...high, nil) }
        return (low...high, (high - low) / Double(steps))
    }
}

extension A2UIDateValue {
    /// The value as the user reads it (locale date and/or time).
    static func display(_ date: Date, enableDate: Bool, enableTime: Bool) -> String {
        date.formatted(date: enableDate ? .abbreviated : .omitted, time: enableTime ? .shortened : .omitted)
    }
}
