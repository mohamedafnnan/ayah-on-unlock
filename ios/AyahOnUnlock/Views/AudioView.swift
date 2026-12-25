import SwiftUI

struct AudioView: View {
    @Environment(ThemeManager.self) private var theme
    @Environment(QuranRepository.self) private var repository
    @Environment(AudioPlayerManager.self) private var audioManager
    @Environment(\.colorScheme) private var systemScheme

    var body: some View {
        @Bindable var bindableAudio = audioManager
        let colors = theme.colors(systemColorScheme: systemScheme)
        let surahs = repository.dataset?.surahs ?? []
        let selectedTitle = surahs.first { $0.number == audioManager.selectedSurah }?.name ?? "Surah \(audioManager.selectedSurah)"
        let downloaded = audioManager.downloadedSurahs(reciterId: audioManager.selectedReciterId)
        let currentDownloaded = audioManager.isDownloaded(reciterId: audioManager.selectedReciterId, surah: audioManager.selectedSurah)
        let dlKey = audioManager.downloadKey(reciterId: audioManager.selectedReciterId, surah: audioManager.selectedSurah)
        let isBusy = audioManager.downloadProgress[dlKey] != nil

        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text(AudioCatalog.disclosure)
                    .font(.caption)
                    .foregroundStyle(colors.textSecondary)

                VStack(alignment: .leading, spacing: 12) {
                    Text("Reciter")
                        .font(.caption.weight(.medium))
                        .foregroundStyle(colors.textSecondary)
                    Picker("Reciter", selection: $bindableAudio.selectedReciterId) {
                        ForEach(AudioCatalog.reciters) { r in
                            Text("\(r.name) (\(r.style))").tag(r.id)
                        }
                    }
                    .pickerStyle(.menu)

                    Text("Surah")
                        .font(.caption.weight(.medium))
                        .foregroundStyle(colors.textSecondary)
                    Picker("Surah", selection: $bindableAudio.selectedSurah) {
                        ForEach(surahs) { s in
                            Text("\(s.number). \(s.name)").tag(s.number)
                        }
                    }
                    .pickerStyle(.menu)

                    Text(audioManager.statusText)
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(colors.accent)

                    HStack(spacing: 8) {
                        Button("Prev") {
                            let prev = audioManager.selectedSurah <= 1 ? 114 : audioManager.selectedSurah - 1
                            let title = surahs.first { $0.number == prev }?.name ?? "Surah \(prev)"
                            audioManager.playSurah(prev, title: title)
                        }
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .background(RoundedRectangle(cornerRadius: 10).fill(colors.surfaceElevated))
                        .foregroundStyle(colors.textPrimary)

                        Button(audioManager.isPlaying ? "Pause" : "Play") {
                            audioManager.togglePlayPause(title: selectedTitle)
                        }
                        .fontWeight(.semibold)
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .background(RoundedRectangle(cornerRadius: 10).fill(colors.primary))
                        .foregroundStyle(colors.onPrimary)

                        Button("Next") {
                            let next = audioManager.selectedSurah >= 114 ? 1 : audioManager.selectedSurah + 1
                            let title = surahs.first { $0.number == next }?.name ?? "Surah \(next)"
                            audioManager.playSurah(next, title: title)
                        }
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .background(RoundedRectangle(cornerRadius: 10).fill(colors.surfaceElevated))
                        .foregroundStyle(colors.textPrimary)
                    }
                    .font(.subheadline)

                    Toggle("Repeat Surah", isOn: $bindableAudio.repeatSurah)
                        .font(.subheadline)
                        .foregroundStyle(colors.textPrimary)

                    Text("Playback speed")
                        .font(.caption.weight(.medium))
                        .foregroundStyle(colors.textSecondary)
                    HStack(spacing: 4) {
                        ForEach(AudioCatalog.speeds, id: \.self) { speed in
                            let selected = abs(audioManager.playbackSpeed - speed) < 0.01
                            Button {
                                audioManager.playbackSpeed = speed
                            } label: {
                                Text("\(String(format: "%.2g", speed))x")
                                    .font(.caption.weight(selected ? .semibold : .regular))
                                    .foregroundStyle(selected ? colors.onPrimary : colors.textSecondary)
                                    .frame(maxWidth: .infinity, minHeight: 40)
                                    .background(RoundedRectangle(cornerRadius: 8).fill(selected ? colors.primary : Color.clear))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(3)
                    .background(RoundedRectangle(cornerRadius: 12).fill(colors.surfaceElevated))
                }
                .padding(16)
                .editorialCard(colors: colors, radius: 18)

                VStack(alignment: .leading, spacing: 10) {
                    Text("Offline downloads")
                        .font(.headline)
                        .foregroundStyle(colors.textPrimary)
                    Text("Downloads are strictly user-initiated per Surah. \(downloaded.count) Surahs saved offline.")
                        .font(.caption)
                        .foregroundStyle(colors.textSecondary)
                    if let err = audioManager.downloadError {
                        Text(err).font(.caption).foregroundStyle(colors.statusDanger)
                    }
                    if isBusy {
                        Button("Cancel download") {
                            audioManager.cancelDownload(reciterId: audioManager.selectedReciterId, surah: audioManager.selectedSurah)
                        }
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .background(RoundedRectangle(cornerRadius: 10).fill(colors.surfaceElevated))
                        .foregroundStyle(colors.statusDanger)
                    } else if currentDownloaded {
                        Button("Delete Surah \(audioManager.selectedSurah)") {
                            audioManager.deleteDownload(reciterId: audioManager.selectedReciterId, surah: audioManager.selectedSurah)
                        }
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .background(RoundedRectangle(cornerRadius: 10).fill(colors.surfaceElevated))
                        .foregroundStyle(colors.statusDanger)
                    } else {
                        Button("Download Surah \(audioManager.selectedSurah)") {
                            audioManager.downloadSurah(reciterId: audioManager.selectedReciterId, surah: audioManager.selectedSurah)
                        }
                        .fontWeight(.medium)
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .background(RoundedRectangle(cornerRadius: 10).fill(colors.primary))
                        .foregroundStyle(colors.onPrimary)
                    }
                }
                .padding(16)
                .editorialCard(colors: colors, radius: 18)
            }
            .padding(16)
        }
        .background(colors.bgCanvas.ignoresSafeArea())
        .navigationTitle("Audio")
    }
}
