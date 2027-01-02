import SwiftUI
import UIKit

/// How far the device's hinge is open (the iPhone Duo).
enum HingePosture {
    /// No hinge, or a system before iOS 27.1.
    case none
    case closed
    /// Bent, like a book held open.
    case partiallyOpen
    /// Open flat, as far as it goes.
    case fullyOpen
}

/// Reports the hinge posture UIKit gives the view's hierarchy.
struct HingeReader: UIViewRepresentable {
    @Binding var posture: HingePosture

    func makeUIView(context: Context) -> UIView {
        let view = UIView()
        view.isUserInteractionEnabled = false
        // Older Xcodes don't have the hinge API: the app builds without it there.
        #if compiler(>=6.4)
        if #available(iOS 27.1, *) {
            let binding = $posture
            view.addInteraction(UIHingeInteraction { _, update in
                let posture: HingePosture
                switch update.hinge?.status {
                case .closed?: posture = .closed
                case .partiallyOpen?: posture = .partiallyOpen
                case .fullyOpen?: posture = .fullyOpen
                default: posture = .none
                }
                if binding.wrappedValue != posture { binding.wrappedValue = posture }
            })
        }
        #endif
        return view
    }

    func updateUIView(_ uiView: UIView, context: Context) {}
}
