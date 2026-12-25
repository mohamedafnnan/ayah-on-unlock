import XCTest

final class AyahOnUnlockUITests: XCTestCase {
    override func setUpWithError() throws {
        continueAfterFailure = false
    }

    @MainActor
    func testFullAppNavigationAndScreenshots() throws {
        let app = XCUIApplication()
        app.launch()

        // Wait up to 20s for bundled 6,236-ayah offline dataset to finish loading on simulator.
        let dailyHeader = app.staticTexts["Daily ayah"]
        XCTAssertTrue(dailyHeader.waitForExistence(timeout: 20), "Home Daily ayah did not appear after launch")
        XCTAssertEqual(app.state, .runningForeground)
        snap("01_home")

        app.swipeUp()
        sleep(1)
        snap("02_home_scroll")

        // Qur'an tab & Reader
        let quranTab = app.tabBars.buttons["Qur’an"]
        XCTAssertTrue(quranTab.waitForExistence(timeout: 5))
        quranTab.tap()
        sleep(1)
        snap("03_quran_list")

        let firstSurah = app.staticTexts["Al-Faatiha"].firstMatch
        if firstSurah.waitForExistence(timeout: 5) {
            firstSurah.tap()
            sleep(1)
            snap("04_reader_fatihah")

            let tafsirBtn = app.buttons["Tafsir"].firstMatch
            if tafsirBtn.waitForExistence(timeout: 4) && tafsirBtn.isHittable {
                tafsirBtn.tap()
                sleep(1)
                snap("05_reader_tafsir")
            }
        }
        XCTAssertEqual(app.state, .runningForeground)

        // Library tab
        let libraryTab = app.tabBars.buttons["Library"]
        XCTAssertTrue(libraryTab.waitForExistence(timeout: 5))
        libraryTab.tap()
        sleep(1)
        snap("06_library")

        // More tab -> Memorize -> Wallpaper Studio
        let moreTab = app.tabBars.buttons["More"]
        XCTAssertTrue(moreTab.waitForExistence(timeout: 5))
        moreTab.tap()
        sleep(1)
        snap("07_more")

        let memorizeRow = app.staticTexts["Memorize"].firstMatch
        if memorizeRow.waitForExistence(timeout: 4) && memorizeRow.isHittable {
            memorizeRow.tap()
            sleep(1)
            snap("08_memorize")
            app.navigationBars.buttons.element(boundBy: 0).tap()
            sleep(1)
        }

        let wallpaperRow = app.staticTexts["Wallpaper Studio"].firstMatch
        if wallpaperRow.waitForExistence(timeout: 4) && wallpaperRow.isHittable {
            wallpaperRow.tap()
            sleep(1)
            snap("09_wallpaper")
        }

        XCTAssertEqual(app.state, .runningForeground)
    }

    @MainActor
    private func snap(_ name: String) {
        let shot = XCUIScreen.main.screenshot()
        let attachment = XCTAttachment(screenshot: shot)
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)

        // Best-effort direct PNG write (simulator host may sandbox /tmp, xcresult export is primary).
        let dir = URL(fileURLWithPath: "/tmp/ios_qa_screenshots", isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        try? shot.pngRepresentation.write(to: dir.appendingPathComponent("\(name).png"))
    }
}
