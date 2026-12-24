import SwiftUI

struct VitalsScreen: View {
    let day: String

    var body: some View { DetailScreen(title: "Vitals", day: day) {} }
}
