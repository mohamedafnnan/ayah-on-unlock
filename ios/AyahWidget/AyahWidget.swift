import SwiftUI
import WidgetKit

struct AyahEntry: TimelineEntry {
    let date: Date
    let ayah: DailyAyahLight
}

struct AyahTimelineProvider: TimelineProvider {
    func placeholder(in context: Context) -> AyahEntry {
        AyahEntry(date: .now, ayah: .fallback)
    }

    func getSnapshot(in context: Context, completion: @escaping (AyahEntry) -> Void) {
        completion(AyahEntry(date: .now, ayah: DailyAyahLight.loadBundledDailyAyah(for: .now)))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<AyahEntry>) -> Void) {
        let now = Date.now
        let ayah = DailyAyahLight.loadBundledDailyAyah(for: now)
        let nextDay = Calendar.current.startOfDay(for: Calendar.current.date(byAdding: .day, value: 1, to: now) ?? now.addingTimeInterval(86_400))
        let entry = AyahEntry(date: now, ayah: ayah)
        completion(Timeline(entries: [entry], policy: .after(nextDay)))
    }
}

struct AyahWidgetEntryView: View {
    @Environment(\.widgetFamily) private var family
    var entry: AyahEntry

    var body: some View {
        switch family {
        case .accessoryRectangular:
            VStack(alignment: .leading, spacing: 2) {
                Text(entry.ayah.referenceKey)
                    .font(.caption2.weight(.semibold))
                Text(entry.ayah.cleanEnglish)
                    .font(.caption2)
                    .lineLimit(3)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .containerBackground(for: .widget) { Color.clear }

        case .accessoryInline:
            Text("\(entry.ayah.referenceKey) · \(entry.ayah.cleanEnglish)")
                .containerBackground(for: .widget) { Color.clear }

        case .systemSmall:
            VStack(alignment: .leading, spacing: 6) {
                Text(entry.ayah.referenceKey)
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(Color(red: 0.965, green: 0.804, blue: 0.447))
                Text(entry.ayah.ar)
                    .font(.callout)
                    .lineLimit(3)
                    .multilineTextAlignment(.trailing)
                    .environment(\.layoutDirection, .rightToLeft)
                    .foregroundStyle(Color(red: 0.957, green: 0.965, blue: 0.945))
                    .frame(maxWidth: .infinity, alignment: .trailing)
                Spacer(minLength: 0)
                Text(entry.ayah.cleanEnglish)
                    .font(.caption2)
                    .lineLimit(2)
                    .foregroundStyle(Color(red: 0.72, green: 0.79, blue: 0.76))
            }
            .padding(12)
            .containerBackground(for: .widget) {
                Color(red: 0.071, green: 0.239, blue: 0.208)
            }

        default:
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    Text("Daily Ayah")
                        .font(.caption2.weight(.semibold))
                        .foregroundStyle(Color(red: 0.965, green: 0.804, blue: 0.447))
                    Spacer()
                    Text(entry.ayah.ref)
                        .font(.caption2)
                        .foregroundStyle(Color(red: 0.72, green: 0.79, blue: 0.76))
                }
                Text(entry.ayah.ar)
                    .font(.title3)
                    .lineLimit(2)
                    .multilineTextAlignment(.trailing)
                    .environment(\.layoutDirection, .rightToLeft)
                    .foregroundStyle(Color(red: 0.957, green: 0.965, blue: 0.945))
                    .frame(maxWidth: .infinity, alignment: .trailing)
                Text(entry.ayah.cleanEnglish)
                    .font(.caption)
                    .lineLimit(2)
                    .foregroundStyle(Color(red: 0.91, green: 0.94, blue: 0.92))
            }
            .padding(14)
            .containerBackground(for: .widget) {
                Color(red: 0.071, green: 0.239, blue: 0.208)
            }
        }
    }
}

@main
struct AyahWidget: Widget {
    let kind: String = "AyahWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: AyahTimelineProvider()) { entry in
            AyahWidgetEntryView(entry: entry)
        }
        .configurationDisplayName("Daily Ayah")
        .description("Displays a verified daily Qur’anic verse offline on your Lock Screen or Home Screen.")
        .supportedFamilies([.systemSmall, .systemMedium, .accessoryRectangular, .accessoryInline])
    }
}
