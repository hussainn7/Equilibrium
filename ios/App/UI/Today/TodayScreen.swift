import SwiftUI

struct TodayScreen: View {
    @Environment(AppModel.self) private var model
    @Environment(Router.self) private var router

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                if let day = model.selected, let brief = model.brief(for: day.date) {
                    Text(brief.headline).type(.verdict).padding(.horizontal, margin).padding(.top, 60)
                    Text(brief.detail).type(.reason).padding(.horizontal, margin).padding(.top, 8)
                    HeroVial(reading: VialReading(day), day: day.date, isToday: day.date == model.today).padding(.top, 36)
                    Button { router.open(.sleep(day.date)) } label: { LineLabel("Sleep") }.buttonStyle(RowButtonStyle())
                    Button { router.sheet = .settings } label: { LineLabel("Settings") }.buttonStyle(RowButtonStyle())
                }
            }
        }
        .foregroundStyle(Palette.ink)
        .background { EnamelBackground() }
    }
}
