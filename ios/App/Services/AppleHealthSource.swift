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

    /// Shows Apple's page only for kinds of data it hasn't asked about before.
    static func requestAccess() async throws {
        try await store.requestAuthorization(toShare: [], read: readTypes)
    }

    /// What is stored already, so that nights stay on their day.
    let known: [String: DayRecord]

    func steps(for window: SyncWindow) -> [SyncStep] {
        let bpm = HKUnit.count().unitDivided(by: .minute())
        let known = known
        return [
            SyncStep(.sleep, window, into: \.sleepSessions) { from, to in
                let nights = try await Self.nights(Days(from, to), known)
                if nights.isEmpty, !window.isNew(.sleep) { try await Self.checkReadable(Self.sleep) }
                return nights
            },
            SyncStep(.hrv, window, fetch: { try await Self.overnight(.heartRateVariabilitySDNN, .secondUnit(with: .milli), Days($0, $1), known) }) {
                $0.hrv = $1
                $0.hrvKind = .sdnn
            },
            SyncStep(.restingHR, window, fetch: { try await Self.daily(.restingHeartRate, bpm, .discreteAverage, Days($0, $1)) }) { $0.restingHR = $1.rounded() },
            SyncStep(.respiratoryRate, window, fetch: { try await Self.overnight(.respiratoryRate, bpm, Days($0, $1), known) }) { $0.respiratoryRate = $1 },
            SyncStep(.spo2, window, fetch: { try await Self.overnight(.oxygenSaturation, .percent(), Days($0, $1), known) }) { $0.spo2 = $1 * 100 },
            SyncStep(.skinTemp, window, fetch: { try await Self.overnight(.appleSleepingWristTemperature, .degreeCelsius(), Days($0, $1), known) }) { $0.skinTemp = $1 },
            SyncStep(.workouts, window, into: \.workouts) { from, to in
                let workouts = try await Self.workouts(Days(from, to))
                if workouts.isEmpty, !window.isNew(.workouts) { try await Self.checkReadable(HKWorkoutType.workoutType()) }
                return workouts
            },
            SyncStep(.steps, window, fetch: { try await Self.daily(.stepCount, .count(), .cumulativeSum, Days($0, $1)) }) { $0.steps = Int($1) },
            SyncStep(.distance, window, fetch: { try await Self.daily(.distanceWalkingRunning, .meter(), .cumulativeSum, Days($0, $1)) }) { $0.distanceMeters = $1 },
            SyncStep(.calories, window, fetch: { try await Self.daily(.activeEnergyBurned, .kilocalorie(), .cumulativeSum, Days($0, $1)) }) { $0.activeCalories = $1 },
            SyncStep(.vo2Max, window, fetch: { try await Self.daily(.vo2Max, HKUnit(from: "ml/kg*min"), .discreteAverage, Days($0, $1)) }) { $0.vo2Max = $1 },
            SyncStep(.heartRate, window, fetch: { try await Self.heartRate(Days($0, $1), bpm) }) { $0.hrSamples = $1 },
        ]
    }

    /// From the start of the first day to the end of the last.
    private struct Days: Sendable {
        let start: Date
        let end: Date

        init(_ from: String, _ to: String) {
            start = DayKey.date(from: from) ?? .now
            end = DayKey.date(from: DayKey.addDays(to, 1)) ?? .now
        }
    }

    // MARK: Queries

    /// Apple Health never says that reading is not allowed; there is just nothing. If there
    /// isn't a single sample of any age, that is the likely reason, and nothing was deleted.
    private static func checkReadable(_ type: HKSampleType) async throws {
        let any = HKQuery.predicateForSamples(withStart: .distantPast, end: nil)
        let found = try await HKSampleQueryDescriptor(
            predicates: [.sample(type: type, predicate: any)], sortDescriptors: [], limit: 1
        ).result(for: store)
        if found.isEmpty { throw HealthAPIError.notShared }
    }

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
        _ id: HKQuantityTypeIdentifier, _ unit: HKUnit, _ options: HKStatisticsOptions, _ days: Days
    ) async throws -> [String: Double] {
        let start = days.start, end = days.end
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

    private static func heartRate(_ days: Days, _ unit: HKUnit) async throws -> [String: [HRSample]] {
        let start = days.start, end = min(.now, days.end)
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

    private static func overnight(
        _ id: HKQuantityTypeIdentifier, _ unit: HKUnit, _ days: Days, _ known: [String: DayRecord]
    ) async throws -> [String: Double] {
        let type = HKQuantityType(id)
        let from = days.start.addingTimeInterval(-12 * 3600)
        let samples = try await HKSampleQueryDescriptor(
            predicates: [.quantitySample(type: type, predicate: try await predicate(type, from, days.end))],
            sortDescriptors: [SortDescriptor(\.startDate)]
        ).result(for: store)
        guard !samples.isEmpty else { return [:] }
        let readings = samples.map { NightReading(start: $0.startDate, end: $0.endDate, value: $0.quantity.doubleValue(for: unit)) }
        return Overnight.values(readings, nights: try await nights(days, known))
    }

    private static func nights(_ days: Days, _ known: [String: DayRecord]) async throws -> [String: [SleepSession]] {
        let from = days.start.addingTimeInterval(-18 * 3600)
        let samples = try await HKSampleQueryDescriptor(
            predicates: [.categorySample(type: sleep, predicate: try await predicate(sleep, from, days.end))],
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
            return SleepPiece(
                kind: kind, start: sample.startDate, end: sample.endDate, source: sample.sourceRevision.source.bundleIdentifier,
                zone: (sample.metadata?[HKMetadataKeyTimeZone] as? String).flatMap(TimeZone.init(identifier:))
            )
        }
        return SleepAssembler.nights(from: pieces, known: known)
    }

    private static func workouts(_ days: Days) async throws -> [String: [Workout]] {
        let type = HKWorkoutType.workoutType()
        let found = try await HKSampleQueryDescriptor(
            predicates: [.workout(try await predicate(type, days.start, days.end))], sortDescriptors: [SortDescriptor(\.startDate)]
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
    /// up to date before anyone looks. iOS wants this set up again on every launch, also
    /// when it starts the app in the background.
    @MainActor
    static func observe(_ onChange: @escaping @Sendable () async -> Void) {
        let types: [HKSampleType] = [sleep, HKQuantityType(.restingHeartRate)]
        for type in types where !isObserving {
            store.execute(HKObserverQuery(sampleType: type, predicate: nil) { _, done, error in
                guard error == nil else {
                    // Access wasn't given yet. The query is over; the next call starts a new one.
                    Task { @MainActor in isObserving = false }
                    return done()
                }
                Task {
                    await onChange()
                    done()
                }
            })
        }
        isObserving = true
        for type in types { store.enableBackgroundDelivery(for: type, frequency: .immediate) { _, _ in } }
    }

    @MainActor private static var isObserving = false

    static func stopObserving() {
        store.disableAllBackgroundDelivery { _, _ in }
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
