//
//  GroupPage.swift
//  AppSets
//
//  Created by caiju Xu on 2023/12/25.
//

import SwiftUI

enum GroupInfoPageUIState {
    case loading
    case loadSuccess(GroupInfo)
    case notFound
}

@Observable
class GroupInfoUseCase {
    private static let TAG = "GroupInfoUseCase"

    var groupInfoPageUIState: GroupInfoPageUIState = .loading

    private let userRepository = UserRepository.Instance

    func updateGroupInfo(_ groupInfo: GroupInfo?) async {
        guard let groupInfo = groupInfo else {
            groupInfoPageUIState = .notFound
            return
        }
        groupInfoPageUIState = .loadSuccess(groupInfo)
        if groupInfo.userInfoList == nil {
            await updateGroupInfoByGroupId(groupInfo.groupId)
        }
    }

    func updateGroupInfoByGroupId(_ groupId: String?) async {
        guard let groupId = groupId, !groupId.isEmpty else {
            groupInfoPageUIState = .notFound
            return
        }
        groupInfoPageUIState = .loading
        if let groupInfo = await userRepository.getGroupInfoById(groupId) {
            groupInfoPageUIState = .loadSuccess(groupInfo)
        } else {
            groupInfoPageUIState = .notFound
            PurpleLogger.current.d(GroupInfoUseCase.TAG, "updateGroupInfoByGroupId failed")
        }
    }

    func requestJoinGroup(_ groupId: String) async -> Bool {
        let requestId = await userRepository.requestJoinGroup(groupId: groupId)
        return !String.isNullOrEmpty(requestId)
    }
}

struct GroupInfoPage: View {
    private static let TAG = "GroupInfoPage"

    @Environment(MainViewModel.self) var viewModel: MainViewModel

    let onBackClickListener: () -> Void
    let onBioClickListener: (any Bio) -> Void
    let onChatClickListener: (GroupInfo) -> Void

    @State private var joinResultMessage: String? = nil
    @State private var isRequestingJoin: Bool = false

    init(
        onBackClick: @escaping () -> Void,
        onBioClick: @escaping (any Bio) -> Void,
        onChatClick: @escaping (GroupInfo) -> Void
    ) {
        self.onBackClickListener = onBackClick
        self.onBioClickListener = onBioClick
        self.onChatClickListener = onChatClick
    }

    private var currentGroupInfo: GroupInfo? {
        if case let .loadSuccess(groupInfo) = viewModel.groupInfoUseCase.groupInfoPageUIState {
            return groupInfo
        }
        return nil
    }

    private var endButtonText: String {
        guard let groupInfo = currentGroupInfo else {
            return ""
        }
        if RelationsUseCase.Instance.hasGroupRelated(groupInfo.groupId) || groupInfo.isPublic == 1 {
            return "chat"
        }
        return "apply_to_join"
    }

