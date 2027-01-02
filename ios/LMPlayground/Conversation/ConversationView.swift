import SwiftUI

/// The chat with its navigation bar, and the model picker card over both
/// (the card dims the bar too, so it lives outside the navigation stack).
struct ChatScreen: View {
    @Environment(ConversationModel.self) private var model
    /// The sidebar or another screen is over the chat.
    var isCovered = false

    @State private var showPicker = false
    @State private var showParams = false
    @State private var showLibrary = false
    @State private var pendingTooLarge: (ModelDescriptor, String)?

    var body: some View {
        NavigationStack {
            ConversationView(showPicker: $showPicker, showParams: $showParams, showLibrary: $showLibrary,
                             isCovered: isCovered || showPicker || showParams || showLibrary)
        }
        .overlay {
            if showPicker {
                ModelPickerCard(isPresented: $showPicker,
                                onTooLarge: { descriptor, message in pendingTooLarge = (descriptor, message) },
                                onBrowse: { showLibrary = true },
                                onParams: { showParams = true })
            }
        }
        .sheet(isPresented: $showParams) {
            GenerationParamsSheet()
        }
        .sheet(isPresented: $showLibrary) {
            NavigationStack {
                ModelLibraryView()
                    .toolbar { Button("Done") { showLibrary = false } }
            }
        }
        .alert("Not enough memory", isPresented: Binding(
            get: { pendingTooLarge != nil }, set: { if !$0 { pendingTooLarge = nil } })) {
            Button("Load anyway", role: .destructive) {
                if let (descriptor, _) = pendingTooLarge {
                    Task { await model.select(model: descriptor, force: true) }
                }
            }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text(pendingTooLarge?.1 ?? "")
        }
    }
}

struct ConversationView: View {
    /// The widest the messages and the input get: on a wide screen (the
    /// open iPhone Duo, an iPad) they stay a centered column, so lines
    /// don't run the whole width.
    static let readableWidth: CGFloat = 768

    @Environment(ConversationModel.self) private var model
    @Environment(DictationController.self) private var dictation
    @Environment(ModelRuntime.self) private var runtime
    @Environment(ModelStore.self) private var store
    @Environment(\.openSidebar) private var openSidebar
    @Environment(\.verticalSizeClass) private var verticalSizeClass
    @Environment(\.scenePhase) private var scenePhase

    @Binding var showPicker: Bool
    @Binding var showParams: Bool
    @Binding var showLibrary: Bool
    var isCovered = false
    /// The user message open in the in-place editor.
    @State private var editing: ChatMessage.ID?
    @State private var sessionReport: String?
    @State private var renaming = false
    @State private var newTitle = ""
    @Environment(\.chatStore) private var chatStore

