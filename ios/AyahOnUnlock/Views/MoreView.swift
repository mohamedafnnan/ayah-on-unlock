import SwiftUI

struct MoreView: View {
    @Environment(ThemeManager.self) private var theme
    @Environment(UserStore.self) private var userStore
    @Environment(\.colorScheme) private var systemScheme

    let onOpenAyah: (Ayah) -> Void

    var body: some View {
        @Bindable var bindableUser = userStore
        let colors = theme.colors(systemColorScheme: systemScheme)

        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    sectionHeader("Learn", colors: colors)
                    groupedCard(colors: colors) {
                        NavigationLink { MemorizeView() } label: {
                            routeRow("Memorize", "Local spaced-repetition Hifz practice", colors: colors)
                        }
                        Divider().overlay(colors.borderSubtle).padding(.horizontal, 12)
                        NavigationLink { AudioView() } label: {
                            routeRow("Audio", "Surah-level recitation & offline downloads", colors: colors)
                        }
                    }

                    sectionHeader("Read & Reflect", colors: colors)
                    groupedCard(colors: colors) {
                        NavigationLink { TopicsView(onOpenAyah: onOpenAyah) } label: {
                            routeRow("Topics", "Browse related ayahs", colors: colors)
                        }
                        Divider().overlay(colors.borderSubtle).padding(.horizontal, 12)
                        NavigationLink { DictionaryView(onOpenAyah: onOpenAyah) } label: {
                            routeRow("Dictionary", "Arabic words & English glosses", colors: colors)
                        }
                        Divider().overlay(colors.borderSubtle).padding(.horizontal, 12)
                        NavigationLink { DuasView() } label: {
                            routeRow("Duas & Zikr", "Curated supplications & sources", colors: colors)
                        }
                    }

                    sectionHeader("Prayer & Wallpaper", colors: colors)
                    groupedCard(colors: colors) {
                        NavigationLink { PrayerQiblaView() } label: {
                            routeRow("Prayer times & Qibla", "Offline schedule & compass", colors: colors)
                        }
                        Divider().overlay(colors.borderSubtle).padding(.horizontal, 12)
                        NavigationLink { WallpaperStudioView() } label: {
                            routeRow("Wallpaper Studio", "Export Lock Screen ayah images & widget guide", colors: colors)
                        }
                    }

                    sectionHeader("Personalize", colors: colors)
                    VStack(alignment: .leading, spacing: 12) {
                        Text("Theme mode")
                            .font(.subheadline.weight(.medium))
                            .foregroundStyle(colors.textPrimary)
                        HStack(spacing: 4) {
                            ForEach(AppThemeMode.allCases) { mode in
                                let selected = theme.mode == mode
                                Button {
                                    theme.mode = mode
                                } label: {
                                    Text(mode.label)
                                        .font(.caption.weight(selected ? .semibold : .regular))
                                        .foregroundStyle(selected ? colors.onPrimary : colors.textSecondary)
                                        .frame(maxWidth: .infinity, minHeight: 40)
                                        .background(
                                            RoundedRectangle(cornerRadius: 8)
                                                .fill(selected ? colors.primary : Color.clear)
                                        )
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        .padding(3)
                        .background(RoundedRectangle(cornerRadius: 12).fill(colors.surfaceElevated))

                        Text("Theme palette")
                            .font(.subheadline.weight(.medium))
                            .foregroundStyle(colors.textPrimary)
                        LazyVGrid(columns: [GridItem(.flexible(), spacing: 8), GridItem(.flexible(), spacing: 8)], spacing: 8) {
                            ForEach(AppThemePalette.allCases) { palette in
                                let selected = theme.palette == palette
                                Button {
                                    theme.palette = palette
                                    if palette.darkOnly && theme.mode == .light {
                                        theme.mode = .dark
                                    }
                                } label: {
                                    Text(palette.label)
                                        .font(.caption.weight(selected ? .semibold : .regular))
                                        .foregroundStyle(selected ? colors.onPrimary : colors.textPrimary)
                                        .frame(maxWidth: .infinity, minHeight: 44)
                                        .background(
                                            RoundedRectangle(cornerRadius: 10)
                                                .fill(selected ? colors.primary : colors.surfaceElevated)
                                        )
                                }
                                .buttonStyle(.plain)
                            }
                        }

                        Divider().overlay(colors.borderSubtle)

                        HStack {
                            Text("Qur’an translation")
                                .font(.subheadline)
                                .foregroundStyle(colors.textPrimary)
                            Spacer()
                            Picker("Translation", selection: $bindableUser.translationLanguage) {
                                ForEach(TranslationLanguage.allCases) { lang in
                                    Text(lang.label).tag(lang)
                                }
                            }
                            .onChange(of: userStore.translationLanguage) { userStore.save() }
                        }

                        Toggle("Hide reading goal & streak", isOn: $bindableUser.hideGamification)
                            .font(.subheadline)
                            .foregroundStyle(colors.textPrimary)
                            .onChange(of: userStore.hideGamification) { userStore.save() }

                        VStack(alignment: .leading, spacing: 4) {
                            Text("Arabic size: \(Int(userStore.arabicFontSize))pt")
                                .font(.caption)
                                .foregroundStyle(colors.textSecondary)
                            Slider(value: $bindableUser.arabicFontSize, in: 20...40, step: 1)
                                .tint(colors.accent)
                                .onChange(of: userStore.arabicFontSize) { userStore.save() }
                        }
                    }
                    .padding(16)
                    .editorialCard(colors: colors, radius: 18)

                    sectionHeader("About & Data", colors: colors)
                    groupedCard(colors: colors) {
                        NavigationLink { AboutSourcesView() } label: {
                            routeRow("About & Sources", "Offline licenses, credits & integrity notes", colors: colors)
                        }
                    }
                }
                .padding(16)
            }
            .background(colors.bgCanvas.ignoresSafeArea())
            .navigationTitle("More")
        }
    }

    private func sectionHeader(_ text: String, colors: ThemeColors) -> some View {
        Text(text)
            .font(.caption.weight(.semibold))
            .foregroundStyle(colors.textSecondary)
            .padding(.leading, 4)
    }

    private func groupedCard<Content: View>(colors: ThemeColors, @ViewBuilder content: () -> Content) -> some View {
        VStack(spacing: 0) {
            content()
        }
        .editorialCard(colors: colors, radius: 18)
    }

    private func routeRow(_ title: String, _ detail: String, colors: ThemeColors) -> some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.subheadline.weight(.medium))
                    .foregroundStyle(colors.textPrimary)
                Text(detail)
                    .font(.caption)
                    .foregroundStyle(colors.textSecondary)
            }
            Spacer()
            Image(systemName: "chevron.right")
                .font(.caption)
                .foregroundStyle(colors.textMuted)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 14)
        .contentShape(Rectangle())
    }
}
