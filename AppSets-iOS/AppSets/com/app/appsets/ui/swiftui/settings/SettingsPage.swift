import SwiftUI

struct SettingsPage: View {

    let onBackClickListener: () -> Void

    @Environment(MainViewModel.self) var viewModel: MainViewModel

    @State private var showServerConfig: Bool = false
    @State private var showLogsAlert: Bool = false
    @State private var logsAlertMessage: String = ""

    init(onBackClick: @escaping () -> Void) {
        self.onBackClickListener = onBackClick
    }

    private var settings: AppSettings {
        AppSettings.Instance
    }

    var body: some View {
        VStack(spacing: 0) {
            BackActionTopBar(
                backText: "settings",
                onBackClick: onBackClickListener
            )
            .padding(.bottom, -DesignTopBarHeight)

            ScrollView {
                VStack(spacing: 0) {
                    Spacer().frame(height: DesignTopBarHeight)

                    sessionSection

                    settingsDivider

                    interfaceEffectSection

                    settingsDivider

                    homePageSection

                    settingsDivider

                    serverSection

                    settingsDivider

                    logsSection

                    settingsDivider

                    SettingsGroup(title: "Permissions and Privacy") {
                        SettingsClickableItem(
                            icon: "hand.raised",
                            title: "Check",
                            onClick: {
                                viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.PrivacyPage)
                            }
                        )
                    }

                    settingsDivider

                    SettingsGroup(title: "About") {
                        SettingsClickableItem(
                            icon: "info.circle",
                            title: "Check",
                            onClick: {
                                viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.AboutPage)
                            }
                        )
                    }

                    Spacer().frame(height: 32)
                }
                .frame(maxWidth: 560)
                .frame(maxWidth: .infinity)
            }
            .scrollIndicators(.hidden)
        }
        .frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity)
        .edgesIgnoringSafeArea(.all)
        .sheet(isPresented: $showServerConfig) {
            ServerConfigSheet(
                initialUrl: currentServerUrl,
                onSave: { schema, host, port in
                    AppConfig.Instance.updateServer(schema: schema, host: host, port: port)
                    showServerConfig = false
                },
                onCancel: {
                    showServerConfig = false
                }
            )
            .presentationDetents([.medium])
        }
        .alert("Logs", isPresented: $showLogsAlert) {
            Button("ok", role: .cancel) {}
        } message: {
            Text(logsAlertMessage)
        }
    }

    private var settingsDivider: some View {
        Divider()
            .padding(.horizontal, 24)
            .padding(.vertical, 8)
    }

    // MARK: - Session

    private var sessionSection: some View {
        SettingsGroup(title: "Session") {
            SettingsChoiceItem(
                icon: "bubble.left.and.bubble.right",
                title: "Chat Bubble Alignment",
                choices: ["Start/End", "All Start", "All End"],
                selectedIndex: bubbleAlignmentBinding
            )
            SettingsChoiceItem(
                icon: "checkmark.seal",
                title: "Message Reliability",
                subtitle: "Enable background IM",
                choices: ["Yes", "No"],
                selectedIndex: boolBinding(\.isBackgroundIMEnable)
            )
            SettingsChoiceItem(
                icon: "clock",
                title: "Show Time",
                choices: ["Show", "Hide"],
                selectedIndex: boolBinding(\.isImMessageShowDate)
            )
            SettingsChoiceItem(
                icon: "paperplane",
                title: "Data Sending Method",
                choices: ["Relay Delivery", "Send Directly"],
                selectedIndex: deliveryTypeBinding
            )
        }
    }

    private var bubbleAlignmentBinding: Binding<Int> {
        Binding(
            get: {
                switch settings.imBubbleAlignment {
                case AppSettings.IM_BUBBLE_ALIGNMENT_ALL_START: return 1
                case AppSettings.IM_BUBBLE_ALIGNMENT_ALL_END: return 2
                default: return 0
                }
            },
            set: { index in
                switch index {
                case 1: settings.imBubbleAlignment = AppSettings.IM_BUBBLE_ALIGNMENT_ALL_START
                case 2: settings.imBubbleAlignment = AppSettings.IM_BUBBLE_ALIGNMENT_ALL_END
                default: settings.imBubbleAlignment = AppSettings.IM_BUBBLE_ALIGNMENT_START_END
                }
            }
        )
    }

    private var deliveryTypeBinding: Binding<Int> {
        Binding(
            get: {
                settings.imMessageDeliveryType == AppSettings.IM_MESSAGE_DELIVERY_TYPE_DI ? 1 : 0
            },
            set: { index in
                settings.imMessageDeliveryType = index == 1
                    ? AppSettings.IM_MESSAGE_DELIVERY_TYPE_DI
                    : AppSettings.IM_MESSAGE_DELIVERY_TYPE_RT
            }
        )
    }

    // MARK: - Interface effect

    private var hazeTypeBinding: Binding<Int> {
        Binding(
            get: {
                settings.hazeEffectType == AppSettings.HAZE_EFFECT_TYPE_BLUR ? 1 : 0
            },
            set: { index in
                settings.hazeEffectType = index == 1
                    ? AppSettings.HAZE_EFFECT_TYPE_BLUR
                    : AppSettings.HAZE_EFFECT_TYPE_GLASS
            }
        )
    }

    private var hazeIntensityBinding: Binding<Double> {
        Binding(
            get: { settings.hazeEffectIntensity },
            set: { settings.hazeEffectIntensity = $0 }
        )
    }

    private var interfaceEffectSection: some View {
        SettingsGroup(title: "Interface Effect") {
            SettingsChoiceItem(
                icon: "sparkles",
                title: "Haze Effect Type",
                choices: ["Glass", "Blur"],
                selectedIndex: hazeTypeBinding
            )
            SettingsSliderItem(
                icon: "slider.horizontal.3",
                title: "Haze Effect Intensity",
                subtitle: "Controls the translucency of translucent surfaces",
                value: hazeIntensityBinding
            )
            hazeEffectPreview
                .padding(.horizontal, 24)
                .padding(.vertical, 12)
        }
    }

    private var hazeEffectPreview: some View {
        ZStack {
            LinearGradient(
                colors: [
                    Color(red: 0.38, green: 0.40, blue: 0.95),
                    Color(red: 0.22, green: 0.74, blue: 0.97),
                    Color(red: 0.96, green: 0.62, blue: 0.04)
                ],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
            Circle()
                .fill(Color(red: 1.0, green: 0.37, blue: 0.38))
                .frame(width: 72, height: 72)
                .offset(x: -110, y: -20)
            Circle()
                .fill(Color(red: 0.20, green: 0.83, blue: 0.60))
                .frame(width: 58, height: 58)
                .offset(x: 120, y: -30)
            RoundedRectangle(cornerRadius: 24)
                .fill(Color(red: 1.0, green: 0.85, blue: 0.24))
                .frame(width: 60, height: 48)
                .offset(x: 80, y: 44)

            RoundedRectangle(cornerRadius: 24)
                .fill(hazePreviewFill)
                .frame(width: 212, height: 76)
                .overlay(
                    RoundedRectangle(cornerRadius: 24)
                        .stroke(.white.opacity(0.28), lineWidth: 1)
                )
        }
        .frame(height: 148)
        .clipShape(RoundedRectangle(cornerRadius: 24))
    }

    private var hazePreviewFill: AnyShapeStyle {
        if settings.hazeEffectType == AppSettings.HAZE_EFFECT_TYPE_GLASS {
            return AnyShapeStyle(.ultraThinMaterial)
        }
        return AnyShapeStyle(Theme.colorSchema.surface.opacity(0.55 + settings.hazeEffectIntensity * 0.3))
    }

    // MARK: - Home page

    private var homePageSection: some View {
        SettingsGroup(title: "Home Page") {
            SettingsChoiceItem(
                icon: "bag",
                title: "Application",
                choices: ["Show", "Hide"],
                selectedIndex: homeBoolBinding(\.isEnableAppCentral)
            )
            SettingsChoiceItem(
                icon: "safari",
                title: "OutSide",
                choices: ["Show", "Hide"],
                selectedIndex: homeBoolBinding(\.isEnableOutSide)
            )
            SettingsChoiceItem(
                icon: "bubble.left.and.bubble.right",
                title: "Conversation",
                choices: ["Show", "Hide"],
                selectedIndex: homeBoolBinding(\.isEnableConversation)
            )
        }
    }

    private func boolBinding(_ keyPath: ReferenceWritableKeyPath<AppSettings, Bool>) -> Binding<Int> {
        Binding(
            get: { settings[keyPath: keyPath] ? 0 : 1 },
            set: { settings[keyPath: keyPath] = ($0 == 0) }
        )
    }

    private func homeBoolBinding(_ keyPath: ReferenceWritableKeyPath<AppSettings, Bool>) -> Binding<Int> {
        Binding(
            get: { settings[keyPath: keyPath] ? 0 : 1 },
            set: { index in
                settings[keyPath: keyPath] = (index == 0)
                // Rebuild the navigation bar so the change takes effect now.
                viewModel.navigationUseCase.initTabItems()
            }
        )
    }

    // MARK: - Server

    private var currentServerUrl: String {
        let config = AppConfig.Instance.appConfiguration
        return "\(config.apiSchema)://\(config.apiHost):\(config.apiPort)"
    }

    private var serverSection: some View {
        SettingsGroup(title: "Server") {
            SettingsClickableItem(
                icon: "cloud",
                title: "Server Address",
                subtitle: currentServerUrl,
                onClick: {
                    showServerConfig = true
                }
            )
        }
    }

    // MARK: - Logs

    private var loggingBinding: Binding<Int> {
        Binding(
            get: { settings.isLoggingEnabled ? 0 : 1 },
            set: { settings.isLoggingEnabled = ($0 == 0) }
        )
    }

    private var logsSection: some View {
        SettingsGroup(title: "Logs") {
            SettingsChoiceItem(
                icon: "ladybug",
                title: "Enable Logging",
                choices: ["Yes", "No"],
                selectedIndex: loggingBinding
            )
            SettingsClickableItem(
                icon: "doc.text.magnifyingglass",
                title: "View Logs",
                onClick: {
                    logsAlertMessage = "Logs are available in the Xcode console on iOS."
                    showLogsAlert = true
                }
            )
            SettingsClickableItem(
                icon: "trash",
                title: "Clear Logs",
                onClick: {
                    logsAlertMessage = "Logs cleared."
                    showLogsAlert = true
                }
            )
        }
    }
}