    var body: some View {
        // Beside the list, not an overlay on it: over an empty list, that
        // never drew.
        ZStack {
            messageList
            if model.messages.isEmpty {
                // Gone where the keyboard leaves no room for it, rather than
                // pushing the input under the keyboard.
                ViewThatFits(in: .vertical) {
                    GreetingView(lineIndex: model.greetingLine)
                    Color.clear
                }
                .allowsHitTesting(false)
            }
        }
        // The chat dissolves under the bar and the input: a progressive blur,
        // strong at the screen's edge and easing off toward the chat, rather
        // than a backing with a line under it.
        .scrollEdgeEffectStyle(.soft, for: .vertical)
        // A bar, not an inset, so the scroll edge effect reaches under it.
        .safeAreaBar(edge: .bottom) {
            VStack(spacing: 8) {
                // A phone on its side has no room for them over the keyboard.
                if verticalSizeClass != .compact { HintPills() }
                InputBar(showParams: $showParams, onPickModel: openPicker,
                         opensOnLoad: !isCovered && !renaming && editing == nil)
            }
            .frame(maxWidth: Self.readableWidth)
        }
        .navigationTitle(model.session?.title ?? String(localized: "New chat"))
        .navigationBarTitleDisplayMode(.inline)
        // The menu on the left; new chat and the chat's own menu on the
        // right. The chat's title stays the window's, not the bar's.
        .toolbar {
            if let openSidebar {
                ToolbarItem(placement: .topBarLeading) {
                    Button { openSidebar() } label: {
                        if let symbol = openSidebar.systemImage {
                            Image(systemName: symbol)
                        } else {
                            Image(uiImage: MenuIcon.image)
                        }
                    }
                    .accessibilityLabel("Open navigation drawer")
                    .accessibilityIdentifier("menuButton")
                }
            }
            ToolbarItem(placement: .principal) {
                Color.clear
                    .frame(width: 1, height: 1)
                    .accessibilityHidden(true)
            }
            // One capsule: new chat and the chat's menu.
            ToolbarItemGroup(placement: .topBarTrailing) {
                Button("New chat", systemImage: "square.and.pencil") { model.newConversation() }
                    .keyboardShortcut("n", modifiers: .command)
                    .accessibilityIdentifier("newChatButton")
                Menu {
                    Button("New chat", systemImage: "square.and.pencil") { model.newConversation() }
                    if runtime.loaded != nil {
                        Button("Generation Parameters", systemImage: "slider.horizontal.3") { showParams = true }
                    }
                    if let session = model.session {
                        Section(session.title) {
                            Button("Rename", systemImage: "pencil") {
                                newTitle = session.title
                                renaming = true
                            }
                            Button("Delete", systemImage: "trash", role: .destructive) { deleteChat() }
                        }
                    }
                } label: {
                    Label("More options", systemImage: "ellipsis")
                }
                .accessibilityIdentifier("chatMenu")
            }
        }
        .alert("Rename chat", isPresented: $renaming) {
            TextField("Title", text: $newTitle)
            Button("Save") {
                if let id = model.session?.id { model.rename(id, title: newTitle) }
            }
            Button("Cancel", role: .cancel) {}
        }
        .onChange(of: model.isGenerating) { _, generating in
            if generating { editing = nil }
        }
        .onChange(of: model.session?.id) { editing = nil }
        .alert("Session Info", isPresented: Binding(
            get: { sessionReport != nil }, set: { if !$0 { sessionReport = nil } })) {
            Button("Close", role: .cancel) {}
        } message: {
            Text(sessionReport ?? "")
        }
        .alert("Something went wrong", isPresented: Binding(
            get: { model.errorMessage != nil }, set: { if !$0 { model.errorMessage = nil } })) {
            Button("OK", role: .cancel) {}
        } message: {
            Text(model.errorMessage ?? "")
        }
        .alert("Enable document Q&A", isPresented: Binding(
            get: { model.documentAwaitingEmbeddingModel != nil },
            set: { if !$0 { model.dismissEmbeddingModelPrompt() } })) {
            Button("Download") { model.confirmEmbeddingModelDownload() }
            Button("Cancel", role: .cancel) { model.dismissEmbeddingModelPrompt() }
        } message: {
            let embedding = ModelCatalog.embeddingModel
            Text("Answering questions about documents needs a small embedding model, \(embedding.name) (\(embedding.sizeLabel)), downloaded once and kept on your device.")
        }
        .alert("Enable voice dictation", isPresented: Binding(
            get: { dictation.needsModelDownload }, set: { dictation.needsModelDownload = $0 })) {
            Button("Download") { dictation.downloadModel() }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Speaking instead of typing needs a speech-recognition model, \(dictation.model.name) (\(dictation.model.sizeLabel)), downloaded once and kept on your device. It works offline, in 35 languages.")
        }
        .alert("Dictation", isPresented: Binding(
            get: { dictation.errorMessage != nil }, set: { if !$0 { dictation.errorMessage = nil } })) {
            Button("OK", role: .cancel) {}
        } message: {
            Text(dictation.errorMessage ?? "")
        }
        .onChange(of: scenePhase) { _, phase in
            if phase == .background {
                model.interruptForBackground()
                // iOS silences the microphone of a background app.
                dictation.onMicReleased()
                AppServices.releaseAuxiliaryModels(rag: model.rag)
            }
        }
    }

    private var messageList: some View {
        MessageList(editing: editing) { message in
            let isLast = message.id == model.messages.last?.id
            MessageView(message: message,
                        isStreaming: model.isGenerating && isLast,
                        actions: actions(for: message, isLast: isLast),
                        isEditing: editing == message.id,
                        onEditEnded: { text in
                            editing = nil
                            if let text { model.edit(message, text: text) }
                        })
                .equatable()
        }
        // A list of its own per chat, which opens at its end: one opened in
        // the last chat's took over where that was scrolled to, which could
        // point where nothing was drawn.
        .id(model.session?.id)
        .scrollDismissesKeyboard(.interactively)
        // A tap on the chat closes the keyboard; buttons and links in the
        // messages take their taps first. Not while a message is being
        // edited: its field is in the chat.
        .onTapGesture {
            if editing == nil { UIApplication.shared.dismissKeyboard() }
        }
    }

