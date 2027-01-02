import CoreHaptics
import Foundation
import UIKit

/// What a reply feels like as it is generated (Android: GenerationHaptics): a
/// calm heartbeat while the model thinks, and a light typing tick as the
/// answer is written. Driven by the tokens coming in, so it stops when they do.
@MainActor
final class GenerationHaptics {

    /// Throttles the tick, so a fast stream feels like typing rather than one
    /// long buzz.
    private static let tickInterval: TimeInterval = 0.06
    /// From one beat to the next: 60 a minute.
    private static let heartbeatInterval: TimeInterval = 1

    private let impact = UIImpactFeedbackGenerator(style: .light)
    private var engine: CHHapticEngine?
    private var enabled = false
    private var lastTick = Date.distantPast
    private var lastHeartbeat = Date.distantPast

    /// A reply is about to be generated.
    func begin(enabled: Bool) {
        self.enabled = enabled
        lastHeartbeat = .distantPast
        if enabled { impact.prepare() }
    }

    /// More of the reply came in: `text` is all of it so far.
    func received(_ text: String) {
        guard enabled else { return }
        let now = Date()
        if Self.isThinking(text) {
            guard now.timeIntervalSince(lastHeartbeat) >= Self.heartbeatInterval else { return }
            // On the beat, not on the token that came just after it, so the
            // rhythm holds; afresh after a gap.
            let due = lastHeartbeat.addingTimeInterval(Self.heartbeatInterval)
            lastHeartbeat = now.timeIntervalSince(due) < Self.heartbeatInterval ? due : now
            playHeartbeat()
        } else {
            guard now.timeIntervalSince(lastTick) >= Self.tickInterval else { return }
            lastTick = now
            impact.impactOccurred(intensity: 0.5)
        }
    }

    /// Whether the reply so far is still inside its thinking block.
    nonisolated static func isThinking(_ text: String) -> Bool {
        text.hasPrefix("<think>") && !text.contains("</think>")
    }

    private func playHeartbeat() {
        guard CHHapticEngine.capabilitiesForHardware().supportsHaptics else { return }
        do {
            let engine = try self.engine ?? CHHapticEngine()
            // Leaves the audio session alone, and rests between replies.
            engine.playsHapticsOnly = true
            engine.isAutoShutdownEnabled = true
            try engine.start()
            self.engine = engine
            // A dull thud rather than a click.
            let beat = CHHapticEvent(eventType: .hapticTransient, parameters: [
                CHHapticEventParameter(parameterID: .hapticIntensity, value: 0.6),
                CHHapticEventParameter(parameterID: .hapticSharpness, value: 0.1),
            ], relativeTime: 0)
            try engine.makePlayer(with: CHHapticPattern(events: [beat], parameters: [])).start(atTime: CHHapticTimeImmediate)
        } catch {
            // Haptics are a nicety; the next beat starts over.
            engine = nil
        }
    }
}
