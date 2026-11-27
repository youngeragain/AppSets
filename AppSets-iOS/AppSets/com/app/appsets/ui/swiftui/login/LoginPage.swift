//
//  LoginPage.swift
//  AppSets
//
//  Created by caiju Xu on 2023/12/25.
//

import SwiftUI

struct LoginPage: View {
    
    @Environment(MainViewModel.self) var viewModel: MainViewModel

    @State private var account: String = ""
    @State private var password: String = ""
    @State private var isLoggingIn: Bool = false
    @State private var errorMessage: String? = nil

    var onBackClickListener: () -> Void

    let context: Context = LocalContext.current
    
    init(onBackClick: @escaping () -> Void) {
        self.onBackClickListener = onBackClick
    }

    var body: some View {
        ZStack(alignment: .top) {
            Theme.colorSchema.background
                .ignoresSafeArea()
            
            VStack(alignment: .leading, spacing: 0) {
                Spacer().frame(height: DesignTopBarHeight + 12)
                
                Button(action: {
                    viewModel.navigationUseCase.navigateTo(PageRouteNameProvider.SignUpPage)
                }) {
                    Text("sign_up")
                        .font(.system(size: 14))
                        .foregroundColor(Theme.colorSchema.onSurface)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 8)
                }
                
                Text("login")
                    .font(.system(size: 138))
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
                    .foregroundColor(Theme.colorSchema.onSurface)
                    .frame(maxWidth: .infinity, alignment: .leading)
                
                Spacer(minLength: 24)
                
                VStack(spacing: 12) {
                    TextField(text: $account, label: {
                        Text("account")
                    })
                    .padding(16)
                    .overlay(
                        RoundedRectangle(cornerRadius: 32)
                            .stroke(Theme.colorSchema.outline, lineWidth: 1)
                    )
                    
                    SecureField(text: $password, label: {
                        Text("password")
                    })
                    .padding(16)
                    .overlay(
                        RoundedRectangle(cornerRadius: 32)
                            .stroke(Theme.colorSchema.outline, lineWidth: 1)
                    )
                    
                    if let errorMessage = errorMessage {
                        Text(errorMessage)
                            .font(.system(size: 12))
                            .foregroundColor(Theme.colorSchema.error)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }
                    
                    Button(action: performLogin) {
                        HStack {
                            Spacer()
                            if isLoggingIn {
                                ProgressView()
                                    .tint(Theme.colorSchema.onSurface)
                            } else {
                                Text("ok")
                                    .tint(Theme.colorSchema.onSecondaryContainer)
                            }
                            Spacer()
                        }
                        .padding(.vertical, 16)
                        .background(
                            RoundedRectangle(cornerRadius: 32)
                                .foregroundColor(Theme.colorSchema.secondaryContainer)
                        )
                    }
                    .disabled(isLoggingIn)
                    
                    Spacer().frame(height: 12)
                }
            }
            .frame(maxWidth: 560)
            .frame(maxWidth: .infinity)
            .padding(.horizontal, 12)
            
            BackActionTopBar(
                backText: nil,
                onBackClick: onBackClickListener
            )
            
            if isLoggingIn {
                VStack(spacing: 6) {
                    Image(systemName: "app.fill")
                        .font(.system(size: 68))
                        .foregroundColor(Theme.colorSchema.primary)
                    Text("logging_in")
                        .font(.system(size: 12))
                }
                .padding(.vertical, 12)
                .padding(.horizontal, 20)
                .background(Theme.colorSchema.surface)
                .clipShape(RoundedRectangle(cornerRadius: 24))
                .overlay(
                    RoundedRectangle(cornerRadius: 24)
                        .stroke(Theme.colorSchema.outline, lineWidth: 1)
                )
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(Color.black.opacity(0.3).ignoresSafeArea())
            }
        }
        .frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity)
        .edgesIgnoringSafeArea(.all)
    }
    
    private func performLogin() {
        guard !isLoggingIn else {
            return
        }
        guard !account.isEmpty, !password.isEmpty else {
            errorMessage = NSLocalizedString("please_input_account_and_password", comment: "")
            return
        }
        errorMessage = nil
        isLoggingIn = true
        Task {
            let success = await viewModel.userLoginUseCase.login(
                context: context,
                account: account,
                password: password
            )
            DispatchQueue.main.async {
                isLoggingIn = false
                if !success {
                    errorMessage = NSLocalizedString("login_failed", comment: "")
                }
            }
        }
    }
}

#Preview {
    LoginPage(
        onBackClick: {}
    )
}
