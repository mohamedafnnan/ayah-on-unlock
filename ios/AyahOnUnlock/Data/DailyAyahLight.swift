import Foundation

/// Lightweight ayah representation shared between the main app and AyahWidgetExtension.
struct DailyAyahLight: Codable, Sendable, Equatable {
    let ar: String
    let en: String
    let ref: String

    var referenceKey: String {
        let parts = ref.split(separator: " ")
        return parts.last.map(String.init) ?? ref
    }

    var surahName: String {
        let parts = ref.split(separator: " ")
        if parts.count > 1 {
            return parts.dropLast().joined(separator: " ")
        }
        return ref
    }

    var cleanEnglish: String {
        en.replacingOccurrences(of: #"\[\d+\]"#, with: "", options: .regularExpression)
            .replacingOccurrences(of: #"^\(\d+\)\s*"#, with: "", options: .regularExpression)
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }

    static let fallback = DailyAyahLight(
        ar: "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
        en: "In the name of Allah, the Entirely Merciful, the Especially Merciful.",
        ref: "Al-Faatiha 1:1"
    )

    static func epochDay(for date: Date = .now) -> Int64 {
        Int64(floor(date.timeIntervalSince1970 / 86_400.0))
    }

    static func pickDailyAyah(from verses: [DailyAyahLight], epochDay: Int64) -> DailyAyahLight {
        guard !verses.isEmpty else { return fallback }
        var h = UInt64(bitPattern: epochDay) &* 0x9E37_79B9_7F4A_7C15
        h = (h ^ (h >> 30)) &* 0xBF58_476D_1CE4_E5B9
        h = (h ^ (h >> 27)) &* 0x94D0_49BB_1331_11EB
        h = h ^ (h >> 31)
        let idx = Int(h % UInt64(verses.count))
        return verses[idx]
    }

    static func loadBundledDailyAyah(for date: Date = .now) -> DailyAyahLight {
        guard let url = Bundle.main.url(forResource: "verses", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let all = try? JSONDecoder().decode([DailyAyahLight].self, from: data) else {
            return fallback
        }
        return pickDailyAyah(from: all, epochDay: epochDay(for: date))
    }
}
