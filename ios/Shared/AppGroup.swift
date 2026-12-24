import Foundation

/// The folder the app and its widgets share.
enum AppGroup {
    static let id = "group.com.hussainn7.equilibrium"

    /// Falls back to the app's own folder when the group is missing, which happens in
    /// builds signed without it. The app then works fully; only the widgets stay empty.
    static let directory: URL = {
        let base = FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: id)
            ?? URL.applicationSupportDirectory
        let directory = base.appending(path: "Equilibrium", directoryHint: .isDirectory)
        try? FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        return directory
    }()
}