struct SettingsGroup<Content: View>: View {
    let title: String
    @ViewBuilder let content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(title)
                .font(.system(size: 14, weight: .semibold))
                .foregroundColor(Theme.colorSchema.primary)
                .padding(.horizontal, 24)
                .padding(.vertical, 8)
            content
        }
    }
}

struct SettingsToggleItem: View {
    let title: String
    @Binding var isOn: Bool

    var body: some View {
        HStack {
            Text(title)
                .font(.system(size: 14))
            Spacer()
            Toggle("", isOn: $isOn)
                .labelsHidden()
                .tint(Theme.colorSchema.primary)
        }
        .padding(.horizontal, 24)
        .padding(.vertical, 12)
    }
}

struct SettingsClickableItem: View {
    let icon: String
    let title: String
    var subtitle: String? = nil
    let onClick: () -> Void

    var body: some View {
        Button(action: onClick) {
            HStack(spacing: 16) {
                Image(systemName: icon)
                    .frame(width: 22, height: 22)
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant.opacity(0.8))
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.system(size: 14))
                        .foregroundColor(Theme.colorSchema.onSurface)
                    if let subtitle, !subtitle.isEmpty {
                        Text(subtitle)
                            .font(.system(size: 11))
                            .foregroundColor(Theme.colorSchema.onSurfaceVariant.opacity(0.7))
                            .lineLimit(1)
                    }
                }
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.system(size: 14))
                    .foregroundColor(Theme.colorSchema.outlineVariant)
            }
            .padding(.horizontal, 24)
            .padding(.vertical, 16)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

