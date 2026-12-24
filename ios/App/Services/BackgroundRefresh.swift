import BackgroundTasks
import UserNotifications

/// Keeps widgets current while the app is closed, and sends the morning summary if the
/// person asked for one.
@MainActor
enum BackgroundRefresh {
    static let taskID = "\(AppGroup.appID).refresh"
    private static let notifiedKey = "lastMorningSummary"

    static func schedule() {
        let request = BGAppRefreshTaskRequest(identifier: taskID)
        request.earliestBeginDate = Date(timeIntervalSinceNow: 30 * 60)
        try? BGTaskScheduler.shared.submit(request)
    }

    /// Call at launch and after connecting.
    static func followAppleHealth(_ model: AppModel) {
        guard model.settings.source == .appleHealth else { return }
        AppleHealthSource.observe { [model] in await run(model) }
    }

    static func run(_ model: AppModel) async {
        schedule()
        await model.load()
        await model.sync()
        await sendMorningSummary(model)
    }

    static func allowNotifications() async -> Bool {
        (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])) ?? false
    }

    /// Once per day, as soon as last night has been scored, and never after noon.
    private static func sendMorningSummary(_ model: AppModel) async {
        let today = DayKey.today(), defaults = UserDefaults.standard
        guard model.settings.morningSummary, model.isConnected, defaults.string(forKey: notifiedKey) != today,
              (5..<12).contains(Calendar.current.component(.hour, from: Date())),
              model.summary(today)?.recovery != nil, let brief = model.brief(for: today) else { return }
        let content = UNMutableNotificationContent()
        content.title = brief.headline
        content.body = [brief.detail, brief.action].compactMap { $0 }.joined(separator: " ")
        try? await UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: "morning", content: content, trigger: nil))
        defaults.set(today, forKey: notifiedKey)
    }
}
