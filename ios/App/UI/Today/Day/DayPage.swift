import Foundation

/// Everything Today shows about one day, worked out once when the day or its data changes.
struct DayPage {
    let key: String
    let isToday: Bool
    let isEvening: Bool
    /// nil when nothing has arrived for the day yet.
    let day: DaySummary?
    let brief: Brief
    let reading: VialReading
    let usualRecovery: ClosedRange<Double>?
    /// Seven days ending with this one, oldest first.
    let week: [WeekDay]
    /// The nearest days with data on either side.
    let before: String?
    let after: String?

    struct WeekDay: Identifiable {
        let id: String
        let day: DaySummary?
    }

    /// What the page depends on. Comparing is cheap: unchanged days share their storage.
    struct Source: Equatable {
        let key: String
        let today: String
        let isEvening: Bool
        let summaries: [String: DaySummary]
    }

    @MainActor static func source(_ model: AppModel) -> Source {
        Source(
            key: model.selectedDay, today: model.today,
            isEvening: Calendar.current.component(.hour, from: AppModel.now) >= BriefEngine.eveningHour,
            summaries: model.summaries
        )
    }

    @MainActor init(_ model: AppModel) {
        let source = Self.source(model), key = source.key
        self.key = key
        isToday = key == source.today
        isEvening = isToday && source.isEvening
        day = source.summaries[key]
        brief = model.brief(for: key) ?? Self.empty(isToday: isToday, hasData: model.hasData)
        let earlier = source.summaries.keys.filter { $0 < key }.max()
        reading = day.map(VialReading.init) ?? VialReading(
            load: nil, low: 0, high: 0,
            typical: earlier.flatMap { source.summaries[$0]?.balance.typicalLoad } ?? 40, state: .unknown
        )
        usualRecovery = model.usual(before: key) { $0.recovery.map { Double($0.score) } }
        week = DayKey.last(7, endingAt: key).map { WeekDay(id: $0, day: source.summaries[$0]) }
        before = earlier
        after = isToday ? nil : source.summaries.keys.filter { $0 > key }.min() ?? source.today
    }

    private static func empty(isToday: Bool, hasData: Bool) -> Brief {
        guard hasData else {
            return Brief(headline: "Nothing here yet", detail: "Wear your band for a night. Your first day shows up here after it syncs.")
        }
        return isToday
            ? Brief(headline: "Waiting for last night", detail: "Your day starts here once your band has synced.")
            : Brief(headline: "No data", detail: "Your band sent nothing for this day.")
    }

    /// What suits the rest of the day, unless it only repeats the range on the vial.
    var action: String? {
        guard let action = brief.action, let day else { return nil }
        if isEvening { return action }
        guard day.recovery?.isCalibrating == false else { return nil }
        return day.balance.state == .room && day.flagged.isEmpty ? nil : action
    }

    /// A model may word the reason once there is something to explain.
    var isExplainable: Bool { day?.recovery?.isCalibrating == false }
}
