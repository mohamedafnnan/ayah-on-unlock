import Foundation

struct QuranWord: Codable, Sendable, Hashable, Identifiable {
    let ar: String
    let en: String
    let tr: String?

    var id: String { "\(ar)-\(tr ?? "")-\(en)" }
    var transliteration: String { tr ?? "" }
    var gloss: String { en }
}

struct RawVerse: Codable, Sendable {
    let ar: String
    let en: String
    let ref: String
    let words: [QuranWord]?
}

struct RawMalayalamVerse: Codable, Sendable {
    let id: Int
    let translation: String
    let footnotes: String?
}

struct RawMalayalamChapter: Codable, Sendable {
    let id: Int
    let verses: [RawMalayalamVerse]
}

struct StructureInfo: Codable, Sendable {
    let page: Int
    let juz: Int
    let hizb: Int
    let ruku: Int
}

struct DuaEntry: Codable, Sendable, Identifiable, Hashable {
    let id: String
    let category: String
    let occasion: String
    let arabic: String
    let transliteration: String
    let meaning: String
    let sourceRef: String
    let sourceUrl: String
    let status: String
    let notes: String

    enum CodingKeys: String, CodingKey {
        case id, category, occasion, arabic, transliteration, meaning, status, notes
        case sourceRef = "source_ref"
        case sourceUrl = "source_url"
    }

    var isQuranic: Bool {
        let ref = sourceRef.lowercased()
        let st = status.lowercased()
        return ref.hasPrefix("qur’an") || ref.hasPrefix("qur'an") || ref.hasPrefix("quran") ||
            st.contains("qur’an text") || st.contains("qur'an text")
    }
}

struct Ayah: Identifiable, Sendable, Hashable {
    let id: String
    let chapterNumber: Int
    let ayahNumber: Int
    let surahName: String
    let reference: String
    let arabic: String
    let english: String
    let malayalam: String
    let malayalamFootnotes: [String]
    let tafsirEn: String
    let words: [QuranWord]
    let topics: [String]
    let page: Int
    let juz: Int
    let hizb: Int
    let ruku: Int

    var key: String { id }
    var shortRef: String { "\(chapterNumber):\(ayahNumber)" }

    func translation(for language: TranslationLanguage) -> String {
        switch language {
        case .english: english
        case .malayalam: malayalam.isEmpty ? english : malayalam
        }
    }

    var asLight: DailyAyahLight {
        DailyAyahLight(ar: arabic, en: english, ref: reference)
    }

    static func == (lhs: Ayah, rhs: Ayah) -> Bool { lhs.id == rhs.id }
    func hash(into hasher: inout Hasher) { hasher.combine(id) }
}

struct SurahSummary: Identifiable, Sendable, Hashable {
    let number: Int
    let name: String
    let ayahCount: Int
    let startPage: Int
    let startJuz: Int

    var id: Int { number }
}

struct QuranDataset: Sendable {
    let verses: [Ayah]
    let versesByKey: [String: Ayah]
    let surahs: [SurahSummary]
    let versesBySurah: [Int: [Ayah]]
    let versesByPage: [Int: [Ayah]]
    let allTopics: [String]
    let duas: [DuaEntry]

    func dailyAyah(for date: Date = .now) -> Ayah? {
        guard !verses.isEmpty else { return nil }
        let day = DailyAyahLight.epochDay(for: date)
        var h = UInt64(bitPattern: day) &* 0x9E37_79B9_7F4A_7C15
        h = (h ^ (h >> 30)) &* 0xBF58_476D_1CE4_E5B9
        h = (h ^ (h >> 27)) &* 0x94D0_49BB_1331_11EB
        h = h ^ (h >> 31)
        let idx = Int(h % UInt64(verses.count))
        return verses[idx]
    }
}
