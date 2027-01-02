import SwiftUI
import UniformTypeIdentifiers

/// Downloaded and available models, storage and import: Android's Models
/// screen.
struct ModelLibraryView: View {
    @Environment(ModelStore.self) private var store
    @Environment(DownloadManager.self) private var downloads

    @State private var pendingDelete: ModelDescriptor?
    @State private var visionChoice: ModelDescriptor?
    @State private var importing = false
    @State private var importError: String?
    @State private var query = ""
    /// Only models with all of these are listed.
    @State private var filters: Set<ModelCapability> = []

    private var searching: Bool { !filters.isEmpty || !query.trimmingCharacters(in: .whitespaces).isEmpty }

    private var language: String { Locale.current.language.languageCode?.identifier ?? "en" }

    var body: some View {
        let downloaded = store.downloaded.filter {
            $0.matches(query) && filters.isSubset(of: $0.capabilities(downloaded: true))
        }
        let available = store.available.filter {
            $0.matches(query) && filters.isSubset(of: $0.capabilities(downloaded: false))
        }
        let auxiliary = auxiliaryModels.filter {
            filters.isEmpty && ModelSearch.matches(query, in: [$0.name, $0.filename])
        }
        let splitByLanguage = language != "en"
        let supported = splitByLanguage ? available.filter { $0.catalog?.supportsLanguage(language) ?? true } : available
        let others = splitByLanguage ? available.filter { !($0.catalog?.supportsLanguage(language) ?? true) } : []

        List {
            // While searching, only the models that match are listed.
            if !searching {
                Section {
                    StorageCard(info: store.storageInfo, onImport: { importing = true })
                }
            }

            if !searching || !downloaded.isEmpty || !auxiliary.isEmpty {
                Section("Downloaded") {
                    if downloaded.isEmpty && auxiliary.isEmpty {
                        Text("No models yet. Download one below, or import a GGUF file.")
                            .foregroundStyle(.secondary)
                    }
                    ForEach(downloaded) { model in
                        ModelRow(model: model, mode: .downloaded)
                            .swipeActions {
                                Button("Delete", role: .destructive) { pendingDelete = model }
                            }
                            .contextMenu {
                                Button("Delete", systemImage: "trash", role: .destructive) { pendingDelete = model }
                            }
                    }
                    ForEach(auxiliary, id: \.filename) { model in
                        AuxiliaryModelRow(model: model, purpose: model.filename == ModelCatalog.embeddingModel.filename
                                          ? "Document search" : "Voice dictation")
                    }
                }
            }

            if !searching || !supported.isEmpty {
                Section(splitByLanguage ? "Supports your language" : "Available to download") {
                    ForEach(supported) { model in
                        availableRow(model)
                    }
                }
            }

            if !others.isEmpty {
                Section("Other models") {
                    ForEach(others) { model in
                        availableRow(model)
                    }
                }
            }

            if !searching {
                Section {
                    Toggle("Download over cellular", isOn: Binding(
                        get: { downloads.allowsCellular },
                        set: { downloads.allowsCellular = $0 }))
                } footer: {
                    Text("Models are several gigabytes. Files you put in On My iPhone › LM Playground › Models also appear here.")
                }
            }
        }
        .overlay {
            if searching && downloaded.isEmpty && auxiliary.isEmpty && available.isEmpty {
                if query.trimmingCharacters(in: .whitespaces).isEmpty {
                    ContentUnavailableView.search
                } else {
                    ContentUnavailableView.search(text: query)
                }
            }
        }
        .navigationTitle("Models")
        .cellularDownloadPrompt()
        .scrollDismissesKeyboard(.immediately)
        .safeAreaBar(edge: .bottom) { ModelSearchBar(query: $query, filters: $filters) }
        .refreshable { store.refresh() }
        .onAppear { store.refresh() }
        .fileImporter(isPresented: $importing, allowedContentTypes: [.data]) { result in
            guard case .success(let url) = result else { return }
            Task {
                do { _ = try await store.importModel(from: url) }
                catch { importError = error.localizedDescription }
            }
        }
        .alert("Couldn't import the model", isPresented: Binding(
            get: { importError != nil }, set: { if !$0 { importError = nil } })) {
            Button("OK", role: .cancel) {}
        } message: {
            Text(importError ?? "")
        }
        .confirmationDialog(pendingDelete.map { "Delete \($0.name)?" } ?? "",
                            isPresented: Binding(get: { pendingDelete != nil }, set: { if !$0 { pendingDelete = nil } }),
                            titleVisibility: .visible) {
            if let model = pendingDelete {
                Button("Delete (\(store.reclaimableBytes(model).formattedBytes))", role: .destructive) {
                    store.delete(model)
                }
            }
        }
        .confirmationDialog(visionChoice.map { "Download \($0.name)" } ?? "",
                            isPresented: Binding(get: { visionChoice != nil }, set: { if !$0 { visionChoice = nil } }),
                            titleVisibility: .visible) {
            if let model = visionChoice, let catalog = model.catalog {
                Button("With images") { downloads.download(catalog, includeProjector: true) }
                Button("Text only") { downloads.download(catalog, includeProjector: false) }
            }
        } message: {
            Text("The image module lets the model look at photos. You can add it later.")
        }
    }

