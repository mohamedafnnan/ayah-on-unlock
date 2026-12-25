import SwiftUI

struct DictionaryView: View {
    @Environment(ThemeManager.self) private var theme
    @Environment(QuranRepository.self) private var repository
    @Environment(UserStore.self) private var userStore
    @Environment(\.colorScheme) private var systemScheme

    let onOpenAyah: (Ayah) -> Void

    @State private var query = ""
    @State private var cardOffset = 1
    @State private var revealMeaning = false

    var body: some View {
        let colors = theme.colors(systemColorScheme: systemScheme)
        let verses = repository.dataset?.verses ?? []
        let epochDay = Int(DailyAyahLight.epochDay())
        let daily = sampleWord(verses: verses, seed: epochDay)
        let flash = sampleWord(verses: verses, seed: epochDay + cardOffset * 17)

        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("Glosses come directly from bundled word-by-word data; root/lemma analysis is not auto-generated.")
                    .font(.caption)
                    .foregroundStyle(colors.textSecondary)

                if let (verse, word) = daily {
                    let saved = userStore.savedVocab["\(verse.key):\(word.ar)"] != nil
                    VStack(spacing: 8) {
                        Text("Daily vocabulary")
                            .font(.caption.weight(.medium))
                            .foregroundStyle(colors.accent)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        Text(word.ar)
                            .font(.system(size: 32))
                            .foregroundStyle(colors.textPrimary)
                            .environment(\.layoutDirection, .rightToLeft)
                        if !word.transliteration.isEmpty {
                            Text(word.transliteration)
                                .font(.subheadline)
                                .foregroundStyle(colors.accent)
                        }
                        Text(word.gloss)
                            .font(.headline)
                            .foregroundStyle(colors.textPrimary)
                        Text("From \(verse.reference)")
                            .font(.caption)
                            .foregroundStyle(colors.textSecondary)
                        HStack(spacing: 8) {
                            Button(saved ? "Saved" : "Save word") {
                                userStore.toggleVocab(ayahKey: verse.key, word: word)
                            }
                            .frame(maxWidth: .infinity, minHeight: 44)
                            .background(RoundedRectangle(cornerRadius: 10).fill(colors.surfaceElevated))
                            .foregroundStyle(colors.accent)
                            Button("Open ayah") { onOpenAyah(verse) }
                                .frame(maxWidth: .infinity, minHeight: 44)
                                .background(RoundedRectangle(cornerRadius: 10).fill(colors.surfaceElevated))
                                .foregroundStyle(colors.accent)
                        }
                        .font(.caption.weight(.medium))
                    }
                    .padding(16)
                    .editorialCard(colors: colors, radius: 18)
                }

                if let (fVerse, fWord) = flash {
                    VStack(spacing: 10) {
                        Text("Recall flashcard")
                            .font(.caption.weight(.medium))
                            .foregroundStyle(colors.accent)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        Text(fWord.ar)
                            .font(.system(size: 34))
                            .foregroundStyle(colors.textPrimary)
                            .environment(\.layoutDirection, .rightToLeft)
                        if revealMeaning {
                            if !fWord.transliteration.isEmpty {
                                Text(fWord.transliteration).font(.subheadline).foregroundStyle(colors.accent)
                            }
                            Text(fWord.gloss).font(.headline).foregroundStyle(colors.textPrimary)
                            Text(fVerse.reference).font(.caption).foregroundStyle(colors.textSecondary)
                        } else {
                            Text("Try recalling the meaning, then tap Show meaning.")
                                .font(.caption)
                                .foregroundStyle(colors.textSecondary)
                        }
                        Button(revealMeaning ? "Hide meaning" : "Show meaning") {
                            revealMeaning.toggle()
                        }
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(colors.onPrimary)
                        .frame(maxWidth: .infinity, minHeight: 46)
                        .background(RoundedRectangle(cornerRadius: 10).fill(colors.primary))
                        Button("Next word") {
                            cardOffset += 1
                            revealMeaning = false
                        }
                        .font(.caption.weight(.medium))
                        .foregroundStyle(colors.accent)
                        .frame(maxWidth: .infinity, minHeight: 44)
                        .background(RoundedRectangle(cornerRadius: 10).fill(colors.surfaceElevated))
                    }
                    .padding(16)
                    .editorialCard(colors: colors, radius: 18)
                }

                TextField("Search Arabic, transliteration, or English", text: $query)
                    .font(.subheadline)
                    .padding(.horizontal, 12)
                    .frame(minHeight: 48)
                    .editorialCard(colors: colors, radius: 10)

                let trimmed = query.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
                if !trimmed.isEmpty {
                    let hits = searchWords(verses: verses, query: trimmed)
                    ForEach(Array(hits.prefix(25).enumerated()), id: \.offset) { _, pair in
                        Button { onOpenAyah(pair.0) } label: {
                            HStack(spacing: 12) {
                                Text(pair.1.ar)
                                    .font(.title3)
                                    .foregroundStyle(colors.textPrimary)
                                    .frame(width: 72)
                                    .environment(\.layoutDirection, .rightToLeft)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(pair.1.gloss)
                                        .font(.subheadline.weight(.medium))
                                        .foregroundStyle(colors.textPrimary)
                                    Text("\(pair.1.transliteration) · \(pair.0.shortRef)")
                                        .font(.caption)
                                        .foregroundStyle(colors.textSecondary)
                                }
                                Spacer()
                            }
                            .padding(10)
                            .editorialCard(colors: colors, radius: 12)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .padding(16)
        }
        .background(colors.bgCanvas.ignoresSafeArea())
        .navigationTitle("Dictionary")
    }

    private func sampleWord(verses: [Ayah], seed: Int) -> (Ayah, QuranWord)? {
        guard !verses.isEmpty else { return nil }
        let step = max(1, verses.count / 180)
        var pool: [(Ayah, QuranWord)] = []
        for idx in stride(from: 0, to: verses.count, by: step) {
            let v = verses[idx]
            if let w = v.words.first(where: { !$0.ar.isEmpty && $0.gloss.count >= 3 && $0.gloss.count <= 40 }) {
                pool.append((v, w))
            }
        }
        guard !pool.isEmpty else { return nil }
        let pick = Int(UInt(bitPattern: seed &* 2_654_435_761) % UInt(pool.count))
        return pool[pick]
    }

    private func searchWords(verses: [Ayah], query: String) -> [(Ayah, QuranWord)] {
        var results: [(Ayah, QuranWord)] = []
        for v in verses {
            for w in v.words {
                if w.ar.contains(query) || w.gloss.lowercased().contains(query) || w.transliteration.lowercased().contains(query) {
                    results.append((v, w))
                    if results.count >= 30 { return results }
                }
            }
        }
        return results
    }
}
