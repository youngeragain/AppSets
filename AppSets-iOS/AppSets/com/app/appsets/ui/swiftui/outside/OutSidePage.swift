//
//  OutSideComponent.swift
//  AppSets
//
//  Created by caiju Xu on 2023/12/12.
//

import SwiftUI

struct OutSidePage: View {
    @Environment(MainViewModel.self) var viewModel: MainViewModel
 
    let onBioClickListener: (any Bio) -> Void

    @State private var viewerMedias: [ScreenMediaFileUrl] = []
    @State private var viewerIndex: Int = 0
    @State private var showMediaViewer: Bool = false
    
    init(onBioClick: @escaping (any Bio) -> Void) {
        self.onBioClickListener = onBioClick
    }
    
    var body: some View {
        let screenUseCase = viewModel.screenUseCase
        ZStack(alignment: .top) {
            ScreenList(
                screens: screenUseCase.userScreens,
                onBioClick: onBioClickListener,
                onLoadMore: {
                    screenUseCase.loadMoreOutSideScreen()
                },
                onScreenMediaClick: { media, medias in
                    viewerMedias = medias
                    viewerIndex = medias.firstIndex(where: { $0.mediaFileUrl == media.mediaFileUrl }) ?? 0
                    showMediaViewer = true
                }
            )
            .frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity)
            .edgesIgnoringSafeArea(.all)
            .onAppear {
                screenUseCase.loadOutSideScreen()
            }
            
            LinearGradient(
                colors: [Theme.colorSchema.background, Theme.colorSchema.background.opacity(0)],
                startPoint: .top,
                endPoint: .bottom
            )
            .frame(height: DesignTopSafeAreaInset + 12)
            .allowsHitTesting(false)
        }
        .fullScreenCover(isPresented: $showMediaViewer) {
            ScreenMediaViewer(medias: viewerMedias, initialIndex: viewerIndex)
        }
    }
}

#Preview {
    OutSidePage(
        onBioClick: { _ in }
    )
}