struct SettingsChoiceItem: View {
    var icon: String? = nil
    let title: String
    var subtitle: String? = nil
    let choices: [String]
    @Binding var selectedIndex: Int

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 16) {
                if let icon {
                    Image(systemName: icon)
                        .frame(width: 22, height: 22)
                        .foregroundColor(Theme.colorSchema.onSurfaceVariant.opacity(0.8))
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.system(size: 14, weight: .medium))
                        .foregroundColor(Theme.colorSchema.onSurface)
                    if let subtitle, !subtitle.isEmpty {
                        Text(subtitle)
                            .font(.system(size: 11))
                            .foregroundColor(Theme.colorSchema.onSurfaceVariant.opacity(0.6))
                    }
                }
                Spacer()
            }
            HStack(spacing: 12) {
                ForEach(choices.indices, id: \.self) { index in
                    Button(action: {
                        withAnimation(.easeInOut(duration: 0.25)) {
                            selectedIndex = index
                        }
                    }) {
                        HStack(spacing: 4) {
                            if selectedIndex == index {
                                Image(systemName: "checkmark")
                                    .font(.system(size: 12))
                            }
                            Text(choices[index])
                                .font(.system(size: 12))
                                .lineLimit(1)
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background(
                            selectedIndex == index
                                ? Theme.colorSchema.secondaryContainer
                                : Color.clear
                        )
                        .clipShape(Capsule())
                        .overlay(
                            Capsule().stroke(Theme.colorSchema.outline, lineWidth: 1)
                        )
                    }
                    .foregroundColor(Theme.colorSchema.onSurface)
                    .buttonStyle(.plain)
                }
            }
        }
        .padding(.horizontal, 24)
        .padding(.vertical, 12)
    }
}

