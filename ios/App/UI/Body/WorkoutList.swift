import SwiftUI

/// The last workouts and the load of each. A row leads to the day it was part of.
struct WorkoutList: View {
    let sessions: [BodyStory.Session]
    let summary: String

    @Environment(AppModel.self) private var model
    @Environment(Router.self) private var router
    @State private var showsAll = false

    private static let few = 5
    private var showsLoad: Bool { !model.settings.hideScores }

    var body: some View {
        Part("Workouts") {
            Text(summary).type(.reason).lineSpacing(4).fixedSize(horizontal: false, vertical: true)
            VStack(alignment: .leading, spacing: 0) {
                if showsLoad {
                    Text("Load").type(.axis).foregroundStyle(Palette.ink2)
                        .frame(maxWidth: .infinity, alignment: .trailing)
                        .padding(.bottom, 8)
                        .accessibilityHidden(true)
                }
                ForEach(showsAll ? sessions : Array(sessions.prefix(Self.few))) { session in
                    Palette.line.frame(height: 1)
                    Button { router.open(.balance(session.day)) } label: { row(session) }
                        .buttonStyle(RowButtonStyle())
                        .accessibilityHint("Opens the balance of that day")
                }
                if sessions.count > Self.few {
                    Palette.line.frame(height: 1)
                    Button(showsAll ? "Show fewer" : "Show all \(sessions.count) of the last three months") { showsAll.toggle() }
                        .buttonStyle(QuietButtonStyle())
                        .padding(.top, 6)
                }
            }
        }
    }

    private func row(_ session: BodyStory.Session) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(session.workout.name).type(.row, weight: 600).foregroundStyle(Palette.ink)
                Text(detail(session)).type(.label).foregroundStyle(Palette.ink2)
            }
            .multilineTextAlignment(.leading)
            Spacer(minLength: 0)
            if showsLoad, let load = session.workout.load {
                Text(Say.whole(load)).type(.row, weight: 600).foregroundStyle(Palette.ink).accessibilityLabel("Load \(Say.whole(load))")
            }
        }
        .padding(.vertical, 11)
        .frame(minHeight: 48)
        .accessibilityElement(children: .combine)
    }

    private func detail(_ session: BodyStory.Session) -> String {
        var parts = [DayLabel.short(session.day, today: model.today), BriefEngine.duration(session.workout.durationMinutes)]
        if let meters = session.workout.distanceMeters, meters >= 100 {
            parts.append(BodyValue.distance.text(BodyValue.length(meters)))
        }
        return parts.joined(separator: " · ")
    }
}
