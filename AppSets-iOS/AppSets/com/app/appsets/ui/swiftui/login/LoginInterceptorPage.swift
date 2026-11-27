//
//  LoginInterceptorPage.swift
//  AppSets
//
//  Created by caiju Xu on 2024/7/11.
//

import SwiftUI

struct LoginInterceptorPage<V:View>: View {
    
    let navigationUseCase: NavigationUseCase
    
    let onBackClickListener: () -> Void
    
    let onLoginClickListener: () -> Void
    
    @ViewBuilder let content: ()-> V
    
    var body: some View {
        VStack {
            if !LocalAccountManager.Instance.isLogged() && LocalPageRouteNameNeedLoggedProvider.current.contains(navigationUseCase.route) {
                LoginInterceptorConent().onAppear(perform: {
                    navigationUseCase.visible = false
                })
            }else{
                content()
            }
        }.frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity)
            .edgesIgnoringSafeArea(.all)
    }
    
    init(
        navigationUseCase: NavigationUseCase,
        onBackClick: @escaping () -> Void,
        onLoginClick: @escaping () -> Void,
        conetnt contentViewBuilder: @escaping () -> V
    ) {
        self.navigationUseCase = navigationUseCase
        self.onBackClickListener = onBackClick
        self.onLoginClickListener = onLoginClick
        self.content = contentViewBuilder
    }
    
    func LoginInterceptorConent() -> some View {
        // Mirrors Android's LoginPromptContent: a top back bar and a single
        // centered login action over the content that required a session.
        ZStack {
            VStack {
                BackActionTopBar(
                    backText: nil,
                    onBackClick: onBackClickListener
                )
                Spacer()
            }

            Button(action: onLoginClickListener) {
                Text("login")
                    .font(.system(size: 14, weight: .medium))
                    .foregroundColor(Theme.colorSchema.primary)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 8)
                    .background(
                        Theme.colorSchema.secondaryContainer.clipShape(Capsule())
                    )
            }
        }
        .frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity)
        .edgesIgnoringSafeArea(.all)
    }
}

#Preview {
    LoginInterceptorPage(
        navigationUseCase: NavigationUseCase(),
        onBackClick: {
        
        },
        onLoginClick: {
            
        }
    ){
        Text("Real Content")
    }

}
