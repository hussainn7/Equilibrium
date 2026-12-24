import Foundation
import HealthKit

/// Reads whatever the Google Health app, an Apple Watch or another band has written to
/// Apple Health. Needs no account. Google Health does not write HRV or skin
/// temperature there, so Fitbit users get those only from the direct Google connection.
struct AppleHealthSource: HealthSource {
    static let isAvailable = HKHealthStore.isHealthDataAvailable()
    static let store = HKHealthStore()

    private static let sleep = HKCategoryType(.sleepAnalysis)
    static let readTypes: Set<HKObjectType> = [
        sleep, HKQuantityType(.heartRate), HKQuantityType(.restingHeartRate), HKQuantityType(.heartRateVariabilitySDNN),
        HKQuantityType(.respiratoryRate), HKQuantityType(.oxygenSaturation), HKQuantityType(.appleSleepingWristTemperature),
        HKQuantityType(.stepCount), HKQuantityType(.distanceWalkingRunning), HKQuantityType(.activeEnergyBurned),
        HKQuantityType(.vo2Max), HKWorkoutType.workoutType(),
    ]

    static func requestAccess() async throws {
        try await store.requestAuthorization(toShare: [], read: readTypes)
    }

    func steps(for window: SyncWindow) -> [SyncStep] {
        guard let start = DayKey.date(from: window.from),
              let end = DayKey.date(from: DayKey.addDays(window.to, 1)),
              let heartStart = DayKey.date(from: window.heartRateFrom) else { return [] }
        let bpm = HKUnit.count().unitDivided(by: .minute())

        return [
            SyncStep(.sleep, fetch: { try await Self.nights(start, end) }) { $0.sleepSessions = $1 },
            SyncStep(.hrv, fetch: { try await Self.overnight(.heartRateVariabilitySDNN, .secondUnit(with: .milli), start, end) }) {
                $0.hrv = $1
                $0.hrvKind = .sdnn
            },
            SyncStep(.restingHR, fetch: { try await Self.daily(.restingHeartRate, bpm, .discreteAverage, start, end) }) { $0.restingHR = $1.rounded() },
            SyncStep(.respiratoryRate, fetch: { try await Self.overnight(.respiratoryRate, bpm, start, end) }) { $0.respiratoryRate = $1 },
            SyncStep(.spo2, fetch: { try await Self.overnight(.oxygenSaturation, .percent(), start, end) }) { $0.spo2 = $1 * 100 },
            SyncStep(.skinTemp, fetch: { try await Self.overnight(.appleSleepingWristTemperature, .degreeCelsius(), start, end) }) { $0.skinTemp = $1 },
            SyncStep(.workouts, fetch: { try await Self.workouts(start, end) }) { $0.workouts = $1 },
            SyncStep(.steps, fetch: { try await Self.daily(.stepCount, .count(), .cumulativeSum, start, end) }) { $0.steps = Int($1) },
            SyncStep(.distance, fetch: { try await Self.daily(.distanceWalkingRunning, .meter(), .cumulativeSum, start, end) }) { $0.distanceMeters = $1 },
            SyncStep(.calories, fetch: { try await Self.daily(.activeEnergyBurned, .kilocalorie(), .cumulativeSum, start, end) }) { $0.activeCalories = $1 },
            SyncStep(.vo2Max, fetch: { try await Self.daily(.vo2Max, HKUnit(from: "ml/kg*min"), .discreteAverage, start, end) }) { $0.vo2Max = $1 },
            SyncStep(.heartRate) {
                let now = Date()
                let samples = try await Self.heartRate(heartStart, min(now, end), bpm)
                return SyncStep.Patch(days: samples.count) { table in
                    table.merge(samples) {
                        $0.hrSamples = $1
                        $0.hrSyncedAt = now
                    }
                }
            },
        ]
    }

    // MARK: Queries

