import SwiftUI
import UniformTypeIdentifiers

struct LibraryView: View {
    @Environment(ThemeManager.self) private var theme
    @Environment(QuranRepository.self) private var repository
    @Environment(UserStore.self) private var userStore
    @Environment(\.colorScheme) private var systemScheme

    let onOpenAyah: (Ayah) -> Void
    let onOpenQuran: () -> Void

    @State private var filter = "all"
    @State private var sortOrder = "recent"
    @State private var query = ""
    @State private var showExporter = false
    @State private var showImporter = false
    @State private var statusBanner: String?

    var body: some View {
        let colors = theme.colors(systemColorScheme: systemScheme)
        let ds = repository.dataset
        let allKeys = userStore.bookmarks.union(userStore.pins).union(Set(userStore.notes.keys))
        let filteredKeys = allKeys.filter { key in
            switch filter {
            case "bookmarks": userStore.bookmarks.contains(key)
            case "pins": userStore.pins.contains(key)
            case "notes": userStore.notes[key] != nil
            default: true
            }
        }
        let verses = filteredKeys.compactMap { ds?.versesByKey[$0] }
            .filter {
                let q = query.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
                guard !q.isEmpty else { return true }
                return $0.shortRef.contains(q) || $0.surahName.lowercased().contains(q) ||
                    $0.english.lowercased().contains(q) ||
                    (userStore.notes[$0.key]?.text.lowercased().contains(q) ?? false)
            }
            .sorted { a, b in
                sortOrder == "surah"
                    ? (a.chapterNumber, a.ayahNumber) < (b.chapterNumber, b.ayahNumber)
                    : a.key > b.key
            }

        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text("\(userStore.bookmarks.count) bookmarks · \(userStore.pins.count) pins · \(userStore.notes.count) notes")
                        .font(.caption)
                        .foregroundStyle(colors.textSecondary)

                    HStack(spacing: 8) {
                        Picker("Filter", selection: $filter) {
                            Text("All saved").tag("all")
                            Text("Bookmarks").tag("bookmarks")
                            Text("Pinned").tag("pins")
                            Text("Notes").tag("notes")
                        }
                        .pickerStyle(.menu)
                        .frame(maxWidth: .infinity, minHeight: 44)
                        .editorialCard(colors: colors, radius: 10)

                        Picker("Sort", selection: $sortOrder) {
                            Text("Sort: Recent").tag("recent")
                            Text("Sort: Surah").tag("surah")
                        }
                        .pickerStyle(.menu)
                        .frame(maxWidth: .infinity, minHeight: 44)
                        .editorialCard(colors: colors, radius: 10)
                    }

                    if !allKeys.isEmpty {
                        TextField("Search saved ayahs or notes", text: $query)
                            .font(.subheadline)
                            .padding(.horizontal, 12)
                            .frame(minHeight: 48)
                            .editorialCard(colors: colors, radius: 10)
                    }

                    if verses.isEmpty {
                        VStack(alignment: .leading, spacing: 12) {
                            Text("No saved ayahs yet. Save an ayah from the Qur’an reader.")
                                .font(.subheadline)
                                .foregroundStyle(colors.textSecondary)
                            Button("Open Qur’an", action: onOpenQuran)
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(colors.accent)
                                .frame(maxWidth: .infinity, minHeight: 48)
                                .background(RoundedRectangle(cornerRadius: 10).fill(colors.surfaceElevated))
                        }
                        .padding(16)
                        .editorialCard(colors: colors, radius: 14)
                    } else {
                        ForEach(verses) { ayah in
                            VStack(alignment: .leading, spacing: 8) {
                                HStack {
                                    Text(ayah.reference)
                                        .font(.subheadline.weight(.medium))
                                        .foregroundStyle(colors.textPrimary)
                                    Spacer()
                                    Button("Open") { onOpenAyah(ayah) }
                                        .font(.caption.weight(.medium))
                                        .foregroundStyle(colors.accent)
                                }
                                Text(ayah.arabic)
                                    .font(.title3)
                                    .foregroundStyle(colors.textPrimary)
                                    .frame(maxWidth: .infinity, alignment: .trailing)
                                    .environment(\.layoutDirection, .rightToLeft)
                                Text(ayah.translation(for: userStore.translationLanguage))
                                    .font(.caption)
                                    .foregroundStyle(colors.textSecondary)
                                if let note = userStore.notes[ayah.key] {
                                    Text("Note: \(note.text)")
                                        .font(.caption)
                                        .foregroundStyle(colors.accentWarm)
                                }
                                if userStore.bookmarks.contains(ayah.key) {
                                    Button("Remove bookmark") {
                                        userStore.toggleBookmark(ayah.key)
                                    }
                                    .font(.caption)
                                    .foregroundStyle(colors.statusDanger)
                                }
                            }
                            .padding(14)
                            .editorialCard(colors: colors, radius: 14)
                        }
                    }

                    HStack(spacing: 8) {
                        Button("Export Backup") { showExporter = true }
                            .frame(maxWidth: .infinity, minHeight: 46)
                            .background(RoundedRectangle(cornerRadius: 10).fill(colors.surfaceElevated))
                            .foregroundStyle(colors.accent)
                        Button("Import Backup") { showImporter = true }
                            .frame(maxWidth: .infinity, minHeight: 46)
                            .background(RoundedRectangle(cornerRadius: 10).fill(colors.surfaceElevated))
                            .foregroundStyle(colors.accent)
                    }
                    .font(.caption.weight(.medium))

                    if let statusBanner {
                        Text(statusBanner)
                            .font(.caption)
                            .foregroundStyle(colors.textSecondary)
                    }
                }
                .padding(16)
            }
            .background(colors.bgCanvas.ignoresSafeArea())
            .navigationTitle("Library")
            .fileExporter(
                isPresented: $showExporter,
                document: JSONBackupDocument(data: userStore.exportBackupJSON() ?? Data()),
                contentType: .json,
                defaultFilename: "ayah-on-unlock-backup.json"
            ) { result in
                switch result {
                case .success: statusBanner = "Backup exported."
                case .failure(let err): statusBanner = "Export failed: \(err.localizedDescription)"
                }
            }
            .fileImporter(isPresented: $showImporter, allowedContentTypes: [.json]) { result in
                switch result {
                case .success(let url):
                    if url.startAccessingSecurityScopedResource() {
                        defer { url.stopAccessingSecurityScopedResource() }
                        do {
                            let data = try Data(contentsOf: url)
                            try userStore.importBackupJSON(data, replace: false)
                            statusBanner = "Backup merged."
                        } catch {
                            statusBanner = "Import failed: \(error.localizedDescription)"
                        }
                    }
                case .failure(let err):
                    statusBanner = "Import failed: \(err.localizedDescription)"
                }
            }
        }
    }
}

struct JSONBackupDocument: FileDocument {
    static var readableContentTypes: [UTType] { [.json] }
    var data: Data

    init(data: Data) { self.data = data }

    init(configuration: ReadConfiguration) throws {
        data = configuration.file.regularFileContents ?? Data()
    }

    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents: data)
    }
}
