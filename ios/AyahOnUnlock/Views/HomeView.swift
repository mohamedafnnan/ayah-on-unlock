import SwiftUI

struct HomeView: View {
    @Environment(ThemeManager.self) private var theme
    @Environment(QuranRepository.self) private var repository
    @Environment(UserStore.self) private var userStore
    @Environment(AudioPlayerManager.self) private var audioManager
    @Environment(PrayerManager.self) private var prayerManager
    @Environment(\.colorScheme) private var systemScheme

    let onOpenAyah: (Ayah) -> Void
    let onSwitchTab: (MainTab) -> Void

    @State private var searchText = ""
    @State private var activeSheet: QuickRoute?

    enum QuickRoute: String, Identifiable {
        case duas, topics, dictionary, prayer, memorize, audio, wallpaper
        var id: String { rawValue }
    }

    var body: some View {
        let colors = theme.colors(systemColorScheme: systemScheme)
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    masthead(colors: colors)

                    searchField(colors: colors)

                    if let ds = repository.dataset {
                        if !searchText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                            searchResults(dataset: ds, colors: colors)
                        } else {
                            if let contKey = userStore.continueReadingKey,
                               let contAyah = ds.versesByKey[contKey] {
                                continueCard(ayah: contAyah, dataset: ds, colors: colors)
                            }

                            if let daily = ds.dailyAyah() {
                                dailyAyahHero(ayah: daily, colors: colors)

                                if !daily.tafsirEn.isEmpty {
                                    dailyReflectionSection(ayah: daily, colors: colors)
                                }
                            }

                            if userStore.continueReadingKey == nil {
                                starterContinueCard(colors: colors)
                            }

                            if !userStore.hideGamification {
                                readingGoalRow(colors: colors)
                            }

                            prayerSummaryCard(colors: colors)

                            quickAccessGrid(colors: colors)
                        }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
            }
            .background(colors.bgCanvas.ignoresSafeArea())
            .toolbar(.hidden, for: .navigationBar)
            .sheet(item: $activeSheet) { route in
                NavigationStack {
                    Group {
                        switch route {
                        case .duas: DuasView()
                        case .topics: TopicsView(onOpenAyah: { activeSheet = nil; onOpenAyah($0) })
                        case .dictionary: DictionaryView(onOpenAyah: { activeSheet = nil; onOpenAyah($0) })
                        case .prayer: PrayerQiblaView()
                        case .memorize: MemorizeView()
                        case .audio: AudioView()
                        case .wallpaper: WallpaperStudioView()
                        }
                    }
                    .toolbar {
                        ToolbarItem(placement: .topBarTrailing) {
                            Button("Done") { activeSheet = nil }
                        }
                    }
                }
            }
        }
    }

    private func masthead(colors: ThemeColors) -> some View {
        VStack(alignment: .leading, spacing: 3) {
            Text("السلام عليكم")
                .font(.system(size: 26, design: .serif))
                .foregroundStyle(colors.textPrimary)
                .environment(\.layoutDirection, .rightToLeft)
                .accessibilityLabel("Assalamu alaikum")
            Text("\(PrayerManager.hijriString()) · \(PrayerManager.gregorianString())")
                .font(.caption)
                .foregroundStyle(colors.textSecondary)
                .lineLimit(1)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.top, 4)
    }

    private func searchField(colors: ThemeColors) -> some View {
        HStack(spacing: 8) {
            TextField("Search Qur’an, duas, topics", text: $searchText)
                .font(.subheadline)
                .foregroundStyle(colors.textPrimary)
                .submitLabel(.search)
            if !searchText.isEmpty {
                Button("Clear") { searchText = "" }
                    .font(.caption.weight(.medium))
                    .foregroundStyle(colors.accent)
            }
        }
        .padding(.horizontal, 14)
        .frame(minHeight: 48)
        .background(
            RoundedRectangle(cornerRadius: 12, style: .continuous)
                .fill(colors.surfaceCard)
        )
        .overlay(
            RoundedRectangle(cornerRadius: 12, style: .continuous)
                .strokeBorder(colors.borderSubtle, lineWidth: 1)
        )
    }

    private func searchResults(dataset: QuranDataset, colors: ThemeColors) -> some View {
        let q = searchText.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let quranHits = dataset.verses.filter {
            $0.shortRef.contains(q) || $0.surahName.lowercased().contains(q) ||
                $0.english.lowercased().contains(q) || $0.arabic.contains(q)
        }.prefix(8)
        let duaHits = dataset.duas.filter {
            $0.occasion.lowercased().contains(q) || $0.meaning.lowercased().contains(q) ||
                $0.category.lowercased().contains(q)
        }.prefix(4)

        return VStack(alignment: .leading, spacing: 12) {
            if !quranHits.isEmpty {
                Text("Qur’an")
                    .font(.caption.weight(.medium))
                    .foregroundStyle(colors.textSecondary)
                ForEach(Array(quranHits)) { ayah in
                    Button {
                        onOpenAyah(ayah)
                    } label: {
                        VStack(alignment: .leading, spacing: 4) {
                            Text("\(ayah.shortRef) · \(ayah.surahName)")
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(colors.textPrimary)
                            Text(ayah.translation(for: userStore.translationLanguage))
                                .font(.caption)
                                .foregroundStyle(colors.textSecondary)
                                .lineLimit(2)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(12)
                        .editorialCard(colors: colors, radius: 12)
                    }
                    .buttonStyle(.plain)
                }
            }
            if !duaHits.isEmpty {
                Text("Duas")
                    .font(.caption.weight(.medium))
                    .foregroundStyle(colors.textSecondary)
                ForEach(Array(duaHits)) { dua in
                    Button {
                        activeSheet = .duas
                    } label: {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(dua.occasion)
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(colors.textPrimary)
                            Text(dua.category)
                                .font(.caption)
                                .foregroundStyle(colors.textSecondary)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(12)
                        .editorialCard(colors: colors, radius: 12)
                    }
                    .buttonStyle(.plain)
                }
            }
            if quranHits.isEmpty && duaHits.isEmpty {
                Text("No matches found.")
                    .font(.subheadline)
                    .foregroundStyle(colors.textSecondary)
                    .padding(.vertical, 12)
            }
        }
    }

    private func dailyAyahHero(ayah: Ayah, colors: ThemeColors) -> some View {
        let saved = userStore.bookmarks.contains(ayah.key)
        return VStack(alignment: .leading, spacing: 14) {
            Button {
                onOpenAyah(ayah)
            } label: {
                VStack(spacing: 14) {
                    HStack {
                        Text("Daily ayah")
                            .font(.caption.weight(.medium))
                            .foregroundStyle(colors.accent)
                        Spacer()
                        Text("\(ayah.shortRef) · \(ayah.surahName)")
                            .font(.caption)
                            .foregroundStyle(colors.textSecondary)
                            .lineLimit(1)
                    }
                    Text(ayah.arabic)
                        .font(.system(size: 26))
                        .foregroundStyle(colors.textPrimary)
                        .multilineTextAlignment(.center)
                        .lineSpacing(14)
                        .environment(\.layoutDirection, .rightToLeft)
                        .frame(maxWidth: .infinity)
                    Text(ayah.translation(for: userStore.translationLanguage))
                        .font(
                            userStore.translationLanguage == .malayalam && !ayah.malayalam.isEmpty
                                ? .custom(DesignTokens.malayalamFontName, size: 14.5)
                                : .system(size: 14.5)
                        )
                        .foregroundStyle(colors.textPrimary)
                        .lineSpacing(4)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
            }
            .buttonStyle(.plain)
            .accessibilityHint("Opens \(ayah.reference) in the Qur’an reader")

            Divider().overlay(colors.borderSubtle)

            HStack(spacing: 6) {
                Button {
                    userStore.toggleBookmark(ayah.key)
                } label: {
                    Text(saved ? "Saved" : "Save")
                        .font(.caption.weight(saved ? .medium : .regular))
                        .foregroundStyle(saved ? colors.accent : colors.textPrimary)
                        .frame(maxWidth: .infinity, minHeight: 44)
                }

                Button {
                    audioManager.playSurah(ayah.chapterNumber, title: ayah.surahName)
                    activeSheet = .audio
                } label: {
                    Text("Listen")
                        .font(.caption)
                        .foregroundStyle(colors.textPrimary)
                        .frame(maxWidth: .infinity, minHeight: 44)
                }

                ShareLink(
                    item: "\(ayah.arabic)\n\n\(ayah.translation(for: userStore.translationLanguage))\n\n\(ayah.reference)"
                ) {
                    Text("Share")
                        .font(.caption)
                        .foregroundStyle(colors.textPrimary)
                        .frame(maxWidth: .infinity, minHeight: 44)
                }

                Button {
                    onOpenAyah(ayah)
                } label: {
                    Text("Read")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(colors.onPrimary)
                        .frame(maxWidth: .infinity, minHeight: 44)
                        .background(
                            RoundedRectangle(cornerRadius: 10, style: .continuous)
                                .fill(colors.primary)
                        )
                }
            }
        }
        .padding(18)
        .editorialCard(colors: colors, radius: 18)
    }

    private func dailyReflectionSection(ayah: Ayah, colors: ThemeColors) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Divider().overlay(colors.borderSubtle).padding(.bottom, 8)
            Text("Daily reflection")
                .font(.subheadline.weight(.medium))
                .foregroundStyle(colors.textPrimary)
            Text("Al-Mukhtasar · \(ayah.reference)")
                .font(.caption2)
                .foregroundStyle(colors.textSecondary)
            Text(String(ayah.tafsirEn.prefix(300)) + (ayah.tafsirEn.count > 300 ? "…" : ""))
                .font(.subheadline)
                .foregroundStyle(colors.textPrimary)
                .lineSpacing(4)
        }
        .padding(.horizontal, 2)
    }

    private func continueCard(ayah: Ayah, dataset: QuranDataset, colors: ThemeColors) -> some View {
        let total = max(1, dataset.versesBySurah[ayah.chapterNumber]?.count ?? 1)
        let pct = Double(ayah.ayahNumber) / Double(total)
        return Button {
            onOpenAyah(ayah)
        } label: {
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    Text("Continue reading")
                        .font(.caption.weight(.medium))
                        .foregroundStyle(colors.accent)
                    Spacer()
                    Text("Juz \(ayah.juz) · Page \(ayah.page)")
                        .font(.caption2)
                        .foregroundStyle(colors.textSecondary)
                }
                Text("\(ayah.surahName) · \(ayah.shortRef)")
                    .font(.headline)
                    .foregroundStyle(colors.textPrimary)
                ProgressView(value: pct)
                    .tint(colors.accent)
            }
            .padding(16)
            .background(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(colors.surfaceElevated)
            )
        }
        .buttonStyle(.plain)
    }

    private func starterContinueCard(colors: ThemeColors) -> some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text("Continue reading")
                    .font(.subheadline.weight(.medium))
                    .foregroundStyle(colors.textPrimary)
                Text("Open the Qur’an when you are ready for one ayah.")
                    .font(.caption)
                    .foregroundStyle(colors.textSecondary)
            }
            Spacer()
            Button("Open Qur’an") {
                onSwitchTab(.quran)
            }
            .font(.caption.weight(.medium))
            .foregroundStyle(colors.accent)
            .padding(.horizontal, 12)
            .frame(minHeight: 44)
            .background(
                RoundedRectangle(cornerRadius: 10, style: .continuous)
                    .fill(colors.surfaceCard)
            )
            .overlay(
                RoundedRectangle(cornerRadius: 10, style: .continuous)
                    .strokeBorder(colors.borderSubtle, lineWidth: 1)
            )
        }
        .padding(14)
        .background(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .fill(colors.surfaceElevated)
        )
    }

    private func readingGoalRow(colors: ThemeColors) -> some View {
        let count = min(3, userStore.todayReadCount)
        return VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("Reading goal")
                    .font(.subheadline.weight(.medium))
                    .foregroundStyle(colors.textPrimary)
                Spacer()
                Text("\(count) / 3 · \(userStore.currentStreak)d")
                    .font(.caption)
                    .foregroundStyle(colors.textSecondary)
            }
            ProgressView(value: Double(count) / 3.0)
                .tint(colors.accent)
        }
        .padding(14)
        .background(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .fill(colors.surfaceElevated)
        )
    }

    private func prayerSummaryCard(colors: ThemeColors) -> some View {
        let next = prayerManager.nextPrayer()
        return Button {
            activeSheet = .prayer
        } label: {
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Text(next.map { $0.time.formatted(date: .omitted, time: .shortened) } ?? "Prayer times")
                        .font(.title3.weight(.medium))
                        .foregroundStyle(colors.textPrimary)
                    Spacer()
                    Text(next?.name ?? "Set a location")
                        .font(.caption)
                        .foregroundStyle(colors.textSecondary)
                }
                if let next {
                    Text("Next: \(next.name) at \(next.time.formatted(date: .omitted, time: .shortened))")
                        .font(.caption)
                        .foregroundStyle(colors.textSecondary)
                } else {
                    Text("Set a location to calculate today’s prayers")
                        .font(.subheadline)
                        .foregroundStyle(colors.textSecondary)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(16)
            .background(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(colors.surfaceElevated)
            )
        }
        .buttonStyle(.plain)
    }

    private func quickAccessGrid(colors: ThemeColors) -> some View {
        let items: [(String, String, QuickRoute)] = [
            ("Duas", "hands.sparkles", .duas),
            ("Topics", "square.grid.2x2", .topics),
            ("Dictionary", "text.book.closed", .dictionary),
            ("Prayer", "clock", .prayer),
            ("Memorize", "brain.head.profile", .memorize),
            ("Audio", "speaker.wave.2", .audio),
            ("Wallpaper", "photo", .wallpaper),
            ("Qibla", "safari", .prayer)
        ]
        return VStack(alignment: .leading, spacing: 8) {
            Text("Quick access")
                .font(.caption.weight(.medium))
                .foregroundStyle(colors.textSecondary)
                .padding(.top, 4)
            LazyVGrid(columns: [GridItem(.flexible(), spacing: 8), GridItem(.flexible(), spacing: 8)], spacing: 8) {
                ForEach(items, id: \.0) { label, icon, route in
                    Button {
                        activeSheet = route
                    } label: {
                        HStack(spacing: 10) {
                            Image(systemName: icon)
                                .font(.subheadline)
                                .foregroundStyle(colors.accent)
                                .frame(width: 22)
                            Text(label)
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(colors.textPrimary)
                                .lineLimit(1)
                            Spacer()
                        }
                        .padding(.horizontal, 12)
                        .frame(minHeight: 50)
                        .editorialCard(colors: colors, radius: 10)
                    }
                    .buttonStyle(.plain)
                }
            }
        }
    }
}
