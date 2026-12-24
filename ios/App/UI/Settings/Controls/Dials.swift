import SwiftUI

/// A dial with its value in large figures. The new value counts once the dial has come to
/// rest, because every change works out all days again.
struct DialEditor<Value: View>: View {
    let name: String
    let value: Int
    let range: ClosedRange<Int>
    var step = 1
    var major = 10
    var label: (Int) -> String = { "\($0)" }
    var spoken: (Int) -> String = { "\($0)" }
    let save: (Int) -> Void
    @ViewBuilder let shown: (Int) -> Value

    @State private var draft: Int?

    var body: some View {
        VStack(spacing: 14) {
            shown(draft ?? value)
                .multilineTextAlignment(.center)
                .padding(.horizontal, margin)
                .frame(maxWidth: .infinity)
                .accessibilityHidden(true)
            ScaleDial(
                name: name, value: Binding(get: { draft ?? value }, set: { draft = $0 }),
                range: range, step: step, major: major, label: label, spoken: spoken
            )
        }
        .task(id: draft) {
            guard draft != nil else { return }
            try? await Task.sleep(for: .milliseconds(400))
            if !Task.isCancelled { commit() }
        }
        .onDisappear(perform: commit)
    }

    private func commit() {
        guard let draft, draft != value else { return }
        save(draft)
    }
}

struct AgeDial: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        DialEditor(
            name: "Age", value: model.settings.age, range: 12...100, spoken: spoken,
            save: { model.settings.age = $0; model.settings.ageIsManual = true }
        ) { age in
            VStack(spacing: 2) {
                Text("\(age)").type(.value).foregroundStyle(Palette.ink)
                Text(remark(age)).type(.label).foregroundStyle(Palette.ink2)
            }
        }
    }

    private func spoken(_ age: Int) -> String {
        let remark = remark(age)
        return remark == "years" ? "\(age) years" : "\(age) years, \(remark)"
    }

    private func remark(_ age: Int) -> String {
        if model.settings.ageIsManual || age != model.settings.age { return "years" }
        // Without a word from the person, only Google can have changed it.
        return model.settings.age == Settings().age ? "assumed until you set it" : "from Google"
    }
}

struct MaxHeartRateDial: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        DialEditor(
            name: "Maximum heart rate", value: Int(model.settings.analysis.load.maxHR.rounded()), range: 120...230,
            spoken: { "\($0) beats per minute" }, save: { model.settings.maxHeartRate = $0 }
        ) { bpm in
            HStack(alignment: .firstTextBaseline, spacing: 6) {
                Text("\(bpm)").type(.value).foregroundStyle(Palette.ink)
                Text("bpm").type(.label).foregroundStyle(Palette.ink2)
            }
        }
    }
}

struct SleepNeedDial: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        DialEditor(
            name: "Sleep need", value: Int(model.settings.sleepNeedMinutes), range: 300...660, step: 6, major: 60,
            label: { "\($0 / 60) h" }, spoken: { "\($0 / 60) hours \($0 % 60) minutes" },
            save: { model.settings.sleepNeedMinutes = Double($0) }
        ) { DurationText(Double($0)).foregroundStyle(Palette.ink) }
    }
}
