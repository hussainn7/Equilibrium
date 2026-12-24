import Foundation

public enum HealthAPIError: Error, LocalizedError, Sendable, Equatable {
    case http(Int, String)
    /// The person did not share this kind of data.
    case notShared
    /// This Google account has never been used with a Fitbit.
    case accountNotLinked
    case unreadable(String)
    case network(String)

    public var errorDescription: String? {
        switch self {
        case .http(let code, let message): return message.isEmpty ? "Google answered with error \(code)." : "\(message) (\(code))"
        case .notShared: return "Not shared with Equilibrium."
        case .accountNotLinked: return "This Google account has no Fitbit data. Sign in to the Google Health app with it first."
        case .unreadable(let what): return "Couldn’t read Google’s reply: \(what)"
        case .network(let message): return message
        }
    }
}

/// Google Health API v4. Follows the published discovery document:
/// - data types are kebab-case in the path and snake_case in filters
/// - filters accept `>=` and `<` only
/// - 64-bit integers arrive as strings
/// - sleep and exercise come in pages of at most 25
/// - an unverified project gets about 2.5 requests per second
public struct GoogleHealthClient: Sendable {
    public typealias TokenProvider = @Sendable (_ forceRefresh: Bool) async throws -> String

    /// Band and watch only. Everything else would let data that Google imported from the
    /// phone back in, and count it twice.
    static let wearables = "users/me/dataSourceFamilies/google-wearables"

    private let base: URL
    private let transport: HTTPTransport
    private let token: TokenProvider
    /// Injected so tests don't have to wait for retries.
    private let sleep: @Sendable (TimeInterval) async throws -> Void

    public init(
        base: URL = GoogleEndpoints.production.health,
        transport: HTTPTransport = URLSession.traceless,
        sleep: @escaping @Sendable (TimeInterval) async throws -> Void = { try await Task.sleep(for: .seconds($0)) },
        token: @escaping TokenProvider
    ) {
        self.base = base
        self.transport = transport
        self.sleep = sleep
        self.token = token
    }

    // MARK: Daily summaries

    /// A `daily-*` type for the days `from` … `to`, both included.
    private func daily(_ type: String, from: String, to: String) async throws -> [DataPoint] {
        let field = type.replacingOccurrences(of: "-", with: "_") + ".date"
        return try await reconcile(type, filter: Self.range(field, from, DayKey.addDays(to, 1)), pageSize: 1000)
    }

    public func hrv(from: String, to: String) async throws -> [String: Double] {
        Self.byDay(try await daily("daily-heart-rate-variability", from: from, to: to).compactMap(\.dailyHeartRateVariability)) {
            ($0.date, $0.averageHeartRateVariabilityMilliseconds?.value
                ?? $0.deepSleepRootMeanSquareOfSuccessiveDifferencesMilliseconds?.value)
        }
    }

    public func restingHeartRate(from: String, to: String) async throws -> [String: Double] {
        Self.byDay(try await daily("daily-resting-heart-rate", from: from, to: to).compactMap(\.dailyRestingHeartRate)) {
            ($0.date, $0.beatsPerMinute?.value)
        }
    }

    public func respiratoryRate(from: String, to: String) async throws -> [String: Double] {
        Self.byDay(try await daily("daily-respiratory-rate", from: from, to: to).compactMap(\.dailyRespiratoryRate)) {
            ($0.date, $0.breathsPerMinute?.value)
        }
    }

    /// Dated by UTC, unlike the other daily types, so the last night may be a day ahead.
    public func oxygenSaturation(from: String, to: String) async throws -> [String: Double] {
        Self.byDay(
            try await daily("daily-oxygen-saturation", from: from, to: DayKey.addDays(to, 1)).compactMap(\.dailyOxygenSaturation)
        ) { ($0.date, $0.averagePercentage?.value) }
    }

    public func skinTemperature(from: String, to: String) async throws -> [String: Double] {
        Self.byDay(
            try await daily("daily-sleep-temperature-derivations", from: from, to: to)
                .compactMap(\.dailySleepTemperatureDerivations)
        ) { ($0.date, $0.nightlyTemperatureCelsius?.value) }
    }

