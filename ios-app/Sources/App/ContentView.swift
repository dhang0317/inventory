import SwiftUI
import WebKit
import WidgetKit

struct ContentView: View {
    var body: some View {
        HubWebView(url: URL(string: FirestoreService.hubURL)!)
            .ignoresSafeArea(.container, edges: .bottom)
            .background(Color.black.ignoresSafeArea())
            .onAppear {
                WidgetCenter.shared.reloadAllTimelines()
            }
    }
}

struct HubWebView: UIViewRepresentable {
    let url: URL

    func makeCoordinator() -> Coordinator {
        Coordinator()
    }

    func makeUIView(context: Context) -> WKWebView {
        let config = WKWebViewConfiguration()
        config.websiteDataStore = .default()
        let webView = WKWebView(frame: .zero, configuration: config)
        webView.navigationDelegate = context.coordinator
        webView.isOpaque = false
        webView.backgroundColor = .black
        webView.scrollView.backgroundColor = .black
        webView.load(URLRequest(url: url))
        return webView
    }

    func updateUIView(_ uiView: WKWebView, context: Context) {}

    class Coordinator: NSObject, WKNavigationDelegate {
        func webView(_ webView: WKWebView,
                     decidePolicyFor navigationAction: WKNavigationAction,
                     decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
            if let target = navigationAction.request.url,
               let host = target.host,
               host.lowercased() != "inventory-amber-xi.vercel.app" {
                UIApplication.shared.open(target)
                decisionHandler(.cancel)
                return
            }
            decisionHandler(.allow)
        }
    }
}
