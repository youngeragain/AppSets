//
//  ConversationOverviewComponent.swift
//  AppSets
//
//  Created by caiju Xu on 2023/12/16.
//

import SwiftUI

struct ConversationOverviewPage: View {
    @Environment(MainViewModel.self) var viewModel: MainViewModel
    
    let onSessionClick: (Session) -> Void
    
    @State private var selectedTab: String = ConversationUseCase.USER
    
    private let tabTypes = [
        ConversationUseCase.AI,
        ConversationUseCase.USER,
        ConversationUseCase.GROUP,
        ConversationUseCase.SYSTEM,
    ]
    
    init(onSessionClick: @escaping (Session) -> Void) {
        self.onSessionClick = onSessionClick
    }
    
    private var conversationUseCase: ConversationUseCase {
        viewModel.conversationUseCase
    }

    private var selectedTabBinding: Binding<String?> {
        Binding(
            get: { selectedTab },
            set: { newValue in
                if let newValue, newValue != selectedTab {
                    selectedTab = newValue
                }
            }
        )
    }
    
    var body: some View {
        VStack(spacing: 6) {
            Spacer().frame(height: DesignTopSafeAreaInset + 12)
            
            if conversationUseCase.isShowAddActions {
                addActionsPanel
                    .transition(.opacity)
            }
            
            tabsBar
            
            // A paging ScrollView is used instead of `TabView(.page)`.
            // The page-style TabView is backed by a UIKit paging container
            // that allows vertical bouncing and re-measures its children,
            // which made the nested session lists jump up and down while
            // scrolling. A plain horizontal pager keeps the vertical lists
            // completely independent.
            ScrollView(.horizontal) {
                LazyHStack(spacing: 0) {
                    ForEach(tabTypes, id: \.self) { tabType in
                        sessionPage(tabType)
                            .containerRelativeFrame(.horizontal)
                            .id(tabType)
                    }
                }
                .scrollTargetLayout()
            }
            .scrollTargetBehavior(.paging)
            .scrollPosition(id: selectedTabBinding)
            .scrollIndicators(.hidden)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .onChange(of: selectedTab) { newTab in
                conversationUseCase.currentTab = newTab
            }
        }
        .frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity)
        .edgesIgnoringSafeArea(.all)
        .onAppear {
            if tabTypes.contains(conversationUseCase.currentTab) {
                selectedTab = conversationUseCase.currentTab
            }
        }
    }
    
    private var tabsBar: some View {
        ScrollView(.horizontal) {
            HStack(spacing: 6) {
                Spacer().frame(width: 12)
                ForEach(tabTypes, id: \.self) { tabType in
                    Button(action: {
                        withAnimation(.easeInOut(duration: 0.25)) {
                            selectedTab = tabType
                        }
                    }) {
                        Text(tabTitle(tabType))
                            .font(.system(size: 12))
                            .foregroundColor(Theme.colorSchema.onSurface)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 8)
                            .background(
                                Capsule()
                                    .fill(
                                        selectedTab == tabType
                                            ? Theme.colorSchema.secondaryContainer
                                            : Color.clear
                                    )
                            )
                            .overlay(
                                Capsule()
                                    .stroke(Theme.colorSchema.outline, lineWidth: 1)
                            )
                    }
                }
                Spacer().frame(width: 12)
            }
        }
        .scrollIndicators(.hidden)
    }
    
    private var addActionsPanel: some View {
        LazyVGrid(
            columns: [GridItem(.flexible()), GridItem(.flexible())],
            spacing: 12
        ) {
            addActionButton("add_ai_agent") {
                viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.ConversationAIGCMarketPage)
            }
            addActionButton("add_friend") {
                viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.SearchPage)
            }
            addActionButton("add_group") {
                viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.SearchPage)
            }
            addActionButton("create_group") {
                viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.CreateGroupPage)
            }
        }
        .padding(12)
        .overlay(
            RoundedRectangle(cornerRadius: 32)
                .stroke(Theme.colorSchema.outline, lineWidth: 1)
        )
        .padding(.horizontal, 12)
    }
    
    private func addActionButton(_ title: LocalizedStringKey, onClick: @escaping () -> Void) -> some View {
        Button(action: onClick) {
            Text(title)
                .font(.system(size: 12))
                .foregroundColor(Theme.colorSchema.onSecondaryContainer)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 10)
                .background(
                    Capsule()
                        .fill(Theme.colorSchema.secondaryContainer)
                )
        }
    }
    
    @ViewBuilder
    private func sessionPage(_ tabType: String) -> some View {
        let sessions = conversationUseCase.sessionsMap[tabType]?.elements ?? []
        if tabType == ConversationUseCase.SYSTEM {
            systemSessionPage(sessions)
        } else if sessions.isEmpty {
            emptySessionPage(tabType)
        } else {
            ScrollView {
                LazyVStack(spacing: 0) {
                    ForEach(sessions) { session in
                        sessionRow(session, tabType: tabType)
                            .contentShape(Rectangle())
                            .onTapGesture {
                                onSessionClick(session)
                            }
                    }
                }
                .padding(.top, 12)
                .padding(.bottom, 120)
            }
            .scrollIndicators(.hidden)
        }
    }
    
    private func emptySessionPage(_ tabType: String) -> some View {
        VStack(spacing: 12) {
            Spacer()
            Text(emptyPrompt(tabType))
                .font(.system(size: 12))
                .foregroundColor(Theme.colorSchema.onSurfaceVariant)
            Button(action: {
                onEmptyAddClick(tabType)
            }) {
                Text("add")
                    .font(.system(size: 12))
                    .padding(.horizontal, 20)
                    .padding(.vertical, 10)
                    .background(
                        Capsule()
                            .fill(Theme.colorSchema.secondaryContainer)
                    )
                    .foregroundColor(Theme.colorSchema.onSecondaryContainer)
            }
            Spacer()
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
    
    private func systemSessionPage(_ sessions: [Session]) -> some View {
        let hasMessages = sessions.contains { !$0.conversationState.messages.elements.isEmpty }
        return Group {
            if !hasMessages {
                Text("empty_sessions")
                    .font(.system(size: 12))
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 12) {
                        ForEach(sessions) { session in
                            ForEach(Array(session.conversationState.messages.elements.enumerated()), id: \.offset) { _, message in
                                if message is IM_System {
                                    systemMessageCard(message)
                                }
                            }
                        }
                    }
                    .padding(.horizontal, 12)
                    .padding(.top, 12)
                    .padding(.bottom, 120)
                }
                .scrollIndicators(.hidden)
            }
        }
    }
    
    private func systemMessageCard(_ message: any ImMessage) -> some View {
        HStack(alignment: .top, spacing: 10) {
            AppSetsAsyncImage(
                url: URL(string: message.fromInfo.avatarUrl ?? ""),
                content: { image in
                    image
                        .resizable()
                        .scaledToFill()
                        .frame(width: 24, height: 24)
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                },
                placeholder: {
                    RoundedRectangle(cornerRadius: 8)
                        .fill(Theme.colorSchema.outline)
                        .frame(width: 24, height: 24)
                }
            )
            VStack(alignment: .leading, spacing: 6) {
                Text(ImMessageStatic.readableContent(message) ?? "")
                    .font(.system(size: 13))
                    .foregroundColor(Theme.colorSchema.onSurface)
                Text(message.readableDate ?? "")
                    .font(.system(size: 10))
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
            }
            Spacer()
        }
        .padding(12)
        .overlay(
            RoundedRectangle(cornerRadius: 24)
                .stroke(Theme.colorSchema.outline, lineWidth: 1)
        )
    }
    
    private func sessionRow(_ session: Session, tabType: String) -> some View {
        HStack(alignment: .center, spacing: 10) {
            AppSetsAsyncImage(
                url: URL(string: session.imObj.avatarUrl ?? ""),
                content: { image in
                    image
                        .resizable()
                        .scaledToFill()
                        .frame(width: 48, height: 48)
                        .clipShape(RoundedRectangle(cornerRadius: 16))
                },
                placeholder: {
                    RoundedRectangle(cornerRadius: 16)
                        .fill(Theme.colorSchema.outline)
                        .frame(width: 48, height: 48)
                }
            )
            
            VStack(alignment: .leading, spacing: 2) {
                Text(session.imObj.name)
                    .font(.system(size: 14))
                    .lineLimit(1)
                    .foregroundColor(Theme.colorSchema.onSurface)
                
                if let latest = session.latestImMessage {
                    if session.imObj is ImGroup {
                        HStack(spacing: 4) {
                            AppSetsAsyncImage(
                                url: URL(string: latest.fromInfo.avatarUrl ?? ""),
                                content: { image in
                                    image
                                        .resizable()
                                        .scaledToFill()
                                        .frame(width: 20, height: 20)
                                        .clipShape(RoundedRectangle(cornerRadius: 6))
                                },
                                placeholder: {
                                    RoundedRectangle(cornerRadius: 6)
                                        .fill(Theme.colorSchema.outline)
                                        .frame(width: 20, height: 20)
                                }
                            )
                            Text(ImMessageStatic.readableContent(latest) ?? "")
                                .font(.system(size: 12))
                                .lineLimit(1)
                                .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                        }
                    } else {
                        Text(ImMessageStatic.readableContent(latest) ?? "")
                            .font(.system(size: 12))
                            .lineLimit(1)
                            .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                    }
                    Text(latest.readableDate ?? "")
                        .font(.system(size: 10))
                        .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                } else {
                    Text("no_news")
                        .font(.system(size: 12))
                        .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                }
                
                if tabType != ConversationUseCase.AI
                    && tabType != ConversationUseCase.SYSTEM
                    && !session.imObj.isRelated {
                    HStack(spacing: 2) {
                        Rectangle()
                            .fill(Theme.colorSchema.outline)
                            .frame(width: 1, height: 10)
                        Text(
                            session.imObj.id == LocalAccountManager.Instance.userInfo.uid
                                ? "i"
                                : "temporary"
                        )
                        .font(.system(size: 10))
                        .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                    }
                }
            }
            Spacer()
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 8)
    }
    
    private func tabTitle(_ tabType: String) -> String {
        switch tabType {
        case ConversationUseCase.AI:
            return NSLocalizedString("generative_ai", comment: "")
        case ConversationUseCase.GROUP:
            return NSLocalizedString("group", comment: "")
        case ConversationUseCase.SYSTEM:
            return NSLocalizedString("system", comment: "")
        default:
            return NSLocalizedString("personal", comment: "")
        }
    }
    
    private func emptyPrompt(_ tabType: String) -> String {
        switch tabType {
        case ConversationUseCase.AI:
            return NSLocalizedString("no_ai_session", comment: "")
        case ConversationUseCase.GROUP:
            return NSLocalizedString("no_group_session", comment: "")
        default:
            return NSLocalizedString("no_personal_session", comment: "")
        }
    }
    
    private func onEmptyAddClick(_ tabType: String) {
        switch tabType {
        case ConversationUseCase.AI:
            viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.ConversationAIGCMarketPage)
        default:
            viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.SearchPage)
        }
    }
}

#Preview {
    ConversationOverviewPage(
        onSessionClick: { _ in }
    )
}
