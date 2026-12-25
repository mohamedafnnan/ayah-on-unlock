import XCTest
@testable import AyahOnUnlock

final class AyahOnUnlockTests: XCTestCase {
    @MainActor
    func testBundledDatasetsLoadCompletely() async throws {
        let repo = QuranRepository()
        await repo.loadIfNeeded()

        XCTAssertNil(repo.errorMessage, "Repository reported error: \(repo.errorMessage ?? "")")
        let ds = try XCTUnwrap(repo.dataset, "Dataset should load from app bundle")

        XCTAssertEqual(ds.verses.count, 6236, "Expected 6,236 Hafs ayahs")
        XCTAssertEqual(ds.surahs.count, 114, "Expected 114 Surahs")
        XCTAssertEqual(ds.versesByPage.count, 604, "Expected 604 Mushaf pages")
        XCTAssertEqual(ds.duas.count, 18, "Expected 18 curated duas")
        XCTAssertFalse(ds.allTopics.isEmpty, "Expected populated topics")

        let fatihah1 = try XCTUnwrap(ds.versesByKey["1:1"])
        XCTAssertFalse(fatihah1.arabic.isEmpty)
        XCTAssertFalse(fatihah1.english.isEmpty)
        XCTAssertFalse(fatihah1.tafsirEn.isEmpty)
        XCTAssertFalse(fatihah1.words.isEmpty)

        let fatihah5 = try XCTUnwrap(ds.versesByKey["1:5"])
        XCTAssertFalse(fatihah5.malayalam.isEmpty)
        XCTAssertFalse(fatihah5.malayalamFootnotes.isEmpty, "Expected bundled Malayalam footnote on 1:5")
    }

    func testDailyAyahSelectionIsDeterministic() {
        let pool = [
            DailyAyahLight(ar: "أ", en: "(1) First[1]", ref: "Al-Faatiha 1:1"),
            DailyAyahLight(ar: "ب", en: "(2) Second[2]", ref: "Al-Faatiha 1:2"),
            DailyAyahLight(ar: "ج", en: "(3) Third[3]", ref: "Al-Faatiha 1:3")
        ]
        let a = DailyAyahLight.pickDailyAyah(from: pool, epochDay: 20_450)
        let b = DailyAyahLight.pickDailyAyah(from: pool, epochDay: 20_450)
        XCTAssertEqual(a, b)
        XCTAssertEqual(pool[0].cleanEnglish, "First")
    }

    func testRefreshIntervalRotation() {
        let pool = (1...20).map {
            DailyAyahLight(ar: "أ\($0)", en: "Verse \($0)", ref: "Al-Baqara 2:\($0)")
        }
        let base = Date(timeIntervalSince1970: 1_700_000_000)
        let sameHour = base.addingTimeInterval(300)
        let nextHour = base.addingTimeInterval(3600)

        let a = DailyAyahLight.pickAyah(from: pool, at: base, interval: .hourly)
        let b = DailyAyahLight.pickAyah(from: pool, at: sameHour, interval: .hourly)
        let c = DailyAyahLight.pickAyah(from: pool, at: nextHour, interval: .hourly)

        XCTAssertEqual(a, b, "Same hourly bucket should return identical ayah")
        XCTAssertNotEqual(a, c, "Next hourly bucket should rotate ayah")
        XCTAssertEqual(AyahRefreshInterval.weekly.seconds, 604_800)
    }

    func testSpacedRepetitionEngine() {
        let now: Int64 = 1_700_000_000_000
        let card = MemorizationCard(id: "c1", surahNumber: 1, startAyah: 1, endAyah: 7)
        XCTAssertTrue(SpacedRepetitionEngine.isDue(card, nowMs: now))

        let again = SpacedRepetitionEngine.review(card: card, quality: .again, nowMs: now)
        XCTAssertEqual(again.state, .learning)
        XCTAssertEqual(again.intervalDays, 0)
        XCTAssertEqual(again.repetitions, 0)

        let good1 = SpacedRepetitionEngine.review(card: card, quality: .good, nowMs: now)
        XCTAssertEqual(good1.intervalDays, 1)
        XCTAssertEqual(good1.repetitions, 1)
        XCTAssertFalse(SpacedRepetitionEngine.isDue(good1, nowMs: now))

        let good2 = SpacedRepetitionEngine.review(card: good1, quality: .good, nowMs: now + SpacedRepetitionEngine.millisPerDay)
        XCTAssertEqual(good2.intervalDays, 6)
        XCTAssertEqual(good2.state, .reviewing)

        let easy1 = SpacedRepetitionEngine.review(card: card, quality: .easy, nowMs: now)
        XCTAssertEqual(easy1.intervalDays, 4)
        XCTAssertEqual(easy1.state, .reviewing)
    }

    @MainActor
    func testPrayerTimesAndQiblaCalculation() {
        let pm = PrayerManager()
        pm.setManualCoordinates(lat: 21.4225, lon: 39.8262, label: "Makkah")
        let slots = pm.todaySlots()
        XCTAssertEqual(slots.count, 6)
        for i in 1..<slots.count {
            XCTAssertGreaterThan(slots[i].time, slots[i - 1].time, "\(slots[i].name) should follow \(slots[i - 1].name)")
        }
        XCTAssertNotNil(pm.qiblaBearing)
    }
}
