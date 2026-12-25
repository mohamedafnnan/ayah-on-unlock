import SwiftUI

struct MemorizeView: View {
    @Environment(ThemeManager.self) private var theme
    @Environment(QuranRepository.self) private var repository
    @Environment(UserStore.self) private var userStore
    @Environment(AudioPlayerManager.self) private var audioManager
    @Environment(\.colorScheme) private var systemScheme

    enum RecallMode: String, CaseIterable, Identifiable {
        case hidden = "Hidden"
        case firstWord = "First word"
        case revealed = "Revealed"
        var id: String { rawValue }
    }

    @State private var activeCardId: String?
    @State private var recallMode: RecallMode = .hidden
    @State private var selectedSurah = 1
    @State private var startAyahText = "1"
    @State private var endAyahText = "7"
    @State private var showAddForm = false
    @State private var formError: String?

    var body: some View {
        let colors = theme.colors(systemColorScheme: systemScheme)
        let nowMs = UserStore.nowMs
        let cards = userStore.memorizationCards
        let dueCards = cards.filter { SpacedRepetitionEngine.isDue($0, nowMs: nowMs) }
        let activeCard = cards.first { $0.id == activeCardId } ?? dueCards.first ?? cards.first
        let surahs = repository.dataset?.surahs ?? []

        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("Track your local memorization practice. Recall ratings are personal study notes, not religious evaluation.")
                    .font(.caption)
                    .foregroundStyle(colors.textSecondary)

                // Flat 4-column hairline stat strip (zero nested boxes)
                HStack(spacing: 0) {
                    ForEach(Array(MemorizationState.allCases.enumerated()), id: \.element) { idx, state in
                        if idx > 0 {
                            Divider().frame(height: 28).overlay(colors.borderSubtle)
                        }
                        VStack(spacing: 2) {
                            Text("\(cards.filter { $0.state == state }.count)")
                                .font(.headline)
                                .foregroundStyle(colors.textPrimary)
                            Text(state.label)
                                .font(.caption2)
                                .foregroundStyle(colors.textSecondary)
                                .lineLimit(1)
                        }
                        .frame(maxWidth: .infinity)
                    }
                }
                .padding(.vertical, 12)
                .editorialCard(colors: colors, radius: 14)

                // Active practice card
                if let card = activeCard, let ds = repository.dataset {
                    practiceCard(card: card, dataset: ds, nowMs: nowMs, colors: colors)
                }

                // Due queue
                VStack(alignment: .leading, spacing: 10) {
                    Text("Revision Queue (\(dueCards.count) due)")
                        .font(.headline)
                        .foregroundStyle(colors.textPrimary)
                    if dueCards.isEmpty {
                        Text("No cards are due right now. Add a range below to start.")
                            .font(.caption)
                            .foregroundStyle(colors.textSecondary)
                    } else {
                        ForEach(dueCards.prefix(8)) { due in
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(cardTitle(due, ds: repository.dataset))
                                        .font(.subheadline.weight(.medium))
                                        .foregroundStyle(colors.textPrimary)
                                    Text("\(due.state.label) · \(due.repetitions) reps")
                                        .font(.caption)
                                        .foregroundStyle(colors.textMuted)
                                }
                                Spacer()
                                Button(activeCard?.id == due.id ? "Active" : "Review") {
                                    activeCardId = due.id
                                    recallMode = .hidden
                                }
                                .font(.caption.weight(.medium))
                                .foregroundStyle(activeCard?.id == due.id ? colors.accent : colors.onPrimary)
                                .padding(.horizontal, 14)
                                .frame(minHeight: 40)
                                .background(
                                    RoundedRectangle(cornerRadius: 8)
                                        .fill(activeCard?.id == due.id ? colors.surfaceSelected : colors.primary)
                                )
                            }
                        }
                    }
                }
                .padding(16)
                .editorialCard(colors: colors, radius: 18)

                // Add range form
                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        Text("Start / Add Range")
                            .font(.headline)
                            .foregroundStyle(colors.textPrimary)
                        Spacer()
                        if !cards.isEmpty {
                            Button(showAddForm ? "Hide" : "Add") { showAddForm.toggle() }
                                .font(.caption.weight(.medium))
                                .foregroundStyle(colors.accent)
                        }
                    }

                    if cards.isEmpty || showAddForm {
                        Picker("Surah", selection: $selectedSurah) {
                            ForEach(surahs) { s in
                                Text("\(s.number) · \(s.name) (\(s.ayahCount))").tag(s.number)
                            }
                        }
                        .pickerStyle(.menu)
                        .onChange(of: selectedSurah) {
                            let maxCount = surahs.first { $0.number == selectedSurah }?.ayahCount ?? 7
                            startAyahText = "1"
                            endAyahText = "\(min(7, maxCount))"
                        }

                        HStack(spacing: 8) {
                            TextField("Start ayah", text: $startAyahText)
                                .keyboardType(.numberPad)
                                .padding(10)
                                .background(RoundedRectangle(cornerRadius: 8).fill(colors.surfaceElevated))
                            TextField("End ayah", text: $endAyahText)
                                .keyboardType(.numberPad)
                                .padding(10)
                                .background(RoundedRectangle(cornerRadius: 8).fill(colors.surfaceElevated))
                        }
                        if let formError {
                            Text(formError).font(.caption).foregroundStyle(colors.statusDanger)
                        }
                        Button("Add Range to Queue") {
                            let maxCount = surahs.first { $0.number == selectedSurah }?.ayahCount ?? 7
                            guard let s = Int(startAyahText), let e = Int(endAyahText),
                                  s >= 1, e >= s, e <= maxCount else {
                                formError = "Enter a valid range between 1 and \(maxCount)."
                                return
                            }
                            formError = nil
                            userStore.addMemorizationCard(surah: selectedSurah, startAyah: s, endAyah: e)
                            activeCardId = userStore.memorizationCards.first?.id
                            recallMode = .hidden
                            showAddForm = false
                        }
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(colors.onPrimary)
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .background(RoundedRectangle(cornerRadius: 10).fill(colors.primary))
                    }
                }
                .padding(16)
                .editorialCard(colors: colors, radius: 18)
            }
            .padding(16)
        }
        .background(colors.bgCanvas.ignoresSafeArea())
        .navigationTitle("Memorize")
    }

    private func practiceCard(card: MemorizationCard, dataset: QuranDataset, nowMs: Int64, colors: ThemeColors) -> some View {
        let verses = (card.startAyah...card.endAyah).compactMap { dataset.versesByKey["\(card.surahNumber):\($0)"] }
        let arabicJoined = verses.map { "\($0.arabic) (\($0.ayahNumber))" }.joined(separator: "  ")
        let firstWords = verses.compactMap { v -> String? in
            let w = v.words.first?.ar ?? v.arabic.split(separator: " ").first.map(String.init)
            return w.map { "\($0) … (\(v.ayahNumber))" }
        }.joined(separator: "\n")

        return VStack(alignment: .leading, spacing: 12) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(cardTitle(card, ds: dataset))
                        .font(.headline)
                        .foregroundStyle(colors.textPrimary)
                    Text("\(card.state.label) · \(card.repetitions) reps · ease \(String(format: "%.2f", card.easeFactor))")
                        .font(.caption)
                        .foregroundStyle(colors.textSecondary)
                }
                Spacer()
                Button("Listen", systemImage: "play.circle") {
                    audioManager.playSurah(card.surahNumber, title: dataset.surahs.first { $0.number == card.surahNumber }?.name ?? "Surah \(card.surahNumber)")
                }
                .labelStyle(.iconOnly)
                .foregroundStyle(colors.accent)
            }

            // Borderless tonal 3-mode selector
            HStack(spacing: 4) {
                ForEach(RecallMode.allCases) { mode in
                    let selected = recallMode == mode
                    Button { recallMode = mode } label: {
                        Text(mode.rawValue)
                            .font(.caption.weight(selected ? .semibold : .regular))
                            .foregroundStyle(selected ? colors.textPrimary : colors.textSecondary)
                            .frame(maxWidth: .infinity, minHeight: 40)
                            .background(RoundedRectangle(cornerRadius: 6).fill(selected ? colors.surfaceCard : Color.clear))
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(4)
            .background(RoundedRectangle(cornerRadius: 10).fill(colors.surfaceElevated))

            // Flat tonal flashcard surface (zero nested borders)
            VStack(spacing: 12) {
                switch recallMode {
                case .hidden:
                    Text("Arabic hidden for recall")
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(colors.textPrimary)
                    Text("Recite from memory, try First word for a cue, or reveal below.")
                        .font(.caption)
                        .foregroundStyle(colors.textSecondary)
                        .multilineTextAlignment(.center)
                    Button("Tap to reveal") { recallMode = .revealed }
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(colors.onPrimary)
                        .frame(maxWidth: .infinity, minHeight: 46)
                        .background(RoundedRectangle(cornerRadius: 10).fill(colors.primary))

                case .firstWord:
                    Text(firstWords)
                        .font(.title3)
                        .foregroundStyle(colors.textPrimary)
                        .multilineTextAlignment(.trailing)
                        .lineSpacing(12)
                        .environment(\.layoutDirection, .rightToLeft)
                        .frame(maxWidth: .infinity, alignment: .trailing)
                    Button("Tap to reveal") { recallMode = .revealed }
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(colors.onPrimary)
                        .frame(maxWidth: .infinity, minHeight: 46)
                        .background(RoundedRectangle(cornerRadius: 10).fill(colors.primary))

                case .revealed:
                    Text(arabicJoined)
                        .font(.system(size: 23))
                        .foregroundStyle(colors.textPrimary)
                        .multilineTextAlignment(.trailing)
                        .lineSpacing(14)
                        .environment(\.layoutDirection, .rightToLeft)
                        .frame(maxWidth: .infinity, alignment: .trailing)
                }
            }
            .padding(16)
            .frame(maxWidth: .infinity)
            .background(RoundedRectangle(cornerRadius: 14).fill(colors.surfaceElevated))

            Text("How was your recall?")
                .font(.caption)
                .foregroundStyle(colors.textSecondary)

            HStack(spacing: 6) {
                ForEach(RecallQuality.allCases, id: \.self) { q in
                    let preview = SpacedRepetitionEngine.compactPreview(card: card, quality: q, nowMs: nowMs)
                    let isGood = q == .good
                    let isAgain = q == .again
                    Button {
                        userStore.reviewMemorizationCard(id: card.id, quality: q)
                        recallMode = .hidden
                    } label: {
                        VStack(spacing: 2) {
                            Text(q.label)
                                .font(.caption.weight(.semibold))
                            Text(preview)
                                .font(.caption2)
                        }
                        .foregroundStyle(isGood ? colors.onPrimary : (isAgain ? colors.statusDanger : colors.textPrimary))
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .background(
                            RoundedRectangle(cornerRadius: 10)
                                .fill(isGood ? colors.primary : (isAgain ? colors.statusDangerBg : colors.surfaceElevated))
                        )
                    }
                    .buttonStyle(.plain)
                }
            }

            HStack {
                Button("Reset") {
                    userStore.resetMemorizationCard(id: card.id)
                    recallMode = .hidden
                }
                .font(.caption)
                .foregroundStyle(colors.textSecondary)
                Spacer()
                Button("Delete") {
                    userStore.deleteMemorizationCard(id: card.id)
                    activeCardId = nil
                }
                .font(.caption)
                .foregroundStyle(colors.statusDanger)
            }
        }
        .padding(16)
        .editorialCard(colors: colors, radius: 18)
    }

    private func cardTitle(_ card: MemorizationCard, ds: QuranDataset?) -> String {
        let name = ds?.surahs.first { $0.number == card.surahNumber }?.name ?? "Surah \(card.surahNumber)"
        return "\(name)  \(card.rangeLabel)"
    }
}
