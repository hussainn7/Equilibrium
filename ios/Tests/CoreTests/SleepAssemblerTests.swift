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

    func testANightWrittenTwiceCountsOnce() {
        let night = SleepAssembler.nights(from: [
            piece(.stage(.light), 0, 200), piece(.stage(.awake), 200, 230), piece(.stage(.deep), 230, 480),
            piece(.stage(.light), 1, 201), piece(.stage(.awake), 201, 231), piece(.stage(.deep), 231, 480),
            piece(.stage(.unknown), 0, 480),
        ])["2026-06-02"]![0]
        XCTAssertEqual(night.minutesAsleep, 450)
        XCTAssertEqual(night.minutesAwake, 30)
        XCTAssertFalse(night.stages.contains { $0.stage == .unknown })
        XCTAssertEqual(night.stages, night.stages.sorted { $0.start < $1.start })
    }

    func testANightStaysOnItsDayAfterAFlightWest() {
        let night = [piece(.stage(.unknown), 0, 480)]
        var filed = DayRecord(date: "2026-06-03")
        filed.sleepSessions = SleepAssembler.nights(from: night)["2026-06-02"]!
        XCTAssertEqual(Array(SleepAssembler.nights(from: night, known: ["2026-06-03": filed]).keys), ["2026-06-03"])

        // 07:00 here is still the evening before, or already the next evening, elsewhere.
        let end = evening.addingTimeInterval(480 * 60)
        for hours in [-13, 13] {
            let away = TimeZone(secondsFromGMT: TimeZone.current.secondsFromGMT(for: end) + hours * 3600)!
            let piece = SleepPiece(kind: .stage(.unknown), start: evening, end: end, source: "watch", zone: away)
            XCTAssertEqual(Array(SleepAssembler.nights(from: [piece]).keys), [hours < 0 ? "2026-06-01" : "2026-06-02"])
        }
    }

    func testAValuePerNightOrTheOnlyOneOfTheDay() {
        let nights = SleepAssembler.nights(from: [piece(.stage(.unknown), 0, 480), piece(.stage(.unknown), 1440, 1920)])
        func reading(_ minute: Double, _ value: Double) -> NightReading {
            NightReading(start: evening.addingTimeInterval(minute * 60), end: evening.addingTimeInterval(minute * 60), value: value)
        }
        let values = Overnight.values([reading(60, 14), reading(120, 16), reading(700, 30), reading(1440 + 720, 13)], nights: nights)
        XCTAssertEqual(values, ["2026-06-02": 15, "2026-06-03": 13])
    }

    func testInBedAloneIsNotSleep() {
        XCTAssertTrue(SleepAssembler.nights(from: [piece(.inBed, 0, 400)]).isEmpty)
    }
}