    /// Edit and regenerate run the model; branching only needs a saved chat
    /// to copy. Nothing changes a chat while a reply is being written.
    private func actions(for message: ChatMessage, isLast: Bool) -> MessageActions {
        let idle = !model.isGenerating
        let ready = idle && runtime.loaded != nil
        var actions = MessageActions()
        switch message.role {
        case .user:
            if ready { actions.onEdit = { editing = message.id } }
        case .assistant:
            if ready && isLast {
                actions.onContinue = { model.continueReply() }
                actions.onRegenerate = { model.regenerate(message) }
            }
            if idle && model.session != nil {
                actions.onBranch = { model.branch(from: message) }
            }
            if model.hasEngineSession {
                actions.onSessionInfo = { Task { sessionReport = await model.sessionReport() } }
            }
        }
        return actions
    }

    /// As the sidebar's Delete: the chat, its images and its documents' files.
    private func deleteChat() {
        guard let id = model.session?.id else { return }
        model.newConversation()
        let images = (try? chatStore?.deleteSession(id)) ?? []
        ChatImageStore.delete(images)
        model.rag.sweepOrphanFiles()
    }

    private func openPicker() {
        // The card sits over the chat, not above the keyboard.
        UIApplication.shared.dismissKeyboard()
        if store.downloaded.isEmpty {
            showLibrary = true
        } else {
            withAnimation(.snappy(duration: 0.25)) { showPicker = true }
        }
    }
}

/// The chat's messages, opening at the end. Made anew for each chat, so its
/// scroll position starts there.
private struct MessageList<Row: View>: View {
    @Environment(ConversationModel.self) private var model
    /// The user message open in the in-place editor, scrolled to the middle.
    let editing: ChatMessage.ID?
    @ViewBuilder var row: (ChatMessage) -> Row

    /// Where the chat is scrolled: the message at the top while scrolled up,
    /// which then stays put as rows above it are measured. Scrolled to the
    /// end by the last message: to the bottom edge, it overshoots by the
    /// input's inset.
    @State private var position = ScrollPosition(idType: ChatMessage.ID.self)
    /// Whether the end of the conversation is on screen: streaming keeps it
    /// there, and scrolling up offers a way back instead.
    @State private var atBottom = true
    /// A finger is on the chat or it coasts from one: it goes where that
    /// takes it, and where it ends up decides whether the end is followed.
    @State private var touching = false
    @State private var tracking = Tracking()

    /// Outside SwiftUI's state: these change with every frame of a scroll,
    /// and nothing drawn depends on them.
    private final class Tracking {
        /// The top of what is on screen.
        var top: CGFloat = 0
        /// Stay at the end as it moves. A fast reply outruns any check of
        /// how far the end is, so only a drag away turns this off.
        var following = true
    }

    /// How many of the latest messages are drawn; more join on the way up.
    @State private var shown = Self.page

    private static var page: Int { 30 }
    /// How far from the top the next page starts being drawn.
    private static var pageMargin: CGFloat { 1000 }
    /// How far from the end still counts as at it.
    private static var endSlack: CGFloat { 40 }

    /// What the chat reacts to as it scrolls or its frame changes.
    private struct Extent: Equatable {
        var top: CGFloat
        var fromEnd: CGFloat
        var contentHeight: CGFloat
        var visibleHeight: CGFloat
        var visibleWidth: CGFloat
    }

