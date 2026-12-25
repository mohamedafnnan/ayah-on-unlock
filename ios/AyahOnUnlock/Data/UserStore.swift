import Foundation

struct SavedNote: Codable, Sendable, Equatable, Identifiable {
    var ayahKey: String
    var text: String
    var updatedAtMs: Int64

    var id: String { ayahKey }
}

struct SavedVocabWord: Codable, Sendable, Equatable, Identifiable {
    var wordKey: String
    var arabic: String
    var transliteration: String
    var gloss: String
    var savedAtMs: Int64

    var id: String { wordKey }
}

struct UserBackupPayload: Codable, Sendable {
    var schemaVersion: Int = 2
    var exportedAtMs: Int64
    var bookmarks: Set<String>
    var pins: Set<String>
    var notes: [SavedNote]
    var memorizationCards: [MemorizationCard]
    var savedVocab: [SavedVocabWord]
    var continueReadingKey: String?
    var dailyReadKeys: [String: Set<String>]
}

@Observable
@MainActor
final class UserStore {
    var bookmarks: Set<String> = []
    var pins: Set<String> = []
    var notes: [String: SavedNote] = [:]
    var memorizationCards: [MemorizationCard] = []
    var savedVocab: [String: SavedVocabWord] = [:]
    var continueReadingKey: String?
    var dailyReadKeys: [String: Set<String>] = [:]
    var translationLanguage: TranslationLanguage = .english
    var readingMode: ReadingMode = .comfortable
    var arabicFontSize: Double = 26
    var translationFontSize: Double = 15
    var hideGamification: Bool = false

    private let fileURL: URL

