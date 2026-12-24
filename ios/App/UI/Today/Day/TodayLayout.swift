import Foundation

/// The parts of Today that people can move and hide. The verdict and the vial always stay.
enum TodayPart: String, CaseIterable, Identifiable {
    case vitals, heart, night, week, question, ask

    var id: String { rawValue }

    var title: String {
        switch self {
        case .vitals: return "Vitals"
        case .heart: return "Today so far"
        case .night: return "Last night"
        case .week: return "This week"
        case .question: return "Evening question"
        case .ask: return "Ask about today"
        }
    }
}

/// Order and visibility, stored as "vitals heart -night": a minus hides a part.
struct TodayLayout: RawRepresentable, Equatable {
    struct Item: Equatable, Identifiable {
        let part: TodayPart
        var isShown = true
        var id: TodayPart { part }
    }

    var items = TodayPart.allCases.map { Item(part: $0) }

    var shown: [TodayPart] { items.filter(\.isShown).map(\.part) }

    init() {}

    init?(rawValue: String) {
        let stored = rawValue.split(separator: " ").compactMap { word -> Item? in
            TodayPart(rawValue: word.trimmingCharacters(in: ["-"])).map { Item(part: $0, isShown: !word.hasPrefix("-")) }
        }
        // Parts added in a later version join at the end.
        items = stored + items.filter { item in !stored.contains { $0.part == item.part } }
    }

    var rawValue: String { items.map { ($0.isShown ? "" : "-") + $0.part.rawValue }.joined(separator: " ") }
}
