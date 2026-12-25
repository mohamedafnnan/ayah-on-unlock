import AppIntents
import SwiftUI
import WidgetKit

enum AyahRefreshOption: String, AppEnum {
    case every15Minutes
    case every30Minutes
    case hourly
    case every3Hours
    case every6Hours
    case every12Hours
    case daily
    case weekly

    static var typeDisplayRepresentation = TypeDisplayRepresentation(name: "Refresh Interval")

    static var caseDisplayRepresentations: [AyahRefreshOption: DisplayRepresentation] = [
        .every15Minutes: "Every 15 minutes",
        .every30Minutes: "Every 30 minutes",
        .hourly: "Every hour",
        .every3Hours: "Every 3 hours",
        .every6Hours: "Every 6 hours",
        .every12Hours: "Every 12 hours",
        .daily: "Once a day",
        .weekly: "Once a week"
    ]

    var refreshInterval: AyahRefreshInterval {
        switch self {
        case .every15Minutes: .every15Minutes
        case .every30Minutes: .every30Minutes
        case .hourly: .hourly
        case .every3Hours: .every3Hours
        case .every6Hours: .every6Hours
        case .every12Hours: .every12Hours
        case .daily: .daily
        case .weekly: .weekly
        }
    }
}

struct AyahWidgetConfigIntent: WidgetConfigurationIntent {
    static var title: LocalizedStringResource = "Ayah Refresh Schedule"
    static var description = IntentDescription("Choose how often the Lock Screen or Home Screen widget rotates to a new ayah.")

    @Parameter(title: "Refresh every", default: .daily)
    var interval: AyahRefreshOption
}

struct AyahEntry: TimelineEntry {
    let date: Date
    let ayah: DailyAyahLight
}

struct AyahTimelineProvider: AppIntentTimelineProvider {
    func placeholder(in context: Context) -> AyahEntry {
        AyahEntry(date: .now, ayah: .fallback)
    }

    func snapshot(for configuration: AyahWidgetConfigIntent, in context: Context) async -> AyahEntry {
        let interval = configuration.interval.refreshInterval
        return AyahEntry(date: .now, ayah: DailyAyahLight.loadBundledAyah(for: .now, interval: interval))
    }

    func timeline(for configuration: AyahWidgetConfigIntent, in context: Context) async -> Timeline<AyahEntry> {
        let now = Date.now
        let interval = configuration.interval.refreshInterval
        let stepSeconds = TimeInterval(interval.seconds)
        let verses = DailyAyahLight.loadBundledVerses()

        let entryCount: Int = switch interval {
        case .every15Minutes, .every30Minutes, .hourly: 12
        case .every3Hours, .every6Hours, .every12Hours: 8
        case .daily, .weekly: 7
        }

        let currentBucket = DailyAyahLight.bucket(for: now, interval: interval)
        let entries: [AyahEntry] = (0..<entryCount).map { offset in
            let entryDate = offset == 0
                ? now
                : Date(timeIntervalSince1970: Double(currentBucket + Int64(offset)) * stepSeconds)
            let ayah = DailyAyahLight.pickAyah(from: verses, at: entryDate, interval: interval)
            return AyahEntry(date: entryDate, ayah: ayah)
        }

        return Timeline(entries: entries, policy: .atEnd)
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
                    Text("Ayah")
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
        AppIntentConfiguration(
            kind: kind,
            intent: AyahWidgetConfigIntent.self,
            provider: AyahTimelineProvider()
        ) { entry in
            AyahWidgetEntryView(entry: entry)
        }
        .configurationDisplayName("Ayah on Unlock")
        .description("Displays a verified Qur’anic verse offline and refreshes on your chosen schedule.")
        .supportedFamilies([.systemSmall, .systemMedium, .accessoryRectangular, .accessoryInline])
    }
}
