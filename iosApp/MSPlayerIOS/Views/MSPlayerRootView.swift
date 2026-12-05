import AVKit
import SwiftUI
import UniformTypeIdentifiers

public enum MSMainTab: String, CaseIterable, Identifiable {
    case home = "Home"
    case videos = "Videos"
    case music = "Music"
    case files = "Files"
    case me = "Me"

    public var id: String { rawValue }

    public var systemImage: String {
        switch self {
        case .home: return "house.fill"
        case .videos: return "play.rectangle.fill"
        case .music: return "music.note"
        case .files: return "folder.fill"
        case .me: return "person.crop.circle.fill"
        }
    }
}

public struct MSPlayerRootView: View {
    @EnvironmentObject private var themeManager: MSThemeManager
    @EnvironmentObject private var libraryStore: MSMediaLibraryStore
    @EnvironmentObject private var playerController: MSAVPlayerController
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @Environment(\.colorScheme) private var colorScheme

    @State private var selectedTab: MSMainTab = .home
    @State private var showFileImporter = false

    public init() {}

    public var body: some View {
        Group {
            if horizontalSizeClass == .regular {
                // iPad / Landscape Tablet NavigationSplitView
                NavigationSplitView {
                    List(MSMainTab.allCases, selection: $selectedTab) { tab in
                        Label(tab.rawValue, systemImage: tab.systemImage)
                            .tag(tab)
                    }
                    .navigationTitle("MS Player")
                } detail: {
                    tabDestination(selectedTab)
                }
            } else {
                // iPhone 5-Tab Bar
                TabView(selection: $selectedTab) {
                    ForEach(MSMainTab.allCases) { tab in
                        NavigationStack {
                            tabDestination(tab)
                        }
                        .tabItem {
                            Label(tab.rawValue, systemImage: tab.systemImage)
                        }
                        .tag(tab)
                    }
                }
            }
        }
        .tint(themeManager.accentPalette.primaryColor)
        .preferredColorScheme(themeManager.themeMode.preferredColorScheme)
        .fileImporter(
            isPresented: $showFileImporter,
            allowedContentTypes: [.movie, .video, .mpeg4Movie, .quickTimeMovie, .audio, .mp3],
            allowsMultipleSelection: true
        ) { result in
            if case .success(let urls) = result {
                libraryStore.importFiles(urls: urls)
            }
        }
        #if os(iOS)
        .fullScreenCover(isPresented: $playerController.isPlayerSheetPresented) {
            MSNativeVideoPlayerSheet()
                .environmentObject(playerController)
        }
        #endif
        .onAppear {
            playerController.onProgressSaved = { item, pos in
                libraryStore.updateProgress(itemId: item.id, positionSeconds: pos)
            }
        }
    }

    @ViewBuilder
    private func tabDestination(_ tab: MSMainTab) -> some View {
        switch tab {
        case .home:
            MSHomeView(onImportFiles: { showFileImporter = true })
        case .videos:
            MSVideosView(onImportFiles: { showFileImporter = true })
        case .music:
            MSMusicView(onImportFiles: { showFileImporter = true })
        case .files:
            MSFilesView(onImportFiles: { showFileImporter = true })
        case .me:
            MSMeSettingsView()
        }
    }
}

private struct MSHomeView: View {
    @EnvironmentObject private var themeManager: MSThemeManager
    @EnvironmentObject private var libraryStore: MSMediaLibraryStore
    @EnvironmentObject private var playerController: MSAVPlayerController
    @Environment(\.colorScheme) private var colorScheme
    let onImportFiles: () -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                // Clean header with zero broken counters
                HStack {
                    Text("MS Player")
                        .font(.title2.bold())
                    Text("2.0")
                        .font(.caption.bold())
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(themeManager.accentPalette.primaryColor.opacity(0.2))
                        .clipShape(Capsule())
                    Spacer()
                    Button(action: onImportFiles) {
                        Image(systemName: "plus.circle.fill")
                            .font(.title3)
                    }
                    .accessibilityLabel("Import Media")
                }

