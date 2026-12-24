import Foundation

/// Fitbit and Pixel Watch data through the Google Health API.
public struct GoogleHealthSource: HealthSource {
    private let client: GoogleHealthClient

    public init(client: GoogleHealthClient) {
        self.client = client
    }

    public func steps(for window: SyncWindow) -> [SyncStep] {
        let client = client
        return [
            SyncStep(.sleep, window, into: \.sleepSessions) { try await client.sleep(from: $0, to: $1) },
            SyncStep(.hrv, window, fetch: { try await client.hrv(from: $0, to: $1) }) {
                $0.hrv = $1
                $0.hrvKind = .rmssd
            },
            SyncStep(.restingHR, window, fetch: { try await client.restingHeartRate(from: $0, to: $1) }) { $0.restingHR = $1 },
            SyncStep(.respiratoryRate, window, fetch: { try await client.respiratoryRate(from: $0, to: $1) }) { $0.respiratoryRate = $1 },
            SyncStep(.spo2, window, fetch: { try await client.oxygenSaturation(from: $0, to: $1) }) { $0.spo2 = $1 },
            SyncStep(.skinTemp, window, fetch: { try await client.skinTemperature(from: $0, to: $1) }) { $0.skinTemp = $1 },
            SyncStep(.workouts, window, into: \.workouts) { try await client.workouts(from: $0, to: $1) },
            SyncStep(.steps, window, fetch: { try await client.steps(from: $0, to: $1) }) { $0.steps = Int($1) },
            SyncStep(.distance, window, fetch: { try await client.distance(from: $0, to: $1) }) { $0.distanceMeters = $1 },
            SyncStep(.calories, window, fetch: { try await client.activeCalories(from: $0, to: $1) }) { $0.activeCalories = $1 },
            SyncStep(.vo2Max, window, fetch: { try await client.vo2Max(from: $0, to: $1) }) { $0.vo2Max = $1 },
            SyncStep(.heartRate, window, fetch: { from, to in
                let now = Date()
                let end = DayKey.date(from: DayKey.addDays(to, 1)) ?? now
                return try await client.heartRate(from: DayKey.date(from: from) ?? now, to: min(now, end))
            }) { $0.hrSamples = $1 },
        ]
    }
}