    public func vo2Max(from: String, to: String) async throws -> [String: Double] {
        Self.byDay(try await daily("daily-vo2-max", from: from, to: to).compactMap(\.dailyVo2Max)) {
            ($0.date, $0.vo2Max?.value)
        }
    }

    // MARK: Sessions

    public func sleep(from: String, to: String) async throws -> [String: [SleepSession]] {
        let points = try await reconcile(
            "sleep",
            filter: Self.range("sleep.interval.civil_end_time", from, DayKey.addDays(to, 1)),
            pageSize: 25
        )
        var result: [String: [SleepSession]] = [:]
        for point in points {
            guard let (day, session) = Self.sleepSession(point) else { continue }
            result[day, default: []].append(session)
        }
        for (day, sessions) in result {
            var sorted = sessions.sorted { $0.start < $1.start }
            if !sorted.contains(where: \.isMainSleep),
               let longest = sorted.indices.max(by: { sorted[$0].minutesAsleep < sorted[$1].minutesAsleep }) {
                sorted[longest].isMainSleep = true
            }
            result[day] = sorted
        }
        return result
    }

    static func sleepSession(_ point: DataPoint) -> (day: String, session: SleepSession)? {
        guard let sleep = point.sleep, let start = sleep.interval?.start, let end = sleep.interval?.end, end > start else {
            return nil
        }
        let stages = (sleep.stages ?? []).compactMap { raw -> StageSpan? in
            guard let start = raw.startTime.flatMap(Timestamp.parse), let end = raw.endTime.flatMap(Timestamp.parse), end > start else {
                return nil
            }
            return StageSpan(stage: SleepStage(apiValue: raw.type ?? ""), start: start, end: end)
        }
        .sorted { $0.start < $1.start }

        let inBed = end.timeIntervalSince(start) / 60
        let staged = stages.filter(\.stage.isAsleep).reduce(0) { $0 + $1.minutes }
        let asleep = sleep.summary?.minutesAsleep?.value ?? (staged > 0 ? staged : inBed)
        let awake = sleep.summary?.minutesAwake?.value
            ?? stages.filter { $0.stage == .awake }.reduce(0) { $0 + $1.minutes }

        // Classic sleep only knows asleep/restless/awake; that is not a stage breakdown.
        let hasStages = sleep.type != "CLASSIC" && stages.contains { $0.stage == .deep || $0.stage == .rem }
        let session = SleepSession(
            id: point.identifier ?? "sleep-\(Int(start.timeIntervalSince1970))",
            start: start, end: end,
            minutesAsleep: min(asleep, inBed), minutesAwake: awake,
            stages: hasStages ? stages : [],
            isMainSleep: sleep.metadata?.mainSleep ?? false
        )
        return (sleep.interval?.civilEndTime?.date?.key ?? DayKey.string(from: end), session)
    }

    public func workouts(from: String, to: String) async throws -> [String: [Workout]] {
        let points = try await reconcile(
            "exercise",
            filter: Self.range("exercise.interval.civil_start_time", from, DayKey.addDays(to, 1)),
            pageSize: 25
        )
        var result: [String: [Workout]] = [:]
        for point in points {
            guard let exercise = point.exercise, let start = exercise.interval?.start,
                  let end = exercise.interval?.end, end > start else { continue }
            let metrics = exercise.metricsSummary
            let workout = Workout(
                id: point.identifier ?? "workout-\(Int(start.timeIntervalSince1970))",
                name: Self.workoutName(display: exercise.displayName, type: exercise.exerciseType),
                start: start, end: end,
                averageHR: metrics?.averageHeartRateBeatsPerMinute?.value,
                calories: metrics?.caloriesKcal?.value,
                distanceMeters: metrics?.distanceMillimeters.map { $0.value / 1000 }
            )
            result[exercise.interval?.civilStartTime?.date?.key ?? DayKey.string(from: start), default: []].append(workout)
        }
        return result.mapValues { $0.sorted { $0.start < $1.start } }
    }

