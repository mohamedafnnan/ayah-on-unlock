import Photos
import SwiftUI
import UIKit

struct WallpaperCardView: View {
    let arabic: String
    let translation: String
    let reference: String
    let preset: WallpaperPreset
    let showArabic: Bool
    let showTranslation: Bool
    let showReference: Bool
    let isMalayalam: Bool
    let textScale: CGFloat

    var body: some View {
        ZStack {
            preset.backgroundColor
            VStack(spacing: 24 * textScale) {
                if showArabic {
                    Text(arabic)
                        .font(.system(size: 38 * textScale, weight: .regular))
                        .multilineTextAlignment(.center)
                        .lineSpacing(18 * textScale)
                        .environment(\.layoutDirection, .rightToLeft)
                        .foregroundStyle(preset.foregroundColor)
                }
                if showTranslation {
                    Text(translation)
                        .font(
                            isMalayalam
                                ? .custom(DesignTokens.malayalamFontName, size: 22 * textScale)
                                : .system(size: 23 * textScale, weight: .regular)
                        )
                        .multilineTextAlignment(.center)
                        .lineSpacing(8 * textScale)
                        .foregroundStyle(preset.foregroundColor.opacity(0.92))
                }
                if showReference {
                    Text(reference)
                        .font(.system(size: 16 * textScale, weight: .medium))
                        .tracking(0.6)
                        .foregroundStyle(preset.mutedColor)
                        .padding(.top, 6)
                }
            }
            .padding(.horizontal, 56)
            .padding(.vertical, 120)
        }
    }
}

@MainActor
enum WallpaperExporter {
    static func renderImage(
        ayah: Ayah,
        language: TranslationLanguage,
        preset: WallpaperPreset,
        showArabic: Bool,
        showTranslation: Bool,
        showReference: Bool,
        textScale: CGFloat
    ) -> UIImage? {
        let view = WallpaperCardView(
            arabic: ayah.arabic,
            translation: ayah.translation(for: language),
            reference: ayah.reference,
            preset: preset,
            showArabic: showArabic,
            showTranslation: showTranslation,
            showReference: showReference,
            isMalayalam: language == .malayalam,
            textScale: textScale
        )
        .frame(width: 1290, height: 2796)

        let renderer = ImageRenderer(content: view)
        renderer.scale = 1.0
        return renderer.uiImage
    }

    static func saveToPhotos(_ image: UIImage) async throws {
        let status = await PHPhotoLibrary.requestAuthorization(for: .addOnly)
        guard status == .authorized || status == .limited else {
            throw NSError(
                domain: "WallpaperExporter",
                code: 403,
                userInfo: [NSLocalizedDescriptionKey: "Photo Library permission denied. Enable it in Settings to save wallpapers."]
            )
        }
        try await PHPhotoLibrary.shared().performChanges {
            PHAssetChangeRequest.creationRequestForAsset(from: image)
        }
    }
}
