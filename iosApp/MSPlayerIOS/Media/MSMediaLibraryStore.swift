import Foundation
import Photos
import UniformTypeIdentifiers

public struct MSMediaItem: Identifiable, Codable, Hashable {
    public let id: String
    public var title: String
    public var urlString: String
    public var bookmarkData: Data?
    public var folderName: String
    public var isAudio: Bool
    public var durationSeconds: Double
    public var lastPositionSeconds: Double
    public var isFavorite: Bool
    public var dateAdded: Date

    public func resolvedURL() -> URL? {
        if let bookmarkData {
            var stale = false
            if let resolved = try? URL(
                resolvingBookmarkData: bookmarkData,
                options: [],
                relativeTo: nil,
                bookmarkDataIsStale: &stale
            ) {
                _ = resolved.startAccessingSecurityScopedResource()
                return resolved
            }
        }
        return URL(string: urlString)
    }
}

/// Manages iOS Photos permissions, Files/Document Picker imports (with security-scoped bookmarks),
/// and persistent JSON library storage in Application Support.
public final class MSMediaLibraryStore: ObservableObject {
    @Published public var items: [MSMediaItem] = []
    @Published public var photoPermissionStatus: PHAuthorizationStatus = PHPhotoLibrary.authorizationStatus(for: .readWrite)
    @Published public var searchQuery: String = ""

    private let storeURL: URL

    public init() {
        let appSupport = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        let dir = appSupport.appendingPathComponent("MSPlayer", isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        storeURL = dir.appendingPathComponent("library_v2.json")
        loadPersistedItems()
    }

    public var videos: [MSMediaItem] {
        items.filter { !$0.isAudio }
    }

    public var audios: [MSMediaItem] {
        items.filter { $0.isAudio }
    }

    public var continueWatching: [MSMediaItem] {
        videos.filter { $0.lastPositionSeconds > 2.0 }.sorted { $0.dateAdded > $1.dateAdded }
    }

    public var favorites: [MSMediaItem] {
        items.filter { $0.isFavorite }
    }

    public func requestPhotosPermissionAndScan() {
        PHPhotoLibrary.requestAuthorization(for: .readWrite) { [weak self] status in
            DispatchQueue.main.async {
                self?.photoPermissionStatus = status
                if status == .authorized || status == .limited {
                    self?.scanPhotosVideos()
                }
            }
        }
    }

    public func scanPhotosVideos() {
        let options = PHFetchOptions()
        options.sortDescriptors = [NSSortDescriptor(key: "creationDate", ascending: false)]
        let result = PHAsset.fetchAssets(with: .video, options: options)
        let manager = PHImageManager.default()
        let videoOpts = PHVideoRequestOptions()
        videoOpts.isNetworkAccessAllowed = true

        result.enumerateObjects { asset, _, _ in
            manager.requestAVAsset(forVideo: asset, options: videoOpts) { avAsset, _, _ in
                guard let urlAsset = avAsset as? AVURLAsset else { return }
                let id = asset.localIdentifier
                let title = urlAsset.url.deletingPathExtension().lastPathComponent
                let newItem = MSMediaItem(
                    id: id,
                    title: title,
                    urlString: urlAsset.url.absoluteString,
                    bookmarkData: nil,
                    folderName: "Photos Library",
                    isAudio: false,
                    durationSeconds: asset.duration,
                    lastPositionSeconds: 0,
                    isFavorite: asset.isFavorite,
                    dateAdded: asset.creationDate ?? Date()
                )
                DispatchQueue.main.async {
                    if !self.items.contains(where: { $0.id == id }) {
                        self.items.insert(newItem, at: 0)
                        self.persistItems()
                    }
                }
            }
        }
    }

    public func importFiles(urls: [URL]) {
        for url in urls {
            let accessed = url.startAccessingSecurityScopedResource()
            defer { if accessed { url.stopAccessingSecurityScopedResource() } }
            let bookmark = try? url.bookmarkData(options: [], includingResourceValuesForKeys: nil, relativeTo: nil)
            let ext = url.pathExtension.lowercased()
            let isAudio = ["mp3", "m4a", "aac", "wav", "flac", "ogg", "opus"].contains(ext)
            let item = MSMediaItem(
                id: url.absoluteString,
                title: url.deletingPathExtension().lastPathComponent,
                urlString: url.absoluteString,
                bookmarkData: bookmark,
                folderName: url.deletingLastPathComponent().lastPathComponent,
                isAudio: isAudio,
                durationSeconds: 0,
                lastPositionSeconds: 0,
                isFavorite: false,
                dateAdded: Date()
            )
            if !items.contains(where: { $0.id == item.id }) {
                items.insert(item, at: 0)
            }
        }
        persistItems()
    }

    public func addNetworkStream(urlString: String, title: String) {
        let clean = urlString.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        let label = title.isEmpty ? (URL(string: clean)?.lastPathComponent ?? "Network Stream") : title
        let item = MSMediaItem(
            id: clean,
            title: label,
            urlString: clean,
            bookmarkData: nil,
            folderName: "Network Stream",
            isAudio: false,
            durationSeconds: 0,
            lastPositionSeconds: 0,
            isFavorite: false,
            dateAdded: Date()
        )
        if !items.contains(where: { $0.id == item.id }) {
            items.insert(item, at: 0)
            persistItems()
        }
    }

    public func updateProgress(itemId: String, positionSeconds: Double) {
        guard let idx = items.firstIndex(where: { $0.id == itemId }) else { return }
        items[idx].lastPositionSeconds = positionSeconds
        persistItems()
    }

    public func toggleFavorite(itemId: String) {
        guard let idx = items.firstIndex(where: { $0.id == itemId }) else { return }
        items[idx].isFavorite.toggle()
        persistItems()
    }

    private func loadPersistedItems() {
        guard let data = try? Data(contentsOf: storeURL),
              let decoded = try? JSONDecoder().decode([MSMediaItem].self, from: data) else { return }
        items = decoded
    }

    private func persistItems() {
        guard let data = try? JSONEncoder().encode(items) else { return }
        try? data.write(to: storeURL, options: .atomic)
    }
}