    static func workoutName(display: String?, type: String?) -> String {
        if let display, !display.trimmingCharacters(in: .whitespaces).isEmpty { return display }
        guard let type, !type.isEmpty, !type.hasSuffix("UNSPECIFIED") else { return "Workout" }
        let words = type.lowercased().replacingOccurrences(of: "_", with: " ")
        return words.prefix(1).uppercased() + words.dropFirst()
    }

    // MARK: Roll-ups

    /// Daily totals. The API takes at most 90 days per request, so longer spans are split.
    private func dailyTotals(
        _ type: String, from: String, to: String, value: (RollupPoint) -> Double?
    ) async throws -> [String: Double] {
        var result: [String: Double] = [:]
        var start = from
        while start <= to {
            let end = min(DayKey.addDays(start, 89), to)
            var pageToken: String?
            repeat {
                let body = DailyRollupRequest(
                    range: .init(start: .init(key: start), end: .init(key: DayKey.addDays(end, 1))),
                    windowSizeDays: 1, pageSize: 90, pageToken: pageToken, dataSourceFamily: Self.wearables
                )
                let reply: RollupReply = try await post("users/me/dataTypes/\(type)/dataPoints:dailyRollUp", body)
                for point in reply.rollupDataPoints ?? [] {
                    if let key = point.civilStartTime?.date?.key, let v = value(point) { result[key] = v }
                }
                pageToken = reply.nextPageToken.flatMap { $0.isEmpty ? nil : $0 }
            } while pageToken != nil
            start = DayKey.addDays(end, 1)
        }
        return result
    }

    public func steps(from: String, to: String) async throws -> [String: Double] {
        try await dailyTotals("steps", from: from, to: to) { $0.steps?.countSum?.value }
    }

    public func distance(from: String, to: String) async throws -> [String: Double] {
        try await dailyTotals("distance", from: from, to: to) { $0.distance?.millimetersSum.map { $0.value / 1000 } }
    }

    public func activeCalories(from: String, to: String) async throws -> [String: Double] {
        try await dailyTotals("active-energy-burned", from: from, to: to) { $0.activeEnergyBurned?.kcalSum?.value }
    }

    /// Heart rate averaged per minute, split into days. At most 14 days per request.
    public func heartRate(from start: Date, to end: Date) async throws -> [String: [HRSample]] {
        var samples: [HRSample] = []
        var chunkStart = start
        while chunkStart < end {
            let chunkEnd = min(chunkStart.addingTimeInterval(13 * 86_400), end)
            var pageToken: String?
            repeat {
                let body = RollupRequest(
                    range: .init(startTime: Timestamp.format(chunkStart), endTime: Timestamp.format(chunkEnd)),
                    windowSize: "60s", pageSize: 10_000, pageToken: pageToken, dataSourceFamily: Self.wearables
                )
                let reply: RollupReply = try await post("users/me/dataTypes/heart-rate/dataPoints:rollUp", body)
                samples += (reply.rollupDataPoints ?? []).compactMap { point in
                    guard let t = point.startTime.flatMap(Timestamp.parse),
                          let bpm = point.heartRate?.beatsPerMinuteAvg?.value, bpm > 0 else { return nil }
                    return HRSample(t: t, bpm: bpm)
                }
                pageToken = reply.nextPageToken.flatMap { $0.isEmpty ? nil : $0 }
            } while pageToken != nil
            chunkStart = chunkEnd
        }
        return Dictionary(grouping: samples) { DayKey.string(from: $0.t) }
            .mapValues { $0.sorted { $0.t < $1.t } }
    }

    // MARK: Profile

    public func age() async throws -> Int? {
        let profile: Profile = try await get("users/me/profile", query: [])
        return profile.age
    }

    // MARK: Requests