    /// Someone may wear a band and a watch. Mixing them would double nights and blur
    /// baselines, so the Fitbit wins whenever it has written this type.
    private static func predicate(_ type: HKSampleType, _ start: Date, _ end: Date) async throws -> NSPredicate {
        let range = HKQuery.predicateForSamples(withStart: start, end: end)
        let sources = try await HKSourceQueryDescriptor(predicate: .sample(type: type, predicate: range)).result(for: store)
        let fitbit = sources.filter { $0.bundleIdentifier.lowercased().hasPrefix("com.fitbit") }
        guard !fitbit.isEmpty else { return range }
        return NSCompoundPredicate(andPredicateWithSubpredicates: [range, HKQuery.predicateForObjects(from: Set(fitbit))])
    }

    private static func daily(
        _ id: HKQuantityTypeIdentifier, _ unit: HKUnit, _ options: HKStatisticsOptions, _ start: Date, _ end: Date
    ) async throws -> [String: Double] {
        let type = HKQuantityType(id)
        // Sums are merged across devices by HealthKit itself; averages are not.
        let filter = options == .cumulativeSum
            ? HKQuery.predicateForSamples(withStart: start, end: end)
            : try await predicate(type, start, end)
        let collection = try await HKStatisticsCollectionQueryDescriptor(
            predicate: .quantitySample(type: type, predicate: filter), options: options,
            anchorDate: start, intervalComponents: DateComponents(day: 1)
        ).result(for: store)
        var result: [String: Double] = [:]
        collection.enumerateStatistics(from: start, to: end) { statistics, _ in
            let quantity = options == .cumulativeSum ? statistics.sumQuantity() : statistics.averageQuantity()
            if let value = quantity?.doubleValue(for: unit), value > 0 {
                result[DayKey.string(from: statistics.startDate)] = value
            }
        }
        return result
    }

    private static func heartRate(_ start: Date, _ end: Date, _ unit: HKUnit) async throws -> [String: [HRSample]] {
        guard start < end else { return [:] }
        let type = HKQuantityType(.heartRate)
        let collection = try await HKStatisticsCollectionQueryDescriptor(
            predicate: .quantitySample(type: type, predicate: try await predicate(type, start, end)), options: .discreteAverage,
            anchorDate: start, intervalComponents: DateComponents(minute: 1)
        ).result(for: store)
        let samples = collection.statistics().compactMap { minute in
            minute.averageQuantity().map { HRSample(t: minute.startDate, bpm: $0.doubleValue(for: unit)) }
        }
        return Dictionary(grouping: samples) { DayKey.string(from: $0.t) }
    }

    /// The average of a metric while asleep, dated by the morning.
    private static func overnight(
        _ id: HKQuantityTypeIdentifier, _ unit: HKUnit, _ start: Date, _ end: Date
    ) async throws -> [String: Double] {
        let type = HKQuantityType(id)
        let from = start.addingTimeInterval(-12 * 3600)
        let samples = try await HKSampleQueryDescriptor(
            predicates: [.quantitySample(type: type, predicate: try await predicate(type, from, end))],
            sortDescriptors: [SortDescriptor(\.startDate)]
        ).result(for: store)
        guard !samples.isEmpty else { return [:] }
        let nights = try await nights(start, end).compactMapValues { sessions in sessions.first(where: \.isMainSleep) }
        let readings = samples.map { (start: $0.startDate, end: $0.endDate, value: $0.quantity.doubleValue(for: unit)) }
        return nights.compactMapValues { night in
            let values = readings.filter { $0.end >= night.start && $0.start <= night.end }.map(\.value)
            return values.isEmpty ? nil : Stats.mean(values)
        }
    }