    var body: some View {
        ZStack(alignment: .top) {
            Theme.colorSchema.background
                .ignoresSafeArea()

            switch viewModel.groupInfoUseCase.groupInfoPageUIState {
            case .loading:
                VStack {
                    Spacer()
                    ProgressView()
                    Spacer()
                }
            case .notFound:
                VStack {
                    Spacer()
                    Text("not_found")
                        .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                    Spacer()
                }
            case let .loadSuccess(groupInfo):
                GroupContent(groupInfo: groupInfo)
            }

            BackActionTopBar(
                backText: nil,
                onBackClick: onBackClickListener,
                customEndView: {
                    if let groupInfo = currentGroupInfo {
                        Button(action: {
                            onEndButtonClick(groupInfo)
                        }) {
                            Text(endButtonText)
                                .font(.system(size: 13))
                                .tint(Theme.colorSchema.onSecondaryContainer)
                                .padding(.horizontal, 14)
                                .padding(.vertical, 8)
                                .background(
                                    RoundedRectangle(cornerRadius: 16)
                                        .foregroundColor(Theme.colorSchema.secondaryContainer)
                                )
                        }
                        .disabled(isRequestingJoin)
                    }
                }
            )
            .background(Theme.colorSchema.background)
        }
        .frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity)
        .edgesIgnoringSafeArea(.all)
        .alert(
            "tips",
            isPresented: Binding(
                get: { joinResultMessage != nil },
                set: { if !$0 { joinResultMessage = nil } }
            )
        ) {
            Button("ok", role: .cancel) {
                joinResultMessage = nil
            }
        } message: {
            Text(joinResultMessage ?? "")
        }
    }

    private func onEndButtonClick(_ groupInfo: GroupInfo) {
        if RelationsUseCase.Instance.hasGroupRelated(groupInfo.groupId) || groupInfo.isPublic == 1 {
            onChatClickListener(groupInfo)
            return
        }
        if isRequestingJoin {
            return
        }
        isRequestingJoin = true
        Task {
            let success = await viewModel.groupInfoUseCase.requestJoinGroup(groupInfo.groupId)
            DispatchQueue.main.async {
                isRequestingJoin = false
                joinResultMessage = success ? "request_join_group_success" : "request_join_group_failed"
            }
        }
    }

    @ViewBuilder
    private func GroupContent(groupInfo: GroupInfo) -> some View {
        let members = groupInfo.userInfoList ?? []
        ScrollView {
            VStack(spacing: 12) {
                AppSetsAsyncImage(
                    url: URL(string: groupInfo.bioUrl ?? ""),
                    content: { image in
                        image
                            .resizable()
                            .scaledToFit()
                            .frame(width: 250, height: 250)
                            .clipShape(RoundedRectangle(cornerRadius: 68))
                    },
                    placeholder: {
                        RoundedRectangle(cornerRadius: 68)
                            .frame(width: 250, height: 250)
                            .foregroundColor(Theme.colorSchema.outline)
                    }
                )
                .overlay(
                    RoundedRectangle(cornerRadius: 68)
                        .stroke(Theme.colorSchema.outline, lineWidth: 1)
                )

                VStack(spacing: 6) {
                    Text("\(groupInfo.name ?? "")(\(members.count))")
                        .font(.system(size: 16, weight: .medium))
                        .foregroundColor(Theme.colorSchema.onSurface)
                    Text(
                        String.isNullOrEmpty(groupInfo.instroduction)
                            ? "no_introduction"
                            : (groupInfo.instroduction ?? "")
                    )
                    .font(.system(size: 12))
                    .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                    .multilineTextAlignment(.center)
                }

                if members.isEmpty {
                    Text("no_group_members")
                        .font(.system(size: 14))
                        .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                        .padding(.top, 24)
                } else {
                    LazyVGrid(
                        columns: [GridItem(.adaptive(minimum: 82), spacing: 8)],
                        alignment: .center,
                        spacing: 10
                    ) {
                        ForEach(members, id: \.uid) { userInfo in
                            VStack(spacing: 10) {
                                AppSetsAsyncImage(
                                    url: URL(string: userInfo.bioUrl ?? ""),
                                    content: { image in
                                        image
                                            .resizable()
                                            .scaledToFit()
                                            .frame(width: 52, height: 52)
                                            .clipShape(RoundedRectangle(cornerRadius: 16))
                                    },
                                    placeholder: {
                                        RoundedRectangle(cornerRadius: 16)
                                            .frame(width: 52, height: 52)
                                            .foregroundColor(Theme.colorSchema.outline)
                                    }
                                )
                                .overlay(
                                    RoundedRectangle(cornerRadius: 16)
                                        .stroke(Theme.colorSchema.outline, lineWidth: 1)
                                )
                                Text(userInfo.name ?? "")
                                    .font(.system(size: 12))
                                    .lineLimit(1)
                            }
                            .padding(8)
                            .contentShape(Rectangle())
                            .onTapGesture {
                                onBioClickListener(userInfo)
                            }
                        }
                    }
                    .padding(.top, 8)
                }
            }
            .padding(.horizontal, 12)
            .padding(.top, DesignTopSafeAreaInset + 70)
            .padding(.bottom, 80)
        }
        .scrollIndicators(.hidden)
    }
}

#Preview {
    GroupInfoPage(
        onBackClick: {},
        onBioClick: { _ in },
        onChatClick: { _ in }
    )
}