    /// The embedding and dictation models that are on disk or arriving.
    private var auxiliaryModels: [CatalogModel] {
        [ModelCatalog.embeddingModel, ModelCatalog.dictationModel].filter {
            store.isOnDisk($0.filename) || downloads.downloads[$0.filename] != nil
        }
    }

    @ViewBuilder
    private func availableRow(_ model: ModelDescriptor) -> some View {
        ModelRow(model: model, mode: .available) {
            guard let catalog = model.catalog else { return }
            if model.needsVisionModule, let name = catalog.mmprojFilename,
               let url = catalog.mmprojURL.flatMap(URL.init(string:)) {
                downloads.start(filename: name, url: url)
            } else if model.isVision {
                visionChoice = model
            } else {
                downloads.download(catalog, includeProjector: false)
            }
        }
    }
}

/// One model: logo, name, summary, capability badges and download state.
struct ModelRow: View {
    enum Mode { case downloaded, available }

    @Environment(DownloadManager.self) private var downloads

    let model: ModelDescriptor
    let mode: Mode
    var onDownload: () -> Void = {}

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            ModelLogo(name: model.logo)
            VStack(alignment: .leading, spacing: 4) {
                HStack(spacing: 6) {
                    Text(model.name).font(.headline)
                    CapabilityBadges(capabilities: model.capabilities(downloaded: mode == .downloaded))
                }
                Text(mode == .available && model.needsVisionModule
                     ? String(localized: "Image module for the downloaded model")
                     : model.summary)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                if let date = model.catalog?.releaseDate, mode == .available {
                    Text("Released \(date)").font(.caption).foregroundStyle(.tertiary)
                }
                transferStatus
            }
            Spacer(minLength: 0)
            // One spot for both: Cancel takes Download's place.
            if isTransferring {
                CancelDownloadButton(filenames: transferFilenames)
            } else if mode == .available {
                Button("Download", systemImage: "arrow.down.circle", action: onDownload)
                    .labelStyle(.iconOnly)
                    .font(.title2)
                    .buttonStyle(.borderless)
            }
        }
        .padding(.vertical, 2)
    }

    private var transferFilenames: [String] {
        [model.filename, model.mmprojFilename].compactMap { $0 }
    }

    private var isTransferring: Bool {
        transferFilenames.contains { downloads.isDownloading($0) }
    }

    @ViewBuilder
    private var transferStatus: some View {
        ForEach(transferFilenames, id: \.self) { filename in
            if let progress = downloads.downloads[filename] {
                DownloadProgressView(filename: filename, progress: progress)
            }
        }
    }
}

/// Stops every running download of a row (a model and its image module).
private struct CancelDownloadButton: View {
    @Environment(DownloadManager.self) private var downloads
    let filenames: [String]

    var body: some View {
        Button("Cancel", systemImage: "xmark.circle") {
            for filename in filenames where downloads.isDownloading(filename) { downloads.cancel(filename) }
        }
        .labelStyle(.iconOnly)
        .font(.title2)
        .buttonStyle(.borderless)
    }
}

struct DownloadProgressView: View {
    @Environment(DownloadManager.self) private var downloads
    let filename: String
    let progress: DownloadManager.Progress

