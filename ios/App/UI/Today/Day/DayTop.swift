import SwiftUI

/// The five seconds that count: the verdict, why, and the vial. Swiping sideways turns the
/// words to another day while the vial stays set into the phone.
struct DayTop: View {
    let page: DayPage

    @Environment(AppModel.self) private var model
    @Environment(Router.self) private var router
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var shift: CGFloat = 0
    @State private var isTurning = false
    @State private var written: (subject: Subject, text: String)?

    /// What a written sentence is about. Switching scores off asks for a new one.
    private struct Subject: Equatable {
        let day: String
        let hidesScores: Bool
    }

    private var subject: Subject { Subject(day: page.key, hidesScores: model.settings.hideScores) }

    private var mayWrite: Bool {
        page.isExplainable && model.assistant.isReady && model.assistant.settings.writesBrief
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            words
                .offset(x: reduceMotion ? 0 : shift)
                .opacity(Double(1 - min(1, abs(shift) / 110)))
                .overlay { SidewaysPan(onChange: follow).accessibilityHidden(true) }
            HeroVial(
                reading: page.reading, day: page.key, isToday: page.isToday, isStale: page.isToday && model.isStale,
                showsNumbers: !model.settings.hideScores
            )
            .transaction { $0.animation = nil }
            .overlay { SidewaysPan(onTap: openBalance, onChange: follow).accessibilityHidden(true) }
            .accessibilityAddTraits(page.day == nil ? [] : .isButton)
            .accessibilityAction { openBalance() }
        }
        .accessibilityElement(children: .contain)
        .accessibilityAction(named: "Day before") { turn(to: page.before) }
        .accessibilityAction(named: "Day after") { turn(to: page.after) }
        .task(id: WriteRequest(subject: subject, recovery: page.day?.recovery?.score, state: page.reading, mayWrite: mayWrite)) { await write() }
    }

    private var words: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(page.brief.headline)
                .type(.verdict)
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityAddTraits(.isHeader)
            ReasonText(rules: page.brief.detail, written: written?.subject == subject ? written?.text : nil, keepsRoom: mayWrite)
                .type(.reason)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, margin)
        .padding(.top, 14)
        .contentShape(.rect)
    }

    private func openBalance() {
        if page.day != nil { router.open(.balance(page.key)) }
    }

    // MARK: Turning to another day

    private func follow(_ phase: SidewaysPan.Phase) {
        guard !isTurning else { return }
        switch phase {
        case .moved(let by):
            // The words give way less when there is no day on that side.
            let isOpen = by > 0 ? page.before != nil : page.after != nil
            shift = by * (isOpen ? 0.5 : 0.12)
        case .ended(let by, let speed):
            let isFar = abs(by) > 80 || (abs(speed) > 500 && by * speed > 0)
            let target = by > 0 ? page.before : page.after
            if isFar, let target { turn(to: target) } else { settle() }
        case .cancelled:
            settle()
        }
    }

    private func settle() { withAnimation(.easeOut(duration: 0.2)) { shift = 0 } }

    private func turn(to day: String?) {
        guard let day, !isTurning else { return }
        let side: CGFloat = day < page.key ? 1 : -1
        isTurning = true
        withAnimation(.easeIn(duration: 0.1)) {
            shift = side * 110
        } completion: {
            model.selectedDay = day
            shift = -side * 70
            isTurning = false
            withAnimation(.easeOut(duration: 0.22)) { shift = 0 }
        }
    }

    // MARK: Better wording

    private struct WriteRequest: Equatable {
        let subject: Subject
        let recovery: Int?
        let state: VialReading
        let mayWrite: Bool
    }

    private func write() async {
        let subject = subject
        guard mayWrite, let day = page.day, let context = model.context(for: page.key) else { return }
        // Leafing through old days should not ask a model about each of them.
        if !page.isToday { try? await Task.sleep(for: .seconds(0.8)) }
        guard !Task.isCancelled, let text = await model.assistant.explanation(for: day, context: context),
              !Task.isCancelled else { return }
        written = (subject, text)
    }
}