    var body: some View {
        ScrollView {
            // Not lazy: a lazy stack estimates the rows it hasn't drawn, and
            // redoes that when one changes height, which moves the chat. The
            // cost stays down by drawing the latest messages only.
            VStack(alignment: .leading, spacing: 16) {
                ForEach(model.messages.suffix(shown)) { message in
                    row(message)
                        .id(message.id)
                }
            }
            .scrollTargetLayout()
            .padding()
            .frame(maxWidth: ConversationView.readableWidth)
            .frame(maxWidth: .infinity)
            // At the end, the chat keeps the last message in place, so a
            // section opening in it would push the text above it up.
            .environment(\.holdScroll, HoldScrollAction { [tracking] in
                // Scrolled up, the chat already keeps the message at the top
                // in place.
                guard tracking.following else { return }
                tracking.following = false
                position.scrollTo(y: tracking.top)
            })
        }
        .scrollPosition($position)
        .defaultScrollAnchor(.bottom, for: .initialOffset)
        // A short chat sits at the bottom, by the input.
        .defaultScrollAnchor(.bottom, for: .alignment)
        // Content growing keeps what is on screen in place; following the
        // end is up to the chat.
        .defaultScrollAnchor(.top, for: .sizeChanges)
        .onScrollGeometryChange(for: Extent.self, of: Self.extent, action: scrolled)
        .onScrollPhaseChange { _, phase in touching = phase == .interacting || phase == .decelerating }
        .onChange(of: editing) { _, id in
            if let id { withAnimation { position.scrollTo(id: id, anchor: .center) } }
        }
        // A reply starting (send, edit, regenerate) brings the end into view.
        .onChange(of: model.messages.last?.id) {
            if model.isGenerating { scrollToEnd() }
        }
        .overlay(alignment: .bottomTrailing) {
            Group {
                if !atBottom && !model.messages.isEmpty {
                    Button(action: scrollToEnd) {
                        Label("Jump to bottom", systemImage: "arrow.down")
                            .labelStyle(.iconOnly)
                            .font(.headline)
                            .foregroundStyle(.tint)
                            // 44 points with the style's padding.
                            .frame(width: 30, height: 30)
                    }
                    // The glass button style, not an interactive glass effect:
                    // with that, on iOS 26 a tap here never reached the button.
                    .buttonStyle(.glass)
                    .buttonBorderShape(.circle)
                    .padding()
                    .transition(.opacity.combined(with: .scale))
                    .accessibilityIdentifier("jumpToBottom")
                }
            }
            // On the button alone: around the list, it would animate whatever
            // else changes as the end goes out of view.
            .animation(.easeInOut(duration: 0.2), value: atBottom)
        }
    }

    /// Once there, again: the way down was worked out from the estimated
    /// heights of rows not drawn yet, and the last ones are measured now.
    private func scrollToEnd() {
        guard let last = model.messages.last?.id else { return }
        tracking.following = true
        withAnimation {
            position.scrollTo(id: last, anchor: .bottom)
        } completion: {
            position.scrollTo(id: last, anchor: .bottom)
        }
    }

    private static func extent(_ geometry: ScrollGeometry) -> Extent {
        // The container is the part between the bars; the offset counts from
        // under the top one.
        let top = geometry.contentOffset.y + geometry.contentInsets.top
        let visibleEnd = top + geometry.containerSize.height
        return Extent(top: top, fromEnd: geometry.contentSize.height - visibleEnd,
                      contentHeight: geometry.contentSize.height, visibleHeight: geometry.containerSize.height,
                      visibleWidth: geometry.containerSize.width)
    }

    private func scrolled(from old: Extent, to new: Extent) {
        tracking.top = new.top
        if touching {
            tracking.following = new.fromEnd <= Self.endSlack
            if new.top < Self.pageMargin && shown < model.messages.count { shown += Self.page }
        }
        // At the end, it stays there as the reply streams in, as the
        // keyboard or a taller input takes room, and as the chat gets wider
        // or narrower (the sidebar shown or hidden, the Duo folded or
        // opened), which rewraps every message.
        let resized = new.visibleHeight != old.visibleHeight
            || new.visibleWidth != old.visibleWidth
            || (model.isGenerating && new.contentHeight != old.contentHeight)
        if resized && tracking.following && !touching, let last = model.messages.last?.id {
            position.scrollTo(id: last, anchor: .bottom)
            atBottom = true
        } else {
            atBottom = new.fromEnd <= Self.endSlack
        }
    }
}

/// Keeps the chat where it is scrolled to: called by a message just before
/// it opens or closes a section, so the section grows down from under the
/// finger.
struct HoldScrollAction {
    let action: () -> Void
    func callAsFunction() { action() }
}

extension EnvironmentValues {
    @Entry var holdScroll: HoldScrollAction?
}

