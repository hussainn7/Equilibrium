import Foundation

// Wire types of the Google Health API v4. Names match the API, so they can be checked
// against the discovery document: https://health.googleapis.com/$discovery/rest?version=v4

/// A number that may arrive as a JSON number or, for 64-bit integers, as a string.
struct Number: Decodable, Sendable {
    let value: Double

    init(from decoder: Decoder) throws {
        let c = try decoder.singleValueContainer()
        if let d = try? c.decode(Double.self) {
            value = d
        } else if let d = Double(try c.decode(String.self)) {
            value = d
        } else {
            throw DecodingError.dataCorruptedError(in: c, debugDescription: "not a number")
        }
    }
}

struct CivilDate: Codable, Sendable {
    var year: Int?
    var month: Int?
    var day: Int?

    init(key: String) {
        let parts = key.split(separator: "-").compactMap { Int($0) }
        year = parts.first
        month = parts.dropFirst().first
        day = parts.dropFirst(2).first
    }

    var key: String? {
        guard let year, let month, let day, year > 0, month > 0, day > 0 else { return nil }
        return String(format: "%04d-%02d-%02d", year, month, day)
    }
}

struct CivilDateTime: Codable, Sendable {
    var date: CivilDate?

    init(key: String) { date = CivilDate(key: key) }
}

struct SessionInterval: Decodable, Sendable {
    var startTime: String?
    var endTime: String?
    var civilStartTime: CivilDateTime?
    var civilEndTime: CivilDateTime?

    var start: Date? { startTime.flatMap(Timestamp.parse) }
    var end: Date? { endTime.flatMap(Timestamp.parse) }
}

// MARK: Data points

struct Page: Decodable, Sendable {
    var dataPoints: [DataPoint]?
    var nextPageToken: String?
}

struct DataPoint: Decodable, Sendable {
    struct DailyHRV: Decodable, Sendable {
        var date: CivilDate?
        var averageHeartRateVariabilityMilliseconds: Number?
        var deepSleepRootMeanSquareOfSuccessiveDifferencesMilliseconds: Number?
    }
    struct DailyRestingHR: Decodable, Sendable {
        var date: CivilDate?
        var beatsPerMinute: Number?
    }
    struct DailyBreathing: Decodable, Sendable {
        var date: CivilDate?
        var breathsPerMinute: Number?
    }
    struct DailyOxygen: Decodable, Sendable {
        var date: CivilDate?
        var averagePercentage: Number?
    }
    struct DailyTemperature: Decodable, Sendable {
        var date: CivilDate?
        var nightlyTemperatureCelsius: Number?
        var baselineTemperatureCelsius: Number?
    }
    struct DailyVo2: Decodable, Sendable {
        var date: CivilDate?
        var vo2Max: Number?
    }
    struct Sleep: Decodable, Sendable {
        struct Stage: Decodable, Sendable {
            var type: String?
            var startTime: String?
            var endTime: String?
        }
        struct Summary: Decodable, Sendable {
            var minutesAsleep: Number?
            var minutesAwake: Number?
        }
        struct Metadata: Decodable, Sendable {
            var mainSleep: Bool?
            var nap: Bool?
        }
        var type: String?
        var interval: SessionInterval?
        var stages: [Stage]?
        var summary: Summary?
        var metadata: Metadata?
    }
    struct Exercise: Decodable, Sendable {
        struct Metrics: Decodable, Sendable {
            var averageHeartRateBeatsPerMinute: Number?
            var caloriesKcal: Number?
            var distanceMillimeters: Number?
        }
        var exerciseType: String?
        var displayName: String?
        var interval: SessionInterval?
        var metricsSummary: Metrics?
    }

    var name: String?
    var dataPointName: String?
    var dailyHeartRateVariability: DailyHRV?
    var dailyRestingHeartRate: DailyRestingHR?
    var dailyRespiratoryRate: DailyBreathing?
    var dailyOxygenSaturation: DailyOxygen?
    var dailySleepTemperatureDerivations: DailyTemperature?
    var dailyVo2Max: DailyVo2?
    var sleep: Sleep?
    var exercise: Exercise?

    var identifier: String? { dataPointName ?? name }
}

// MARK: Roll-ups

struct RollupRequest: Encodable {
    struct Range: Encodable { var startTime: String; var endTime: String }
    var range: Range
    var windowSize: String
    var pageSize: Int
    var pageToken: String?
    var dataSourceFamily: String
}

struct DailyRollupRequest: Encodable {
    struct Range: Encodable { var start: CivilDateTime; var end: CivilDateTime }
    var range: Range
    var windowSizeDays: Int
    var pageSize: Int
    var pageToken: String?
    var dataSourceFamily: String
}

struct RollupReply: Decodable, Sendable {
    var rollupDataPoints: [RollupPoint]?
    var nextPageToken: String?
}

struct RollupPoint: Decodable, Sendable {
    struct HeartRate: Decodable, Sendable { var beatsPerMinuteAvg: Number? }
    struct Steps: Decodable, Sendable { var countSum: Number? }
    struct Distance: Decodable, Sendable { var millimetersSum: Number? }
    struct Energy: Decodable, Sendable { var kcalSum: Number? }

    var startTime: String?
    var civilStartTime: CivilDateTime?
    var heartRate: HeartRate?
    var steps: Steps?
    var distance: Distance?
    var activeEnergyBurned: Energy?
}

struct Profile: Decodable, Sendable {
    var age: Int?
}

// MARK: Time

enum Timestamp {
    static func parse(_ string: String) -> Date? {
        (try? Date(string, strategy: .iso8601))
            ?? (try? Date(string, strategy: Date.ISO8601FormatStyle(includingFractionalSeconds: true)))
    }

    static func format(_ date: Date) -> String {
        date.formatted(.iso8601)
    }
}
