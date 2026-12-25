import SwiftUI
import UIKit

struct DuasView: View {
    @Environment(ThemeManager.self) private var theme
    @Environment(QuranRepository.self) private var repository
    @Environment(\.colorScheme) private var systemScheme

    @State private var query = ""
    @State private var selectedCategory: String?
    @State private var expandedID: String?

    var body: some View {
        let colors = theme.colors(systemColorScheme: systemScheme)
        let duas = repository.dataset?.duas ?? []
        let categories = Array(Set(duas.map(\.category))).sorted()
        let filtered = duas.filter { d in
            let catOK = selectedCategory == nil || d.category == selectedCategory
            let q = query.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            let qOK = q.isEmpty || d.occasion.lowercased().contains(q) || d.meaning.lowercased().contains(q) ||
                d.sourceRef.lowercased().contains(q)
            return catOK && qOK
        }

        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                TextField("Search duas", text: $query)
                    .font(.subheadline)
                    .padding(.horizontal, 12)
                    .frame(minHeight: 48)
                    .editorialCard(colors: colors, radius: 10)

                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(categories, id: \.self) { cat in
                            let count = duas.filter { $0.category == cat }.count
                            let selected = selectedCategory == cat
                            Button {
                                selectedCategory = selected ? nil : cat
                            } label: {
                                Text("\(cat) · \(count)")
                                    .font(.caption.weight(.medium))
                                    .foregroundStyle(selected ? colors.onPrimary : colors.textPrimary)
                                    .padding(.horizontal, 14)
                                    .frame(minHeight: 40)
                                    .background(Capsule().fill(selected ? colors.primary : colors.surfaceElevated))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }

                ForEach(filtered) { dua in
                    let expanded = expandedID == dua.id
                    VStack(alignment: .leading, spacing: 8) {
                        Button {
                            expandedID = expanded ? nil : dua.id
                        } label: {
                            VStack(alignment: .leading, spacing: 6) {
                                Text(dua.occasion)
                                    .font(.subheadline.weight(.medium))
                                    .foregroundStyle(colors.textPrimary)
                                Text(dua.meaning)
                                    .font(.caption)
                                    .foregroundStyle(colors.textSecondary)
                                    .lineLimit(expanded ? nil : 2)
                                Text(dua.isQuranic ? "Qur’anic Supplication" : "Prophetic Supplication (Hadith)")
                                    .font(.caption2.weight(.medium))
                                    .foregroundStyle(dua.isQuranic ? colors.accent : colors.accentWarm)
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 4)
                                    .background(Capsule().fill(dua.isQuranic ? colors.surfaceSelected : colors.surfaceElevated))
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)
                        }
                        .buttonStyle(.plain)

                        if expanded {
                            Text(dua.arabic)
                                .font(.title2)
                                .foregroundStyle(colors.textPrimary)
                                .lineSpacing(12)
                                .environment(\.layoutDirection, .rightToLeft)
                                .frame(maxWidth: .infinity, alignment: .trailing)
                                .padding(.vertical, 6)
                            if !dua.transliteration.isEmpty {
                                Text(dua.transliteration)
                                    .font(.caption)
                                    .foregroundStyle(colors.accent)
                            }
                            Text("Source: \(dua.sourceRef)")
                                .font(.caption2)
                                .foregroundStyle(colors.textSecondary)
                            if !dua.notes.isEmpty {
                                Text(dua.notes)
                                    .font(.caption2)
                                    .foregroundStyle(colors.textMuted)
                            }
                            HStack(spacing: 12) {
                                Button("Copy") {
                                    UIPasteboard.general.string = "\(dua.arabic)\n\n\(dua.meaning)\n\n\(dua.sourceRef)"
                                }
                                .font(.caption.weight(.medium))
                                .foregroundStyle(colors.accent)
                                ShareLink(item: "\(dua.occasion)\n\n\(dua.arabic)\n\n\(dua.meaning)\n\nSource: \(dua.sourceRef)") {
                                    Text("Share")
                                        .font(.caption.weight(.medium))
                                        .foregroundStyle(colors.accent)
                                }
                            }
                        }
                    }
                    .padding(14)
                    .editorialCard(colors: colors, radius: 14)
                }
            }
            .padding(16)
        }
        .background(colors.bgCanvas.ignoresSafeArea())
        .navigationTitle("Duas & Zikr")
    }
}
