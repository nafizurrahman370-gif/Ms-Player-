import SwiftUI

@main
struct MSPlayerIOSApp: App {
    @StateObject private var themeManager = MSThemeManager()
    @StateObject private var libraryStore = MSMediaLibraryStore()
    @StateObject private var playerController = MSAVPlayerController()

    var body: some Scene {
        WindowGroup {
            MSPlayerRootView()
                .environmentObject(themeManager)
                .environmentObject(libraryStore)
                .environmentObject(playerController)
        }
    }
}
