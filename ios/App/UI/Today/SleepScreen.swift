import SwiftUI

struct SleepScreen: View {
    let day: String

    var body: some View { DetailScreen(title: "Sleep", day: day) {} }
}
