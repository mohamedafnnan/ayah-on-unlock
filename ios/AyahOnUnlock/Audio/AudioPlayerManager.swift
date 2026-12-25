import AVFoundation
import Foundation
import MediaPlayer

struct ReciterInfo: Identifiable, Sendable, Hashable {
    let id: String
    let name: String
    let style: String
    let baseURL: String

    func surahURL(surah: Int) -> URL? {
        URL(string: "\(baseURL)/\(surah).mp3")
    }
}

enum AudioCatalog {
    static let disclosure = "Surah-level recitation (no fabricated ayah timestamps)"
    static let speeds: [Float] = [0.75, 1.0, 1.25, 1.5]

    static let reciters: [ReciterInfo] = [
        ReciterInfo(
            id: "ar.alafasy",
            name: "Mishary Rashid Alafasy",
            style: "Murattal",
            baseURL: "https://cdn.islamic.network/quran/audio-surah/128/ar.alafasy"
        ),
        ReciterInfo(
            id: "ar.husary",
            name: "Mahmoud Khalil Al-Husary",
            style: "Murattal",
            baseURL: "https://cdn.islamic.network/quran/audio-surah/128/ar.husary"
        ),
        ReciterInfo(
            id: "ar.minshawi",
            name: "Mohamed Siddiq El-Minshawi",
            style: "Murattal",
            baseURL: "https://cdn.islamic.network/quran/audio-surah/128/ar.minshawi"
        )
    ]

    static func reciter(id: String) -> ReciterInfo {
        reciters.first { $0.id == id } ?? reciters[0]
    }
}

@Observable
@MainActor
final class AudioPlayerManager {
    var selectedReciterId: String = "ar.alafasy" {
        didSet { UserDefaults.standard.set(selectedReciterId, forKey: "audio_reciter_id") }
    }
    var selectedSurah: Int = 1 {
        didSet { UserDefaults.standard.set(selectedSurah, forKey: "audio_surah_number") }
    }
    var isPlaying = false
    var repeatSurah = false
    var playbackSpeed: Float = 1.0 {
        didSet {
            if isPlaying { player?.rate = playbackSpeed }
        }
    }
    var currentSurahTitle: String = "Al-Faatiha"
    var statusText: String = "Ready"
    var downloadProgress: [String: Double] = [:]
    var downloadError: String?

    private var player: AVPlayer?
    private var endObserver: NSObjectProtocol?
    private var downloadTasks: [String: URLSessionDownloadTask] = [:]

    private let audioRoot: URL

    init() {
        let savedReciter = UserDefaults.standard.string(forKey: "audio_reciter_id")
        if let savedReciter, AudioCatalog.reciters.contains(where: { $0.id == savedReciter }) {
            self.selectedReciterId = savedReciter
        }
        let savedSurah = UserDefaults.standard.integer(forKey: "audio_surah_number")
        if (1...114).contains(savedSurah) {
            self.selectedSurah = savedSurah
        }
        let docs = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        self.audioRoot = docs.appendingPathComponent("AyahAudio", isDirectory: true)
        try? FileManager.default.createDirectory(at: audioRoot, withIntermediateDirectories: true)
        configureRemoteCommands()
    }

    func localFileURL(reciterId: String, surah: Int) -> URL {
        let padded = String(format: "%03d", surah)
        return audioRoot
            .appendingPathComponent(reciterId, isDirectory: true)
            .appendingPathComponent("\(padded).mp3")
    }

    func isDownloaded(reciterId: String, surah: Int) -> Bool {
        let url = localFileURL(reciterId: reciterId, surah: surah)
        return FileManager.default.fileExists(atPath: url.path)
    }

    func downloadedSurahs(reciterId: String) -> [Int] {
        let dir = audioRoot.appendingPathComponent(reciterId, isDirectory: true)
        guard let items = try? FileManager.default.contentsOfDirectory(atPath: dir.path) else { return [] }
        return items
            .filter { $0.hasSuffix(".mp3") }
            .compactMap { Int($0.replacingOccurrences(of: ".mp3", with: "")) }
            .filter { (1...114).contains($0) }
            .sorted()
    }

    func playSurah(_ surah: Int, title: String) {
        selectedSurah = max(1, min(114, surah))
        currentSurahTitle = title
        let local = localFileURL(reciterId: selectedReciterId, surah: selectedSurah)
        let reciter = AudioCatalog.reciter(id: selectedReciterId)
        let url: URL
        let sourceLabel: String
        if FileManager.default.fileExists(atPath: local.path) {
            url = local
            sourceLabel = "Offline"
        } else if let remote = reciter.surahURL(surah: selectedSurah) {
            url = remote
            sourceLabel = "Streaming"
        } else {
            statusText = "Invalid audio URL"
            return
        }

        try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .default)
        try? AVAudioSession.sharedInstance().setActive(true)

