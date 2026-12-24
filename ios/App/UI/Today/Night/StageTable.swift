import SwiftUI

/// Each stage with its length, where that sits against your usual, and your usual.
struct StageTable: View {
    let stages: [SleepStory.Stage]

    var body: some View {
        ViewThatFits(in: .horizontal) {
            table(hasGauge: true)
            table(hasGauge: false)
            stacked
        }
    }

    private func table(hasGauge: Bool) -> some View {
        Grid(alignment: .leading, horizontalSpacing: 11, verticalSpacing: 0) {
            ForEach(stages) { stage in
                GridRow {
                    StageSwatch(stage: stage.stage)
                    Text(stage.stage.label).type(.row).fixedSize()
                    DurationText(stage.minutes, role: .row, weight: 600).fixedSize()
                    if hasGauge { gauge(stage).frame(minWidth: 60, idealWidth: 60, maxWidth: .infinity) }
                    usual(stage).fixedSize().frame(maxWidth: hasGauge ? nil : .infinity, alignment: .trailing).gridColumnAlignment(.trailing)
                }
                .frame(minHeight: 46)
                .accessibilityElement(children: .combine)
                if stage.id != stages.last?.id { rule }
            }
        }
    }

    private var stacked: some View {
        VStack(alignment: .leading, spacing: 0) {
            ForEach(stages) { stage in
                VStack(alignment: .leading, spacing: 4) {
                    HStack(spacing: 10) {
                        StageSwatch(stage: stage.stage)
                        Text(stage.stage.label).type(.row)
                    }
                    DurationText(stage.minutes, role: .row, weight: 600)
                    usual(stage)
                }
                .padding(.vertical, 12)
                .frame(maxWidth: .infinity, alignment: .leading)
                .accessibilityElement(children: .combine)
                if stage.id != stages.last?.id { rule }
            }
        }
    }

    private var rule: some View { Palette.line.frame(height: 1).accessibilityHidden(true) }

    private func gauge(_ stage: SleepStory.Stage) -> some View {
        let range = stage.range
        func place(_ value: Double) -> CGFloat? { range.map { SmallGauge.position(value, low: $0.lowerBound, high: $0.upperBound) } }
        return SmallGauge(value: place(stage.minutes) ?? 0.5, usual: stage.usual.flatMap { place($0.average) }, isOpen: range == nil)
            .opacity(range == nil ? 0 : 1)
    }

    @ViewBuilder private func usual(_ stage: SleepStory.Stage) -> some View {
        if let usual = stage.usual {
            Text("usual \(usual.average.shortDuration)").type(.label).foregroundStyle(Palette.ink2)
        } else {
            Text("learning").type(.label).foregroundStyle(Palette.ink2)
        }
    }
}
