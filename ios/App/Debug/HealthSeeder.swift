#if DEBUG
import Foundation
import HealthKit

/// Fills the simulator's Health app with a made-up month, so the Apple Health route can
/// be tested without a band. Run a debug build with `-seedHealth YES`. `-seedHealth NO`
/// takes everything out again.
enum HealthSeeder {
    static func runIfAsked() async {
        guard UserDefaults.standard.object(forKey: "seedHealth") != nil else { return }
        let store = AppleHealthSource.store
        let bpm = HKUnit.count().unitDivided(by: .minute())
        let quantities: [HKQuantityTypeIdentifier] = [.heartRate, .restingHeartRate, .respiratoryRate, .oxygenSaturation, .stepCount, .distanceWalkingRunning, .activeEnergyBurned]
        let sleepType = HKCategoryType(.sleepAnalysis)
        let share = Set<HKSampleType>(quantities.map { HKQuantityType($0) } + [sleepType])
        do {
            try await store.requestAuthorization(toShare: share, read: AppleHealthSource.readTypes)
            guard UserDefaults.standard.bool(forKey: "seedHealth") else {
                // Reaches only what this app wrote.
                let all = HKQuery.predicateForSamples(withStart: .distantPast, end: nil)
                var count = 0
                for type in share { count += try await store.deleteObjects(of: type, predicate: all) }
                print("Removed \(count) samples")
                return
            }
            var samples: [HKSample] = []
            func add(_ id: HKQuantityTypeIdentifier, _ unit: HKUnit, _ value: Double, _ start: Date, _ end: Date? = nil) {
                samples.append(HKQuantitySample(type: HKQuantityType(id), quantity: .init(unit: unit, doubleValue: value), start: start, end: end ?? start))
            }
            for day in DemoData.generate(count: 40).days.values {
                guard let midnight = DayKey.date(from: day.date), let night = day.mainSleep else { continue }
                for span in night.stages {
                    let value: HKCategoryValueSleepAnalysis = switch span.stage {
                    case .awake: .awake
                    case .deep: .asleepDeep
                    case .rem: .asleepREM
                    default: .asleepCore
                    }
                    samples.append(HKCategorySample(type: sleepType, value: value.rawValue, start: span.start, end: span.end))
                }
                if let v = day.restingHR { add(.restingHeartRate, bpm, v, night.end) }
                if let v = day.respiratoryRate { add(.respiratoryRate, bpm, v, night.start.addingTimeInterval(7200)) }
                if let v = day.spo2 { add(.oxygenSaturation, .percent(), v / 100, night.start.addingTimeInterval(7200)) }
                let evening = min(midnight.addingTimeInterval(20 * 3600), Date())
                if let v = day.steps, v > 0 { add(.stepCount, .count(), Double(v), evening.addingTimeInterval(-3600), evening) }
                if let v = day.activeCalories, v > 0 { add(.activeEnergyBurned, .kilocalorie(), v, evening.addingTimeInterval(-3600), evening) }
                for sample in day.hrSamples { add(.heartRate, bpm, sample.bpm, sample.t) }
            }
            try await store.save(samples)
            print("Seeded \(samples.count) samples")
        } catch {
            print("Seeding failed: \(error)")
        }
    }
}
#endif
