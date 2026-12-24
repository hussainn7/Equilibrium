import Foundation

/// Values that say something over months rather than days.
enum BodyValue: String, CaseIterable, Identifiable {
    case restingHR, hrv, vo2Max, steps, distance

    var id: String { rawValue }

    var name: String {
        switch self {
        case .restingHR: return "Resting heart rate"
        case .hrv: return "HRV"
        case .vo2Max: return "VO₂ max"
        case .steps: return "Steps a day"
        case .distance: return "Distance a day"
        }
    }

    func value(_ day: TrendDay) -> Double? {
        switch self {
        case .restingHR: return day.restingHR
        case .hrv: return day.hrv
        case .vo2Max: return day.vo2Max
        case .steps: return day.steps
        case .distance: return day.meters.map(Self.length)
        }
    }

    /// Adds up over a day, so it is drawn from zero.
    var isAmount: Bool { self == .steps || self == .distance }

    func text(_ value: Double) -> String {
        switch self {
        case .restingHR: return "\(Say.whole(value)) bpm"
        case .hrv: return "\(Say.whole(value)) ms"
        case .vo2Max: return Say.number(value, digits: 1)
        case .steps: return ((value / 10).rounded() * 10).formatted(.number.precision(.fractionLength(0)))
        case .distance: return "\(Say.number(value, digits: 1)) \(Self.usesMiles ? "mi" : "km")"
        }
    }

    func axis(_ value: Double) -> String {
        switch self {
        case .steps: return value.formatted(.number.precision(.fractionLength(0)))
        case .vo2Max: return Say.number(value, digits: value.truncatingRemainder(dividingBy: 1) == 0 ? 0 : 1)
        case .distance: return Say.number(value, digits: value.truncatingRemainder(dividingBy: 1) == 0 ? 0 : 1)
        default: return Say.whole(value)
        }
    }

    /// One plain sentence about what it is.
    var meaning: String {
        switch self {
        case .restingHR: return "Heartbeats a minute when you are fully at rest."
        case .hrv: return "The tiny differences in time between heartbeats while you sleep."
        case .vo2Max: return "How much oxygen your body can use at full effort. Your band estimates it, so watch the direction more than the number."
        case .steps: return "All steps your band or phone counted, workouts included."
        case .distance: return "How far you went on foot in a day, workouts included."
        }
    }

    static var usesMiles: Bool { Locale.current.measurementSystem != .metric }

    /// Metres in the unit the phone uses for roads.
    static func length(_ meters: Double) -> Double { meters / (usesMiles ? 1609.344 : 1000) }
}
