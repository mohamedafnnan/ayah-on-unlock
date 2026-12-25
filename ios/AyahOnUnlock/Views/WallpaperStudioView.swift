import SwiftUI

struct WallpaperStudioView: View {
    @Environment(ThemeManager.self) private var theme
    @Environment(QuranRepository.self) private var repository
    @Environment(UserStore.self) private var userStore
    @Environment(\.colorScheme) private var systemScheme

    @State private var preset: WallpaperPreset = .forest
    @State private var showArabic = true
    @State private var showTranslation = true
    @State private var showReference = true
    @State private var textScale: Double = 1.0
    @State private var refreshInterval: AyahRefreshInterval = {
        let saved = UserDefaults.standard.string(forKey: "wallpaper_refresh_interval")
        return AyahRefreshInterval(rawValue: saved ?? "") ?? .daily
    }()
    @State private var previewOffset: Int64 = 0
    @State private var statusMessage: String?

    var body: some View {
        let colors = theme.colors(systemColorScheme: systemScheme)
        let ayah = selectedPreviewAyah(dataset: repository.dataset)

        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                if let ayah {
                    WallpaperCardView(
                        arabic: ayah.arabic,
                        translation: ayah.translation(for: userStore.translationLanguage),
                        reference: ayah.reference,
                        preset: preset,
                        showArabic: showArabic,
                        showTranslation: showTranslation,
                        showReference: showReference,
                        isMalayalam: userStore.translationLanguage == .malayalam,
                        textScale: CGFloat(textScale) * 0.55
                    )
                    .frame(height: 360)
                    .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: 18, style: .continuous)
                            .strokeBorder(colors.borderSubtle, lineWidth: 1)
                    )

                    HStack(spacing: 8) {
                        Button("Next ayah") {
                            previewOffset += 1
                        }
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(colors.accent)
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .background(RoundedRectangle(cornerRadius: 12).fill(colors.surfaceElevated))

                        Button("Save to Photos") {
                            Task {
                                guard let img = WallpaperExporter.renderImage(
                                    ayah: ayah,
                                    language: userStore.translationLanguage,
                                    preset: preset,
                                    showArabic: showArabic,
                                    showTranslation: showTranslation,
                                    showReference: showReference,
                                    textScale: CGFloat(textScale)
                                ) else {
                                    statusMessage = "Failed to render wallpaper."
                                    return
                                }
                                do {
                                    try await WallpaperExporter.saveToPhotos(img)
                                    statusMessage = "Saved 1290×2796 wallpaper to Photos!"
                                } catch {
                                    statusMessage = error.localizedDescription
                                }
                            }
                        }
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(colors.onPrimary)
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .background(RoundedRectangle(cornerRadius: 12).fill(colors.primary))
                    }

                    if let statusMessage {
                        Text(statusMessage)
                            .font(.caption)
                            .foregroundStyle(colors.accent)
                    }
                }

                VStack(alignment: .leading, spacing: 10) {
                    Text("Refresh interval")
                        .font(.caption.weight(.medium))
                        .foregroundStyle(colors.textSecondary)
                    Picker("Refresh every", selection: $refreshInterval) {
                        ForEach(AyahRefreshInterval.allCases) { item in
                            Text(item.label).tag(item)
                        }
                    }
                    .pickerStyle(.menu)
                    .onChange(of: refreshInterval) {
                        UserDefaults.standard.set(refreshInterval.rawValue, forKey: "wallpaper_refresh_interval")
                        previewOffset = 0
                    }
                    Text("Long-press the Ayah widget on your Lock Screen or Home Screen → Edit Widget → Refresh every to match this schedule.")
                        .font(.caption2)
                        .foregroundStyle(colors.textMuted)
                }
                .padding(16)
                .editorialCard(colors: colors, radius: 18)

                VStack(alignment: .leading, spacing: 10) {
                    Text("Preset")
                        .font(.caption.weight(.medium))
                        .foregroundStyle(colors.textSecondary)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 10) {
                            ForEach(WallpaperPreset.allCases) { item in
                                Button { preset = item } label: {
                                    Circle()
                                        .fill(item.backgroundColor)
                                        .frame(width: 38, height: 38)
                                        .overlay(
                                            Circle().strokeBorder(
                                                preset == item ? colors.accent : colors.borderSubtle,
                                                lineWidth: preset == item ? 3 : 1
                                            )
                                        )
                                }
                                .accessibilityLabel("\(item.label) wallpaper preset")
                            }
                        }
                    }
                    Toggle("Arabic verse", isOn: $showArabic)
                    Toggle("Translation", isOn: $showTranslation)
                    Toggle("Reference", isOn: $showReference)
                    VStack(alignment: .leading, spacing: 4) {
                        Text("Text scale: \(String(format: "%.2f×", textScale))")
                            .font(.caption)
                            .foregroundStyle(colors.textSecondary)
                        Slider(value: $textScale, in: 0.8...1.3, step: 0.05)
                            .tint(colors.accent)
                    }
                }
                .font(.subheadline)
                .foregroundStyle(colors.textPrimary)
                .padding(16)
                .editorialCard(colors: colors, radius: 18)

                Text("iOS Lock Screen Widgets: Touch and hold your Lock Screen → Customize → Lock Screen → Add Widgets → Ayah on Unlock.")
                    .font(.caption)
                    .foregroundStyle(colors.textSecondary)
            }
            .padding(16)
        }
        .background(colors.bgCanvas.ignoresSafeArea())
        .navigationTitle("Wallpaper Studio")
    }

    private func selectedPreviewAyah(dataset: QuranDataset?) -> Ayah? {
        guard let dataset, !dataset.verses.isEmpty else { return nil }
        let bucket = DailyAyahLight.bucket(for: .now, interval: refreshInterval) &+ previewOffset
        var h = UInt64(bitPattern: bucket) &* 0x9E37_79B9_7F4A_7C15
        h = (h ^ (h >> 30)) &* 0xBF58_476D_1CE4_E5B9
        h = (h ^ (h >> 27)) &* 0x94D0_49BB_1331_11EB
        h = h ^ (h >> 31)
        let idx = Int(h % UInt64(dataset.verses.count))
        return dataset.verses[idx]
    }
}
