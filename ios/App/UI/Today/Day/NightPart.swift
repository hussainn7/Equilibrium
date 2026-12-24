import SwiftUI

/// "Last night": the ruler, its times and the four stages. Opens the sleep screen.
struct NightPart: View {
    let page: DayPage

    @Environment(Router.self) private var router

    private var session: SleepSession? { page.day?.record.mainSleep }
    private var title: String { page.isToday ? "Last night" : "The night before" }

    var body: some View {
        if let session, let sleep = page.day?.sleep, sleep.hasData {
            Button { router.open(.sleep(page.key)) } label: {
                Part(title: title, trailing: { Text("\(sleep.sleptMinutes.shortDuration) asleep") }) { drawing(session) }
            }
            .buttonStyle(RowButtonStyle())
            .accessibilityLabel(title)
            .accessibilityValue(spoken(session, sleep))
        } else {
            Part(title, trailing: page.isWaiting ? "Not in yet" : "Not recorded") {
                Text(page.isWaiting ? "It shows up here after your band has synced." : "Your band didn’t record this night.")
                    .type(.row).foregroundStyle(Palette.ink2)
            }
        }
    }

    @ViewBuilder private func drawing(_ session: SleepSession) -> some View {
        let night = Night(session)
        VStack(alignment: .leading, spacing: 0) {
            GrowsIn { NightRuler(night: night, growth: $0) }
            NightHours(start: session.start, end: session.end).padding(.bottom, 14)
            if night.hasStages {
                StageLengths(minutes: session.stageMinutes)
            } else {
                Text("Only the time asleep was recorded, no stages.").type(.label).foregroundStyle(Palette.ink2)
            }
        }
    }

    private func spoken(_ session: SleepSession, _ sleep: SleepResult) -> String {
        var parts = ["\(BriefEngine.duration(sleep.sleptMinutes)) asleep, from \(DayLabel.time(session.start)) to \(DayLabel.time(session.end))."]
        for stage in SleepStage.shown.reversed() {
            if let minutes = session.stageMinutes[stage], minutes >= 1 { parts.append("\(stage.label) \(BriefEngine.duration(minutes)).") }
        }
        return parts.joined(separator: " ")
    }
}

/// Bed and wake at the ends, full hours in between.
struct NightHours: View {
    let start: Date
    let end: Date

    @ScaledMetric(relativeTo: .footnote) private var textSize = 13.0

    private var axis: CGFloat { min(textSize, 19) }

    var body: some View {
        Canvas { ctx, size in
            func text(_ date: Date, full: Bool) -> GraphicsContext.ResolvedText {
                ctx.resolve(Text(full ? Clock.fullHour(date) : DayLabel.time(date)).font(Typeface.fixed(axis)).foregroundColor(Palette.ink2))
            }
            let y: CGFloat = 8, bed = text(start, full: false), wake = text(end, full: false)
            let bedWidth = bed.measure(in: size).width, wakeWidth = wake.measure(in: size).width
            ctx.draw(bed, at: CGPoint(x: 0, y: y), anchor: .topLeading)
            ctx.draw(wake, at: CGPoint(x: size.width, y: y), anchor: .topTrailing)

            var free = bedWidth + 10
            for hour in hours {
                let x = hour.timeIntervalSince(start) / end.timeIntervalSince(start) * size.width
                let label = text(hour, full: true), half = label.measure(in: size).width / 2
                guard x - half >= free, x + half <= size.width - wakeWidth - 10 else { continue }
                ctx.fill(Path(CGRect(x: x - 0.5, y: 0, width: 1, height: 5)), with: .color(Palette.tick))
                ctx.draw(label, at: CGPoint(x: x, y: y), anchor: .top)
                free = x + half + 10
            }
        }
        .frame(height: axis + 13)
        .accessibilityHidden(true)
    }

    /// Every second hour, odd ones like 1, 3 and 5.
    private var hours: [Date] {
        guard end > start, var next = Calendar.current.nextDate(after: start, matching: DateComponents(minute: 0), matchingPolicy: .nextTime) else { return [] }
        var result: [Date] = []
        while next < end {
            if Calendar.current.component(.hour, from: next) % 2 == 1 { result.append(next) }
            next += 3600
        }
        return result
    }
}

/// Awake, REM, light and deep with their lengths: the key and the numbers in one.
private struct StageLengths: View {
    let minutes: [SleepStage: Double]

    @Environment(\.dynamicTypeSize) private var textSize

    var body: some View {
        if textSize.isAccessibilitySize {
            VStack(alignment: .leading, spacing: 10) {
                ForEach(SleepStage.shown, id: \.self) { stage in
                    HStack(spacing: 12) {
                        StageSwatch(stage: stage)
                        Text(stage.label).type(.label).foregroundStyle(Palette.ink2)
                        Spacer(minLength: 8)
                        length(stage)
                    }
                }
            }
        } else {
            ViewThatFits(in: .horizontal) {
                HStack(alignment: .top, spacing: 8) {
                    ForEach(SleepStage.shown, id: \.self) { stage in
                        if stage != SleepStage.shown.first { Spacer(minLength: 0) }
                        cell(stage)
                    }
                }
                Grid(alignment: .leading, horizontalSpacing: 40, verticalSpacing: 12) {
                    ForEach([0, 2], id: \.self) { i in
                        GridRow { ForEach(SleepStage.shown[i..<i + 2], id: \.self, content: cell) }
                    }
                }
            }
        }
    }

    private func cell(_ stage: SleepStage) -> some View {
        HStack(alignment: .top, spacing: 7) {
            StageSwatch(stage: stage)
            VStack(alignment: .leading, spacing: 1) {
                Text(stage.label).type(.axis).foregroundStyle(Palette.ink2)
                length(stage)
            }
        }
        .fixedSize()
    }

    private func length(_ stage: SleepStage) -> some View {
        Text((minutes[stage] ?? 0).shortDuration).type(.label, weight: 600).foregroundStyle(Palette.ink)
    }
}

extension Double {
    /// "1 h 42" or "18 min", for tables.
    var shortDuration: String {
        let total = Int(rounded())
        return total < 60 ? "\(total) min" : "\(total / 60) h \(String(format: "%02d", total % 60))"
    }
}
