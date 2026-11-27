//
//  ScreenEditPage.swift
//  AppSets
//
//  Created by caiju Xu on 2024/7/11.
//

import SwiftUI

struct ScreenEditPage: View {

    @Environment(MainViewModel.self) var viewModel: MainViewModel

    let onBackClickListener: () -> Void

    @State private var isPublic: Bool = false
    @State private var initialized: Bool = false

    init(onBackClick: @escaping () -> Void) {
        self.onBackClickListener = onBackClick
    }

    var body: some View {
        ZStack(alignment: .top) {
            Theme.colorSchema.background
                .ignoresSafeArea()

            VStack(alignment: .leading, spacing: 12) {
                Text("status")
                    .font(.system(size: 14))
                    .foregroundColor(Theme.colorSchema.onSurface)

                HStack {
                    Text(isPublic ? "public_" : "private_")
                        .font(.system(size: 14))
                        .foregroundColor(Theme.colorSchema.onSurface)
                    Spacer()
                    Toggle("", isOn: $isPublic)
                        .labelsHidden()
                }

                Button(action: {}) {
                    HStack {
                        Spacer()
                        Text("delete")
                            .font(.system(size: 14))
                            .foregroundColor(Theme.colorSchema.onSecondaryContainer)
                        Spacer()
                    }
                    .padding(.vertical, 12)
                    .background(
                        RoundedRectangle(cornerRadius: 24)
                            .foregroundColor(Theme.colorSchema.secondaryContainer)
                    )
                }

                Spacer()
            }
            .padding(.horizontal, 12)
            .padding(.top, DesignTopSafeAreaInset + 70)

            BackActionTopBar(
                backText: "Screen",
                onBackClick: {
                    let changed = initialized && isPublic != (viewModel.screenUseCase.currentScreenInfo?.isPublic == 1)
                    onBackClickListener()
                    if changed {
                        Task {
                            await viewModel.screenUseCase.changeCurrentScreenPublicState(isPublic)
                        }
                    }
                }
            )
            .background(Theme.colorSchema.background)
        }
        .frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity)
        .edgesIgnoringSafeArea(.all)
        .onAppear {
            guard !initialized else { return }
            isPublic = viewModel.screenUseCase.currentScreenInfo?.isPublic == 1
            initialized = true
        }
    }
}

#Preview {
    ScreenEditPage(
        onBackClick: {}
    )
}
