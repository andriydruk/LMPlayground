import SwiftUI

/// The sidebar (Android: SessionListDrawer): models on top, then the pinned
/// and the other saved conversations under small headings, one line each,
/// and New chat and Settings floating at the bottom. The same in the iPhone drawer and the
/// iPad split view.
struct SessionsView: View {
    enum Style { case drawer, sidebar }

    @Environment(ConversationModel.self) private var conversation
    @Environment(\.chatStore) private var chatStore
    var style: Style = .sidebar
    @Binding var showSettings: Bool
    /// Opens the model library.
    var onModels: () -> Void = {}
    /// Called once a chat is opened (or a new one started); the drawer closes.
    var onOpen: () -> Void = {}

    @State private var sessions: [ChatSession] = []
    @State private var renaming: ChatSession?
    @State private var newTitle = ""
    /// The floating buttons', which grows with the text size.
    @State private var buttonsHeight: CGFloat = 60
    /// The safe area at the drawer's trailing side.
    @State private var trailingInset: CGFloat = 0
    @Environment(\.verticalSizeClass) private var verticalSizeClass

    var body: some View {
        VStack(spacing: 0) {
            if style == .drawer { actions }
            list
        }
        // In the drawer the rows stop short of the trailing edge: the chat
        // beside them takes the taps that close it. The buttons span it all.
        .frame(maxWidth: style == .drawer ? 340 : .infinity)
        .padding(.trailing, style == .drawer ? 64 : 0)
        .frame(maxWidth: .infinity, alignment: .leading)
        .toolbar {
            // Beside the chat, on the line of the button that hides the
            // sidebar.
            if style == .sidebar {
                ToolbarItem(placement: .topBarLeading) {
                    // In a stack: the bar shows the icon alone for a bare button.
                    HStack(spacing: 0) { modelsButton }
                        .fixedSize()
                }
                .sharedBackgroundVisibility(.hidden)
            }
        }
        // Floating over the end of the list, which scrolls under them.
        .overlay(alignment: .bottom) { bottomButtons }
        .alert("Rename chat", isPresented: Binding(get: { renaming != nil }, set: { if !$0 { renaming = nil } })) {
            TextField("Title", text: $newTitle)
            Button("Save") {
                if let chat = renaming { conversation.rename(chat.id, title: newTitle) }
            }
            Button("Cancel", role: .cancel) {}
        }
        .task {
            guard let chatStore else { return }
            do {
                for try await value in chatStore.observeSessions() { sessions = value }
            } catch {}
        }
    }

    /// The model library, above the chats in the drawer.
    private var actions: some View {
        modelsButton
            .padding(.horizontal, 10)
            .padding(.top, 16)
    }

    private var modelsButton: some View {
        SidebarAction(title: "Models", systemImage: "square.grid.2x2", action: onModels)
            .accessibilityIdentifier("sidebarModels")
    }

    private var list: some View {
        let pinned = sessions.filter(\.pinned)
        let others = sessions.filter { !$0.pinned }
        return List {
            if !pinned.isEmpty {
                header("Pinned")
                ForEach(pinned) { chat in row(chat) }
            }
            if !others.isEmpty {
                header("Chats")
                ForEach(others) { chat in row(chat) }
            }
        }
        .listStyle(.plain)
        .scrollContentBackground(.hidden)
        .scrollIndicators(.hidden)
        .environment(\.defaultMinListRowHeight, 44)
        // The last chats can scroll up clear of the floating buttons, and
        // fade out as they pass under them.
        .contentMargins(.bottom, buttonsHeight + 24, for: .scrollContent)
        .mask {
            VStack(spacing: 0) {
                Color.black
                LinearGradient(colors: [.black, .black.opacity(0)], startPoint: .top, endPoint: .bottom)
                    .frame(height: buttonsHeight + 30)
            }
        }
        .overlay {
            if sessions.isEmpty {
                ContentUnavailableView("No chats yet", systemImage: "bubble.left.and.bubble.right",
                                       description: Text("Your chats are saved here."))
            }
        }
    }

    private func header(_ title: LocalizedStringKey) -> some View {
        Text(title)
            .font(.subheadline.weight(.semibold))
            .listRowSeparator(.hidden)
            .listRowBackground(Color.clear)
            .listRowInsets(EdgeInsets(top: 22, leading: 22, bottom: 4, trailing: 16))
            .accessibilityAddTraits(.isHeader)
    }

