import SwiftUI

/// The sidebar of the iPhone, and of the iPhone Duo folded and upright: behind
/// the menu button, over a chat that stays where it is (Android:
/// SidebarOverlay). Opening, the chat blurs heavily and goes
/// dark under a tint, quickly, and the sidebar's rows fade in with a short
/// slide from the leading edge. Closing, the rows fade out first and the chat
/// then comes back into focus. It follows the finger from the leading edge,
/// and a drag back or a tap on the chat closes it.
struct SideDrawer<Sidebar: View, Content: View>: View {
    @Binding var isOpen: Bool
    @ViewBuilder var sidebar: Sidebar
    @ViewBuilder var content: Content

    /// How far the chat is blurred and tinted, 0…1.
    @State private var veil: CGFloat = 0
    /// How far the sidebar's rows are in, 0…1.
    @State private var reveal: CGFloat = 0
    /// Set once a drag is known to be horizontal; vertical ones scroll.
    @State private var dragging = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.layoutDirection) private var layoutDirection

    /// The chat's blur when open, in points.
    private static var blurRadius: CGFloat { 30 }
    /// How far the rows travel as they come in.
    private static var slide: CGFloat { 44 }

    var body: some View {
        GeometryReader { geometry in
            let width = min((geometry.size.width * 0.82).rounded(), 340)

            ZStack(alignment: .leading) {
                content
                    // VoiceOver reads the sidebar alone while it is open.
                    .accessibilityHidden(isOpen)
                    .frame(width: geometry.size.width)
                    .blur(radius: Self.blurRadius * veil, opaque: true)
                    .overlay {
                        if veil > 0 || isOpen {
                            Veil()
                                // Before the padding, which the frame after it
                                // leaves out: the folded iPhone Duo's bar
                                // buttons are there and would take the taps.
                                .contentShape(.rect)
                                // Out to the screen's edges on a phone on its side.
                                .padding(.leading, -geometry.safeAreaInsets.leading)
                                .padding(.trailing, -geometry.safeAreaInsets.trailing)
                                .opacity(veil)
                                .onTapGesture { isOpen = false }
                                .accessibilityLabel("Close")
                                .accessibilityAddTraits(.isButton)
                        }
                    }

                // The stack ignores the safe area so the veil runs under the
                // status bar and home indicator; the sidebar's content keeps
                // clear of them itself.
                sidebar
                    .padding(.top, geometry.safeAreaInsets.top)
                    .padding(.bottom, geometry.safeAreaInsets.bottom)
                    .frame(width: geometry.size.width)
                    .frame(maxHeight: .infinity)
                    .opacity(reveal)
                    .offset(x: reduceMotion ? 0 : -Self.slide * (1 - reveal))
                    .allowsHitTesting(isOpen)
                    .accessibilityHidden(!isOpen)
                    .accessibilityAction(.escape) { isOpen = false }
            }
            // One drag for the whole drawer: separate ones on the sidebar and
            // the chat could both track a single swipe and fight over it.
            .simultaneousGesture(dragGesture(width: width, screen: geometry.size.width))
            .ignoresSafeArea(.container, edges: .vertical)
        }
        .onAppear {
            // The drawer goes and comes back as the window changes size.
            veil = isOpen ? 1 : 0
            reveal = veil
        }
        .onChange(of: isOpen) { _, open in
            if open { UIApplication.shared.dismissKeyboard() }
            animate(open: open)
        }
    }

    /// Opening, the veil comes fast and the rows settle after it; closing,
    /// the rows go first and the chat clears more slowly.
    private func animate(open: Bool) {
        if reduceMotion {
            withAnimation(.easeInOut(duration: 0.2)) {
                veil = open ? 1 : 0
                reveal = open ? 1 : 0
            }
        } else if open {
            withAnimation(.easeOut(duration: 0.15)) { veil = 1 }
            withAnimation(.timingCurve(0.2, 0, 0, 1, duration: 0.35)) { reveal = 1 }
        } else {
            withAnimation(.easeOut(duration: 0.1)) { reveal = 0 }
            withAnimation(.timingCurve(0.3, 0, 0.2, 1, duration: 0.3)) { veil = 0 }
        }
    }

    private func dragGesture(width: CGFloat, screen: CGFloat) -> some Gesture {
        // A drag's coordinates start at the left in every language.
        let mirrored = layoutDirection == .rightToLeft
        let sign: CGFloat = mirrored ? -1 : 1
        return DragGesture(minimumDistance: 10)
            .onChanged { value in
                if !dragging {
                    // Closed, it is pulled out from the leading edge only, so
                    // the chat keeps its own drags.
                    let start = mirrored ? screen - value.startLocation.x : value.startLocation.x
                    guard isOpen || start < 20 else { return }
                    // Decide once, at the start: a drag that wobbles later
                    // keeps following the finger.
                    guard abs(value.translation.width) > abs(value.translation.height) else { return }
                    dragging = true
                }
                let progress = min(max((isOpen ? 1 : 0) + sign * value.translation.width / width, 0), 1)
                veil = progress
                reveal = progress
            }
            .onEnded { value in
                guard dragging else { return }
                dragging = false
                let projected = (isOpen ? width : 0) + sign * value.predictedEndTranslation.width
                let open = projected > width / 2
                if open == isOpen {
                    animate(open: open)
                } else {
                    isOpen = open
                }
            }
    }
}

/// The tint over the blurred chat: a raised grey on the leading side, where
/// the rows are, deepening to the background toward the trailing edge.
private struct Veil: View {
    var body: some View {
        LinearGradient(stops: [
            .init(color: Color(.secondarySystemBackground).opacity(0.92), location: 0),
            .init(color: Color(.secondarySystemBackground).opacity(0.85), location: 0.45),
            .init(color: Color(.systemBackground).opacity(0.7), location: 1),
        ], startPoint: .leading, endPoint: .trailing)
    }
}

/// Opens the sidebar from inside the chat; nil where it is already shown, or
/// where the split view has a button of its own (iPad).
struct OpenSidebarAction {
    /// The button's symbol; nil for the drawer's menu icon.
    var systemImage: String?
    let action: () -> Void
    func callAsFunction() { action() }
}

extension EnvironmentValues {
    @Entry var openSidebar: OpenSidebarAction?
}