    init() {
        let support = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        let dir = support.appendingPathComponent("AyahOnUnlock", isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        self.fileURL = dir.appendingPathComponent("user_data_v1.json")
        load()
    }

    static var todayString: String {
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyy-MM-dd"
        formatter.locale = Locale(identifier: "en_US_POSIX")
        return formatter.string(from: .now)
    }

    var todayReadCount: Int {
        dailyReadKeys[Self.todayString]?.count ?? 0
    }

    var currentStreak: Int {
        var streak = 0
        let calendar = Calendar.current
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyy-MM-dd"
        formatter.locale = Locale(identifier: "en_US_POSIX")
        var day = Date.now
        while true {
            let key = formatter.string(from: day)
            if let set = dailyReadKeys[key], !set.isEmpty {
                streak += 1
                guard let prev = calendar.date(byAdding: .day, value: -1, to: day) else { break }
                day = prev
            } else if streak == 0 {
                // Allow checking yesterday if today isn't logged yet
                guard let prev = calendar.date(byAdding: .day, value: -1, to: day) else { break }
                let prevKey = formatter.string(from: prev)
                if let set = dailyReadKeys[prevKey], !set.isEmpty {
                    day = prev
                    continue
                }
                break
            } else {
                break
            }
        }
        return streak
    }

    func toggleBookmark(_ key: String) {
        if bookmarks.contains(key) {
            bookmarks.remove(key)
        } else {
            bookmarks.insert(key)
        }
        save()
    }

    func togglePin(_ key: String) {
        if pins.contains(key) {
            pins.remove(key)
        } else {
            pins.insert(key)
        }
        save()
    }

    func setNote(_ text: String, for key: String) {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty {
            notes.removeValue(forKey: key)
        } else {
            notes[key] = SavedNote(ayahKey: key, text: trimmed, updatedAtMs: Self.nowMs)
        }
        save()
    }

    func markRead(_ key: String) {
        let today = Self.todayString
        var set = dailyReadKeys[today] ?? []
        if set.contains(key) {
            set.remove(key)
        } else {
            set.insert(key)
        }
        dailyReadKeys[today] = set
        continueReadingKey = key
        save()
    }

    func setContinueReading(_ key: String) {
        continueReadingKey = key
        save()
    }

    func isReadToday(_ key: String) -> Bool {
        dailyReadKeys[Self.todayString]?.contains(key) ?? false
    }

    func addMemorizationCard(surah: Int, startAyah: Int, endAyah: Int) {
        let card = MemorizationCard(
            id: "mem_\(surah)_\(startAyah)_\(endAyah)_\(Self.nowMs)",
            surahNumber: surah,
            startAyah: startAyah,
            endAyah: endAyah
        )
        memorizationCards.insert(card, at: 0)
        save()
    }

    func reviewMemorizationCard(id: String, quality: RecallQuality) {
        guard let idx = memorizationCards.firstIndex(where: { $0.id == id }) else { return }
        memorizationCards[idx] = SpacedRepetitionEngine.review(
            card: memorizationCards[idx],
            quality: quality,
            nowMs: Self.nowMs
        )
        save()
    }

    func resetMemorizationCard(id: String) {
        guard let idx = memorizationCards.firstIndex(where: { $0.id == id }) else { return }
        let c = memorizationCards[idx]
        memorizationCards[idx] = MemorizationCard(
            id: c.id,
            surahNumber: c.surahNumber,
            startAyah: c.startAyah,
            endAyah: c.endAyah
        )
        save()
    }

    func deleteMemorizationCard(id: String) {
        memorizationCards.removeAll { $0.id == id }
        save()
    }

    func toggleVocab(ayahKey: String, word: QuranWord) {
        let wKey = "\(ayahKey):\(word.ar)"
        if savedVocab[wKey] != nil {
            savedVocab.removeValue(forKey: wKey)
        } else {
            savedVocab[wKey] = SavedVocabWord(
                wordKey: wKey,
                arabic: word.ar,
                transliteration: word.transliteration,
                gloss: word.gloss,
                savedAtMs: Self.nowMs
            )
        }
        save()
    }

    func exportBackupJSON() -> Data? {
        let payload = UserBackupPayload(
            exportedAtMs: Self.nowMs,
            bookmarks: bookmarks,
            pins: pins,
            notes: Array(notes.values),
            memorizationCards: memorizationCards,
            savedVocab: Array(savedVocab.values),
            continueReadingKey: continueReadingKey,
            dailyReadKeys: dailyReadKeys
        )
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        return try? encoder.encode(payload)
    }

    func importBackupJSON(_ data: Data, replace: Bool) throws {
        let payload = try JSONDecoder().decode(UserBackupPayload.self, from: data)
        if replace {
            bookmarks = payload.bookmarks
            pins = payload.pins
            notes = Dictionary(uniqueKeysWithValues: payload.notes.map { ($0.ayahKey, $0) })
            memorizationCards = payload.memorizationCards
            savedVocab = Dictionary(uniqueKeysWithValues: payload.savedVocab.map { ($0.wordKey, $0) })
            continueReadingKey = payload.continueReadingKey
            dailyReadKeys = payload.dailyReadKeys
        } else {
            bookmarks.formUnion(payload.bookmarks)
            pins.formUnion(payload.pins)
            for n in payload.notes {
                if let existing = notes[n.ayahKey], existing.updatedAtMs > n.updatedAtMs { continue }
                notes[n.ayahKey] = n
            }
            let existingIDs = Set(memorizationCards.map(\.id))
            memorizationCards.append(contentsOf: payload.memorizationCards.filter { !existingIDs.contains($0.id) })
            for w in payload.savedVocab where savedVocab[w.wordKey] == nil {
                savedVocab[w.wordKey] = w
            }
            if continueReadingKey == nil { continueReadingKey = payload.continueReadingKey }
            for (day, keys) in payload.dailyReadKeys {
                dailyReadKeys[day, default: []].formUnion(keys)
            }
        }
        save()
    }

    static var nowMs: Int64 { Int64(Date().timeIntervalSince1970 * 1000) }

    func save() {
        let payload = PersistedState(
            bookmarks: bookmarks,
            pins: pins,
            notes: notes,
            memorizationCards: memorizationCards,
            savedVocab: savedVocab,
            continueReadingKey: continueReadingKey,
            dailyReadKeys: dailyReadKeys,
            translationLanguage: translationLanguage,
            readingMode: readingMode,
            arabicFontSize: arabicFontSize,
            translationFontSize: translationFontSize,
            hideGamification: hideGamification
        )
        if let data = try? JSONEncoder().encode(payload) {
            try? data.write(to: fileURL, options: .atomic)
        }
    }

    private func load() {
        guard let data = try? Data(contentsOf: fileURL),
              let state = try? JSONDecoder().decode(PersistedState.self, from: data) else {
            return
        }
        bookmarks = state.bookmarks
        pins = state.pins
        notes = state.notes
        memorizationCards = state.memorizationCards
        savedVocab = state.savedVocab
        continueReadingKey = state.continueReadingKey
        dailyReadKeys = state.dailyReadKeys
        translationLanguage = state.translationLanguage
        readingMode = state.readingMode
        arabicFontSize = state.arabicFontSize
        translationFontSize = state.translationFontSize
        hideGamification = state.hideGamification
    }

    private struct PersistedState: Codable {
        var bookmarks: Set<String>
        var pins: Set<String>
        var notes: [String: SavedNote]
        var memorizationCards: [MemorizationCard]
        var savedVocab: [String: SavedVocabWord]
        var continueReadingKey: String?
        var dailyReadKeys: [String: Set<String>]
        var translationLanguage: TranslationLanguage
        var readingMode: ReadingMode
        var arabicFontSize: Double
        var translationFontSize: Double
        var hideGamification: Bool
    }
}
