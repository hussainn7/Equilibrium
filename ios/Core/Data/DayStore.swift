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

    /// Throws when there is a file that can't be opened, for example before the phone was
    /// unlocked for the first time. Saving over it then would lose everything in it.
    public func loadDays() throws -> [String: DayRecord] { try read(daysURL) }
    public func loadJournal() throws -> [String: JournalEntry] { try read(journalURL) }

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
        for url in [daysURL, journalURL] {
            try? FileManager.default.removeItem(at: url)
            try? FileManager.default.removeItem(at: damaged(url))
        }
    }

    /// An entry that can't be read never takes the others with it. The file it was in is
    /// kept next to the new one.
    private func read<T: Decodable>(_ url: URL) throws -> [String: T] {
        let data: Data
        do {
            data = try Data(contentsOf: url)
        } catch CocoaError.fileReadNoSuchFile {
            return [:]
        }
        if let all = try? Self.decoder.decode([String: T].self, from: data) { return all }
        try? data.write(to: damaged(url), options: .atomic)
        return (try? Self.decoder.decode([String: Readable<T>].self, from: data))?.compactMapValues(\.value) ?? [:]
    }

    private func damaged(_ url: URL) -> URL {
        url.deletingPathExtension().appendingPathExtension("damaged.json")
    }

    private struct Readable<T: Decodable>: Decodable {
        let value: T?
        init(from decoder: Decoder) throws { value = try? T(from: decoder) }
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
