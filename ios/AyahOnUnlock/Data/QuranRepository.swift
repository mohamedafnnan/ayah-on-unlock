import Foundation

@Observable
@MainActor
final class QuranRepository {
    var dataset: QuranDataset?
    var isLoading = false
    var errorMessage: String?

    func loadIfNeeded() async {
        guard dataset == nil, !isLoading else { return }
        isLoading = true
        errorMessage = nil
        do {
            let loaded = try await Task.detached(priority: .userInitiated) {
                try Self.loadFromBundle()
            }.value
            self.dataset = loaded
        } catch {
            self.errorMessage = error.localizedDescription
        }
        isLoading = false
    }

    nonisolated private static func loadFromBundle() throws -> QuranDataset {
        let bundle = Bundle.main
        let decoder = JSONDecoder()

        let versesData = try loadData(bundle, name: "verses")
        let rawVerses = try decoder.decode([RawVerse].self, from: versesData)

        let mlData = try loadData(bundle, name: "malayalam_translation")
        let rawMl = try decoder.decode([RawMalayalamChapter].self, from: mlData)
        var mlMap: [String: (String, [String])] = [:]
        mlMap.reserveCapacity(6300)
        for ch in rawMl {
            for v in ch.verses {
                let fn: [String]
                if let note = v.footnotes, !note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                    fn = [note]
                } else {
                    fn = []
                }
                mlMap["\(ch.id):\(v.id)"] = (v.translation, fn)
            }
        }

        let structData = try loadData(bundle, name: "quran_structure")
        let structMap = try decoder.decode([String: StructureInfo].self, from: structData)

        let tafsirData = try loadData(bundle, name: "ayah_tafsir_mukhtasar_en")
        let tafsirMap = try decoder.decode([String: String].self, from: tafsirData)

        let topicsData = try loadData(bundle, name: "ayah_topics")
        let topicsMap = try decoder.decode([String: [String]].self, from: topicsData)

        let duaData = try loadData(bundle, name: "dua_catalog")
        let duas = try decoder.decode([DuaEntry].self, from: duaData)

        var verses: [Ayah] = []
        verses.reserveCapacity(rawVerses.count)
        var versesByKey: [String: Ayah] = [:]
        versesByKey.reserveCapacity(rawVerses.count)
        var versesBySurah: [Int: [Ayah]] = [:]
        var versesByPage: [Int: [Ayah]] = [:]
        var topicSet: Set<String> = []

        for raw in rawVerses {
            let parts = raw.ref.split(separator: " ")
            let keyPart = parts.last.map(String.init) ?? "1:1"
            let nums = keyPart.split(separator: ":")
            let ch = nums.count >= 2 ? (Int(nums[0]) ?? 1) : 1
            let ay = nums.count >= 2 ? (Int(nums[1]) ?? 1) : 1
            let sName = parts.count > 1 ? parts.dropLast().joined(separator: " ") : raw.ref
            let info = structMap[keyPart] ?? StructureInfo(page: 1, juz: 1, hizb: 1, ruku: 1)
            let ml = mlMap[keyPart]
            let ayahTopics = topicsMap[keyPart] ?? []
            topicSet.formUnion(ayahTopics)

            let ayah = Ayah(
                id: keyPart,
                chapterNumber: ch,
                ayahNumber: ay,
                surahName: sName,
                reference: raw.ref,
                arabic: raw.ar,
                english: raw.en,
                malayalam: ml?.0 ?? "",
                malayalamFootnotes: ml?.1 ?? [],
                tafsirEn: tafsirMap[keyPart] ?? "",
                words: raw.words ?? [],
                topics: ayahTopics,
                page: info.page,
                juz: info.juz,
                hizb: info.hizb,
                ruku: info.ruku
            )
            verses.append(ayah)
            versesByKey[keyPart] = ayah
            versesBySurah[ch, default: []].append(ayah)
            versesByPage[info.page, default: []].append(ayah)
        }

        let surahs = versesBySurah.keys.sorted().compactMap { num -> SurahSummary? in
            guard let list = versesBySurah[num], let first = list.first else { return nil }
            return SurahSummary(
                number: num,
                name: first.surahName,
                ayahCount: list.count,
                startPage: first.page,
                startJuz: first.juz
            )
        }

        return QuranDataset(
            verses: verses,
            versesByKey: versesByKey,
            surahs: surahs,
            versesBySurah: versesBySurah,
            versesByPage: versesByPage,
            allTopics: topicSet.sorted(),
            duas: duas
        )
    }

    nonisolated private static func loadData(_ bundle: Bundle, name: String) throws -> Data {
        guard let url = bundle.url(forResource: name, withExtension: "json") else {
            throw NSError(
                domain: "QuranRepository",
                code: 404,
                userInfo: [NSLocalizedDescriptionKey: "Missing bundled resource \(name).json"]
            )
        }
        return try Data(contentsOf: url)
    }
}