/// The model in the message field: its name and, while it loads, how far in a
/// lighter tone; a tap opens the picker (Android: ModelChip).
private struct ModelChip: View {
    @Environment(ModelRuntime.self) private var runtime
    @Environment(ModelStore.self) private var store
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 4) {
                Text(title)
                    .fontWeight(.semibold)
                    .lineLimit(1)
                    // The progress gives way before the name.
                    .layoutPriority(1)
                if let subtitle {
                    Text(verbatim: subtitle)
                        .foregroundStyle(.secondary)
                        .monospacedDigit()
                        .contentTransition(.numericText())
                        .lineLimit(1)
                }
            }
            .font(.subheadline)
            .padding(.horizontal, 6)
            .frame(minHeight: 44)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("modelPickerButton")
    }

    private var title: String {
        switch runtime.phase {
        case .loading(let filename, _):
            return store.downloaded.first { $0.filename == filename }?.name ?? filename
        default:
            return runtime.loaded?.descriptor.name ?? String(localized: "Choose a model")
        }
    }

    private var subtitle: String? {
        if case .loading(_, let progress) = runtime.phase {
            return progress > 0 ? progress.formatted(.percent.precision(.fractionLength(0)))
                                : String(localized: "Loading…")
        }
        return nil
    }
}

/// The sidebar button: two lines, the lower one shorter (Android:
/// ChatIcons.Menu). A template image, so the bar tints it like a symbol.
private enum MenuIcon {
    static let image: UIImage = {
        let size = CGSize(width: 20, height: 20)
        let image = UIGraphicsImageRenderer(size: size).image { _ in
            let path = UIBezierPath()
            path.move(to: CGPoint(x: 2, y: 7))
            path.addLine(to: CGPoint(x: 18, y: 7))
            path.move(to: CGPoint(x: 2, y: 13))
            path.addLine(to: CGPoint(x: 12, y: 13))
            path.lineWidth = 2
            path.lineCapStyle = .round
            UIColor.black.setStroke()
            path.stroke()
        }
        return image.withRenderingMode(.alwaysTemplate)
    }()
}

/// Model loading as light around the message field: a glow whose colors travel
/// around it, and a bright line, clockwise from the top, as far as the load has
/// come (Android: loadingGlow).
private struct LoadingGlow: View {
    @Environment(ModelRuntime.self) private var runtime
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    /// The field's corners; `.infinity` for a capsule.
    var cornerRadius: CGFloat

    var body: some View {
        ZStack {
            if case .loading(_, let progress) = runtime.phase {
                TimelineView(.animation(minimumInterval: 1 / 30, paused: reduceMotion)) { context in
                    let turn = reduceMotion ? 0 : context.date.timeIntervalSinceReferenceDate
                        .truncatingRemainder(dividingBy: 3.2) / 3.2
                    GeometryReader { geometry in
                        light(progress: progress,
                              colors: Self.colors(turn: turn, flatness: geometry.size.height / geometry.size.width))
                    }
                }
                .transition(.opacity)
            }
        }
        .animation(.easeOut(duration: 0.5), value: isLoading)
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }

    private var isLoading: Bool {
        if case .loading = runtime.phase { return true }
        return false
    }

    private func light(progress: Double, colors: AngularGradient) -> some View {
        ZStack {
            line(to: 1, colors, width: 9).blur(radius: 9).opacity(0.6)
            line(to: progress, colors, width: 5).blur(radius: 4).opacity(0.7)
            line(to: 1, colors, width: 2.5).opacity(0.3)
            line(to: progress, colors, width: 2.5)
        }
    }

    private func line(to end: Double, _ colors: AngularGradient, width: CGFloat) -> some View {
        Outline(cornerRadius: cornerRadius)
            .trim(from: 0, to: end)
            .stroke(colors, style: StrokeStyle(lineWidth: width, lineCap: .round))
            .padding(1.25)
            .animation(.linear(duration: 0.2), value: end)
    }

    /// Blue, violet, pink, orange and teal.
    private static let palette: [SIMD3<Double>] = [
        [0.10, 0.55, 1.00], [0.56, 0.36, 1.00], [1.00, 0.31, 0.64], [1.00, 0.60, 0.24], [0.18, 0.81, 0.77],
    ]

    /// The palette around the field, turned by `turn` of a full circle. The
    /// turn happens on a circle flattened to the field's shape, so the colors
    /// keep their pace along the long sides.
    private static func colors(turn: Double, flatness: Double) -> AngularGradient {
        let steps = 48
        let stops = (0...steps).map { step in
            let angle = Double(step) / Double(steps)
            let place = (angle - turn + 1).truncatingRemainder(dividingBy: 1) * Double(palette.count)
            let index = Int(place) % palette.count
            let color = palette[index]
                + (palette[(index + 1) % palette.count] - palette[index]) * (place - place.rounded(.down))
            var flat = atan2(sin(angle * 2 * .pi) * flatness, cos(angle * 2 * .pi)) / (2 * .pi)
            if flat < 0 { flat += 1 }
            return Gradient.Stop(color: Color(red: color.x, green: color.y, blue: color.z),
                                 location: step == steps ? 1 : flat)
        }
        return AngularGradient(stops: stops, center: .center)
    }

