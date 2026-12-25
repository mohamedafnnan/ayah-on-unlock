import SwiftUI

struct AboutSourcesView: View {
    @Environment(ThemeManager.self) private var theme
    @Environment(\.colorScheme) private var systemScheme

    var body: some View {
        let colors = theme.colors(systemColorScheme: systemScheme)
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                VStack(alignment: .leading, spacing: 8) {
                    Text("Ayah on Unlock (iOS)")
                        .font(.headline)
                        .foregroundStyle(colors.textPrimary)
                    Text("Offline-first Qur’an companion built around REMEMBER, READ, and LEARN. Zero accounts, ads, or analytics.")
                        .font(.subheadline)
                        .foregroundStyle(colors.textSecondary)
                }
                .padding(16)
                .editorialCard(colors: colors, radius: 16)

                VStack(alignment: .leading, spacing: 10) {
                    Text("Sources & Licenses (Offline)")
                        .font(.headline)
                        .foregroundStyle(colors.textPrimary)
                    sourceRow("Arabic Qur’an Text", "Tanzil Hafs (tanzil.net) · CC BY 3.0", colors: colors)
                    sourceRow("English Translation", "Saheeh International (bundled; redistribution terms noted for review)", colors: colors)
                    sourceRow("Malayalam Translation", "QuranEnc v1.0.3 (Abdul Hamid Haidar & Kunhi Muhammad) with bundled footnotes", colors: colors)
                    sourceRow("Tafsir (English)", "Al-Mukhtasar · Tafsir Center (tafsir.net) · CC BY 4.0", colors: colors)
                    sourceRow("Structure Metadata", "quran-meta v7.0.0 (604 pages, 30 Juz, 60 Hizb, 556 Ruku)", colors: colors)
                    sourceRow("Topics", "Adapted from QSAC (CC BY 4.0) as browsing suggestions, not authoritative tafsir", colors: colors)
                    sourceRow("Malayalam Font", "Noto Sans Malayalam (SIL Open Font License 1.1)", colors: colors)
                    sourceRow("Prayer Calculations", "Adhan Swift (batoulapps/adhan-swift, MIT License)", colors: colors)
                    sourceRow("Surah Audio", "Islamic Network CDN (cdn.islamic.network) — Surah-level MP3 only; no fabricated ayah timestamps", colors: colors)
                }
                .padding(16)
                .editorialCard(colors: colors, radius: 16)

                Text("Integrity note: All religious texts are bundled directly from the repository’s verified baseline assets. Human scholarly review and licensing checks remain tracked in the repository docs.")
                    .font(.caption)
                    .foregroundStyle(colors.textMuted)
            }
            .padding(16)
        }
        .background(colors.bgCanvas.ignoresSafeArea())
        .navigationTitle("Sources & Licenses")
    }

    private func sourceRow(_ title: String, _ detail: String, colors: ThemeColors) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title)
                .font(.caption.weight(.semibold))
                .foregroundStyle(colors.accent)
            Text(detail)
                .font(.caption)
                .foregroundStyle(colors.textSecondary)
        }
    }
}
