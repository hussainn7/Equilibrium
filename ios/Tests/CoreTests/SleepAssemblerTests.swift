import XCTest
@testable import EquilibriumCore

final class SleepAssemblerTests: XCTestCase {
    private let evening = DayKey.date(from: "2026-06-01")!.addingTimeInterval(23 * 3600)

    private func piece(_ kind: SleepPiece.Kind, _ from: Double, _ to: Double, _ source: String = "band") -> SleepPiece {
        SleepPiece(kind: kind, start: evening.addingTimeInterval(from * 60), end: evening.addingTimeInterval(to * 60), source: source)
    }

    func testPiecesBecomeOneNightDatedByTheMorning() {
        let nights = SleepAssembler.nights(from: [
            piece(.inBed, -10, 470), piece(.stage(.light), 0, 60), piece(.stage(.deep), 60, 120),
            piece(.stage(.awake), 120, 130), piece(.stage(.rem), 130, 460),
        ])
        XCTAssertEqual(Array(nights.keys), ["2026-06-02"])
        let night = nights["2026-06-02"]![0]
        XCTAssertEqual(night.minutesAsleep, 450)
        XCTAssertEqual(night.minutesAwake, 10)
        XCTAssertEqual(night.stages.count, 4)
        XCTAssertTrue(night.isMainSleep)
    }

    func testNapIsSeparateAndTheLongSleepIsMain() {
        let day = SleepAssembler.nights(from: [piece(.stage(.unknown), 0, 420), piece(.stage(.unknown), 900, 930)])["2026-06-02"]!
        XCTAssertEqual(day.map(\.isMainSleep), [true, false])
        XCTAssertTrue(day[0].stages.isEmpty, "asleep without stages is not a stage chart")
    }

    func testTwoDevicesDoNotDoubleTheNight() {
        let day = SleepAssembler.nights(from: [
            piece(.stage(.unknown), 0, 430, "phone"),
            piece(.stage(.light), 5, 200, "band"), piece(.stage(.deep), 200, 420, "band"),
        ])["2026-06-02"]!
        XCTAssertEqual(day.count, 1)
        XCTAssertEqual(day[0].minutesAsleep, 415)
    }

    func testInBedAloneIsNotSleep() {
        XCTAssertTrue(SleepAssembler.nights(from: [piece(.inBed, 0, 400)]).isEmpty)
    }
}
