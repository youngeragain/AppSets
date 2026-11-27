//
//  AppToolsPage.swift
//  AppSets
//
//  Created by caiju Xu on 2024/7/12.
//

import Foundation
import SwiftUI

struct AppTool: Identifiable {
    let icon: String
    let name: String
    let description: String
    let type: String

    var id: String {
        type
    }
}

struct AppsToolsPage: View {
    private static let TAG = "AppsToolsPage"

    static let TOOL_TYPE_APPSETS_SHARE = "AppSets_Share"
    static let TOOL_TYPE_APPSETS_PROXY = "AppSets_Proxy"
    static let TOOL_TYPE_APPSETS_LAUNCHER = "AppSets_Launcher"
    static let TOOL_TYPE_APPSETS_COMPOSE_PLUGIN = "AppSets_Compose_Plugin"
    static let TOOL_TYPE_APPSETS_TRANSFORM = "AppSets_Transform"
    static let TOOL_TYPE_APPSETS_INTENT_CALLER = "AppSets_Intent_Caller"
    static let TOOL_TYPE_APPSETS_WEATHER = "AppSets_Weather"
    static let TOOL_TYPE_APPSETS_FILE_MANAGER = "AppSets_File_Manager"
    static let TOOL_TYPE_APPSETS_GRAPHIC = "AppSets_Graphic"
    static let TOOL_TYPE_APPSETS_VIDEO = "AppSets_Video"

    static func appToolList() -> [AppTool] {
        [
            AppTool(
                icon: "arrow.left.arrow.right",
                name: "AppSets Share",
                description: "Share content between devices",
                type: TOOL_TYPE_APPSETS_SHARE
            ),
            AppTool(
                icon: "network",
                name: "AppSets Proxy",
                description: "Network proxy and VPN tools",
                type: TOOL_TYPE_APPSETS_PROXY
            ),
            AppTool(
                icon: "house",
                name: "AppSets Launcher",
                description: "Custom launcher on the system",
                type: TOOL_TYPE_APPSETS_LAUNCHER
            ),
            AppTool(
                icon: "puzzlepiece.extension",
                name: "Compose Plugin",
                description: "Run AppSets Compose plugins",
                type: TOOL_TYPE_APPSETS_COMPOSE_PLUGIN
            ),
            AppTool(
                icon: "qrcode",
                name: "Transform Content",
                description: "Transform text with MD5, Base64, AES and more",
                type: TOOL_TYPE_APPSETS_TRANSFORM
            ),
            AppTool(
                icon: "arrow.up.forward.app",
                name: "Intent Caller",
                description: "Call a URL or system intent",
                type: TOOL_TYPE_APPSETS_INTENT_CALLER
            ),
            AppTool(
                icon: "folder",
                name: "File Manager",
                description: "Browse and manage files",
                type: TOOL_TYPE_APPSETS_FILE_MANAGER
            ),
            AppTool(
                icon: "square.and.pencil",
                name: "Graphic",
                description: "Graphic tools",
                type: TOOL_TYPE_APPSETS_GRAPHIC
            ),
            AppTool(
                icon: "cloud.sun",
                name: "Weather",
                description: "Check current weather",
                type: TOOL_TYPE_APPSETS_WEATHER
            ),
            AppTool(
                icon: "camera.viewfinder",
                name: "Camera",
                description: "Scan QR codes with camera",
                type: TOOL_TYPE_APPSETS_VIDEO
            )
        ]
    }

    let onBackClickListener: () -> Void

    let onAppToolClickListner: (String) -> Void

    init(onBackClick: @escaping () -> Void,
         onAppToolClick: @escaping (String) -> Void) {
        onBackClickListener = onBackClick
        onAppToolClickListner = onAppToolClick
        PurpleLogger.current.d(AppsToolsPage.TAG, "init")
    }

    var body: some View {
        VStack(alignment: .leading) {
            BackActionTopBar(
                backText: "Tools",
                onBackClick: onBackClickListener
            )
            .padding(.bottom, -DesignTopBarHeight)
            ScrollView {
                VStack(spacing: 12) {
                    Spacer().frame(height: DesignTopBarHeight)
                    ForEach(AppsToolsPage.appToolList()) { appTool in
                        VStack(spacing: 0) {
                            HStack(spacing: 12) {
                                Image(systemName: appTool.icon)
                                    .fontWeight(.light)
                                    .frame(width: 24, height: 24)
                                    .padding(12)
                                    .tint(Theme.colorSchema.onSurface)
                                VStack(alignment: .leading, spacing: 4) {
                                    Text(appTool.name)
                                        .font(.body)
                                        .foregroundColor(Theme.colorSchema.onSurface)
                                    Text(appTool.description)
                                        .font(.caption)
                                        .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                                }
                                Spacer()
                            }
                            .contentShape(Rectangle())
                            .onTapGesture {
                                onAppToolClickListner(appTool.type)
                            }
                            Divider()
                                .foregroundColor(Theme.colorSchema.outline)
                        }
                    }
                }.padding()
            }
            Spacer()
        }
        .frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity)
        .edgesIgnoringSafeArea(.bottom)
    }
}

#Preview {
    AppsToolsPage(
        onBackClick: {}, onAppToolClick: { _ in }
    )
}