    private static func nights(_ start: Date, _ end: Date) async throws -> [String: [SleepSession]] {
        let from = start.addingTimeInterval(-18 * 3600)
        let samples = try await HKSampleQueryDescriptor(
            predicates: [.categorySample(type: sleep, predicate: try await predicate(sleep, from, end))],
            sortDescriptors: [SortDescriptor(\.startDate)]
        ).result(for: store)
        let pieces = samples.compactMap { sample -> SleepPiece? in
            guard let value = HKCategoryValueSleepAnalysis(rawValue: sample.value) else { return nil }
            let kind: SleepPiece.Kind
            switch value {
            case .inBed: kind = .inBed
            case .awake: kind = .stage(.awake)
            case .asleepCore: kind = .stage(.light)
            case .asleepDeep: kind = .stage(.deep)
            case .asleepREM: kind = .stage(.rem)
            case .asleepUnspecified: kind = .stage(.unknown)
            @unknown default: return nil
            }
            return SleepPiece(kind: kind, start: sample.startDate, end: sample.endDate, source: sample.sourceRevision.source.bundleIdentifier)
        }
        return SleepAssembler.nights(from: pieces)
    }

    private static func workouts(_ start: Date, _ end: Date) async throws -> [String: [Workout]] {
        let type = HKWorkoutType.workoutType()
        let found = try await HKSampleQueryDescriptor(
            predicates: [.workout(try await predicate(type, start, end))], sortDescriptors: [SortDescriptor(\.startDate)]
        ).result(for: store)
        let bpm = HKUnit.count().unitDivided(by: .minute())
        let workouts = found.map { w in
            Workout(
                id: w.uuid.uuidString, name: w.workoutActivityType.displayName, start: w.startDate, end: w.endDate,
                averageHR: w.statistics(for: HKQuantityType(.heartRate))?.averageQuantity()?.doubleValue(for: bpm),
                calories: w.statistics(for: HKQuantityType(.activeEnergyBurned))?.sumQuantity()?.doubleValue(for: .kilocalorie()),
                distanceMeters: w.statistics(for: HKQuantityType(.distanceWalkingRunning))?.sumQuantity()?.doubleValue(for: .meter())
                    ?? w.statistics(for: HKQuantityType(.distanceCycling))?.sumQuantity()?.doubleValue(for: .meter())
            )
        }
        return Dictionary(grouping: workouts) { DayKey.string(from: $0.start) }
    }

    // MARK: Background

    /// Wakes the app when a night or a new resting heart rate arrives, so widgets are
    /// up to date before anyone looks.
    static func observe(_ onChange: @escaping @Sendable () async -> Void) {
        for type in [sleep, HKQuantityType(.restingHeartRate)] as [HKSampleType] {
            let query = HKObserverQuery(sampleType: type, predicate: nil) { _, done, error in
                guard error == nil else { return done() }
                Task {
                    await onChange()
                    done()
                }
            }
            store.execute(query)
            store.enableBackgroundDelivery(for: type, frequency: .hourly) { _, _ in }
        }
    }
}

private extension HKWorkoutActivityType {
    var displayName: String {
        switch self {
        case .running: return "Run"
        case .walking: return "Walk"
        case .cycling: return "Ride"
        case .swimming: return "Swim"
        case .hiking: return "Hike"
        case .yoga: return "Yoga"
        case .pilates: return "Pilates"
        case .rowing: return "Rowing"
        case .elliptical: return "Elliptical"
        case .stairClimbing, .stairs: return "Stairs"
        case .highIntensityIntervalTraining: return "Intervals"
        case .traditionalStrengthTraining, .functionalStrengthTraining: return "Strength"
        case .coreTraining: return "Core"
        case .crossTraining, .mixedCardio: return "Cross training"
        case .soccer: return "Football"
        case .basketball: return "Basketball"
        case .tennis: return "Tennis"
        case .badminton: return "Badminton"
        case .climbing: return "Climbing"
        case .martialArts, .boxing, .kickboxing: return "Martial arts"
        case .socialDance, .cardioDance: return "Dance"
        case .downhillSkiing, .crossCountrySkiing: return "Skiing"
        case .snowboarding: return "Snowboarding"
        default: return "Workout"
        }
    }
}
