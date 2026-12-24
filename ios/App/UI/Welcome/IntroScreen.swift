import SwiftUI

/// The whole idea in one drawing: the night sets the range, the day moves the bubble.
struct IntroScreen: View {
    let next: () -> Void
    let finish: () -> Void

    @State private var moment = Moment.goodNight
    /// Someone who has touched the drawing plays it alone from then on.
    @State private var wasTouched = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.accessibilityVoiceOverEnabled) private var voiceOver

    /// Three moments, in the words Today uses for them.
    enum Moment: CaseIterable {
        case goodNight, afterRun, shortNight

        var label: String {
            switch self {
            case .goodNight: return "Good night"
            case .afterRun: return "After a run"
            case .shortNight: return "Short night"
            }
        }

        var verdict: String {
            switch self {
            case .goodNight: return "Room to push"
            case .afterRun: return "In balance"
            case .shortNight: return "Ease off today"
            }
        }

        var reason: String {
            switch self {
            case .goodNight: return "You slept well, so the range sits high."
            case .afterRun: return "Your run moved the bubble into the range."
            case .shortNight: return "You slept too little, so the range moves down."
            }
        }

        var reading: VialReading {
            switch self {
            case .goodNight: return VialReading(load: 6, low: 40, high: 58, typical: 36, state: .known)
            case .afterRun: return VialReading(load: 49, low: 40, high: 58, typical: 36, state: .known)
            case .shortNight: return VialReading(load: 6, low: 16, high: 34, typical: 36, state: .known)
            }
        }
    }

    var body: some View {
        StepScreen(title: "Equilibrium", showsBack: false) {
            VStack(alignment: .leading, spacing: 0) {
                Opening("How much suits you today?", "Your night sets the yellow range. Your day moves the bubble. Between the marks, you are in balance.")
                HeroVial(reading: moment.reading, day: "welcome").padding(.top, 8)
                VStack(alignment: .leading, spacing: 4) {
                    Text(moment.verdict).type(.section).foregroundStyle(Palette.ink)
                    Text(moment.reason).type(.label).foregroundStyle(Palette.ink2)
                }
                .id(moment)
                .transition(.opacity)
                .frame(maxWidth: .infinity, minHeight: 50, alignment: .topLeading)
                .padding(.horizontal, margin)
                .padding(.top, 16)
                .accessibilityElement(children: .combine)
                Segments(options: Moment.allCases.map { ($0, $0.label) }, selection: choice)
                    .padding(.horizontal, margin)
                    .padding(.top, 16)
                    .padding(.bottom, 24)
            }
            .animation(.easeOut(duration: 0.25), value: moment)
        } actions: {
            Button("Use my own data", action: next).buttonStyle(PrimaryButtonStyle())
            DemoButton(finish: finish)
        }
        .task {
            // Shows once, unasked, that the bubble answers to the day.
            guard !reduceMotion, !voiceOver else { return }
            try? await Task.sleep(for: .seconds(2.8))
            if !Task.isCancelled, !wasTouched { moment = .afterRun }
        }
    }

    private var choice: Binding<Moment> {
        Binding(get: { moment }, set: { wasTouched = true; moment = $0 })
    }
}
