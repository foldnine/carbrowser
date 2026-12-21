import Foundation

enum SearchEngine: String, CaseIterable, Identifiable {
    case duckDuckGo
    case google

    var id: String { rawValue }

    var displayName: String {
        switch self {
        case .duckDuckGo: return "DuckDuckGo"
        case .google: return "Google"
        }
    }

    func searchURL(for query: String) -> URL? {
        let base: String
        switch self {
        case .duckDuckGo: base = "https://duckduckgo.com/"
        case .google: base = "https://www.google.com/search"
        }
        guard var components = URLComponents(string: base) else { return nil }
        components.queryItems = [URLQueryItem(name: "q", value: query)]
        // URLComponents leaves "+" unescaped, and servers read it as a space
        // ("c++" would search for "c  "). Escape it explicitly.
        components.percentEncodedQuery = components.percentEncodedQuery?
            .replacingOccurrences(of: "+", with: "%2B")
        return components.url
    }
}

/// Turns address-bar text into a URL to load: a web address if it looks like
/// one, otherwise a search.
enum URLInputParser {
    static func destination(for rawInput: String, searchEngine: SearchEngine) -> URL? {
        let input = rawInput.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !input.isEmpty else { return nil }
        return webURL(from: input) ?? searchEngine.searchURL(for: input)
    }

    /// Returns a URL only for http(s) addresses or text that looks like a host
    /// ("example.com", "example.com/path", "192.168.1.1:8080", "localhost:3000").
    static func webURL(from input: String) -> URL? {
        guard !input.contains(where: \.isWhitespace) else { return nil }
        let lowercased = input.lowercased()

        if lowercased.hasPrefix("http://") || lowercased.hasPrefix("https://") {
            guard let url = URL(string: input), url.host?.isEmpty == false else { return nil }
            return url
        }
        // Any other explicit scheme (ftp://, javascript:, file://...) is not
        // loaded from the address bar; it becomes a search instead.
        if lowercased.contains("://") || lowercased.hasPrefix("javascript:") { return nil }

        guard let url = URL(string: "https://" + input),
              let host = url.host,
              looksLikeHost(host) else { return nil }
        return url
    }

    private static func looksLikeHost(_ host: String) -> Bool {
        if host.lowercased() == "localhost" { return true }
        let labels = host.split(separator: ".", omittingEmptySubsequences: false)
        guard labels.count >= 2, labels.allSatisfy({ !$0.isEmpty }), let tld = labels.last else {
            return false
        }
        let isIPv4 = labels.count == 4 && labels.allSatisfy { label in
            Int(label).map { (0...255).contains($0) } ?? false
        }
        if isIPv4 { return true }
        // Allow letters, digits and hyphens (punycode "xn--..."), but not an
        // all-numeric TLD such as in "3.14".
        return tld.count >= 2
            && tld.allSatisfy { $0.isLetter || $0.isNumber || $0 == "-" }
            && !tld.allSatisfy(\.isNumber)
    }
}
