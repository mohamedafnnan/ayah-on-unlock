import SwiftUI

struct QuranTabView: View {
    @Environment(ThemeManager.self) private var theme
    @Environment(QuranRepository.self) private var repository
    @Environment(\.colorScheme) private var systemScheme

    @Binding var path: NavigationPath
    @State private var query = ""

    var body: some View {
        let colors = theme.colors(systemColorScheme: systemScheme)
        NavigationStack(path: $path) {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    TextField("Search Surah or ayah (e.g. 2:255)", text: $query)
                        .font(.subheadline)
                        .foregroundStyle(colors.textPrimary)
                        .padding(.horizontal, 14)
                        .frame(minHeight: 48)
                        .editorialCard(colors: colors, radius: 10)
                        .padding(.horizontal, 16)

                    if let ds = repository.dataset {
                        let filtered = filteredSurahs(ds.surahs)
                        LazyVStack(spacing: 0) {
                            ForEach(filtered) { surah in
                                Button {
                                    if let first = ds.versesBySurah[surah.number]?.first {
                                        path.append(first)
                                    }
                                } label: {
                                    HStack(spacing: 14) {
                                        Text("\(surah.number)")
                                            .font(.caption.weight(.medium))
                                            .foregroundStyle(colors.accent)
                                            .frame(width: 34, height: 34)
                                            .background(Circle().fill(colors.surfaceSelected))
                                        VStack(alignment: .leading, spacing: 2) {
                                            Text(surah.name)
                                                .font(.subheadline.weight(.medium))
                                                .foregroundStyle(colors.textPrimary)
                                            Text("\(surah.ayahCount) ayahs · Juz \(surah.startJuz) · p.\(surah.startPage)")
                                                .font(.caption)
                                                .foregroundStyle(colors.textMuted)
                                        }
                                        Spacer()
                                        Image(systemName: "chevron.right")
                                            .font(.caption)
                                            .foregroundStyle(colors.textMuted)
                                    }
                                    .padding(.horizontal, 16)
                                    .padding(.vertical, 12)
                                }
                                .buttonStyle(.plain)
                                Divider().overlay(colors.borderSubtle).padding(.leading, 64)
                            }
                        }
                    }
                }
                .padding(.vertical, 8)
            }
            .background(colors.bgCanvas.ignoresSafeArea())
            .navigationTitle("The Qur’an")
            .navigationDestination(for: Ayah.self) { ayah in
                SurahReaderView(initialAyah: ayah)
            }
        }
    }

    private func filteredSurahs(_ surahs: [SurahSummary]) -> [SurahSummary] {
        let q = query.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard !q.isEmpty else { return surahs }
        return surahs.filter {
            $0.name.lowercased().contains(q) || "\($0.number)".contains(q)
        }
    }
}
