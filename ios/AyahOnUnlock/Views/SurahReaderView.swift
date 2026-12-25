import SwiftUI
import UIKit

struct SurahReaderView: View {
    @Environment(ThemeManager.self) private var theme
    @Environment(QuranRepository.self) private var repository
    @Environment(UserStore.self) private var userStore
    @Environment(AudioPlayerManager.self) private var audioManager
    @Environment(\.colorScheme) private var systemScheme

    let initialAyah: Ayah

    @State private var currentPage: Int
    @State private var focusIndex: Int
    @State private var editingNoteAyah: Ayah?
    @State private var noteDraft = ""

    init(initialAyah: Ayah) {
        self.initialAyah = initialAyah
        _currentPage = State(initialValue: initialAyah.page)
        _focusIndex = State(initialValue: max(0, initialAyah.ayahNumber - 1))
    }

    var body: some View {
        let colors = theme.colors(systemColorScheme: systemScheme)
        let ds = repository.dataset
        let surahVerses = ds?.versesBySurah[initialAyah.chapterNumber] ?? [initialAyah]
        let pageVerses = ds?.versesByPage[currentPage] ?? surahVerses

        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                modePicker(colors: colors)

                switch userStore.readingMode {
                case .comfortable:
                    ForEach(surahVerses) { ayah in
                        AyahCardRow(
                            ayah: ayah,
                            colors: colors,
                            onEditNote: { beginNote(for: ayah) },
                            onListen: { audioManager.playSurah(ayah.chapterNumber, title: ayah.surahName) }
                        )
                    }

                case .mushaf:
                    mushafHeader(pageVerses: pageVerses, colors: colors)
                    ForEach(pageVerses) { ayah in
                        AyahCardRow(
                            ayah: ayah,
                            colors: colors,
                            onEditNote: { beginNote(for: ayah) },
                            onListen: { audioManager.playSurah(ayah.chapterNumber, title: ayah.surahName) }
                        )
                    }

                case .focus:
                    let safeIdx = min(max(0, focusIndex), surahVerses.count - 1)
                    let focused = surahVerses[safeIdx]
                    AyahCardRow(
                        ayah: focused,
                        colors: colors,
                        defaultOpenTafsir: true,
                        onEditNote: { beginNote(for: focused) },
                        onListen: { audioManager.playSurah(focused.chapterNumber, title: focused.surahName) }
                    )
                    HStack(spacing: 10) {
                        Button("‹ Previous") {
                            focusIndex = max(0, safeIdx - 1)
                        }
                        .disabled(safeIdx == 0)
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .background(RoundedRectangle(cornerRadius: 10).fill(colors.surfaceElevated))
                        .foregroundStyle(safeIdx == 0 ? colors.textMuted : colors.accent)

                        Text("\(safeIdx + 1) / \(surahVerses.count)")
                            .font(.caption)
                            .foregroundStyle(colors.textSecondary)

                        Button("Next ›") {
                            focusIndex = min(surahVerses.count - 1, safeIdx + 1)
                        }
                        .disabled(safeIdx >= surahVerses.count - 1)
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .background(RoundedRectangle(cornerRadius: 10).fill(colors.surfaceElevated))
                        .foregroundStyle(safeIdx >= surahVerses.count - 1 ? colors.textMuted : colors.accent)
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 10)
        }
        .background(colors.bgCanvas.ignoresSafeArea())
        .navigationTitle(initialAyah.surahName)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button("Listen", systemImage: "play.circle") {
                    audioManager.playSurah(initialAyah.chapterNumber, title: initialAyah.surahName)
                }
            }
        }
        .sheet(item: $editingNoteAyah) { ayah in
            NavigationStack {
                VStack(alignment: .leading, spacing: 12) {
                    Text(ayah.reference)
                        .font(.headline)
                        .foregroundStyle(colors.textPrimary)
                    Text("Notes are stored independently so removing a bookmark never deletes your note.")
                        .font(.caption)
                        .foregroundStyle(colors.textSecondary)
                    TextEditor(text: $noteDraft)
                        .frame(minHeight: 160)
                        .padding(8)
                        .editorialCard(colors: colors, radius: 10)
                    Spacer()
                }
                .padding(16)
                .background(colors.bgCanvas.ignoresSafeArea())
                .navigationTitle("Personal Note")
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("Cancel") { editingNoteAyah = nil }
                    }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Save") {
                            userStore.setNote(noteDraft, for: ayah.key)
                            editingNoteAyah = nil
                        }
                    }
                }
            }
        }
        .onAppear {
            userStore.setContinueReading(initialAyah.key)
        }
    }

    private func beginNote(for ayah: Ayah) {
        noteDraft = userStore.notes[ayah.key]?.text ?? ""
        editingNoteAyah = ayah
    }

    private func modePicker(colors: ThemeColors) -> some View {
        HStack(spacing: 4) {
            ForEach(ReadingMode.allCases) { mode in
                let selected = userStore.readingMode == mode
                Button {
                    userStore.readingMode = mode
                    userStore.save()
                } label: {
                    Text(mode.label)
                        .font(.caption.weight(selected ? .semibold : .regular))
                        .foregroundStyle(selected ? colors.onPrimary : colors.textSecondary)
                        .frame(maxWidth: .infinity, minHeight: 40)
                        .background(
                            RoundedRectangle(cornerRadius: 8, style: .continuous)
                                .fill(selected ? colors.primary : Color.clear)
                        )
                }
                .buttonStyle(.plain)
            }
        }
        .padding(3)
        .background(
            RoundedRectangle(cornerRadius: 12, style: .continuous)
                .fill(colors.surfaceElevated)
        )
    }

    private func mushafHeader(pageVerses: [Ayah], colors: ThemeColors) -> some View {
        let first = pageVerses.first
        return VStack(spacing: 8) {
            HStack {
                Text("Juz \(first?.juz ?? 1)")
                    .font(.caption.weight(.medium))
                    .foregroundStyle(colors.accent)
                Spacer()
                Text("Page \(currentPage) / 604")
                    .font(.subheadline.weight(.medium))
                    .foregroundStyle(colors.textPrimary)
                Spacer()
                Text("Hizb \(first?.hizb ?? 1)")
                    .font(.caption.weight(.medium))
                    .foregroundStyle(colors.accent)
            }
            ProgressView(value: Double(currentPage) / 604.0)
                .tint(colors.primary)
            HStack {
                Button("‹ Prev") { currentPage = max(1, currentPage - 1) }
                    .disabled(currentPage <= 1)
                Spacer()
                Button("Next ›") { currentPage = min(604, currentPage + 1) }
                    .disabled(currentPage >= 604)
            }
            .font(.subheadline.weight(.medium))
            .foregroundStyle(colors.accent)
        }
        .padding(12)
        .editorialCard(colors: colors, radius: 14)
    }
}

