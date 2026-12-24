import SwiftUI

/// Bed to wake for each night, over the hours you usually go to bed and get up.
struct BedWakeChart: View {
    /// Oldest first, one entry per day; nil leaves a gap.
    let nights: [(day: String, bed: Date, wake: Date)?]

    var body: some View { Color.clear.frame(height: 168) }
}
