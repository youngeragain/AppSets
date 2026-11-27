//
//  StandardSearchBar.swift
//  AppSets
//
//  Created by caiju Xu on 2023/12/16.
//

import SwiftUI

struct StandardSearchBar: View {
    var brokerTest: BrokerTest = BrokerTest.Instance

    let onClickListener: (String) -> Void

    /// Search-page mode: the bar becomes a live text field with a back button
    /// on the leading side and a search action on the trailing side.
    let isSearchMode: Bool
    let searchText: Binding<String>
    let onSubmitSearch: () -> Void
    let onBackClick: () -> Void

    @FocusState private var isSearchFocused: Bool

    init(
        onClick: @escaping (String) -> Void,
        isSearchMode: Bool = false,
        searchText: Binding<String> = .constant(""),
        onSubmitSearch: @escaping () -> Void = {},
        onBackClick: @escaping () -> Void = {}
    ) {
        onClickListener = onClick
        self.isSearchMode = isSearchMode
        self.searchText = searchText
        self.onSubmitSearch = onSubmitSearch
        self.onBackClick = onBackClick
    }

    var body: some View {
        VStack {
            HStack(spacing: 8) {
                if isSearchMode {
                    searchInput
                } else {
                    searchButton
                }
                userAvatar
            }
            Spacer().frame(height: 4)
        }
    }

    private var searchButton: some View {
        Button(action: {
            onClickListener("SearchBarIcon")
        }) {
            HStack(spacing: 8) {
                designSymbolImage("drawable/search-search_symbol")
                    .resizable()
                    .scaledToFit()
                    .frame(width: 20, height: 20)
                    .tint(Theme.colorSchema.onSurface)

                Text("seach")
                    .font(.system(size: 12))
                    .foregroundColor(Theme.colorSchema.onSurface)
                    .lineLimit(1)
            }
            .frame(minWidth: 120, maxWidth: 150, minHeight: 42, maxHeight: 42, alignment: .leading)
            .padding(.horizontal, 8)
            .background(Theme.colorSchema.outline.clipShape(Capsule()))
            .contentShape(Capsule())
        }
    }

    @ViewBuilder
    private var searchInput: some View {
        let field = HStack(spacing: 8) {
            Button(action: onBackClick) {
                Image(systemName: "chevron.left")
                    .font(.system(size: 15, weight: .regular))
                    .foregroundColor(Theme.colorSchema.onSurface)
                    .frame(width: 24, height: 24)
                    .contentShape(Rectangle())
            }

            TextField("search", text: searchText)
                .font(.system(size: 13))
                .foregroundColor(Theme.colorSchema.onSurface)
                .focused($isSearchFocused)
                .submitLabel(.search)
                .onSubmit(onSubmitSearch)

            Button(action: onSubmitSearch) {
                Image(systemName: "magnifyingglass")
                    .font(.system(size: 15))
                    .foregroundColor(Theme.colorSchema.onSurface)
                    .frame(width: 24, height: 24)
                    .contentShape(Rectangle())
            }
        }
        .padding(.horizontal, 12)
        // Keep a compact search field instead of stretching it across the
        // whole navigation bar.
        .frame(minWidth: 140, maxWidth: 240, minHeight: 42, maxHeight: 42)
        .contentShape(Capsule())
        .onAppear {
            isSearchFocused = true
        }

        if #available(iOS 26.0, *) {
            field.glassEffect(.regular, in: Capsule())
        } else {
            field.background(Capsule().fill(.ultraThinMaterial))
        }
    }

    @ViewBuilder
    private var userAvatar: some View {
        if LocalAccountManager.Instance.isLogged() {
            Button(action: {
                onClickListener("UserIcon")
            }) {
                let borderColor = if brokerTest.isOnline {
                    Color.green
                } else {
                    Color.red
                }
                AppSetsAsyncImage(
                    url: URL(string: LocalAccountManager.Instance.userInfo.avatarUrl ?? ""),
                    content: { image in
                        image
                            .resizable()
                            .scaledToFill()
                            .frame(width: 42, height: 42)
                            .clipShape(Circle())
                    },
                    placeholder: {
                        ZStack {
                            Circle()
                                .fill(Theme.colorSchema.outline)
                            designSymbolImage("drawable/face-face_symbol")
                                .resizable()
                                .scaledToFit()
                                .frame(width: 20, height: 20)
                                .tint(Theme.colorSchema.onSurface)
                        }
                        .frame(width: 42, height: 42)
                    }
                )
                .overlay {
                    Circle().stroke(borderColor, lineWidth: 2)
                }
            }
        } else {
            Button(action: {
                onClickListener("UserIcon")
            }) {
                ZStack {
                    Circle()
                        .fill(Theme.colorSchema.outline)
                    designSymbolImage("drawable/face-face_symbol")
                        .resizable()
                        .scaledToFit()
                        .frame(width: 20, height: 20)
                        .tint(Theme.colorSchema.onSurface)
                }
                .frame(width: 42, height: 42)
            }
        }
    }
}

#Preview {
    StandardSearchBar(onClick: { _ in })
}
