import CoreText
import Foundation

/// Registers bundled fonts for the process with CoreText (iOS and macOS alike).
public enum HzFontRegistry {
    /// Registers every TTF in `subdirectory` of `bundle`, then checks each of `postScriptNames` resolves to that
    /// face. A missing or unloadable font is a programming error and traps: Horizon never falls back to the system
    /// font silently. Registering an already registered file is fine. `owner` names the library in messages.
    public static func register(bundle: Bundle, subdirectory: String, postScriptNames: [String], owner: String) {
        let urls = bundle.urls(forResourcesWithExtension: "ttf", subdirectory: subdirectory) ?? []
        precondition(!urls.isEmpty, "\(owner): no TTFs in the package bundle (\(subdirectory)/)")
        for url in urls {
            var error: Unmanaged<CFError>?
            if !CTFontManagerRegisterFontsForURL(url as CFURL, .process, &error) {
                let cfError = error?.takeRetainedValue()
                // Already registered (e.g. by a host app that bundles the same files) is fine.
                let code = cfError.map { CFErrorGetCode($0) } ?? 0
                precondition(code == CTFontManagerError.alreadyRegistered.rawValue,
                             "\(owner): cannot register \(url.lastPathComponent): \(String(describing: cfError))")
            }
        }
        for name in postScriptNames {
            precondition(isAvailable(name), "\(owner): font \(name) did not load")
        }
    }

    /// Whether a face with this PostScript name is available (CoreText substitutes a fallback for unknown names).
    public static func isAvailable(_ postScriptName: String) -> Bool {
        let font = CTFontCreateWithName(postScriptName as CFString, 12, nil)
        return CTFontCopyPostScriptName(font) as String == postScriptName
    }

    /// The face's natural line height at `size` (ascent + descent + line gap), what a text view uses for one line
    /// before any line spacing.
    public static func naturalLineHeight(postScriptName: String, size: CGFloat) -> CGFloat {
        let font = CTFontCreateWithName(postScriptName as CFString, size, nil)
        return CTFontGetAscent(font) + CTFontGetDescent(font) + CTFontGetLeading(font)
    }
}