    /// A rounded rectangle whose path starts at the middle of the top.
    private struct Outline: Shape {
        var cornerRadius: CGFloat

        func path(in rect: CGRect) -> Path {
            let r = min(cornerRadius, rect.width / 2, rect.height / 2)
            var path = Path()
            path.move(to: CGPoint(x: rect.midX, y: rect.minY))
            path.addArc(tangent1End: CGPoint(x: rect.maxX, y: rect.minY),
                        tangent2End: CGPoint(x: rect.maxX, y: rect.midY), radius: r)
            path.addArc(tangent1End: CGPoint(x: rect.maxX, y: rect.maxY),
                        tangent2End: CGPoint(x: rect.midX, y: rect.maxY), radius: r)
            path.addArc(tangent1End: CGPoint(x: rect.minX, y: rect.maxY),
                        tangent2End: CGPoint(x: rect.minX, y: rect.midY), radius: r)
            path.addArc(tangent1End: CGPoint(x: rect.minX, y: rect.minY),
                        tangent2End: CGPoint(x: rect.midX, y: rect.minY), radius: r)
            path.closeSubpath()
            return path
        }
    }
}

/// The input: one line of glass with attach and dictation while idle;
/// focused (or holding text) it grows into a multi-line editor with the
/// thinking toggle and send. Swiping it up opens the generation parameters,
/// as on Android. Dictation writes into the draft whether or not the field
/// has focus.
struct InputBar: View {
    @Environment(ConversationModel.self) private var model
    @Environment(ModelRuntime.self) private var runtime
    @Environment(DictationController.self) private var dictation
    @Binding var showParams: Bool
    /// Opens the model picker.
    var onPickModel: () -> Void = {}
    /// Open the keyboard when a model finishes loading; not while something
    /// else is over the chat or has the keyboard.
    var opensOnLoad = true
    @FocusState private var focused: Bool
    /// Set by a tap on the collapsed bar until the editor takes focus.
    @State private var expanding = false
    /// The text before dictation began; recognized words are written on top
    /// of it, so rewriting never compounds. Nil while dictation isn't writing.
    @State private var dictationBase: String?
    /// What dictation last wrote, to tell the user's own edits apart.
    @State private var dictationWritten: String?

    private var expanded: Bool {
        expanding || focused || !model.draft.isEmpty || model.pendingImage != nil
    }

    var body: some View {
        VStack(spacing: 8) {
            if !model.documents.isEmpty {
                DocumentChipsRow()
            }
            Group {
                if expanded { editor } else { collapsed }
            }
            .simultaneousGesture(
                DragGesture(minimumDistance: 24).onEnded { value in
                    if value.translation.height < -40, abs(value.translation.width) < 60, runtime.loaded != nil {
                        showParams = true
                    }
                })
        }
        .padding(.horizontal, 12)
        .padding(.bottom, 8)
        .animation(.snappy(duration: 0.25), value: expanded)
        .onChange(of: focused) { _, now in
            if now { expanding = false }
        }
        .onChange(of: runtime.loaded?.descriptor.filename) { _, loaded in
            guard loaded != nil, opensOnLoad, !focused else { return }
            // The editor takes focus as it appears, or now if it is there.
            if expanded { focused = true } else { expanding = true }
        }
        .onChange(of: dictation.state) { _, state in
            guard case .listening(let text) = state else { return }
            let base = dictationBase ?? model.draft
            dictationBase = base
            writeDictation(Self.join(base, text))
        }
        .onChange(of: dictation.transcript) { _, transcript in
            guard let transcript else { return }
            // The final text replaces what was written live; an empty one
            // (nothing heard) restores the base.
            writeDictation(Self.join(dictationBase ?? model.draft, transcript))
            dictationBase = nil
            dictation.consumeTranscript()
        }
        .onChange(of: model.draft) { _, draft in
            // The field is the user's again the moment they change it (or
            // send it): dictation stops rather than overwrite their edit.
            if dictationBase != nil, draft != dictationWritten {
                dictationBase = nil
                dictation.abandon()
            }
        }
    }