                if !libraryStore.continueWatching.isEmpty {
                    Text("Continue Watching")
                        .font(.headline)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 12) {
                            ForEach(libraryStore.continueWatching) { item in
                                Button {
                                    playerController.play(item: item)
                                } label: {
                                    VStack(alignment: .leading, spacing: 6) {
                                        RoundedRectangle(cornerRadius: 14)
                                            .fill(themeManager.surfaceColor(for: colorScheme))
                                            .frame(width: 180, height: 102)
                                            .overlay(
                                                Image(systemName: "play.circle.fill")
                                                    .font(.largeTitle)
                                                    .foregroundStyle(themeManager.accentPalette.primaryColor)
                                            )
                                        Text(item.title)
                                            .font(.subheadline.weight(.semibold))
                                            .lineLimit(1)
                                            .foregroundStyle(themeManager.textPrimary(for: colorScheme))
                                    }
                                    .frame(width: 180, alignment: .leading)
                                }
                            }
                        }
                    }
                } else {
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Ready for HD & 4K Playback")
                            .font(.headline)
                        Text("Allow Photos access or import videos and songs from the iOS Files app.")
                            .font(.subheadline)
                            .foregroundStyle(themeManager.textSecondary(for: colorScheme))
                        HStack {
                            Button("Scan Photos") {
                                libraryStore.requestPhotosPermissionAndScan()
                            }
                            .buttonStyle(.borderedProminent)
                            Button("Import Files", action: onImportFiles)
                                .buttonStyle(.bordered)
                        }
                    }
                    .padding()
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(themeManager.surfaceColor(for: colorScheme))
                    .clipShape(RoundedRectangle(cornerRadius: 18))
                }
            }
            .padding()
        }
        .background(themeManager.canvasColor(for: colorScheme).ignoresSafeArea())
        .navigationBarTitleDisplayMode(.inline)
    }
}

private struct MSVideosView: View {
    @EnvironmentObject private var themeManager: MSThemeManager
    @EnvironmentObject private var libraryStore: MSMediaLibraryStore
    @EnvironmentObject private var playerController: MSAVPlayerController
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.horizontalSizeClass) private var sizeClass
    let onImportFiles: () -> Void

    @State private var isGrid = false

    private var columns: [GridItem] {
        let count = sizeClass == .regular ? 3 : 2
        return Array(repeating: GridItem(.flexible(), spacing: 12), count: count)
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                if isGrid {
                    LazyVGrid(columns: columns, spacing: 12) {
                        ForEach(libraryStore.videos) { video in
                            Button { playerController.play(item: video) } label: {
                                VStack(alignment: .leading, spacing: 6) {
                                    RoundedRectangle(cornerRadius: 14)
                                        .fill(themeManager.surfaceColor(for: colorScheme))
                                        .aspectRatio(16/9, contentMode: .fit)
                                        .overlay(Image(systemName: "play.fill").foregroundStyle(themeManager.accentPalette.primaryColor))
                                    Text(video.title)
                                        .font(.subheadline.weight(.semibold))
                                        .lineLimit(1)
                                        .foregroundStyle(themeManager.textPrimary(for: colorScheme))
                                }
                            }
                        }
                    }
                } else {
                    ForEach(libraryStore.videos) { video in
                        Button { playerController.play(item: video) } label: {
                            HStack(spacing: 12) {
                                RoundedRectangle(cornerRadius: 12)
                                    .fill(themeManager.accentPalette.primaryColor.opacity(0.18))
                                    .frame(width: 84, height: 52)
                                    .overlay(Image(systemName: "play.fill").foregroundStyle(themeManager.accentPalette.primaryColor))
                                VStack(alignment: .leading, spacing: 4) {
                                    Text(video.title)
                                        .font(.subheadline.weight(.semibold))
                                        .lineLimit(1)
                                        .foregroundStyle(themeManager.textPrimary(for: colorScheme))
                                    Text(video.folderName)
                                        .font(.caption)
                                        .foregroundStyle(themeManager.textSecondary(for: colorScheme))
                                }
                                Spacer()
                            }
                            .padding(10)
                            .background(themeManager.surfaceColor(for: colorScheme))
                            .clipShape(RoundedRectangle(cornerRadius: 16))
                        }
                    }
                }
            }
            .padding()
        }
        .background(themeManager.canvasColor(for: colorScheme).ignoresSafeArea())
        .navigationTitle("Videos")
        .toolbar {
            ToolbarItemGroup(placement: .automatic) {
                Button { isGrid.toggle() } label: {
                    Image(systemName: isGrid ? "list.bullet" : "square.grid.2x2")
                }
                Button(action: onImportFiles) {
                    Image(systemName: "plus")
                }
            }
        }
    }
}

private struct MSMusicView: View {
    @EnvironmentObject private var themeManager: MSThemeManager
    @EnvironmentObject private var libraryStore: MSMediaLibraryStore
    @EnvironmentObject private var playerController: MSAVPlayerController
    @Environment(\.colorScheme) private var colorScheme
    let onImportFiles: () -> Void

