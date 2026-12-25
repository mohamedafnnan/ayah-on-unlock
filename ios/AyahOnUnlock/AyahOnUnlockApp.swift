import SwiftUI

@main
struct AyahOnUnlockApp: App {
    @State private var themeManager = ThemeManager()
    @State private var repository = QuranRepository()
    @State private var userStore = UserStore()
    @State private var audioManager = AudioPlayerManager()
    @State private var prayerManager = PrayerManager()

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environment(themeManager)
                .environment(repository)
                .environment(userStore)
                .environment(audioManager)
                .environment(prayerManager)
                .preferredColorScheme(themeManager.preferredColorScheme)
                .task {
                    await repository.loadIfNeeded()
                }
        }
    }
}
