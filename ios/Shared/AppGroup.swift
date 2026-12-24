import Foundation

/// The folder the app and its widgets share.
enum AppGroup {
    /// Set in Config.xcconfig, so a fork only has to change it in one place.
    static let appID = Bundle.main.object(forInfoDictionaryKey: "EQAppID") as? String ?? "com.hussainn7.equilibrium"
    /// AltStore and SideStore rename the group when they sign the app, and note the new name here.
    static let id = (Bundle.main.object(forInfoDictionaryKey: "ALTAppGroups") as? [String])?.first ?? "group.\(appID)"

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