struct SettingsSliderItem: View {
    var icon: String? = nil
    let title: String
    var subtitle: String? = nil
    @Binding var value: Double

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 16) {
                if let icon {
                    Image(systemName: icon)
                        .frame(width: 22, height: 22)
                        .foregroundColor(Theme.colorSchema.onSurfaceVariant.opacity(0.8))
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.system(size: 14, weight: .medium))
                        .foregroundColor(Theme.colorSchema.onSurface)
                    if let subtitle, !subtitle.isEmpty {
                        Text(subtitle)
                            .font(.system(size: 11))
                            .foregroundColor(Theme.colorSchema.onSurfaceVariant.opacity(0.6))
                    }
                }
                Spacer()
                Text("\(Int((value * 100).rounded()))%")
                    .font(.system(size: 12))
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
            }
            Slider(value: Binding(get: { value }, set: { value = $0 }), in: 0...1)
                .tint(Theme.colorSchema.primary)
                .padding(.leading, icon == nil ? 0 : 38)
        }
        .padding(.horizontal, 24)
        .padding(.vertical, 12)
    }
}

private struct ServerConfigSheet: View {
    let initialUrl: String
    let onSave: (String, String, Int) -> Void
    let onCancel: () -> Void

    @State private var urlText: String
    @State private var errorText: String? = nil

    init(
        initialUrl: String,
        onSave: @escaping (String, String, Int) -> Void,
        onCancel: @escaping () -> Void
    ) {
        self.initialUrl = initialUrl
        self.onSave = onSave
        self.onCancel = onCancel
        _urlText = State(initialValue: initialUrl)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text("Server Address")
                .font(.system(size: 20, weight: .semibold))
                .foregroundColor(Theme.colorSchema.onSurface)

            TextField("https://example.com:3401", text: $urlText)
                .font(.system(size: 14))
                .keyboardType(.URL)
                .autocapitalization(.none)
                .disableAutocorrection(true)
                .padding(12)
                .overlay(
                    RoundedRectangle(cornerRadius: 16)
                        .stroke(Theme.colorSchema.outline, lineWidth: 1)
                )

            Text("Changing the server address affects where the app loads data from.")
                .font(.system(size: 11))
                .foregroundColor(Theme.colorSchema.onSurfaceVariant)

            if let errorText {
                Text(errorText)
                    .font(.system(size: 12))
                    .foregroundColor(Theme.colorSchema.error)
            }

            Spacer()

            HStack {
                Spacer()
                Button("cancel") { onCancel() }
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                Button("save") {
                    guard let (schema, host, port) = parse(urlText) else {
                        errorText = "Invalid server address"
                        return
                    }
                    onSave(schema, host, port)
                }
                .foregroundColor(Theme.colorSchema.primary)
            }
        }
        .padding(24)
    }

    private func parse(_ raw: String) -> (String, String, Int)? {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard let components = URLComponents(string: trimmed),
              let scheme = components.scheme?.lowercased(),
              scheme == "http" || scheme == "https",
              let host = components.host,
              !host.isEmpty else {
            return nil
        }
        let port = components.port ?? (scheme == "https" ? 443 : 80)
        guard port > 0, port <= 65535 else {
            return nil
        }
        return (scheme, host, port)
    }
}

#Preview {
    SettingsPage(
        onBackClick: {}
    )
}
