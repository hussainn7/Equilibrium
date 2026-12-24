import SwiftUI

struct VitalScreen: View {
    let vital: Vital
    let day: String

    var body: some View { DetailScreen(title: vital.label, day: day) {} }
}
