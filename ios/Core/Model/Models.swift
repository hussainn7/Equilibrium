import Foundation

// MARK: - Sleep

public enum SleepStage: String, Codable, CaseIterable, Sendable {
    case awake, light, deep, rem, unknown

    /// Maps the sleep stage names used by the Google Health API.
    public init(apiValue: String) {
        switch apiValue.uppercased() {
        case "AWAKE", "RESTLESS": self = .awake
        case "LIGHT", "ASLEEP": self = .light
        case "DEEP": self = .deep
        case "REM": self = .rem
        default: self = .unknown
        }
    }

    public var isAsleep: Bool {
        self == .light || self == .deep || self == .rem
    }
}

public struct StageSpan: Codable, Hashable, Sendable {
    public var stage: SleepStage
    public var start: Date
    public var end: Date

    public init(stage: SleepStage, start: Date, end: Date) {
        self.stage = stage
        self.start = start
        self.end = end
    }

    public var minutes: Double {
        max(0, end.timeIntervalSince(start) / 60)
    }
}

public struct SleepSession: Codable, Hashable, Sendable, Identifiable {
    public var id: String
    public var start: Date
    public var end: Date
    public var minutesAsleep: Double
    public var minutesAwake: Double
    public var stages: [StageSpan]
    public var isMainSleep: Bool

    public init(
        id: String,
        start: Date,
        end: Date,
        minutesAsleep: Double,
        minutesAwake: Double,
        stages: [StageSpan] = [],
        isMainSleep: Bool = true
    ) {
        self.id = id
        self.start = start
        self.end = end
        self.minutesAsleep = minutesAsleep
        self.minutesAwake = minutesAwake
        self.stages = stages
        self.isMainSleep = isMainSleep
    }

    public var minutesInBed: Double {
        max(0, end.timeIntervalSince(start) / 60)
    }

    /// Time asleep as a percentage of time in bed.
    public var efficiency: Double? {
        guard minutesInBed > 0 else { return nil }
        return min(100, minutesAsleep / minutesInBed * 100)
    }

    public var stageMinutes: [SleepStage: Double] {
        stages.reduce(into: [:]) { $0[$1.stage, default: 0] += $1.minutes }
    }
}

// MARK: - Heart rate

/// One minute of heart rate. Stored as `[unix seconds, bpm]`, because a month of
/// samples would otherwise make up most of the file and of the launch time.
public struct HRSample: Codable, Hashable, Sendable {
    public var t: Date
    public var bpm: Double

    public init(t: Date, bpm: Double) {
        self.t = t
        self.bpm = bpm
    }

    public init(from decoder: Decoder) throws {
        var c = try decoder.unkeyedContainer()
        t = Date(timeIntervalSince1970: try c.decode(Double.self))
        bpm = try c.decode(Double.self)
    }

    public func encode(to encoder: Encoder) throws {
        var c = encoder.unkeyedContainer()
        try c.encode(t.timeIntervalSince1970.rounded())
        try c.encode((bpm * 10).rounded() / 10)
    }
}

// MARK: - Workouts

public struct Workout: Codable, Hashable, Sendable, Identifiable {
    public var id: String
    public var name: String
    public var start: Date
    public var end: Date
    public var averageHR: Double?
    public var calories: Double?
    public var distanceMeters: Double?
    /// 0–100, filled in by `LoadEngine`.
    public var load: Double?

    public init(
        id: String,
        name: String,
        start: Date,
        end: Date,
        averageHR: Double? = nil,
        calories: Double? = nil,
        distanceMeters: Double? = nil,
        load: Double? = nil
    ) {
        self.id = id
        self.name = name
        self.start = start
        self.end = end
        self.averageHR = averageHR
        self.calories = calories
        self.distanceMeters = distanceMeters
        self.load = load
    }

    public var durationMinutes: Double {
        max(0, end.timeIntervalSince(start) / 60)
    }
}

// MARK: - One day

/// Two ways to express HRV. Their numbers differ, so they never share a baseline.
/// Fitbit and Health Connect use RMSSD; Apple Watch has long used SDNN.
public enum HRVKind: String, Codable, Sendable {
    case rmssd, sdnn
}

/// Everything known about one calendar day. Overnight values (HRV, breathing,
/// SpO₂, skin temperature) belong to the day you wake up on.
public struct DayRecord: Codable, Hashable, Sendable {
    public var date: String

