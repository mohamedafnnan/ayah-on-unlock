import SwiftUI

struct TopicsView: View {
    @Environment(ThemeManager.self) private var theme
    @Environment(QuranRepository.self) private var repository
    @Environment(\.colorScheme) private var systemScheme

    let onOpenAyah: (Ayah) -> Void
    @State private var query = ""
    @State private var selectedTopic: String?

    var body: some View {
        let colors = theme.colors(systemColorScheme: systemScheme)
        let ds = repository.dataset
        let allTopics = ds?.allTopics ?? []
        let filteredTopics = allTopics.filter {
            let q = query.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            return q.isEmpty || $0.lowercased().contains(q)
        }

        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                Text("Topic annotations are adapted from QSAC (CC BY 4.0) as browsing suggestions, not authoritative tafsir or scholarly classification.")
                    .font(.caption)
                    .foregroundStyle(colors.textSecondary)

                TextField("Search topics", text: $query)
                    .font(.subheadline)
                    .padding(.horizontal, 12)
                    .frame(minHeight: 48)
                    .editorialCard(colors: colors, radius: 10)

                if let topic = selectedTopic, let ds {
                    let matching = ds.verses.filter { $0.topics.contains(topic) }.prefix(30)
                    HStack {
                        Text("\(topic) (\(matching.count)+)")
                            .font(.headline)
                            .foregroundStyle(colors.textPrimary)
                        Spacer()
                        Button("All topics") { selectedTopic = nil }
                            .font(.caption.weight(.medium))
                            .foregroundStyle(colors.accent)
                    }
                    ForEach(Array(matching)) { ayah in
                        Button { onOpenAyah(ayah) } label: {
                            VStack(alignment: .leading, spacing: 4) {
                                Text("\(ayah.shortRef) · \(ayah.surahName)")
                                    .font(.caption.weight(.medium))
                                    .foregroundStyle(colors.accent)
                                Text(ayah.arabic)
                                    .font(.title3)
                                    .foregroundStyle(colors.textPrimary)
                                    .frame(maxWidth: .infinity, alignment: .trailing)
                                    .environment(\.layoutDirection, .rightToLeft)
                                Text(ayah.english)
                                    .font(.caption)
                                    .foregroundStyle(colors.textSecondary)
                                    .lineLimit(2)
                            }
                            .padding(12)
                            .editorialCard(colors: colors, radius: 12)
                        }
                        .buttonStyle(.plain)
                    }
                } else {
                    ForEach(filteredTopics, id: \.self) { topic in
                        let count = ds?.verses.filter { $0.topics.contains(topic) }.count ?? 0
                        Button {
                            selectedTopic = topic
                        } label: {
                            HStack {
                                Text(topic)
                                    .font(.subheadline.weight(.medium))
                                    .foregroundStyle(colors.textPrimary)
                                Spacer()
                                Text("\(count) ayahs")
                                    .font(.caption)
                                    .foregroundStyle(colors.textSecondary)
                            }
                            .padding(14)
                            .editorialCard(colors: colors, radius: 12)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .padding(16)
        }
        .background(colors.bgCanvas.ignoresSafeArea())
        .navigationTitle("Topics")
    }
}
