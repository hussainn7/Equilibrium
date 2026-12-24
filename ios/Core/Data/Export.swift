import Foundation

/// The file people take with them. Both apps write it in the same shape.
public struct Export: Codable, Sendable {
    public var version = 1
    public var days: [String: DayRecord]
    public var journal: [String: JournalEntry]

    public init(days: [String: DayRecord], journal: [String: JournalEntry]) {
        self.days = days
        self.journal = journal
    }

    public init(contentsOf url: URL) throws {
        let data = try Data(contentsOf: url)
        do {
            let file = try DayStore.decoder.decode(Export.self, from: data)
            // Anything can be in a file, and a day that isn't one would upset every calculation.
            days = file.days.filter { Self.isDay($0.key) && $0.key == $0.value.date }
            journal = file.journal.filter { Self.isDay($0.key) && $0.key == $0.value.date }
        } catch {
            throw ExportError.notAnExport
        }
    }

    /// Adds this file to what is already on the phone. Of two versions of a day the one
    /// synced last wins; journal entries come from the file.
    public func merged(into days: [String: DayRecord], _ journal: [String: JournalEntry]) -> Export {
        Export(
            days: days.merging(self.days) { ($0.syncedAt ?? .distantPast) < ($1.syncedAt ?? .distantPast) ? $1 : $0 },
            journal: journal.merging(self.journal) { $1 }
        )
    }

    private static func isDay(_ key: String) -> Bool {
        DayKey.date(from: key).map(DayKey.string) == key && key <= DayKey.addDays(DayKey.today(), 1)
    }
}

public enum ExportError: LocalizedError {
    case notAnExport

    public var errorDescription: String? { "This file isn’t an Equilibrium export." }
}
