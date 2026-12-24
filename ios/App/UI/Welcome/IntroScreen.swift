import SwiftUI

/// The whole idea in one drawing to play with: the night sets the range, the day moves the bubble.
struct IntroScreen: View {
    let next: () -> Void
    let finish: () -> Void

    @State private var sleptWell = true
    @State private var load = 6.0
    /// Someone who has moved the bubble needs no hint any more.
    @State private var wasDragged = false
    @State private var wasTouched = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.accessibilityVoiceOverEnabled) private var voiceOver

    private var reading: VialReading {
        VialReading(load: load, low: sleptWell ? 40 : 16, high: sleptWell ? 58 : 34, typical: 36, state: .known)
    }

    /// Where the bubble is, in words close to the ones Today uses.
    private enum Place { case below, inside, above }

    private var place: Place { load < reading.low ? .below : (load > reading.high ? .above : .inside) }

    private var verdict: String {
        switch place {
        case .below: return sleptWell ? "Room to push" : "Ease off today"
        case .inside: return "In balance"
        case .above: return "That’s plenty"
        }
    }

    private var reason: String {
        switch place {
        case .below: return sleptWell ? "You slept well, so you can do more today." : "You slept badly, so aim lower today."
        case .inside: return "This is the right amount for today."
        case .above: return "More than your body is ready for today."
        }
    }

    var body: some View {
        StepScreen(title: "Equilibrium", showsBack: false) {
            VStack(alignment: .leading, spacing: 0) {
                Opening("Know when to push and when to rest", "Sleep sets the two lines. Moving pushes the bubble. Land in between.")
                HeroVial(reading: reading, day: "welcome", bubbleWord: wasDragged ? nil : "‹ Drag ›", onDrag: drag).padding(.top, 8)
                VStack(alignment: .leading, spacing: 4) {
                    Text(verdict).type(.section).foregroundStyle(Palette.ink)
                    Text(reason).type(.label).foregroundStyle(Palette.ink2)
                }
                .id(verdict)
                .transition(.opacity)
                .frame(maxWidth: .infinity, minHeight: 50, alignment: .topLeading)
                .padding(.horizontal, margin)
                .padding(.top, 16)
                .accessibilityElement(children: .combine)
                Choices(options: [(true, "Slept well"), (false, "Slept badly")], selection: night)
                    .padding(.horizontal, margin)
                    .padding(.top, 16)
                    .padding(.bottom, 24)
            }
            .animation(.easeOut(duration: 0.2), value: verdict)
            .sensoryFeedback(trigger: place) { _, _ in wasDragged ? .impact(weight: .light) : nil }
        } actions: {
            Button("Connect my data", action: next).buttonStyle(PrimaryButtonStyle())
            DemoButton(finish: finish)
        }
        .task {
            // Shows once, unasked, that the bubble moves.
            guard !reduceMotion, !voiceOver else { return }
            try? await Task.sleep(for: .seconds(1.8))
            if !Task.isCancelled, !wasTouched { load = 49 }
        }
    }

    private func drag(_ new: Double) {
        wasTouched = true
        wasDragged = true
        load = new
    }

    private var night: Binding<Bool> {
        Binding(get: { sleptWell }, set: { wasTouched = true; sleptWell = $0 })
    }
}
