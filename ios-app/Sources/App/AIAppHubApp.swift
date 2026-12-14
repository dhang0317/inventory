import SwiftUI
import WidgetKit

@main
struct AIAppHubApp: App {
    @Environment(\.openURL) private var openURL

    init() {
        StudyReminder.requestPermissionAndSchedule()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                .preferredColorScheme(.dark)
                .onOpenURL { incoming in
                    guard incoming.scheme == "aiapphub",
                          let comps = URLComponents(url: incoming, resolvingAgainstBaseURL: false) else {
                        return
                    }
                    let targetStr = comps.queryItems?.first(where: { $0.name == "url" })?.value ?? FirestoreService.hubURL
                    let category = comps.queryItems?.first(where: { $0.name == "cat" })?.value ?? ""

                    if category.contains("學習") {
                        StudyReminder.markStudiedToday()
                    }
                    if let targetURL = URL(string: targetStr) {
                        openURL(targetURL)
                    }
                    WidgetCenter.shared.reloadAllTimelines()
                }
        }
    }
}