    var body: some View {
        if let failure = progress.failure {
            HStack {
                Label(failure, systemImage: "exclamationmark.triangle").font(.caption).foregroundStyle(.red)
                Button("Dismiss") { downloads.dismissFailure(filename) }.font(.caption).buttonStyle(.borderless)
            }
        } else {
            VStack(alignment: .leading, spacing: 2) {
                if MmprojPairing.isMmproj(filename) {
                    Text("Image module").font(.caption).foregroundStyle(.secondary)
                }
                ProgressView(value: progress.fraction)
                    .animation(.linear(duration: 1), value: progress.fraction)
                    .padding(.vertical, 4)
                if let wait = downloads.networkWait {
                    networkWaitStatus(wait).font(.caption)
                } else {
                    HStack {
                        Text(progress.sizeText)
                        Spacer(minLength: 8)
                        Text(progress.paceText)
                    }
                    .font(.caption.monospacedDigit())
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                }
            }
        }
    }

    /// A list gives a Label's icon a wide column, so lay it out here.
    private func waitLabel(_ text: LocalizedStringKey, icon: String) -> some View {
        HStack(spacing: 4) {
            Image(systemName: icon).accessibilityHidden(true)
            Text(text)
        }
        .foregroundStyle(.secondary)
    }

    @ViewBuilder
    private func networkWaitStatus(_ wait: DownloadManager.NetworkWait) -> some View {
        switch wait {
        case .wifi:
            VStack(alignment: .leading, spacing: 2) {
                waitLabel("Waiting for Wi‑Fi", icon: "wifi")
                Button("Use Cellular Data") { downloads.allowsCellular = true }
                    .buttonStyle(.borderless)
            }
        case .connection:
            waitLabel("Waiting for a network connection", icon: "wifi.slash")
        }
    }
}

/// The embedding and dictation models: shown only once on disk or arriving,
/// and never offered for chat. Their features download them on demand.
struct AuxiliaryModelRow: View {
    @Environment(ModelStore.self) private var store
    @Environment(DownloadManager.self) private var downloads
    let model: CatalogModel
    let purpose: LocalizedStringKey

    var body: some View {
        if store.isOnDisk(model.filename) || downloads.downloads[model.filename] != nil {
            HStack(alignment: .top, spacing: 12) {
                ModelLogo(name: model.logo)
                VStack(alignment: .leading, spacing: 4) {
                    Text(model.name).font(.headline)
                    Text(purpose).font(.subheadline).foregroundStyle(.secondary)
                    if let progress = downloads.downloads[model.filename] {
                        DownloadProgressView(filename: model.filename, progress: progress)
                    }
                }
                Spacer(minLength: 0)
                if downloads.isDownloading(model.filename) {
                    CancelDownloadButton(filenames: [model.filename])
                }
            }
            .swipeActions {
                if store.isOnDisk(model.filename) {
                    Button("Delete", role: .destructive) {
                        try? FileManager.default.removeItem(at: store.url(for: model.filename))
                        store.refresh()
                    }
                }
            }
        }
    }
}

struct ModelLogo: View {
    let name: String
    var size: CGFloat = 40

    var body: some View {
        Image(name)
            .resizable()
            .scaledToFill()
            .frame(width: size, height: size)
            .clipShape(Circle())
            .overlay(Circle().stroke(.quaternary))
            .accessibilityHidden(true)
    }
}

struct CapabilityBadges: View {
    let capabilities: Set<ModelCapability>

    var body: some View {
        HStack(spacing: 4) {
            ForEach(ModelCapability.allCases.filter(capabilities.contains)) { capability in
                Image(systemName: capability.symbol).accessibilityLabel(capability.label)
            }
        }
        .font(.caption)
        .foregroundStyle(.secondary)
    }
}

/// The list's search field, with the badges in it as switches: only models
/// with all the chosen ones are listed. The system's search field, which this
/// looks like, takes no buttons of its own.
private struct ModelSearchBar: View {
    @Binding var query: String
    @Binding var filters: Set<ModelCapability>
    @FocusState private var focused: Bool

