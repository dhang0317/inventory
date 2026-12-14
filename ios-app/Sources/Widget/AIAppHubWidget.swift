import WidgetKit
import SwiftUI

struct WidgetAppEntry: TimelineEntry {
    let date: Date
    let items: [HubAppItem]
    let icons: [String: UIImage]
}

struct AIAppHubProvider: TimelineProvider {
    func placeholder(in context: Context) -> WidgetAppEntry {
        WidgetAppEntry(date: Date(), items: [], icons: [:])
    }

    func getSnapshot(in context: Context, completion: @escaping (WidgetAppEntry) -> Void) {
        Task {
            let entry = await loadEntry()
            completion(entry)
        }
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<WidgetAppEntry>) -> Void) {
        Task {
            let entry = await loadEntry()
            let nextRefresh = Calendar.current.date(byAdding: .minute, value: 30, to: Date()) ?? Date().addingTimeInterval(1800)
            completion(Timeline(entries: [entry], policy: .after(nextRefresh)))
        }
    }

    private func loadEntry() async -> WidgetAppEntry {
        let apps = await FirestoreService.fetchApps()
        let visible = Array(apps.prefix(16))
        var icons: [String: UIImage] = [:]

        await withTaskGroup(of: (String, UIImage?).self) { group in
            for app in visible {
                group.addTask {
                    let img = await FirestoreService.fetchIcon(for: app.url)
                    return (app.id, img)
                }
            }
            for await (id, img) in group {
                if let img = img {
                    icons[id] = img
                }
            }
        }
        return WidgetAppEntry(date: Date(), items: visible, icons: icons)
    }
}

struct AIAppHubWidgetEntryView: View {
    @Environment(\.widgetFamily) var family
    var entry: WidgetAppEntry

    private var columnsCount: Int {
        family == .systemMedium ? 4 : 4
    }

    private var maxItems: Int {
        family == .systemMedium ? 8 : 16
    }

    var body: some View {
        let shown = Array(entry.items.prefix(maxItems))
        let columns = Array(repeating: GridItem(.flexible(), spacing: 8), count: columnsCount)

        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("AI App Hub")
                    .font(.system(size: 13, weight: .bold))
                    .foregroundColor(.white)
                Spacer()
            }

            if shown.isEmpty {
                Spacer()
                Text("目前沒有任何 App")
                    .font(.system(size: 12))
                    .foregroundColor(Color(white: 0.45))
                    .frame(maxWidth: .infinity)
                Spacer()
            } else {
                LazyVGrid(columns: columns, spacing: 8) {
                    ForEach(shown) { item in
                        Link(destination: item.deepLinkURL) {
                            VStack(spacing: 4) {
                                ZStack {
                                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                                        .fill(Color(red: 0.07, green: 0.07, blue: 0.07))
                                        .overlay(
                                            RoundedRectangle(cornerRadius: 14, style: .continuous)
                                                .stroke(Color(white: 0.16), lineWidth: 1)
                                        )

                                    if let uiImg = entry.icons[item.id] {
                                        Image(uiImage: uiImg)
                                            .resizable()
                                            .scaledToFit()
                                            .padding(6)
                                    } else {
                                        Text(item.badgeLetter)
                                            .font(.system(size: 20, weight: .bold))
                                            .foregroundColor(Color(white: 0.85))
                                    }
                                }
                                .frame(width: family == .systemMedium ? 46 : 56, height: family == .systemMedium ? 46 : 56)

                                Text(item.name)
                                    .font(.system(size: 10, weight: .medium))
                                    .foregroundColor(Color(white: 0.9))
                                    .lineLimit(1)
                            }
                        }
                    }
                }
                Spacer(minLength: 0)
            }
        }
        .padding(12)
        .background(Color.black)
    }
}

@main
struct AIAppHubWidget: Widget {
    let kind: String = "AIAppHubWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: AIAppHubProvider()) { entry in
            AIAppHubWidgetEntryView(entry: entry)
        }
        .configurationDisplayName("AI App Hub")
        .description("同步 Firestore 清單，大圖示快速開啟你的 App。")
        .supportedFamilies([.systemMedium, .systemLarge])
    }
}