    // Overnight
    /// Milliseconds.
    public var hrv: Double?
    public var hrvKind: HRVKind?
    public var restingHR: Double?
    public var respiratoryRate: Double?
    public var spo2: Double?
    /// Skin temperature in °C. Only the difference from your normal means anything.
    public var skinTemp: Double?

    // Activity
    public var steps: Int?
    public var distanceMeters: Double?
    public var activeCalories: Double?
    public var vo2Max: Double?

    public var sleepSessions: [SleepSession]
    public var workouts: [Workout]
    public var hrSamples: [HRSample]
    /// Minutes per heart rate zone, kept when the samples of an old day are dropped.
    public var zoneMinutes: [Double]?

    public var syncedAt: Date?

    public init(date: String) {
        self.date = date
        self.sleepSessions = []
        self.workouts = []
        self.hrSamples = []
    }

    // Optional on disk, so records written by older versions keep loading.
    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        date = try c.decode(String.self, forKey: .date)
        hrv = try c.decodeIfPresent(Double.self, forKey: .hrv)
        hrvKind = try c.decodeIfPresent(HRVKind.self, forKey: .hrvKind)
        restingHR = try c.decodeIfPresent(Double.self, forKey: .restingHR)
        respiratoryRate = try c.decodeIfPresent(Double.self, forKey: .respiratoryRate)
        spo2 = try c.decodeIfPresent(Double.self, forKey: .spo2)
        skinTemp = try c.decodeIfPresent(Double.self, forKey: .skinTemp)
        steps = try c.decodeIfPresent(Int.self, forKey: .steps)
        distanceMeters = try c.decodeIfPresent(Double.self, forKey: .distanceMeters)
        activeCalories = try c.decodeIfPresent(Double.self, forKey: .activeCalories)
        vo2Max = try c.decodeIfPresent(Double.self, forKey: .vo2Max)
        sleepSessions = try c.decodeIfPresent([SleepSession].self, forKey: .sleepSessions) ?? []
        workouts = try c.decodeIfPresent([Workout].self, forKey: .workouts) ?? []
        hrSamples = try c.decodeIfPresent([HRSample].self, forKey: .hrSamples) ?? []
        zoneMinutes = try c.decodeIfPresent([Double].self, forKey: .zoneMinutes)
        syncedAt = try c.decodeIfPresent(Date.self, forKey: .syncedAt)
    }

    /// The flagged main sleep, otherwise the longest session.
    public var mainSleep: SleepSession? {
        sleepSessions.first(where: \.isMainSleep)
            ?? sleepSessions.max(by: { $0.minutesAsleep < $1.minutesAsleep })
    }

    public var naps: [SleepSession] {
        guard let main = mainSleep else { return [] }
        return sleepSessions.filter { $0.id != main.id }
    }
}

// MARK: - Journal

public enum JournalFactor: String, Codable, CaseIterable, Sendable, Identifiable {
    case alcohol, lateCaffeine, lateMeal, stress, sick, screens, travel, sauna, meditation

    public var id: String { rawValue }

    public var label: String {
        switch self {
        case .alcohol: return "Alcohol"
        case .lateCaffeine: return "Late caffeine"
        case .lateMeal: return "Late meal"
        case .stress: return "Stress"
        case .sick: return "Feeling unwell"
        case .screens: return "Screens in bed"
        case .travel: return "Travel"
        case .sauna: return "Sauna"
        case .meditation: return "Meditation"
        }
    }

    /// For the middle of a sentence.
    public var words: String { label.lowercased() }
}

/// What happened the evening and day *before* waking up on `date`.
public struct JournalEntry: Codable, Hashable, Sendable {
    public var date: String
    public var factors: Set<JournalFactor>
    public var note: String?

    public init(date: String, factors: Set<JournalFactor> = [], note: String? = nil) {
        self.date = date
        self.factors = factors
        self.note = note
    }

    /// Skips factors that only a newer version knows, and keeps the rest of the entry.
    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        date = try c.decode(String.self, forKey: .date)
        factors = Set(try c.decodeIfPresent([String].self, forKey: .factors)?.compactMap(JournalFactor.init) ?? [])
        note = try c.decodeIfPresent(String.self, forKey: .note)
    }

    /// Answered, and nothing was different.
    public var isNothing: Bool { factors.isEmpty && (note ?? "").isEmpty }
}