    var body: some View {
        HStack(spacing: 2) {
            Image(systemName: "magnifyingglass")
                .fontWeight(.medium)
                .padding(.trailing, 6)
                .accessibilityHidden(true)
            TextField("Search", text: $query)
                .focused($focused)
                .submitLabel(.search)
                .autocorrectionDisabled()
                .textInputAutocapitalization(.never)
                .accessibilityIdentifier("modelSearchField")
            ForEach(ModelCapability.allCases) { capability in
                let isOn = filters.contains(capability)
                Button {
                    withAnimation { filters.formSymmetricDifference([capability]) }
                } label: {
                    Image(systemName: capability.symbol)
                        .font(.subheadline)
                        .symbolVariant(isOn ? .fill : .none)
                        .foregroundStyle(isOn ? Color.white : .secondary)
                        .frame(width: 34, height: 34)
                        .background(isOn ? Color.accentColor : .clear, in: .circle)
                        .frame(width: 38, height: 44)
                        .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(capability.label)
                .accessibilityAddTraits(isOn ? .isSelected : [])
            }
            if !query.isEmpty {
                Button("Clear", systemImage: "xmark.circle.fill") { query = "" }
                    .labelStyle(.iconOnly)
                    .buttonStyle(.plain)
                    .foregroundStyle(.secondary)
                    .frame(width: 32, height: 44)
            }
        }
        .padding(.leading, 14)
        .padding(.trailing, 5)
        .frame(minHeight: 48)
        .contentShape(.capsule)
        .onTapGesture { focused = true }
        .glassEffect(.regular.interactive(), in: .capsule)
        .padding(.horizontal, 20)
        .padding(.bottom, 8)
    }
}

private extension ModelCapability {
    var symbol: String {
        switch self {
        case .vision: "eye"
        case .tools: "wrench.and.screwdriver"
        case .thinking: "lightbulb"
        }
    }

    var label: LocalizedStringKey {
        switch self {
        case .vision: "Vision"
        case .tools: "Tools"
        case .thinking: "Thinking"
        }
    }
}

/// Where models live and how much room is left, with Import (Android: the
/// storage card on the Models screen). The folder opens in Files.
struct StorageCard: View {
    let info: ModelStore.StorageInfo
    var onImport: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 12) {
                Button(action: openFolder) {
                    HStack(spacing: 12) {
                        Image(systemName: "folder")
                            .font(.title3)
                            .foregroundStyle(.tint)
                        // The app's and the folder's own names, as Files shows them.
                        Text(verbatim: "LM Playground › Models")
                            .lineLimit(1)
                            .minimumScaleFactor(0.8)
                    }
                }
                .buttonStyle(.plain)
                Spacer(minLength: 8)
                Button(action: onImport) {
                    Label("Import", systemImage: "square.and.arrow.down")
                        .labelStyle(.titleAndIcon)
                        .font(.subheadline.weight(.medium))
                }
                .buttonStyle(.bordered)
                .buttonBorderShape(.capsule)
                .fixedSize(horizontal: true, vertical: false)
                    .accessibilityIdentifier("importButton")
            }
            if info.totalBytes > 0 {
                ProgressView(value: Double(info.modelsBytes), total: Double(info.totalBytes))
            }
            HStack {
                Text("Models: \(info.modelsBytes.formattedBytes)")
                Spacer()
                Text("\(info.freeBytes.formattedBytes) available")
            }
            .font(.footnote)
            .foregroundStyle(.secondary)
        }
        .padding(.vertical, 4)
    }

    /// The Models folder in the Files app.
    private func openFolder() {
        let path = AppDirectories.models.path(percentEncoded: true)
        if let url = URL(string: "shareddocuments://\(path)") {
            UIApplication.shared.open(url)
        }
    }
}

extension View {
    /// Offers cellular data when a download starts away from Wi‑Fi, instead
    /// of leaving it to wait silently.
    func cellularDownloadPrompt() -> some View {
        modifier(CellularDownloadPrompt())
    }
}

private struct CellularDownloadPrompt: ViewModifier {
    @Environment(DownloadManager.self) private var downloads
    @State private var id = UUID()

    func body(content: Content) -> some View {
        content
            .onAppear { downloads.promptHosts.append(id) }
            .onDisappear { downloads.promptHosts.removeAll { $0 == id } }
            .alert("Download over cellular?", isPresented: Binding(
                get: { downloads.cellularPrompt && downloads.promptHosts.last == id },
                set: { if !$0 { downloads.cellularPrompt = false } })) {
                Button("Use Cellular Data") { downloads.allowsCellular = true }
                Button("Wait for Wi‑Fi", role: .cancel) {}
            } message: {
                Text("You're not on Wi‑Fi. Models are several gigabytes, so downloads wait for Wi‑Fi unless you allow cellular data.")
            }
    }
}