    /// Merges what several devices recorded into one stream.
    private func reconcile(_ type: String, filter: String, pageSize: Int) async throws -> [DataPoint] {
        var points: [DataPoint] = []
        var pageToken: String?
        repeat {
            var query = [
                URLQueryItem(name: "filter", value: filter),
                URLQueryItem(name: "pageSize", value: String(pageSize)),
                URLQueryItem(name: "dataSourceFamily", value: Self.wearables),
            ]
            if let pageToken { query.append(.init(name: "pageToken", value: pageToken)) }
            let page: Page = try await get("users/me/dataTypes/\(type)/dataPoints:reconcile", query: query)
            points += page.dataPoints ?? []
            pageToken = page.nextPageToken.flatMap { $0.isEmpty ? nil : $0 }
        } while pageToken != nil
        return points
    }

    private func url(_ path: String, _ query: [URLQueryItem]) throws -> URL {
        // Built by hand because URL path helpers escape the ":" in custom methods.
        guard var parts = URLComponents(string: base.absoluteString + "/" + path) else {
            throw HealthAPIError.unreadable("bad address")
        }
        if !query.isEmpty { parts.queryItems = query }
        guard let url = parts.url else { throw HealthAPIError.unreadable("bad address") }
        return url
    }

    private func get<Reply: Decodable>(_ path: String, query: [URLQueryItem]) async throws -> Reply {
        try await send(URLRequest(url: try url(path, query)))
    }

    private func post<Body: Encodable, Reply: Decodable>(_ path: String, _ body: Body) async throws -> Reply {
        var request = URLRequest(url: try url(path, []))
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.httpBody = try JSONEncoder().encode(body)
        return try await send(request)
    }

    private func send<Reply: Decodable>(_ original: URLRequest) async throws -> Reply {
        var attempt = 0
        var refreshed = false
        while true {
            try Task.checkCancellation()
            var request = original
            request.setValue("Bearer \(try await token(refreshed))", forHTTPHeaderField: "Authorization")
            let data: Data, response: HTTPURLResponse
            do {
                (data, response) = try await transport.send(request)
            } catch is CancellationError {
                throw CancellationError()
            } catch {
                throw HealthAPIError.network(error.localizedDescription)
            }
            switch response.statusCode {
            case 200..<300:
                do {
                    return try JSONDecoder().decode(Reply.self, from: data)
                } catch {
                    throw HealthAPIError.unreadable(String(describing: error).prefix(160).description)
                }
            case 401 where !refreshed:
                refreshed = true
            case 429, 500, 502, 503, 504:
                guard attempt < 3 else { throw Self.failure(response.statusCode, data) }
                attempt += 1
                let wait = response.value(forHTTPHeaderField: "Retry-After").flatMap(Double.init) ?? pow(2, Double(attempt))
                try await sleep(min(wait, 30) + Double.random(in: 0...0.5))
            default:
                throw Self.failure(response.statusCode, data)
            }
        }
    }

    private static func failure(_ code: Int, _ data: Data) -> HealthAPIError {
        struct Envelope: Decodable {
            struct Detail: Decodable { let reason: String? }
            struct Body: Decodable { let message: String?; let details: [Detail]? }
            let error: Body?
        }
        let body = (try? JSONDecoder().decode(Envelope.self, from: data))?.error
        let reasons = (body?.details ?? []).compactMap(\.reason)
        if reasons.contains("ACCOUNT_NOT_LINKED") { return .accountNotLinked }
        // A disabled API also answers 403, but with advice the person needs to see.
        if code == 403, body?.message?.localizedCaseInsensitiveContains("scope") ?? true { return .notShared }
        return .http(code, body?.message ?? "")
    }

    // MARK: Helpers

    private static func range(_ field: String, _ from: String, _ until: String) -> String {
        "\(field) >= \"\(from)\" AND \(field) < \"\(until)\""
    }

    private static func byDay<T>(_ items: [T], _ entry: (T) -> (CivilDate?, Double?)) -> [String: Double] {
        items.reduce(into: [:]) { result, item in
            let (date, value) = entry(item)
            if let key = date?.key, let value, value > 0 { result[key] = value }
        }
    }
}
