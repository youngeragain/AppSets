//
//  AppSettings.swift
//  AppSets
//
//  Created by caiju Xu on 2024/7/14.
//

import Foundation

@Observable
class AppSettings {

    public static let IM_BUBBLE_ALIGNMENT_ALL_START = "all_start"
    public static let IM_BUBBLE_ALIGNMENT_ALL_END = "all_end"
    public static let IM_BUBBLE_ALIGNMENT_START_END = "start_end"

    public static let IM_MESSAGE_DELIVERY_TYPE_DI = "send_directly"
    public static let IM_MESSAGE_DELIVERY_TYPE_RT = "relay_transmission"

    public static let HAZE_EFFECT_TYPE_GLASS = "glass"
    public static let HAZE_EFFECT_TYPE_BLUR = "blur"

    private static let TAG = "AppSettings"

    public static let Instance = AppSettings()

    private enum Keys {
        static let deliveryType = "settings.im.deliveryType"
        static let bubbleAlignment = "settings.im.bubbleAlignment"
        static let showDate = "settings.im.showDate"
        static let backgroundIM = "settings.im.background"
        static let enableAppCentral = "settings.home.appCentral"
        static let enableOutSide = "settings.home.outSide"
        static let enableConversation = "settings.home.conversation"
        static let hazeType = "settings.ui.hazeType"
        static let hazeIntensity = "settings.ui.hazeIntensity"
        static let loggingEnabled = "settings.log.enabled"
    }

    private let defaults = UserDefaults.standard

    var imMessageDeliveryType: String {
        didSet { defaults.set(imMessageDeliveryType, forKey: Keys.deliveryType) }
    }

    var imBubbleAlignment: String {
        didSet { defaults.set(imBubbleAlignment, forKey: Keys.bubbleAlignment) }
    }

    var isImMessageShowDate: Bool {
        didSet { defaults.set(isImMessageShowDate, forKey: Keys.showDate) }
    }

    var isImMessageDateShowSeconds: Bool = false

    var isBackgroundIMEnable: Bool {
        didSet { defaults.set(isBackgroundIMEnable, forKey: Keys.backgroundIM) }
    }

    var isEnableAppCentral: Bool {
        didSet { defaults.set(isEnableAppCentral, forKey: Keys.enableAppCentral) }
    }

    var isEnableOutSide: Bool {
        didSet { defaults.set(isEnableOutSide, forKey: Keys.enableOutSide) }
    }

    var isEnableConversation: Bool {
        didSet { defaults.set(isEnableConversation, forKey: Keys.enableConversation) }
    }

    var hazeEffectType: String {
        didSet { defaults.set(hazeEffectType, forKey: Keys.hazeType) }
    }

    var hazeEffectIntensity: Double {
        didSet { defaults.set(hazeEffectIntensity, forKey: Keys.hazeIntensity) }
    }

    var isLoggingEnabled: Bool {
        didSet { defaults.set(isLoggingEnabled, forKey: Keys.loggingEnabled) }
    }

    private init() {
        imMessageDeliveryType = defaults.string(forKey: Keys.deliveryType)
            ?? AppSettings.IM_MESSAGE_DELIVERY_TYPE_RT
        imBubbleAlignment = defaults.string(forKey: Keys.bubbleAlignment)
            ?? AppSettings.IM_BUBBLE_ALIGNMENT_START_END
        isImMessageShowDate = defaults.object(forKey: Keys.showDate) as? Bool ?? true
        isBackgroundIMEnable = defaults.object(forKey: Keys.backgroundIM) as? Bool ?? true
        isEnableAppCentral = defaults.object(forKey: Keys.enableAppCentral) as? Bool ?? true
        isEnableOutSide = defaults.object(forKey: Keys.enableOutSide) as? Bool ?? true
        isEnableConversation = defaults.object(forKey: Keys.enableConversation) as? Bool ?? true
        hazeEffectType = defaults.string(forKey: Keys.hazeType)
            ?? AppSettings.HAZE_EFFECT_TYPE_GLASS
        hazeEffectIntensity = defaults.object(forKey: Keys.hazeIntensity) as? Double ?? 0.8
        isLoggingEnabled = defaults.object(forKey: Keys.loggingEnabled) as? Bool ?? true
    }
}
