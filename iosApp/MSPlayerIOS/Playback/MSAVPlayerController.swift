import AVFoundation
import AVKit
import Combine
import MediaPlayer

/// Native iOS AVFoundation playback controller with:
/// - Background audio session (`AVAudioSession.Category.playback`)
/// - Lock-screen & Control Center commands (`MPNowPlayingInfoCenter`, `MPRemoteCommandCenter`)
/// - Native Picture-in-Picture (`AVPictureInPictureController` via `AVPlayerViewController`)
/// - Variable speed (0.25x - 4.0x), seek, and resume timestamp callbacks
public final class MSAVPlayerController: NSObject, ObservableObject {
    public let player = AVPlayer()

    @Published public var currentItem: MSMediaItem?
    @Published public var isPlaying: Bool = false
    @Published public var currentTimeSeconds: Double = 0
    @Published public var durationSeconds: Double = 0
    @Published public var playbackRate: Float = 1.0
    @Published public var isPlayerSheetPresented: Bool = false
    @Published public var errorMessage: String?

    private var timeObserver: Any?
    private var cancellables = Set<AnyCancellable>()
    public var onProgressSaved: ((MSMediaItem, Double) -> Void)?

    public override init() {
        super.init()
        configureBackgroundAudioSession()
        configureRemoteCommands()
        observePlaybackTime()
    }

    deinit {
        if let observer = timeObserver {
            player.removeTimeObserver(observer)
        }
    }

    private func configureBackgroundAudioSession() {
        #if os(iOS)
        do {
            let session = AVAudioSession.sharedInstance()
            try session.setCategory(.playback, mode: .moviePlayback, options: [.allowAirPlay, .allowBluetoothA2DP])
            try session.setActive(true)
        } catch {
            errorMessage = "Audio session warning: \(error.localizedDescription)"
        }
        #endif
    }

    private func configureRemoteCommands() {
        let commandCenter = MPRemoteCommandCenter.shared()
        commandCenter.playCommand.addTarget { [weak self] _ in
            self?.play()
            return .success
        }
        commandCenter.pauseCommand.addTarget { [weak self] _ in
            self?.pause()
            return .success
        }
        commandCenter.skipForwardCommand.preferredIntervals = [10]
        commandCenter.skipForwardCommand.addTarget { [weak self] _ in
            self?.seek(by: 10)
            return .success
        }
        commandCenter.skipBackwardCommand.preferredIntervals = [10]
        commandCenter.skipBackwardCommand.addTarget { [weak self] _ in
            self?.seek(by: -10)
            return .success
        }
    }

    private func observePlaybackTime() {
        let interval = CMTime(seconds: 0.5, preferredTimescale: CMTimeScale(NSEC_PER_SEC))
        timeObserver = player.addPeriodicTimeObserver(forInterval: interval, queue: .main) { [weak self] time in
            guard let self else { return }
            let sec = CMTimeGetSeconds(time)
            if sec.isFinite {
                self.currentTimeSeconds = sec
            }
            if let dur = self.player.currentItem?.duration {
                let dSec = CMTimeGetSeconds(dur)
                if dSec.isFinite && dSec > 0 {
                    self.durationSeconds = dSec
                }
            }
            self.isPlaying = self.player.timeControlStatus == .playing
            self.updateNowPlayingInfo()
        }
    }

    public func play(item: MSMediaItem, openFullscreen: Bool = true) {
        guard let url = item.resolvedURL() else {
            errorMessage = "Unable to open media URL."
            return
        }
        let asset = AVURLAsset(url: url)
        let playerItem = AVPlayerItem(asset: asset)
        player.replaceCurrentItem(with: playerItem)
        currentItem = item
        errorMessage = nil

        if item.lastPositionSeconds > 2.0 {
            let target = CMTime(seconds: item.lastPositionSeconds, preferredTimescale: 600)
            player.seek(to: target)
        }

        player.playImmediately(atRate: playbackRate)
        isPlaying = true
        if !item.isAudio && openFullscreen {
            isPlayerSheetPresented = true
        }
        updateNowPlayingInfo()
    }

    public func play() {
        player.playImmediately(atRate: playbackRate)
        isPlaying = true
        updateNowPlayingInfo()
    }

    public func pause() {
        player.pause()
        isPlaying = false
        saveCurrentProgress()
        updateNowPlayingInfo()
    }

    public func togglePlayPause() {
        if isPlaying { pause() } else { play() }
    }

    public func seek(by deltaSeconds: Double) {
        let target = max(0, min(durationSeconds > 0 ? durationSeconds : .greatestFiniteMagnitude, currentTimeSeconds + deltaSeconds))
        player.seek(to: CMTime(seconds: target, preferredTimescale: 600))
    }

    public func setRate(_ rate: Float) {
        playbackRate = max(0.25, min(4.0, rate))
        if isPlaying {
            player.rate = playbackRate
        }
        updateNowPlayingInfo()
    }

    public func saveCurrentProgress() {
        guard let item = currentItem else { return }
        onProgressSaved?(item, currentTimeSeconds)
    }

    private func updateNowPlayingInfo() {
        guard let item = currentItem else { return }
        var info: [String: Any] = [
            MPMediaItemPropertyTitle: item.title,
            MPMediaItemPropertyArtist: item.folderName,
            MPNowPlayingInfoPropertyElapsedPlaybackTime: currentTimeSeconds,
            MPNowPlayingInfoPropertyPlaybackRate: isPlaying ? playbackRate : 0.0
        ]
        if durationSeconds > 0 {
            info[MPMediaItemPropertyPlaybackDuration] = durationSeconds
        }
        MPNowPlayingInfoCenter.default().nowPlayingInfo = info
    }
}
