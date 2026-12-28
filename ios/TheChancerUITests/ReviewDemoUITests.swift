import XCTest

/**
 * The App Review demo video (Guideline 2.1), recorded by
 * `.github/scripts/record_ios_review_demo.sh`. Not part of the normal test
 * run: only the ReviewDemo scheme runs it.
 *
 * Starts on the Home Screen and taps the app icon, so the video shows the
 * launch. The script sets the `TCSeed` default first, so the round is always
 * the same: 3 players, the word is Pizza, Player 2 is the Chancer.
 * About 30 seconds; keep it between 20 and 35.
 */
final class ReviewDemoUITests: XCTestCase {
    private let app = XCUIApplication()

    func testReviewDemo() throws {
        let springboard = XCUIApplication(bundleIdentifier: "com.apple.springboard")
        XCUIDevice.shared.press(.home)
        // The script starts recording when this file appears.
        if let ready = ProcessInfo.processInfo.environment["DEMO_READY_FILE"] {
            FileManager.default.createFile(atPath: ready, contents: nil)
        }
        pause(1.5)

        // Launch from the Home Screen.
        let icon = springboard.icons["The Chancer"]
        for _ in 0..<5 where !icon.isHittable { springboard.swipeLeft() }
        icon.tap()
        XCTAssert(app.buttons["Start game"].waitForExistence(timeout: 15))
        pause(1.5)

        // Players: 4 saved, down to 3.
        app.buttons["Fewer players"].tap()
        pause(1.0)
        app.buttons["Start game"].tap()

        // The phone goes round. Player 1 sees the word, Player 2 is the Chancer.
        reveal(hold: 1.6)
        reveal(hold: 1.6)
        reveal(hold: 0.3)

        // Discussion, then the vote: Player 2 is caught.
        pause(0.8)
        app.buttons["Start voting"].tap()
        for pick in ["Player 2", "Player 1", "Player 2"] { app.buttons[pick].tap() }
        let accused = app.buttons.containing(label("Tap to see")).firstMatch
        XCTAssert(accused.waitForExistence(timeout: 5))
        pause(1.0)
        accused.tap()
        XCTAssert(app.buttons["Menu"].waitForExistence(timeout: 5))
        pause(2.0)

        // Back to the menu: the rules and the settings.
        app.buttons["Menu"].tap()
        pause(0.8)
        app.buttons["How to play"].tap()
        pause(2.5)
        app.alerts.buttons["OK"].tap()
        app.switches["Chancer hints"].tap()
        pause(0.5)
        app.switches["Chancer hints"].tap()
    }

    /** Hold the card for `hold` seconds, let go, pass the phone on. */
    private func reveal(hold: TimeInterval) {
        let card = app.buttons["Hold to reveal"]
        card.press(forDuration: hold)
        app.buttons.matching(label("Pass to|Everyone's seen it", regex: true)).firstMatch.tap()
    }

    private func label(_ text: String, regex: Bool = false) -> NSPredicate {
        regex ? NSPredicate(format: "label MATCHES %@", "^(\(text)).*") : NSPredicate(format: "label CONTAINS %@", text)
    }

    private func pause(_ s: TimeInterval) { Thread.sleep(forTimeInterval: s) }
}
