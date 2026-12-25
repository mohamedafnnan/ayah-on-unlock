import SwiftUI

enum MainTab: Hashable {
    case home
    case quran
    case library
    case more
}

struct ContentView: View {
    @Environment(ThemeManager.self) private var theme
    @Environment(QuranRepository.self) private var repository
    @Environment(\.colorScheme) private var systemScheme

    @State private var selectedTab: MainTab = .home
    @State private var readerDestination: Ayah?
    @State private var quranPath = NavigationPath()

    var body: some View {
        let colors = theme.colors(systemColorScheme: systemScheme)
        Group {
            if repository.isLoading && repository.dataset == nil {
                VStack(spacing: 14) {
                    ProgressView()
                        .tint(colors.accent)
                    Text("Loading offline Qur’an…")
                        .font(.subheadline)
                        .foregroundStyle(colors.textSecondary)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(colors.bgCanvas.ignoresSafeArea())
            } else if let error = repository.errorMessage, repository.dataset == nil {
                ContentUnavailableView(
                    "Unable to load Qur’an data",
                    systemImage: "exclamationmark.triangle",
                    description: Text(error)
                )
                .background(colors.bgCanvas.ignoresSafeArea())
            } else {
                TabView(selection: $selectedTab) {
                    HomeView(
                        onOpenAyah: { ayah in
                            selectedTab = .quran
                            quranPath = NavigationPath()
                            quranPath.append(ayah)
                        },
                        onSwitchTab: { selectedTab = $0 }
                    )
                    .tabItem { Label("Home", systemImage: "house") }
                    .tag(MainTab.home)

                    QuranTabView(path: $quranPath)
                        .tabItem { Label("Qur’an", systemImage: "book") }
                        .tag(MainTab.quran)

                    LibraryView(
                        onOpenAyah: { ayah in
                            selectedTab = .quran
                            quranPath = NavigationPath()
                            quranPath.append(ayah)
                        },
                        onOpenQuran: { selectedTab = .quran }
                    )
                    .tabItem { Label("Library", systemImage: "bookmark") }
                    .tag(MainTab.library)

                    MoreView(
                        onOpenAyah: { ayah in
                            selectedTab = .quran
                            quranPath = NavigationPath()
                            quranPath.append(ayah)
                        }
                    )
                    .tabItem { Label("More", systemImage: "ellipsis") }
                    .tag(MainTab.more)
                }
                .tint(colors.accent)
            }
        }
    }
}