    private func row(_ chat: ChatSession) -> some View {
        let selected = conversation.session?.id == chat.id
        return Button {
            if !selected { conversation.open(chat) }
            onOpen()
        } label: {
            Text(chat.title)
                .font(.callout)
                .lineLimit(1)
                .frame(maxWidth: .infinity, alignment: .leading)
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .listRowSeparator(.hidden)
        .listRowInsets(EdgeInsets(top: 0, leading: 22, bottom: 0, trailing: 16))
        // Beside the chat, the open one is marked; the drawer covers the chat
        // and closes on a choice.
        .listRowBackground(
            RoundedRectangle(cornerRadius: 12)
                .fill(Color.primary.opacity(selected && style != .drawer ? 0.1 : 0))
                .padding(.horizontal, 10))
        .accessibilityAddTraits(selected ? .isSelected : [])
        // A long press, as on Android; horizontal drags close the drawer.
        .contextMenu {
            Button(chat.pinned ? "Unpin" : "Pin", systemImage: chat.pinned ? "pin.slash" : "pin") {
                try? chatStore?.pinSession(chat.id, pinned: !chat.pinned)
            }
            Button("Rename", systemImage: "pencil") {
                newTitle = chat.title
                renaming = chat
            }
            Button("Delete", systemImage: "trash", role: .destructive) { delete(chat) }
        }
    }

    /// New chat, in the accent colour, and Settings, floating at the bottom:
    /// as tall as the message field beside them and on its line (see InputBar).
    private var bottomButtons: some View {
        HStack {
            Button {
                conversation.newConversation()
                onOpen()
            } label: {
                Label("New chat", systemImage: "square.and.pencil")
                    .font(.headline)
                    .padding(.horizontal, 4)
                    .frame(minHeight: 38)
            }
            .buttonStyle(.glassProminent)
            .tint(Color(red: 0.1, green: 0.55, blue: 1))
            .accessibilityIdentifier("sidebarNewChat")
            Spacer()
            Button {
                showSettings = true
            } label: {
                Image(systemName: "gearshape")
                    .font(.title3)
                    .frame(minWidth: 38, minHeight: 38)
            }
            .buttonStyle(.glass)
            .buttonBorderShape(.circle)
            .keyboardShortcut(",", modifiers: .command)
            .accessibilityLabel("Settings")
            .accessibilityIdentifier("settingsButton")
            .offset(x: settingsOffset)
        }
        .padding(.horizontal, 12)
        .padding(.bottom, 8)
        .onGeometryChange(for: CGFloat.self, of: \.size.height) { buttonsHeight = $0 }
        .onGeometryChange(for: CGFloat.self, of: \.safeAreaInsets.trailing) { trailingInset = $0 }
    }

    /// Moves Settings into the folded iPhone Duo's side column, in line with
    /// the system's buttons there, whose middle is 48 points from the edge.
    /// Not with the phone on its side: the camera can be at the bottom there.
    private var settingsOffset: CGFloat {
        guard style == .drawer, verticalSizeClass == .regular, trailingInset > 0 else { return 0 }
        // From the 12 points of padding and half the button's 52.
        return trailingInset + 12 + 26 - 48
    }

    private func delete(_ chat: ChatSession) {
        if conversation.session?.id == chat.id { conversation.newConversation() }
        let images = (try? chatStore?.deleteSession(chat.id)) ?? []
        ChatImageStore.delete(images)
        // Its documents' rows went with it; drop their file copies.
        conversation.rag.sweepOrphanFiles()
    }
}

/// A destination above the chats: an icon and a label, full width.
private struct SidebarAction: View {
    let title: LocalizedStringKey
    let systemImage: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 14) {
                Image(systemName: systemImage)
                    .font(.title3)
                    .frame(width: 28)
                Text(title)
                    .font(.title3)
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 12)
            .frame(minHeight: 48)
            .contentShape(.rect)
        }
        .buttonStyle(SidebarRowStyle())
    }
}

/// A sidebar row: highlighted with a pill while pressed.
private struct SidebarRowStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .foregroundStyle(.primary)
            .background(
                Capsule()
                    .fill(Color.primary.opacity(configuration.isPressed ? 0.1 : 0))
            )
    }
}
