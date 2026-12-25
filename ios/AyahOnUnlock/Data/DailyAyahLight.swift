import Foundation

enum AyahRefreshInterval: String, CaseIterable, Identifiable, Codable, Sendable {
    case every15Minutes
    case every30Minutes
    case hourly
    case every3Hours
    case every6Hours
    case every12Hours
    case daily
    case weekly

    var id: String { rawValue }

    var label: String {
        switch self {
        case .every15Minutes: "Every 15 minutes"
        case .every30Minutes: "Every 30 minutes"
        case .hourly: "Every hour"
        case .every3Hours: "Every 3 hours"
        case .every6Hours: "Every 6 hours"
        case .every12Hours: "Every 12 hours"
        case .daily: "Once a day"
        case .weekly: "Once a week"
        }
    }

    var seconds: Int64 {
        switch self {
        case .every15Minutes: 15 * 60
        case .every30Minutes: 30 * 60
        case .hourly: 60 * 60
        case .every3Hours: 3 * 60 * 60
        case .every6Hours: 6 * 60 * 60
        case .every12Hours: 12 * 60 * 60
        case .daily: 24 * 60 * 60
        case .weekly: 7 * 24 * 60 * 60
        }
    }
}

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

    static func bucket(for date: Date, interval: AyahRefreshInterval) -> Int64 {
        Int64(floor(date.timeIntervalSince1970 / Double(interval.seconds)))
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

    static func pickAyah(from verses: [DailyAyahLight], at date: Date, interval: AyahRefreshInterval) -> DailyAyahLight {
        pickDailyAyah(from: verses, epochDay: bucket(for: date, interval: interval))
    }

    static func loadBundledVerses() -> [DailyAyahLight] {
        guard let url = Bundle.main.url(forResource: "verses", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let all = try? JSONDecoder().decode([DailyAyahLight].self, from: data) else {
            return []
        }
        return all
    }

    static func loadBundledDailyAyah(for date: Date = .now) -> DailyAyahLight {
        pickDailyAyah(from: loadBundledVerses(), epochDay: epochDay(for: date))
    }

    static func loadBundledAyah(for date: Date = .now, interval: AyahRefreshInterval) -> DailyAyahLight {
        pickAyah(from: loadBundledVerses(), at: date, interval: interval)
    }
}
