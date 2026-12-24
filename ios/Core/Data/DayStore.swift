import Foundation

/// Everything the app keeps on disk: one JSON file for synced days and one for the
/// journal. Nothing here ever leaves the phone.
public actor DayStore {
    /// Minute-by-minute heart rate is dropped after this many days. What the load needs of it stays.
    public static let heartRateDays = 100

    private let daysURL: URL
    private let journalURL: URL

    public init(directory: URL) {
        try? FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        daysURL = directory.appendingPathComponent("days.json")
        journalURL = directory.appendingPathComponent("journal.json")
    }

    public func loadDays() -> [String: DayRecord] { read(daysURL) ?? [:] }
    public func loadJournal() -> [String: JournalEntry] { read(journalURL) ?? [:] }

    public func save(days: [String: DayRecord], today: String = DayKey.today(), config: LoadConfig = LoadConfig()) throws {
        let cutoff = DayKey.addDays(today, -Self.heartRateDays)
        let trimmed = days.mapValues { record -> DayRecord in
            guard record.date < cutoff, !record.hrSamples.isEmpty else { return record }
            var copy = record
            copy.zoneMinutes = LoadEngine.day(record, config: config).zoneMinutes
            copy.hrSamples = []
            return copy
        }
        // Synced health data can always be fetched again, so keep it out of cloud backups.
        try write(trimmed, to: daysURL, inBackups: false)
    }

    public func save(journal: [String: JournalEntry]) throws {
        try write(journal, to: journalURL, inBackups: true)
    }

    public func wipe() {
        try? FileManager.default.removeItem(at: daysURL)
        try? FileManager.default.removeItem(at: journalURL)
    }

    private func read<T: Decodable>(_ url: URL) -> T? {
        guard let data = try? Data(contentsOf: url) else { return nil }
        return try? Self.decoder.decode(T.self, from: data)
    }

    private func write<T: Encodable>(_ value: T, to url: URL, inBackups: Bool) throws {
        var options: Data.WritingOptions = .atomic
        #if os(iOS)
        options.insert(.completeFileProtectionUntilFirstUserAuthentication)
        #endif
        try Self.encoder.encode(value).write(to: url, options: options)
        var url = url
        var values = URLResourceValues()
        values.isExcludedFromBackup = !inBackups
        try? url.setResourceValues(values)
    }

    public static let encoder: JSONEncoder = {
        let e = JSONEncoder()
        e.dateEncodingStrategy = .iso8601
        e.outputFormatting = .sortedKeys
        return e
    }()

    public static let decoder: JSONDecoder = {
        let d = JSONDecoder()
        d.dateDecodingStrategy = .iso8601
        return d
    }()
}
