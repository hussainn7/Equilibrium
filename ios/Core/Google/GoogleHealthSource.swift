import Foundation

/// Fitbit and Pixel Watch data through the Google Health API.
public struct GoogleHealthSource: HealthSource {
    private let client: GoogleHealthClient

    public init(client: GoogleHealthClient) {
        self.client = client
    }

    public func steps(for window: SyncWindow) -> [SyncStep] {
        let client = client
        let from = window.from, to = window.to
        return [
            SyncStep(.sleep, fetch: { try await client.sleep(from: from, to: to) }) { $0.sleepSessions = $1 },
            SyncStep(.hrv, fetch: { try await client.hrv(from: from, to: to) }) {
                $0.hrv = $1
                $0.hrvKind = .rmssd
            },
            SyncStep(.restingHR, fetch: { try await client.restingHeartRate(from: from, to: to) }) { $0.restingHR = $1 },
            SyncStep(.respiratoryRate, fetch: { try await client.respiratoryRate(from: from, to: to) }) { $0.respiratoryRate = $1 },
            SyncStep(.spo2, fetch: { try await client.oxygenSaturation(from: from, to: to) }) { $0.spo2 = $1 },
            SyncStep(.skinTemp, fetch: { try await client.skinTemperature(from: from, to: to) }) { $0.skinTemp = $1 },
            SyncStep(.workouts, fetch: { try await client.workouts(from: from, to: to) }) { $0.workouts = $1 },
            SyncStep(.steps, fetch: { try await client.steps(from: from, to: to) }) { $0.steps = Int($1) },
            SyncStep(.distance, fetch: { try await client.distance(from: from, to: to) }) { $0.distanceMeters = $1 },
            SyncStep(.calories, fetch: { try await client.activeCalories(from: from, to: to) }) { $0.activeCalories = $1 },
            SyncStep(.vo2Max, fetch: { try await client.vo2Max(from: from, to: to) }) { $0.vo2Max = $1 },
            SyncStep(.heartRate) {
                let now = Date()
                let start = DayKey.date(from: window.heartRateFrom) ?? now
                let end = min(now, DayKey.date(from: DayKey.addDays(to, 1)) ?? now)
                let samples = try await client.heartRate(from: start, to: end)
                return SyncStep.Patch(days: samples.count) { table in
                    table.merge(samples) { $0.hrSamples = $1 }
                    // Days without any samples are done too; don't ask for them again.
                    for key in DayKey.keys(from: window.heartRateFrom, to: to) where table.days[key] != nil {
                        table.update(key) { $0.hrSyncedAt = now }
                    }
                }
            },
        ]
    }
}
