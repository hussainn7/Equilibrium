import Foundation

enum Theme: String, Codable, CaseIterable, Identifiable, Sendable {
    case system, light, dark
    var id: String { rawValue }
}

/// Where data comes from. One source at a time, so baselines stay comparable.
enum DataSource: String, Codable, Sendable {
    case none, demo, appleHealth, google
}

/// Everything the person can change, stored as one JSON value.
struct Settings: Codable, Equatable, Sendable {
    var source = DataSource.none
    var onboarded = false
    var age = 30
    /// The person typed their age; don't replace it with the one from Google.
    var ageIsManual = false
    /// 0 means "estimate from age".
    var maxHeartRate = 0
    var sleepNeedMinutes = 456.0
    var theme = Theme.system
    /// Show words instead of scores.
    var hideScores = false
    var morningSummary = false
    /// Empty means the one in the build.
    var googleClientID = ""

    var analysis: AnalysisConfig {
        AnalysisConfig(
            load: LoadConfig(age: age, maxHROverride: maxHeartRate > 0 ? Double(maxHeartRate) : nil),
            sleep: SleepConfig(baseNeedMinutes: sleepNeedMinutes)
        )
    }

    init() {}

    // Every field is optional on disk, so adding a setting never loses the others.
    init(from decoder: Decoder) throws {
        self.init()
        let c = try decoder.container(keyedBy: CodingKeys.self)
        source = try c.decodeIfPresent(DataSource.self, forKey: .source) ?? source
        onboarded = try c.decodeIfPresent(Bool.self, forKey: .onboarded) ?? onboarded
        age = try c.decodeIfPresent(Int.self, forKey: .age) ?? age
        ageIsManual = try c.decodeIfPresent(Bool.self, forKey: .ageIsManual) ?? ageIsManual
        maxHeartRate = try c.decodeIfPresent(Int.self, forKey: .maxHeartRate) ?? maxHeartRate
        sleepNeedMinutes = try c.decodeIfPresent(Double.self, forKey: .sleepNeedMinutes) ?? sleepNeedMinutes
        theme = try c.decodeIfPresent(Theme.self, forKey: .theme) ?? theme
        hideScores = try c.decodeIfPresent(Bool.self, forKey: .hideScores) ?? hideScores
        morningSummary = try c.decodeIfPresent(Bool.self, forKey: .morningSummary) ?? morningSummary
        googleClientID = try c.decodeIfPresent(String.self, forKey: .googleClientID) ?? googleClientID
    }

    private static let key = "settings"

    static func load(_ defaults: UserDefaults = .standard) -> Settings {
        defaults.data(forKey: key).flatMap { try? JSONDecoder().decode(Settings.self, from: $0) } ?? Settings()
    }

    static func wereSaved(_ defaults: UserDefaults = .standard) -> Bool { defaults.object(forKey: key) != nil }

    func save(_ defaults: UserDefaults = .standard) {
        defaults.set(try? JSONEncoder().encode(self), forKey: Self.key)
    }
}
