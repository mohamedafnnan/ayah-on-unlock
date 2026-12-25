import SwiftUI

struct PrayerQiblaView: View {
    @Environment(ThemeManager.self) private var theme
    @Environment(PrayerManager.self) private var prayerManager
    @Environment(\.colorScheme) private var systemScheme

    @State private var showCoordsSheet = false
    @State private var latDraft = ""
    @State private var lonDraft = ""

    var body: some View {
        @Bindable var bindablePrayer = prayerManager
        let colors = theme.colors(systemColorScheme: systemScheme)
        let slots = prayerManager.todaySlots()
        let next = prayerManager.nextPrayer()

        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                VStack(alignment: .leading, spacing: 10) {
                    Text(prayerManager.hasLocation ? "Location saved on device" : "Set a location")
                        .font(.headline)
                        .foregroundStyle(colors.textPrimary)
                    if let lat = prayerManager.latitude, let lon = prayerManager.longitude {
                        Text(String(format: "%.3f°, %.3f°", lat, lon))
                            .font(.caption)
                            .foregroundStyle(colors.textSecondary)
                    }
                    HStack(spacing: 8) {
                        Button("Current location") { prayerManager.requestLocation() }
                            .frame(maxWidth: .infinity, minHeight: 44)
                            .background(RoundedRectangle(cornerRadius: 10).fill(colors.primary))
                            .foregroundStyle(colors.onPrimary)
                        Button("Coordinates") {
                            latDraft = prayerManager.latitude.map { String($0) } ?? ""
                            lonDraft = prayerManager.longitude.map { String($0) } ?? ""
                            showCoordsSheet = true
                        }
                        .frame(maxWidth: .infinity, minHeight: 44)
                        .background(RoundedRectangle(cornerRadius: 10).fill(colors.surfaceElevated))
                        .foregroundStyle(colors.accent)
                    }
                    .font(.caption.weight(.medium))
                    if let note = prayerManager.statusNote {
                        Text(note).font(.caption).foregroundStyle(colors.textSecondary)
                    }
                }
                .padding(16)
                .editorialCard(colors: colors, radius: 18)

                // Qibla compass
                VStack(spacing: 12) {
                    HStack {
                        Label("Qibla", systemImage: "safari")
                            .font(.headline)
                            .foregroundStyle(colors.textPrimary)
                        Spacer()
                        if let bearing = prayerManager.qiblaBearing {
                            Text(String(format: "%.1f°", bearing))
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(colors.accent)
                        }
                    }
                    if let bearing = prayerManager.qiblaBearing {
                        ZStack {
                            Circle()
                                .stroke(colors.borderSubtle, lineWidth: 2)
                                .frame(width: 160, height: 160)
                            Image(systemName: "location.north.fill")
                                .font(.system(size: 46))
                                .foregroundStyle(colors.accent)
                                .rotationEffect(.degrees(bearing - prayerManager.headingDegrees))
                        }
                        .padding(.vertical, 8)
                    } else {
                        Text("Set a location to show the Qibla bearing.")
                            .font(.caption)
                            .foregroundStyle(colors.textSecondary)
                    }
                }
                .padding(16)
                .editorialCard(colors: colors, radius: 18)

                // Today's schedule
                VStack(alignment: .leading, spacing: 8) {
                    Label("Today", systemImage: "calendar")
                        .font(.headline)
                        .foregroundStyle(colors.textPrimary)
                    if slots.isEmpty {
                        Text("Set a location above to calculate prayer times.")
                            .font(.subheadline)
                            .foregroundStyle(colors.textSecondary)
                    } else {
                        ForEach(slots) { slot in
                            let isNext = slot.name == next?.name
                            HStack {
                                Text(slot.name)
                                    .font(.subheadline.weight(isNext ? .semibold : .regular))
                                    .foregroundStyle(isNext ? colors.accent : colors.textPrimary)
                                Spacer()
                                Text(slot.time.formatted(date: .omitted, time: .shortened))
                                    .font(.subheadline.weight(isNext ? .semibold : .regular))
                                    .foregroundStyle(isNext ? colors.accent : colors.textSecondary)
                            }
                            .padding(.vertical, 4)
                        }
                    }
                }
                .padding(16)
                .editorialCard(colors: colors, radius: 18)

                VStack(alignment: .leading, spacing: 10) {
                    Text("Calculation settings")
                        .font(.headline)
                        .foregroundStyle(colors.textPrimary)
                    Picker("Method", selection: $bindablePrayer.method) {
                        ForEach(PrayerCalcMethod.allCases) { m in
                            Text(m.label).tag(m)
                        }
                    }
                    Toggle("Hanafi Asr calculation", isOn: $bindablePrayer.useHanafi)
                        .font(.subheadline)
                        .foregroundStyle(colors.textPrimary)
                    Text("Calculated times may differ from local mosque timetables or moon-sighting conventions.")
                        .font(.caption2)
                        .foregroundStyle(colors.textMuted)
                }
                .padding(16)
                .editorialCard(colors: colors, radius: 18)
            }
            .padding(16)
        }
        .background(colors.bgCanvas.ignoresSafeArea())
        .navigationTitle("Prayer times")
        .onAppear { prayerManager.startHeading() }
        .onDisappear { prayerManager.stopHeading() }
        .sheet(isPresented: $showCoordsSheet) {
            NavigationStack {
                Form {
                    TextField("Latitude (e.g. 21.4225)", text: $latDraft)
                        .keyboardType(.decimalPad)
                    TextField("Longitude (e.g. 39.8262)", text: $lonDraft)
                        .keyboardType(.decimalPad)
                }
                .navigationTitle("Enter Coordinates")
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button("Cancel") { showCoordsSheet = false } }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Save") {
                            if let lat = Double(latDraft), let lon = Double(lonDraft),
                               (-90...90).contains(lat), (-180...180).contains(lon) {
                                prayerManager.setManualCoordinates(lat: lat, lon: lon, label: nil)
                                showCoordsSheet = false
                            }
                        }
                    }
                }
            }
        }
    }
}
