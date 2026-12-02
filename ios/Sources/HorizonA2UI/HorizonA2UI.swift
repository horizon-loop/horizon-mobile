import A2UICore
import A2UIJSON
import A2UISwiftUI
import BasicCatalog
import Foundation
import JSONSchema
import SwiftUI

/// HorizonUI for the official A2UI SwiftUI renderer (A2UI 1.0): the catalogs an app passes to `MessageProcessor`
/// and `Surface`, drawn with HorizonMobile on iOS and HorizonDesktop on macOS.
///
/// ```swift
/// let catalogs = HorizonA2UI.catalogs()
/// let processor = MessageProcessor(catalogs: catalogs)
/// // ...
/// Surface(viewModel: surface, catalogs: catalogs)
///     .hzAutomaticTheme()          // iOS (HorizonMobile); .hzDesktopAutomaticTheme() on macOS
/// ```
///
/// - `catalog()` is the HorizonUI catalog (`catalogID`): the 18 Basic Catalog components (with their optional
///   HorizonUI props) and the HorizonUI components, from the web library's `catalog.json`.
/// - `basicCatalog()` is the A2UI v1.0 Basic Catalog (`basicCatalogID`) drawn with HorizonUI, for agents that only
///   know the basic catalog.
@MainActor
public enum HorizonA2UI {
    /// The HorizonUI catalog's ID, as published by the web library.
    public static let catalogID = HorizonCatalogDefinition.defaultID
    /// The A2UI v1.0 Basic Catalog's ID.
    public static let basicCatalogID = V10BasicCatalog.catalogURI

    /// The component names that HorizonA2UI draws on this platform with a view of the native library that stands
    /// in for the web component (no exact counterpart yet), with what it uses. Empty entries mean exact.
    public static var substitutes: [String: String] { HorizonA2UIViews.substitutes }

    /// The A2UI v1.0 Basic Catalog, drawn with HorizonUI. `formatNumber`, `formatCurrency` and `pluralize` use
    /// `locale`; `openUrl` hands URLs to `openURLHandler`, which the catalog holds weakly.
    public static func basicCatalog(locale: Locale = BasicFunctions.defaultLocale,
                                    openURLHandler: (any OpenURLHandler)? = nil) -> Catalog<ComponentImplementation> {
        Catalog(id: basicCatalogID, protocolVersion: .v10,
                components: V10BasicCatalog.components.map(implementation),
                functions: V10BasicFunctions.makeFunctions(locale: locale, openURLHandler: openURLHandler))
    }

    /// The HorizonUI catalog. Its functions are the Basic Catalog functions it declares; a declared function
    /// without a renderer implementation runs on the agent (A2UI 1.0 `callAgentFunction`).
    public static func catalog(locale: Locale = BasicFunctions.defaultLocale,
                               openURLHandler: (any OpenURLHandler)? = nil) -> Catalog<ComponentImplementation> {
        let definition = HorizonCatalogDefinition.shared
        let basicFunctions = Dictionary(
            V10BasicFunctions.makeFunctions(locale: locale, openURLHandler: openURLHandler).map { ($0.api.name, $0) },
            uniquingKeysWith: { first, _ in first })
        let functions: [any FunctionImplementation] = definition.functions.map { api in
            basicFunctions[api.name] ?? SchemaOnlyFunction(api: api)
        }
        return Catalog(id: definition.id, protocolVersion: .v10, components: definition.components.map(implementation),
                       functions: functions, instructions: definition.instructions)
    }

    /// Both catalogs, HorizonUI first (the default for surfaces that name neither).
    public static func catalogs(locale: Locale = BasicFunctions.defaultLocale,
                                openURLHandler: (any OpenURLHandler)? = nil) -> [Catalog<ComponentImplementation>] {
        [catalog(locale: locale, openURLHandler: openURLHandler),
         basicCatalog(locale: locale, openURLHandler: openURLHandler)]
    }

    /// The HorizonUI catalog definition (`catalog.json`), for capability negotiation (inline catalogs) or tooling.
    public static var catalogJSON: Data { HorizonCatalogDefinition.shared.json }

    private static func implementation(_ api: AnyComponentAPI) -> ComponentImplementation {
        ComponentImplementation(api: api, builder: HorizonA2UIViews.builder(for: api.name))
    }
}

/// `catalog.json` (A2UI 1.0 catalog definition) turned into renderer APIs. Component schemas reference the A2UI
/// common types (`common_types.json#/$defs/...`) and the catalog's own `$defs`; references are rewritten to the
/// bundled common types, the catalog `$defs` travel with each component schema, and the A2UI 1.0 envelope keys
/// (`@catalogId`, `@accessibility`, `@metadata`) are declared like the official Basic Catalog does.
struct HorizonCatalogDefinition: @unchecked Sendable {
    let id: String
    let json: Data
    let components: [AnyComponentAPI]
    let functions: [FunctionAPI]
    let instructions: String?

