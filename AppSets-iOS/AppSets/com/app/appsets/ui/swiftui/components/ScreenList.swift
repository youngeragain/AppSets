//
//  ScreenList.swift
//  AppSets
//
//  Created by caiju Xu on 2023/12/27.
//

import SwiftUI

struct ScreenList: View {
    
    var screens: [ScreenInfo]
    
    let onBioClickListener: (any Bio) -> Void
    
    let onLoadMore: () -> Void
    let contentTopPadding: CGFloat
    let onScreenMediaClick: ((ScreenMediaFileUrl, [ScreenMediaFileUrl]) -> Void)?
    
    init(
        screens: [ScreenInfo],
        onBioClick: @escaping (any Bio) -> Void,
        onLoadMore: @escaping () -> Void = {},
        contentTopPadding: CGFloat = DesignTopSafeAreaInset + 12,
        onScreenMediaClick: ((ScreenMediaFileUrl, [ScreenMediaFileUrl]) -> Void)? = nil
    ) {
        self.screens = screens
        self.onBioClickListener = onBioClick
        self.onLoadMore = onLoadMore
        self.contentTopPadding = contentTopPadding
        self.onScreenMediaClick = onScreenMediaClick
    }
    
    var body: some View {
        ScrollView(.vertical) {
            // Adaptive columns: one column on phones in portrait, more on
            // landscape / iPad (Android uses a multi-column staggered grid
            // in landscape as well).
            LazyVGrid(
                columns: [GridItem(.adaptive(minimum: 320, maximum: 460), spacing: 6)],
                alignment: .center,
                spacing: 6
            ) {
                ForEach(screens.indices, id: \.self) { index in
                    let screenInfo = screens[index]
                    Screen(
                        screenInfo: screenInfo,
                        onBioClick: onBioClickListener,
                        onMediaClick: onScreenMediaClick
                    )
                    .padding(12)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(
                        Theme.colorSchema.surface,
                        in: RoundedRectangle(cornerRadius: 32)
                    )
                    .overlay(
                        RoundedRectangle(cornerRadius: 32)
                            .stroke(Theme.colorSchema.outline, lineWidth: 1)
                    )
                    .clipShape(RoundedRectangle(cornerRadius: 32))
                    .contentShape(RoundedRectangle(cornerRadius: 32))
                    .onTapGesture {
                        onBioClickListener(screenInfo)
                    }
                    .onAppear {
                        if index == screens.count - 1 {
                            onLoadMore()
                        }
                    }
                }
            }
            .padding(.horizontal, 12)
            .padding(.top, contentTopPadding)
            .padding(.bottom, 150)
        }
        .scrollIndicators(.hidden)
    }
}

#Preview {
    ScreenList(
        screens: [],
        onBioClick: { _ in }
    )
}
