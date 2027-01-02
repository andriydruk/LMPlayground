import SwiftUI

/// Sessions sidebar and the conversation. On the iPhone, and on the iPhone Duo
/// folded or upright, the sidebar is a drawer behind the menu button; on the
/// iPad both show. On the open iPhone Duo held on its side, bent like a book,
/// the two split at the fold, half and half; opened flat, the sidebar narrows
/// back to a phone's width.
struct RootView: View {
    @Environment(ModelRuntime.self) private var runtime
    @State private var showCrash = false
    @State private var showSettings = false
    @State private var showLibrary = false
    @State private var drawerOpen = false
    @State private var debugScreen: DebugScreen?
    @Environment(\.horizontalSizeClass) private var sizeClass
    @State private var hinge = HingePosture.none
    @State private var splitFrame = SplitFrame()

    /// The chat area's size and the safe area around it, which together span
    /// the window.
    private struct SplitFrame: Equatable {
        var size: CGSize = .zero
        var insets = EdgeInsets()
    }

    /// Launched for an automated Engine Lab run (`-labAutorun` / `-labDownload`).
    private static let labLaunch = UserDefaults.standard.bool(forKey: "labAutorun")
        || UserDefaults.standard.string(forKey: "labDownload") != nil

    var body: some View {
        Group {
            if UserDefaults.standard.string(forKey: "labChat") != nil {
                NavigationStack { ChatSelfTestView() }
            } else if Self.labLaunch {
                NavigationStack { EngineLabView() }
            } else {
                ZStack {
                    if sizeClass == .compact || isUpright {
                        SideDrawer(isOpen: $drawerOpen) {
                            SessionsView(style: .drawer, showSettings: $showSettings, onModels: { showLibrary = true },
                                         onOpen: { withAnimation(.snappy(duration: 0.3)) { drawerOpen = false } })
                        } content: {
                            ChatScreen(isCovered: drawerOpen || showSettings || showLibrary)
                                .environment(\.openSidebar, OpenSidebarAction { withAnimation(.snappy(duration: 0.3)) { drawerOpen = true } })
                        }
                    } else if let width = sidebarWidthOnSide {
                        FoldSplit(sidebarWidth: width) {
                            SessionsView(showSettings: $showSettings, onModels: { showLibrary = true })
                        } content: {
                            ChatScreen(isCovered: showSettings || showLibrary)
                        }
                    } else {
                        NavigationSplitView {
                            SessionsView(showSettings: $showSettings, onModels: { showLibrary = true })
                                // About a phone's width: the rest goes to the chat.
                                .navigationSplitViewColumnWidth(min: 280, ideal: 320, max: 400)
                        } detail: {
                            ChatScreen(isCovered: showSettings || showLibrary)
                        }
                    }
                }
                .onGeometryChange(for: SplitFrame.self) { proxy in
                    SplitFrame(size: proxy.size, insets: proxy.safeAreaInsets)
                } action: { splitFrame = $0 }
                .background(HingeReader(posture: $hinge))
            }
        }
        .sheet(isPresented: $showSettings) {
            SettingsView()
        }
        .sheet(isPresented: $showLibrary) {
            NavigationStack {
                ModelLibraryView()
                    .toolbar { Button("Done") { showLibrary = false } }
            }
        }
        .sheet(item: $debugScreen) { screen in
            NavigationStack { screen.view }
        }
        #if DEBUG
        .task { await openDebugRoute() }
        #endif
        .onAppear {
            AppSettings.applyAppearance()
            showCrash = runtime.crashFromLastLaunch != nil
        }
        .alert("A model crashed the app", isPresented: $showCrash) {
            Button("OK", role: .cancel) { runtime.crashFromLastLaunch = nil }
        } message: {
            if let crash = runtime.crashFromLastLaunch {
                Text("\(crash.filename) stopped the app while loading (\(crash.step)). It won't be loaded automatically.")
            }
        }
    }
}

extension RootView {
    /// The window: the chat area and the safe area around it.
    private var windowSize: CGSize {
        CGSize(width: splitFrame.size.width + splitFrame.insets.leading + splitFrame.insets.trailing,
               height: splitFrame.size.height + splitFrame.insets.top + splitFrame.insets.bottom)
    }