    static let shared: HorizonCatalogDefinition = {
        guard let url = Bundle.module.url(forResource: "catalog", withExtension: "json"),
              let data = try? Data(contentsOf: url) else {
            preconditionFailure("HorizonA2UI: Resources/catalog.json is missing from the bundle")
        }
        do {
            return try HorizonCatalogDefinition(json: data)
        } catch {
            preconditionFailure("HorizonA2UI: Resources/catalog.json does not load: \(error)")
        }
    }()

    static let commonTypesURI = "https://a2ui.org/specification/v1_0/common_types.json"
    static let defaultID = "https://horizonui.dev/a2ui/v1/catalog.json"

    init(json data: Data) throws {
        let root = try JSONDecoder().decode(JSONValue.self, from: data)
        guard let object = root.objectValue else { throw A2UICatalogError("catalog.json is not an object") }
        json = data
        id = object["catalogId"]?.stringValue ?? object["$id"]?.stringValue ?? Self.defaultID
        instructions = object["instructions"]?.stringValue
        let defs = object["$defs"].map { Self.rewriteRefs($0) }
        let context = A2UISchemaRegistry.makeContext()

        var components: [AnyComponentAPI] = []
        for (name, rawSchema) in (object["components"]?.objectValue ?? [:]).sorted(by: { $0.key < $1.key }) {
            guard var schema = Self.rewriteRefs(rawSchema).objectValue else { continue }
            if let defs { schema["$defs"] = defs }
            var properties = schema["properties"]?.objectValue ?? [:]
            for (key, value) in Self.envelopeProperties where properties[key] == nil { properties[key] = value }
            schema["properties"] = .object(properties)
            let metadata = rawSchema["metadata"]?.dictionaryValue
            components.append(AnyComponentAPI(
                name: name, schema: try Schema(rawSchema: .object(schema), context: context),
                allowedParents: rawSchema["allowedParents"]?.arrayValue?.compactMap(\.stringValue),
                allowedChildren: rawSchema["allowedChildren"]?.arrayValue?.compactMap(\.stringValue),
                metadata: metadata))
        }
        self.components = components

        var functions: [FunctionAPI] = []
        for (name, definition) in (object["functions"]?.objectValue ?? [:]).sorted(by: { $0.key < $1.key }) {
            // A FunctionDefinition validates the whole call (`@call` + `args`); the renderer API takes `args`.
            let args = definition["properties"]?.objectValue?["args"] ?? .object(["type": .string("object")])
            let parameters = Self.rewriteRefs(args)
            let returnType = FunctionReturnType(rawValue: definition["returnType"]?.stringValue ?? "any") ?? .any
            var api = FunctionAPI(name: name, returnType: returnType,
                                  schema: try Schema(rawSchema: parameters, context: context))
            if let callers = definition["allowedCallers"]?.stringValue, let allowed = AllowedCallers(rawValue: callers) {
                api.allowedCallers = allowed
            }
            api.requiresUserActivation = definition["requiresUserActivation"]?.boolValue ?? false
            functions.append(api)
        }
        self.functions = functions
    }

    private static let envelopeProperties: [String: JSONValue] = [
        "id": .object(["$ref": .string("\(commonTypesURI)#/$defs/ComponentId")]),
        "@catalogId": .object(["type": .string("string")]),
        "@accessibility": .object(["$ref": .string("\(commonTypesURI)#/$defs/AccessibilityAttributes")]),
        "@metadata": .object([
            "type": .string("object"),
            "properties": .object(["extensions": .object(["$ref": .string("\(commonTypesURI)#/$defs/Extensions")])]),
            "additionalProperties": .boolean(false),
        ]),
    ]

    /// `common_types.json#/...` (relative, or any versioned absolute form) -> the bundled v1.0 common types.
    static func rewriteRefs(_ value: JSONValue) -> JSONValue {
        switch value {
        case .object(let object):
            var out = object
            for (key, child) in object {
                if key == "$ref", let ref = child.stringValue, let hash = ref.firstIndex(of: "#"),
                   ref[..<hash].hasSuffix("common_types.json") {
                    out[key] = .string(commonTypesURI + ref[hash...])
                } else {
                    out[key] = rewriteRefs(child)
                }
            }
            return .object(out)
        case .array(let items):
            return .array(items.map(rewriteRefs))
        default:
            return value
        }
    }
}
