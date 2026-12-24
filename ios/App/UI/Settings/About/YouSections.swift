import SwiftUI
import UserNotifications

/// Three values the scores are built on. Each opens in place, one at a time.
struct AboutYou: View {
    @Environment(AppModel.self) private var model
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var open: Item?

    private enum Item { case age, heart, sleep }

    var body: some View {
        RowSection("You") {
            row(.age, "Age", detail: "\(model.settings.age)") {
                AgeDial()
                explain("Only used to estimate your maximum heart rate.")
            }
            Hairline()
            row(.heart, "Maximum heart rate", detail: heart) {
                Choices(options: [(false, "From my age"), (true, "My own")], selection: isOwn)
                    .padding(.horizontal, margin)
                    .padding(.bottom, 18)
                if model.settings.maxHeartRate > 0 { MaxHeartRateDial() }
                explain("Load counts how close your heart gets to this. The estimate is 208 minus 0.7 times your age. If you know yours from a hard effort or a test, set it here.")
            }
            Hairline()
            row(.sleep, "Sleep need", detail: BriefEngine.duration(model.settings.sleepNeedMinutes)) {
                SleepNeedDial()
                explain("What you need on an ordinary night. After short nights the app adds up to one hour.")
            }
        }
    }

    private var maxHR: Int { Int(model.settings.analysis.load.maxHR.rounded()) }
    private var heart: String { model.settings.maxHeartRate > 0 ? "\(maxHR) bpm" : "\(maxHR) bpm, from your age" }

    private var isOwn: Binding<Bool> {
        Binding(get: { model.settings.maxHeartRate > 0 }, set: { model.settings.maxHeartRate = $0 ? maxHR : 0 })
    }

    private func explain(_ text: String) -> some View {
        Text(text).type(.label).foregroundStyle(Palette.ink2)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, margin)
            .padding(.top, 14)
            .padding(.bottom, 20)
    }

    private func row(_ item: Item, _ title: String, detail: String, @ViewBuilder content: () -> some View) -> some View {
        let isOpen = open == item
        return VStack(alignment: .leading, spacing: 0) {
            Button {
                withAnimation(reduceMotion ? nil : .easeOut(duration: 0.25)) { open = isOpen ? nil : item }
            } label: {
                LineLabel(title: title, detail: detail, showsArrow: false) {
                    Icon(.down).foregroundStyle(Palette.tick).rotationEffect(.degrees(isOpen ? 180 : 0))
                }
            }
            .buttonStyle(RowButtonStyle())
            .accessibilityHint(isOpen ? "Closes" : "Opens a scale to change it")
            if isOpen {
                VStack(alignment: .leading, spacing: 0) { content() }.padding(.top, 6).transition(.opacity)
            }
        }
    }
}

struct Look: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        @Bindable var model = model
        RowSection("Look") {
            Choices(options: [(.system, "Like iPhone"), (.light, "Light"), (.dark, "Dark")], selection: $model.settings.theme)
                .padding(.horizontal, margin)
                .padding(.top, 12)
                .padding(.bottom, 8)
            SwitchRow(
                title: "Words instead of scores", detail: "“Above usual” in place of a number. Nothing is lost, you can switch back at any time.",
                isOn: $model.settings.hideScores
            )
        }
    }
}

struct MorningSummary: View {
    @Environment(AppModel.self) private var model
    @Environment(\.openURL) private var openURL
    @Environment(\.scenePhase) private var phase
    @State private var isBlocked = false

    var body: some View {
        RowSection("Morning") {
            SwitchRow(title: "Morning summary", detail: detail, isOn: isOn)
            if isBlocked {
                VStack(alignment: .leading, spacing: 4) {
                    Notice(text: "Notifications are turned off for Equilibrium. Allow them in the Settings app, then switch this on.")
                    if let url = URL(string: UIApplication.openNotificationSettingsURLString) {
                        Button("Open the Settings app") { openURL(url) }.buttonStyle(QuietButtonStyle())
                    }
                }
                .padding(.horizontal, margin)
                .padding(.bottom, 14)
            }
        }
        .task(id: phase) { await check() }
    }

    private var detail: String {
        model.isConnected
            ? "One notification once your night has been scored, never after noon. iOS decides when apps may wake up, so on some days it may not come."
            : "One notification once your night has been scored. It starts when your own data is connected."
    }

    private var isOn: Binding<Bool> {
        Binding(get: { model.settings.morningSummary }, set: { wanted in
            guard wanted else { model.settings.morningSummary = false; isBlocked = false; return }
            Task {
                let isAllowed = await BackgroundRefresh.allowNotifications()
                model.settings.morningSummary = isAllowed
                isBlocked = !isAllowed
            }
        })
    }

    /// Permission can be taken back in the Settings app at any time.
    private func check() async {
        let status = await UNUserNotificationCenter.current().notificationSettings().authorizationStatus
        if status == .denied, model.settings.morningSummary {
            model.settings.morningSummary = false
            isBlocked = true
        } else if status != .denied {
            isBlocked = false
        }
    }
}
