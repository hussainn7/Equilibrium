import Foundation

/// Everything Today shows about one day, worked out once when the day or its data changes.
struct DayPage {
    let key: String
    let isToday: Bool
    let isEvening: Bool
    /// Last night may still arrive. By the evening it won't.
    var isWaiting: Bool { isToday && !isEvening }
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
        /// The first sync is under way.
        let isReading: Bool
        let summaries: [String: DaySummary]
    }

    @MainActor static func source(_ model: AppModel) -> Source {
        Source(
            key: model.selectedDay, today: model.today,
            isEvening: Calendar.current.component(.hour, from: AppModel.now) >= BriefEngine.eveningHour,
            isReading: model.isSyncing && !model.hasData,
            summaries: model.summaries
        )
    }

    @MainActor init(_ model: AppModel) {
        let source = Self.source(model), key = source.key
        self.key = key
        isToday = key == source.today
        isEvening = isToday && source.isEvening
        day = source.summaries[key]
        brief = source.isReading
            ? Brief(headline: "Reading your days", detail: "The first time takes a minute.")
            : Self.brief(day, model.brief(for: key), isToday: isToday, isEvening: isEvening, hasData: model.hasData)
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

    /// The engine's words, and others for days it knows nothing about.
    private static func brief(_ day: DaySummary?, _ brief: Brief?, isToday: Bool, isEvening: Bool, hasData: Bool) -> Brief {
        guard hasData else {
            return Brief(headline: "Nothing here yet", detail: "Wear your band for a night. Your first day shows up here after it syncs.")
        }
        guard let day, let brief else {
            guard isToday else { return Brief(headline: "No data", detail: "Your band sent nothing for this day.") }
            return isEvening
                ? Brief(headline: "No data yet today", detail: "Your day shows up here once your band has synced.")
                : Brief(headline: "Waiting for last night", detail: "Your day starts here once your band has synced.")
        }
        if isEvening, day.recovery == nil, day.sleep?.hasData != true {
            return Brief(headline: "No night recorded", detail: "So there is no recovery and no range today. Your load still counts.")
        }
        return brief
    }

    /// What to do with the rest of the day, unless it only repeats the range on the vial.
    var action: String? {
        guard let action = brief.action, let day, day.recovery?.isCalibrating == false else { return nil }
        if isEvening { return action }
        return day.balance.state == .room && day.flagged.isEmpty ? nil : action
    }

    /// A model may word the reason once there is something to explain.
    var isExplainable: Bool { day?.recovery?.isCalibrating == false }
}