    var body: some View {
        List {
            ForEach(libraryStore.audios) { track in
                Button {
                    playerController.play(item: track, openFullscreen: false)
                } label: {
                    HStack {
                        Image(systemName: "music.note")
                            .foregroundStyle(themeManager.accentPalette.primaryColor)
                        VStack(alignment: .leading) {
                            Text(track.title).lineLimit(1)
                            Text(track.folderName).font(.caption).foregroundStyle(.secondary)
                        }
                    }
                }
            }
        }
        .navigationTitle("Music Studio")
        .toolbar {
            Button("Import Audio", action: onImportFiles)
        }
    }
}

private struct MSFilesView: View {
    @EnvironmentObject private var libraryStore: MSMediaLibraryStore
    @EnvironmentObject private var playerController: MSAVPlayerController
    let onImportFiles: () -> Void
    @State private var streamUrl = ""

    var body: some View {
        Form {
            Section("Import Local Media") {
                Button("Open iOS Files Picker", action: onImportFiles)
                Button("Scan Photos Library") { libraryStore.requestPhotosPermissionAndScan() }
            }
            Section("Network Stream (HLS / MP4)") {
                TextField("https://.../playlist.m3u8", text: $streamUrl)
                    .autocorrectionDisabled()
                Button("Play Stream") {
                    libraryStore.addNetworkStream(urlString: streamUrl, title: "Network Stream")
                    if let first = libraryStore.items.first(where: { $0.urlString == streamUrl.trimmingCharacters(in: .whitespacesAndNewlines) }) {
                        playerController.play(item: first)
                    }
                }
                .disabled(streamUrl.trimmingCharacters(in: .whitespaces).isEmpty)
            }
        }
        .navigationTitle("Files")
    }
}

private struct MSMeSettingsView: View {
    @EnvironmentObject private var themeManager: MSThemeManager

    var body: some View {
        Form {
            Section("Appearance") {
                NavigationLink {
                    MSAppearanceThemeScreen()
                } label: {
                    HStack {
                        Label("Theme", systemImage: "paintbrush.fill")
                        Spacer()
                        Text(themeManager.themeMode.label)
                            .foregroundStyle(.secondary)
                    }
                }
            }
            Section("About & Developer") {
                HStack {
                    Text("MS Player")
                        .fontWeight(.semibold)
                    Spacer()
                    Text("v2.0.0")
                        .foregroundStyle(.secondary)
                }
                HStack {
                    Label("Developed by Musfikur07", systemImage: "checkmark.seal.fill")
                        .foregroundStyle(themeManager.accentPalette.primaryColor)
                }
            }
        }
        .navigationTitle("Me")
    }
}

/// Native iOS Theme Selection Screen (Me -> Appearance -> Theme)
public struct MSAppearanceThemeScreen: View {
    @EnvironmentObject private var themeManager: MSThemeManager

    public init() {}

    public var body: some View {
        Form {
            Section("Theme Mode") {
                ForEach(MSThemeMode.allCases) { mode in
                    Button {
                        themeManager.themeMode = mode
                    } label: {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(mode.label).fontWeight(.semibold)
                                Text(mode.subtitle).font(.caption).foregroundStyle(.secondary)
                            }
                            Spacer()
                            if themeManager.themeMode == mode {
                                Image(systemName: "checkmark.circle.fill")
                                    .foregroundStyle(themeManager.accentPalette.primaryColor)
                            }
                        }
                    }
                    .foregroundStyle(.primary)
                }
            }

            Section("Accent Palette") {
                HStack(spacing: 14) {
                    ForEach(MSAccentPalette.allCases) { palette in
                        Button {
                            themeManager.accentPalette = palette
                        } label: {
                            Circle()
                                .fill(LinearGradient(colors: [palette.primaryColor, palette.secondaryColor], startPoint: .topLeading, endPoint: .bottomTrailing))
                                .frame(width: 40, height: 40)
                                .overlay {
                                    if themeManager.accentPalette == palette {
                                        Image(systemName: "checkmark").foregroundStyle(.black).font(.caption.bold())
                                    }
                                }
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.vertical, 4)
            }
        }
        .navigationTitle("Theme & Appearance")
    }
}

#if os(iOS)
private struct MSNativeVideoPlayerSheet: UIViewControllerRepresentable {
    @EnvironmentObject private var playerController: MSAVPlayerController

    func makeUIViewController(context: Context) -> AVPlayerViewController {
        let vc = AVPlayerViewController()
        vc.player = playerController.player
        vc.allowsPictureInPicturePlayback = true
        vc.canStartPictureInPictureAutomaticallyFromInline = true
        return vc
    }

    func updateUIViewController(_ uiViewController: AVPlayerViewController, context: Context) {
        if uiViewController.player !== playerController.player {
            uiViewController.player = playerController.player
        }
    }
}
#endif