        if let observer = endObserver {
            NotificationCenter.default.removeObserver(observer)
            endObserver = nil
        }

        let item = AVPlayerItem(url: url)
        player = AVPlayer(playerItem: item)
        player?.rate = playbackSpeed
        player?.play()
        isPlaying = true
        statusText = "Playing Surah \(selectedSurah) (\(sourceLabel))"
        updateNowPlaying(title: title, reciter: reciter.name)

        endObserver = NotificationCenter.default.addObserver(
            forName: .AVPlayerItemDidPlayToEndTime,
            object: item,
            queue: .main
        ) { [weak self] _ in
            Task { @MainActor in
                guard let self else { return }
                if self.repeatSurah {
                    self.player?.seek(to: .zero)
                    self.player?.rate = self.playbackSpeed
                    self.player?.play()
                } else {
                    self.isPlaying = false
                    self.statusText = "Finished Surah \(self.selectedSurah)"
                }
            }
        }
    }

    func togglePlayPause(title: String) {
        if isPlaying {
            player?.pause()
            isPlaying = false
            statusText = "Paused Surah \(selectedSurah)"
        } else if player != nil {
            player?.rate = playbackSpeed
            player?.play()
            isPlaying = true
            statusText = "Playing Surah \(selectedSurah)"
        } else {
            playSurah(selectedSurah, title: title)
        }
    }

    func downloadKey(reciterId: String, surah: Int) -> String { "\(reciterId)_\(surah)" }

    func downloadSurah(reciterId: String, surah: Int) {
        let key = downloadKey(reciterId: reciterId, surah: surah)
        let reciter = AudioCatalog.reciter(id: reciterId)
        guard let remote = reciter.surahURL(surah: surah) else { return }
        let dest = localFileURL(reciterId: reciterId, surah: surah)
        try? FileManager.default.createDirectory(at: dest.deletingLastPathComponent(), withIntermediateDirectories: true)

        downloadError = nil
        downloadProgress[key] = 0.05

        let task = URLSession.shared.downloadTask(with: remote) { [weak self] tempURL, _, error in
            Task { @MainActor in
                guard let self else { return }
                self.downloadTasks.removeValue(forKey: key)
                if let error {
                    self.downloadProgress.removeValue(forKey: key)
                    self.downloadError = error.localizedDescription
                    return
                }
                guard let tempURL else {
                    self.downloadProgress.removeValue(forKey: key)
                    self.downloadError = "Download returned no file."
                    return
                }
                do {
                    if FileManager.default.fileExists(atPath: dest.path) {
                        try FileManager.default.removeItem(at: dest)
                    }
                    try FileManager.default.moveItem(at: tempURL, to: dest)
                    self.downloadProgress.removeValue(forKey: key)
                    self.statusText = "Saved Surah \(surah) offline"
                } catch {
                    self.downloadProgress.removeValue(forKey: key)
                    self.downloadError = error.localizedDescription
                }
            }
        }
        downloadTasks[key] = task
        task.resume()
    }

    func cancelDownload(reciterId: String, surah: Int) {
        let key = downloadKey(reciterId: reciterId, surah: surah)
        downloadTasks[key]?.cancel()
        downloadTasks.removeValue(forKey: key)
        downloadProgress.removeValue(forKey: key)
    }

    func deleteDownload(reciterId: String, surah: Int) {
        let dest = localFileURL(reciterId: reciterId, surah: surah)
        try? FileManager.default.removeItem(at: dest)
    }

    private func updateNowPlaying(title: String, reciter: String) {
        MPNowPlayingInfoCenter.default().nowPlayingInfo = [
            MPMediaItemPropertyTitle: "\(selectedSurah). \(title)",
            MPMediaItemPropertyArtist: reciter,
            MPMediaItemPropertyAlbumTitle: "Ayah on Unlock",
            MPNowPlayingInfoPropertyPlaybackRate: isPlaying ? Double(playbackSpeed) : 0.0
        ]
    }

    private func configureRemoteCommands() {
        let center = MPRemoteCommandCenter.shared()
        center.playCommand.addTarget { [weak self] _ in
            Task { @MainActor in
                guard let self else { return }
                self.player?.rate = self.playbackSpeed
                self.player?.play()
                self.isPlaying = true
            }
            return .success
        }
        center.pauseCommand.addTarget { [weak self] _ in
            Task { @MainActor in
                guard let self else { return }
                self.player?.pause()
                self.isPlaying = false
            }
            return .success
        }
    }
}
