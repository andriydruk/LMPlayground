import SwiftUI

/// What an empty chat says, by the hour of the day (Android: Greeting). Same
/// strings as Android, so it reads the same everywhere.
enum Greeting: CaseIterable {
    case morning, afternoon, evening

    /// `hour` of 0 to 23. The small hours still belong to the evening.
    init(hour: Int) {
        switch hour {
        case 5...11: self = .morning
        case 12...17: self = .afternoon
        default: self = .evening
        }
    }

    var hello: LocalizedStringResource {
        switch self {
        case .morning: "Good morning"
        case .afternoon: "Good afternoon"
        case .evening: "Good evening"
        }
    }

    /// The line under the greeting; each next `index` gives another one.
    func line(_ index: Int) -> LocalizedStringResource {
        let opener: LocalizedStringResource = self == .evening
            ? "What's on your mind tonight?" : "What's on your mind today?"
        let lines: [LocalizedStringResource] = [
            opener,
            "What can I help you with?",
            "Where should we start?",
            "Ask me anything",
            "What are you working on?",
            "Got an idea to explore?",
        ]
        return lines[index % lines.count]
    }
}

/// Centered in an empty chat.
struct GreetingView: View {
    let lineIndex: Int
    /// Read again as the app comes back, so it follows the clock.
    @Environment(\.scenePhase) private var scenePhase
    @State private var greeting = Self.now

    private static var now: Greeting {
        Greeting(hour: Calendar.current.component(.hour, from: .now))
    }

    var body: some View {
        VStack(spacing: 8) {
            Text(greeting.hello)
                .font(.title.weight(.semibold))
            Text(greeting.line(lineIndex))
                .font(.body)
                .foregroundStyle(.secondary)
        }
        .multilineTextAlignment(.center)
        .padding(.horizontal, 32)
        .allowsHitTesting(false)
        .onChange(of: scenePhase) { greeting = Self.now }
        .onChange(of: lineIndex) { greeting = Self.now }
    }
}
