import Foundation
import UIKit

public struct HubAppItem: Identifiable, Codable, Hashable {
    public let id: String
    public let name: String
    public let url: String
    public let category: String
    public let order: Double?
    public let createdAt: Double

    public var badgeLetter: String {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.isEmpty ? "A" : String(trimmed.prefix(1)).uppercased()
    }

    public var deepLinkURL: URL {
        var comps = URLComponents()
        comps.scheme = "aiapphub"
        comps.host = "open"
        comps.queryItems = [
            URLQueryItem(name: "url", value: url),
            URLQueryItem(name: "cat", value: category)
        ]
        return comps.url ?? URL(string: FirestoreService.hubURL)!
    }
}

public enum FirestoreService {
    public static let hubURL = "https://dhang0317.github.io/inventory/"
    private static let endpoint = "https://firestore.googleapis.com/v1/projects/inventory-a86f7/databases/(default)/documents/apps?pageSize=50"

    public static func fetchApps() async -> [HubAppItem] {
        guard let url = URL(string: endpoint) else { return [] }
        var req = URLRequest(url: url, timeoutInterval: 8)
        req.cachePolicy = .reloadIgnoringLocalCacheData

        do {
            let (data, _) = try await URLSession.shared.data(for: req)
            return parse(data: data)
        } catch {
            return []
        }
    }

    public static func fetchIcon(for appURL: String) async -> UIImage? {
        guard let encoded = appURL.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) else {
            return nil
        }
        let candidates = [
            "https://t2.gstatic.com/faviconV2?client=SOCIAL&type=FAVICON&fallback_opts=TYPE,SIZE,URL&url=\(encoded)&size=128",
            "https://www.google.com/s2/favicons?domain_url=\(encoded)&sz=128"
        ]
        for str in candidates {
            guard let u = URL(string: str) else { continue }
            var req = URLRequest(url: u, timeoutInterval: 4)
            if let (data, _) = try? await URLSession.shared.data(for: req),
               let img = UIImage(data: data),
               img.size.width > 16 {
                return img
            }
        }
        return nil
    }

    private static func parse(data: Data) -> [HubAppItem] {
        guard let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let docs = root["documents"] as? [[String: Any]] else {
            return []
        }

        var items: [HubAppItem] = []
        for (idx, doc) in docs.enumerated() {
            let fullName = doc["name"] as? String ?? "\(idx)"
            let id = fullName.split(separator: "/").last.map(String.init) ?? "\(idx)"
            guard let fields = doc["fields"] as? [String: [String: Any]] else { continue }

            let name = fields["name"]?["stringValue"] as? String ?? "未命名"
            let rawUrl = (fields["url"]?["stringValue"] as? String ?? hubURL).trimmingCharacters(in: .whitespacesAndNewlines)
            let url = rawUrl.hasPrefix("http://") || rawUrl.hasPrefix("https://") ? rawUrl : "https://\(rawUrl)"
            let category = (fields["category"]?["stringValue"] as? String ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
            let order = readDouble(fields["order"])
            let createdAt = readDouble(fields["createdAt"]) ?? 0

            items.append(HubAppItem(id: id, name: name, url: url, category: category, order: order, createdAt: createdAt))
        }

        return items.sorted { a, b in
            if let oa = a.order, let ob = b.order, oa != ob { return oa < ob }
            if (a.order != nil) != (b.order != nil) { return a.order != nil }
            return a.createdAt > b.createdAt
        }
    }

    private static func readDouble(_ field: [String: Any]?) -> Double? {
        guard let field = field else { return nil }
        if let s = field["integerValue"] as? String, let v = Double(s) { return v }
        if let v = field["doubleValue"] as? Double { return v }
        return nil
    }
}
