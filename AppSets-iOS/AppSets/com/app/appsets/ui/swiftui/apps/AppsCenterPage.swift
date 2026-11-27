//
//  AppsCommponent.swift
//  AppSets
//
//  Created by caiju Xu on 2023/12/16.
//

import SwiftUI

struct AppsCenterPage: View {
    private static let TAG = "AppsCenterPage"
    
    @Environment(MainViewModel.self) var viewModel: MainViewModel

    let onBioClickListener: (any Bio) -> Void

    init(onBioClick: @escaping (any Bio) -> Void) {
        onBioClickListener = onBioClick
        PurpleLogger.current.d(AppsCenterPage.TAG, "init")
    }

    func ApplicationItem(_ application: Application) -> some View {
        VStack(alignment: .center, spacing: 12) {
            AppSetsAsyncImage(
                url: URL(string: application.iconUrl ?? ""),
                content: { image in
                    image
                        .resizable()
                        .scaledToFit()
                        .frame(width: 68, height: 68, alignment: .center)
                        .clipShape(RoundedRectangle(cornerRadius: 24))
                },
                placeholder: {
                    RoundedRectangle(cornerRadius: 24)
                        .frame(width: 68, height: 68, alignment: .center)
                        .foregroundColor(Theme.colorSchema.outline)
                }
            )
            Text(application.name ?? "")
                .frame(maxWidth: .infinity)
                .font(.system(size: 12))
                .lineLimit(1)
                .truncationMode(.tail)
                .multilineTextAlignment(.center)
        }.padding(.init(top: 6, leading: 12, bottom: 6, trailing: 12)).onTapGesture {
            onBioClickListener(application)
        }
    }

    var body: some View {
        VStack{
            let appsUseCase = viewModel.appsUseCase
            let applications = appsUseCase.applications.flatMap { appWithCategory in
                appWithCategory.applications
            }
            VStack {
                ScrollView(.vertical) {
                    Spacer().frame(height: 52)
                    // Adaptive columns: 4 on a typical iPhone, more on
                    // iPad / landscape, matching Android's
                    // `GridCells.Adaptive(90.dp)` behaviour.
                    let columns = [GridItem(.adaptive(minimum: 96, maximum: 132), spacing: 0)]
                    LazyVGrid(columns: columns, alignment: .center, spacing: 6) {
                        ForEach(applications, id: \.id) { application in
                            ApplicationItem(application)
                        }
                    }
                    Spacer().frame(height: 68)
                }.scrollIndicators(.hidden)
            }
            .frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity)
            .edgesIgnoringSafeArea(.all)
            .onAppear(perform: {
                appsUseCase.loadInitialData(LocalContext.current)
            })
        }
       
    }
}

#Preview {
    AppsCenterPage(
        onBioClick: { _ in
        }
    )
}