    /// One line: attach, a tap target that opens the editor, and the mic.
    private var collapsed: some View {
        HStack(spacing: 2) {
            attach
            if runtime.loaded == nil {
                // Nothing to send to yet: the field offers the picker, or
                // shows the model loading.
                Button(action: onPickModel) {
                    ModelStatusText()
                        .frame(maxWidth: .infinity, minHeight: 44)
                        .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .accessibilityIdentifier("modelPickerButton")
            } else {
                Button {
                    expanding = true
                } label: {
                    Text("Message")
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                        .padding(.leading, 4)
                        .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
                        .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .accessibilityIdentifier("messageField")
                // The hint gives way before the name.
                ModelChip(action: onPickModel)
                    .layoutPriority(1)
                    .disabled(model.isGenerating)
            }
            mic
            if model.isGenerating { stop }
        }
        .padding(4)
        .glassEffect(.regular.interactive(), in: .capsule)
        .overlay { LoadingGlow(cornerRadius: .infinity) }
    }

    /// The text on top, the controls in a row under it.
    private var editor: some View {
        @Bindable var model = model
        return VStack(alignment: .leading, spacing: 6) {
            if let image = model.pendingImage {
                PendingImagePreview(path: image)
                    .padding([.top, .horizontal], 10)
            }
            TextField("Message", text: $model.draft, axis: .vertical)
                .lineLimit(1...8)
                .focused($focused)
                .accessibilityIdentifier("messageField")
                .padding(.horizontal, 14)
                .padding(.top, 12)
                .onSubmit { if model.canSend { model.send() } }
                .task { if expanding { focused = true } }
            HStack(spacing: 2) {
                attach
                ModelChip(action: onPickModel)
                    .disabled(model.isGenerating)
                if runtime.loaded?.descriptor.offersThinkingToggle == true {
                    ThinkingChip(isOn: model.thinkingEnabled) { model.thinkingEnabled.toggle() }
                        .disabled(model.isGenerating)
                }
                Spacer()
                mic
                if model.isGenerating {
                    stop
                } else if model.canSend {
                    send
                }
            }
            .padding(.horizontal, 4)
            .padding(.bottom, 4)
        }
        .glassEffect(.regular, in: .rect(cornerRadius: 24))
        .overlay { LoadingGlow(cornerRadius: 24) }
    }

    private var attach: some View {
        AttachmentMenu(allowsImages: runtime.loaded?.supportsVision == true)
            // In the text colour, like the mic.
            .tint(.primary)
            .disabled(runtime.loaded == nil || model.isGenerating)
    }

    /// Waits for a model, like attach; while on it can always be stopped.
    private var mic: some View {
        MicButton(enabled: (runtime.loaded != nil || dictation.micOn) && !model.isGenerating)
    }

    private var send: some View {
        Button {
            model.send()
        } label: {
            Image(systemName: "arrow.up")
                .font(.body.weight(.semibold))
                .foregroundStyle(.white)
                .frame(width: 36, height: 36)
                .background(Circle().fill(.tint))
                .frame(width: 44, height: 44)
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .disabled(!model.canSend)
        .accessibilityLabel("Send")
        .accessibilityIdentifier("sendButton")
        .keyboardShortcut(.return, modifiers: .command)
    }

    private var stop: some View {
        Button {
            model.stop()
        } label: {
            Image(systemName: "stop.fill")
                .font(.footnote)
                .foregroundStyle(Color(.systemBackground))
                .frame(width: 36, height: 36)
                // A plain colour: the glass would dull `.primary` to grey.
                .background(Circle().fill(Color(.label)))
                .frame(width: 44, height: 44)
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Stop")
        .accessibilityIdentifier("stopButton")
        .keyboardShortcut(".", modifiers: .command)
    }

    private func writeDictation(_ text: String) {
        dictationWritten = text
        model.draft = text
    }

    static func join(_ base: String, _ text: String) -> String {
        if text.isEmpty { return base }
        if base.isEmpty || base.last?.isWhitespace == true { return base + text }
        return base + " " + text
    }
}

/// The collapsed field's text while no model is ready: the one loading and
/// how far, or an offer to choose one (Android: the same in UserInput).
private struct ModelStatusText: View {
    @Environment(ModelRuntime.self) private var runtime
    @Environment(ModelStore.self) private var store

    var body: some View {
        HStack(spacing: 4) {
            if case .loading(let filename, let progress) = runtime.phase {
                Text(verbatim: store.downloaded.first { $0.filename == filename }?.name ?? filename)
                    .lineLimit(1)
                Text(verbatim: progress > 0 ? progress.formatted(.percent.precision(.fractionLength(0)))
                                            : String(localized: "Loading…"))
                    .monospacedDigit()
                    .contentTransition(.numericText())
            } else {
                Text("Choose a model")
                Image(systemName: "chevron.down")
                    .font(.footnote.weight(.semibold))
            }
        }
        .foregroundStyle(.secondary)
    }
}

/// The thinking switch as a pill beside the attach button (Android:
/// ThinkingChip): tinted while on, an outline while off.
private struct ThinkingChip: View {
    var isOn: Bool
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            Label("Thinking", systemImage: isOn ? "lightbulb.fill" : "lightbulb")
                .font(.subheadline.weight(.medium))
                // Whole; the model's name gives way.
                .lineLimit(1)
                .fixedSize()
                .foregroundStyle(isOn ? AnyShapeStyle(.tint) : AnyShapeStyle(.secondary))
                .padding(.horizontal, 12)
                .frame(height: 32)
                .background {
                    if isOn {
                        Capsule().fill(.tint.opacity(0.15))
                    } else {
                        Capsule().strokeBorder(.quaternary)
                    }
                }
                .frame(minHeight: 44)
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(isOn ? "Thinking on" : "Thinking off")
        .accessibilityIdentifier("thinkingToggle")
    }
}

/// One-tap offers above the text field (Android: the model-hint pills): the
/// model a reopened chat used, and the image module a loaded vision model is
/// missing. Plus a note when the device is running hot.
private struct HintPills: View {
    @Environment(ConversationModel.self) private var model
    @Environment(ModelRuntime.self) private var runtime
    @Environment(ModelStore.self) private var store
    @Environment(DownloadManager.self) private var downloads
    @State private var thermal = ProcessInfo.processInfo.thermalState
    @State private var dismissedVisionHint: String?

    var body: some View {
        VStack(spacing: 8) {
            if let notice = model.notice {
                Text(verbatim: notice)
                    .font(.subheadline.weight(.medium))
                    .padding(.horizontal, 14)
                    .padding(.vertical, 8)
                    .background(.regularMaterial, in: Capsule())
                    .transition(.opacity.combined(with: .move(edge: .bottom)))
                    .task(id: notice) {
                        try? await Task.sleep(for: .seconds(3))
                        if !Task.isCancelled { model.notice = nil }
                    }
            }
            if thermal == .serious || thermal == .critical {
                Label("Your device is hot, so replies may be slower.", systemImage: "thermometer.high")
                    .font(.footnote)
                    .foregroundStyle(.orange)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 6)
                    .background(.regularMaterial, in: Capsule())
            }
            if let hint = model.sessionModelHint {
                pill("Previously used: \(hint.name)", systemImage: "sparkles") {
                    Task { await model.select(model: hint) }
                }
                .task(id: hint.filename) {
                    try? await Task.sleep(for: .seconds(3))
                    if model.sessionModelHint?.filename == hint.filename { model.sessionModelHint = nil }
                }
            } else if let missing = missingVisionModule {
                pill("Add image support · Download", systemImage: "arrow.down.circle") {
                    if let catalog = missing.catalog { downloads.download(catalog, includeProjector: true) }
                    dismissedVisionHint = missing.filename
                }
            }
        }
        .animation(.easeInOut(duration: 0.2), value: model.sessionModelHint?.filename)
        .animation(.easeInOut(duration: 0.2), value: model.notice)
        .onReceive(NotificationCenter.default.publisher(for: ProcessInfo.thermalStateDidChangeNotification)) { _ in
            thermal = ProcessInfo.processInfo.thermalState
        }
    }

    /// The loaded catalog model, when its image module can be downloaded.
    private var missingVisionModule: ModelDescriptor? {
        guard let loaded = runtime.loaded?.descriptor, loaded.needsVisionModule,
              loaded.catalog?.mmprojURL != nil, dismissedVisionHint != loaded.filename,
              let projector = loaded.mmprojFilename, !downloads.isDownloading(projector) else { return nil }
        return loaded
    }

    private func pill(_ title: LocalizedStringKey, systemImage: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Label(title, systemImage: systemImage)
                .font(.subheadline.weight(.medium))
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .background(.regularMaterial, in: Capsule())
                .overlay(Capsule().stroke(.quaternary))
        }
        .buttonStyle(.plain)
        .foregroundStyle(.tint)
        .transition(.opacity.combined(with: .move(edge: .bottom)))
    }
}