private struct AyahCardRow: View {
    @Environment(UserStore.self) private var userStore

    let ayah: Ayah
    let colors: ThemeColors
    var defaultOpenTafsir = false
    let onEditNote: () -> Void
    let onListen: () -> Void

    @State private var openPanel: String?

    var body: some View {
        let saved = userStore.bookmarks.contains(ayah.key)
        let readToday = userStore.isReadToday(ayah.key)
        let isML = userStore.translationLanguage == .malayalam

        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("\(ayah.ayahNumber)")
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(colors.accent)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 3)
                    .background(Capsule().fill(colors.surfaceSelected))
                Text("\(ayah.shortRef) · \(ayah.surahName)")
                    .font(.subheadline.weight(.medium))
                    .foregroundStyle(colors.textPrimary)
                Spacer()
                Text("Juz \(ayah.juz) · p.\(ayah.page)")
                    .font(.caption2)
                    .foregroundStyle(colors.textMuted)
            }

            Text(ayah.arabic)
                .font(.system(size: userStore.arabicFontSize))
                .foregroundStyle(colors.textPrimary)
                .multilineTextAlignment(.trailing)
                .lineSpacing(14)
                .environment(\.layoutDirection, .rightToLeft)
                .frame(maxWidth: .infinity, alignment: .trailing)
                .padding(.vertical, 6)

            Text(ayah.translation(for: userStore.translationLanguage))
                .font(
                    isML && !ayah.malayalam.isEmpty
                        ? .custom(DesignTokens.malayalamFontName, size: userStore.translationFontSize)
                        : .system(size: userStore.translationFontSize)
                )
                .foregroundStyle(colors.textPrimary)
                .lineSpacing(4)

            if let note = userStore.notes[ayah.key], !note.text.isEmpty {
                Text("Note: \(note.text)")
                    .font(.caption)
                    .foregroundStyle(colors.accentWarm)
            }

            Divider().overlay(colors.borderSubtle)

            // Borderless horizontal icon action strip
            HStack {
                Button { userStore.toggleBookmark(ayah.key) } label: {
                    Image(systemName: saved ? "bookmark.fill" : "bookmark")
                        .foregroundStyle(saved ? colors.accent : colors.textSecondary)
                        .frame(maxWidth: .infinity, minHeight: 44)
                }
                .accessibilityLabel(saved ? "Remove bookmark" : "Bookmark ayah")

                Button { userStore.markRead(ayah.key) } label: {
                    Image(systemName: readToday ? "checkmark.circle.fill" : "checkmark.circle")
                        .foregroundStyle(readToday ? colors.statusSuccess : colors.textSecondary)
                        .frame(maxWidth: .infinity, minHeight: 44)
                }
                .accessibilityLabel("Mark ayah read today")

                Button(action: onEditNote) {
                    Image(systemName: "square.and.pencil")
                        .foregroundStyle(colors.textSecondary)
                        .frame(maxWidth: .infinity, minHeight: 44)
                }
                .accessibilityLabel("Edit personal note")

                Menu {
                    Button("Listen Surah", systemImage: "play.circle", action: onListen)
                    Button("Copy Text", systemImage: "doc.on.doc") {
                        UIPasteboard.general.string = "\(ayah.arabic)\n\n\(ayah.translation(for: userStore.translationLanguage))\n\n\(ayah.reference)"
                    }
                    Button(userStore.pins.contains(ayah.key) ? "Unpin" : "Pin Ayah", systemImage: "pin") {
                        userStore.togglePin(ayah.key)
                    }
                    ShareLink(
                        item: "\(ayah.arabic)\n\n\(ayah.translation(for: userStore.translationLanguage))\n\n\(ayah.reference)"
                    ) {
                        Label("Share Ayah", systemImage: "square.and.arrow.up")
                    }
                } label: {
                    Image(systemName: "ellipsis")
                        .foregroundStyle(colors.textSecondary)
                        .frame(maxWidth: .infinity, minHeight: 44)
                }
                .accessibilityLabel("More actions")
            }

            // Quiet unboxed study links
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 4) {
                    if !ayah.tafsirEn.isEmpty { studyLink("tafsir", "Tafsir") }
                    if !ayah.words.isEmpty { studyLink("words", "Words") }
                    if isML && !ayah.malayalamFootnotes.isEmpty { studyLink("footnotes", "Footnotes") }
                    studyLink("source", "Source")
                }
            }

            if let active = openPanel {
                drawerContent(active: active)
            }
        }
        .padding(.vertical, 12)
        .overlay(alignment: .bottom) {
            Divider().overlay(colors.borderSubtle)
        }
        .onAppear {
            if defaultOpenTafsir && openPanel == nil && !ayah.tafsirEn.isEmpty {
                openPanel = "tafsir"
            }
        }
    }

    private func studyLink(_ key: String, _ title: String) -> some View {
        let selected = openPanel == key
        return Button {
            openPanel = selected ? nil : key
        } label: {
            Text(selected ? "\(title) ▴" : title)
                .font(.caption.weight(selected ? .medium : .regular))
                .foregroundStyle(selected ? colors.accent : colors.textSecondary)
                .padding(.horizontal, 10)
                .frame(minHeight: 36)
                .background(
                    RoundedRectangle(cornerRadius: 8, style: .continuous)
                        .fill(selected ? colors.surfaceSelected : Color.clear)
                )
        }
        .buttonStyle(.plain)
    }

    private func drawerContent(active: String) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            switch active {
            case "tafsir":
                Text("Ayah Tafsir — Al-Mukhtasar (Tafsir Center, CC BY 4.0)")
                    .font(.caption.weight(.medium))
                    .foregroundStyle(colors.accent)
                Text(ayah.tafsirEn)
                    .font(.subheadline)
                    .foregroundStyle(colors.textPrimary)
                    .lineSpacing(4)
            case "words":
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(ayah.words) { word in
                            VStack(spacing: 4) {
                                Text(word.ar)
                                    .font(.title3)
                                    .foregroundStyle(colors.textPrimary)
                                    .environment(\.layoutDirection, .rightToLeft)
                                if !word.transliteration.isEmpty {
                                    Text(word.transliteration)
                                        .font(.caption2)
                                        .foregroundStyle(colors.accent)
                                }
                                Text(word.gloss)
                                    .font(.caption2)
                                    .foregroundStyle(colors.textSecondary)
                            }
                            .padding(.horizontal, 10)
                            .padding(.vertical, 8)
                            .background(RoundedRectangle(cornerRadius: 10).fill(colors.surfaceCard))
                        }
                    }
                }
                Text("Glosses come directly from bundled word-by-word data; root/lemma analysis is not auto-generated.")
                    .font(.caption2)
                    .foregroundStyle(colors.textMuted)
            case "footnotes":
                ForEach(ayah.malayalamFootnotes, id: \.self) { note in
                    Text(note)
                        .font(.custom(DesignTokens.malayalamFontName, size: 13))
                        .foregroundStyle(colors.textPrimary)
                        .lineSpacing(4)
                }
            default:
                Text("Arabic text: Tanzil Hafs (tanzil.net) · CC BY 3.0")
                Text("English: Saheeh International (redistribution status noted for review)")
                Text("Malayalam: QuranEnc v1.0.3 (Abdul Hamid Haidar & Kunhi Muhammad)")
                Text("Tafsir (EN): Al-Mukhtasar · Tafsir Center · CC BY 4.0")
                Text("Structure: quran-meta v7.0.0 · Page \(ayah.page), Juz \(ayah.juz), Hizb \(ayah.hizb), Ruku \(ayah.ruku)")
            }
        }
        .font(.caption)
        .foregroundStyle(colors.textSecondary)
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(12)
        .background(
            RoundedRectangle(cornerRadius: 12, style: .continuous)
                .fill(colors.surfaceElevated)
        )
    }
}