    /// The open iPhone Duo with the fold across: too narrow for both, so the
    /// sidebar opens over the chat as on any iPhone.
    private var isUpright: Bool {
        hinge.isOpen && windowSize.width <= windowSize.height
    }

    /// The sidebar's width on the open iPhone Duo with the fold upright. Bent,
    /// it is half the window, less the safe area on its leading side, so the
    /// sidebar ends where the screen folds; flat, the split view's width. Nil
    /// elsewhere (an iPad), where the split view sizes it.
    private var sidebarWidthOnSide: CGFloat? {
        guard hinge.isOpen, !isUpright else { return nil }
        return hinge == .partiallyOpen ? (windowSize.width / 2 - splitFrame.insets.leading).rounded() : 320
    }
}

/// The open iPhone Duo on its side: the chats beside the chat, split at the
/// fold while the hinge is bent and narrowing to a phone's width as it opens
/// flat, in one movement. The sidebar split view won't keep a half-width
/// sidebar beside the chat, nor animate its width, so this lays them out
/// itself. The sidebar's top trailing button hides it and a button in the
/// chat's bar brings it back, as in the split view.
private struct FoldSplit<Sidebar: View, Content: View>: View {
    let sidebarWidth: CGFloat
    @ViewBuilder var sidebar: Sidebar
    @ViewBuilder var content: Content
    @State private var sidebarShown = true

    var body: some View {
        HStack(spacing: 0) {
            if sidebarShown {
                NavigationStack {
                    sidebar
                        .navigationBarTitleDisplayMode(.inline)
                        .toolbar {
                            ToolbarItem(placement: .topBarTrailing) {
                                Button("Close", systemImage: "sidebar.leading") { setShown(false) }
                            }
                        }
                }
                .frame(width: sidebarWidth)
                .transition(.move(edge: .leading))
                Divider()
                    .ignoresSafeArea()
            }
            content
                .environment(\.openSidebar, sidebarShown ? nil
                    : OpenSidebarAction(systemImage: "sidebar.leading") { setShown(true) })
        }
        .animation(.snappy(duration: 0.35), value: sidebarWidth)
    }

    private func setShown(_ shown: Bool) {
        withAnimation(.snappy(duration: 0.3)) { sidebarShown = shown }
    }
}

#if DEBUG
extension RootView {
    /// Screenshot and review hook, debug builds only: `-uiSeedChats YES` adds
    /// the scroll test chats, `-uiOpenLatest YES` opens the newest chat,
    /// `-uiModel <filename>` loads a model and
    /// `-uiScreen settings|faq|privacy|general|advanced|models` opens a screen.
    private func openDebugRoute() async {
        let defaults = UserDefaults.standard
        if defaults.bool(forKey: "uiSeedChats") {
            await SeedChats.seed(AppServices.shared.chatStore)
        }
        // `-labClean YES`: delete the test models (see EngineLab.cleanUpModels).
        if defaults.bool(forKey: "labClean") {
            EngineLab.cleanUpModels()
            AppServices.shared.store.refresh()
            try? Date().formatted(.iso8601).write(to: AppDirectories.documents.appending(path: "lab-clean.txt"),
                                                  atomically: true, encoding: .utf8)
        }
        if defaults.bool(forKey: "uiOpenLatest"),
           let latest = await AppServices.shared.chatStore.latestSession() {
            AppServices.shared.conversation.open(latest)
        }
        if let filename = defaults.string(forKey: "uiModel"),
           let descriptor = AppServices.shared.store.downloaded.first(where: { $0.filename == filename }) {
            await AppServices.shared.conversation.select(model: descriptor)
        }
        switch defaults.string(forKey: "uiScreen") {
        case "settings": showSettings = true
        case let name?: debugScreen = DebugScreen(rawValue: name)
        case nil: break
        }
    }
}
#endif

/// Screens a debug launch argument can open on their own.
enum DebugScreen: String, Identifiable {
    case faq, privacy, general, advanced, models

    var id: String { rawValue }

    @MainActor @ViewBuilder
    var view: some View {
        switch self {
        case .faq: FAQView()
        case .privacy: PrivacyPolicyView()
        case .general: GeneralSettingsView()
        case .advanced: AdvancedSettingsView()
        case .models: ModelLibraryView()
        }
    }
}
