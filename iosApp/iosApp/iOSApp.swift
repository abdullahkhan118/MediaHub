import SwiftUI
import Shared


@main
struct iOSApp: App {
    init() {
        SharedFrameworkKt.doInitKoinIos(useMock: true)
    }
    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
