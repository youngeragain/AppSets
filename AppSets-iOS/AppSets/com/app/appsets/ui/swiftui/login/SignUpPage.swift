import SwiftUI
import PhotosUI

struct SignUpPage: View {
    
    @Environment(MainViewModel.self) var viewModel: MainViewModel
    
    @State private var account: String = ""
    @State private var password: String = ""
    @State private var name: String = ""
    @State private var brief: String = ""
    @State private var tags: String = ""
    @State private var sex: String = ""
    @State private var age: String = ""
    @State private var phone: String = ""
    @State private var email: String = ""
    @State private var area: String = ""
    @State private var address: String = ""
    @State private var website: String = ""
    @State private var isSigningUp: Bool = false
    @State private var errorMessage: String? = nil
    @State private var selectedAvatarItem: PhotosPickerItem?
    @State private var selectedAvatarImage: UIImage?
    
    let context: Context = LocalContext.current
    
    var body: some View {
        ZStack(alignment: .top) {
            Theme.colorSchema.background
                .ignoresSafeArea()
            
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    Spacer().frame(height: DesignTopBarHeight + 12)
                    
                    VStack(spacing: 12) {
                        requiredLabel("avatar")
                        
                        PhotosPicker(selection: $selectedAvatarItem, matching: .images) {
                            Group {
                                if let selectedAvatarImage = selectedAvatarImage {
                                    Image(uiImage: selectedAvatarImage)
                                        .resizable()
                                        .scaledToFill()
                                } else {
                                    ZStack {
                                        RoundedRectangle(cornerRadius: 68)
                                            .fill(Theme.colorSchema.surfaceContainerLow)
                                        Image(systemName: "plus")
                                            .font(.system(size: 24))
                                            .foregroundColor(Theme.colorSchema.onSurface)
                                    }
                                }
                            }
                            .frame(width: 250, height: 250)
                            .clipShape(RoundedRectangle(cornerRadius: 68))
                            .overlay(
                                RoundedRectangle(cornerRadius: 68)
                                    .stroke(Theme.colorSchema.outline, lineWidth: 1)
                            )
                        }
                        .onChange(of: selectedAvatarItem) { newItem in
                            Task {
                                if let data = try? await newItem?.loadTransferable(type: Data.self),
                                   let image = UIImage(data: data) {
                                    selectedAvatarImage = image
                                }
                            }
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .center)
                    
                    Spacer().frame(height: 12)
                    
                    requiredLabel("account")
                    inputField(text: $account, placeholder: "account")
                    
                    requiredLabel("password")
                    secureInputField(text: $password, placeholder: "password")
                    
                    requiredLabel("name")
                    inputField(
                        text: Binding(
                            get: { name },
                            set: { name = String($0.prefix(30)) }
                        ),
                        placeholder: "name"
                    )
                    
                    requiredLabel("brief")
                    inputField(text: $brief, placeholder: "personal_profile")
                    
                    optionalLabel("label")
                    inputField(text: $tags, placeholder: "personal_label_placeholder")
                    
                    optionalLabel("sex")
                    inputField(text: $sex, placeholder: "sex_placeholder")
                    
                    optionalLabel("age")
                    inputField(
                        text: Binding(
                            get: { age },
                            set: { age = String($0.filter(\.isNumber).prefix(3)) }
                        ),
                        placeholder: "age",
                        keyboardType: .numberPad
                    )
                    
                    optionalLabel("phone")
                    inputField(
                        text: Binding(
                            get: { phone },
                            set: { phone = String($0.filter(\.isNumber)) }
                        ),
                        placeholder: "phone_number",
                        keyboardType: .phonePad
                    )
                    
                    optionalLabel("email")
                    inputField(text: $email, placeholder: "email_address", keyboardType: .emailAddress)
                    
                    optionalLabel("area")
                    inputField(text: $area, placeholder: "area")
                    
                    optionalLabel("address")
                    inputField(text: $address, placeholder: "address")
                    
                    optionalLabel("website")
                    inputField(
                        text: Binding(
                            get: { website },
                            set: { website = String($0.prefix(100)) }
                        ),
                        placeholder: "website",
                        keyboardType: .URL
                    )
                    
                    Spacer().frame(height: 150)
                }
                .frame(maxWidth: 560)
                .frame(maxWidth: .infinity)
                .padding(.horizontal, 12)
            }
            .scrollIndicators(.hidden)
            
            BackActionTopBar(
                backText: nil,
                onBackClick: {
                    viewModel.navigationUseCase.navigationUp()
                },
                customEndView: {
                    Button(action: performSignUp) {
                        Text("ok")
                            .font(.system(size: 13))
                            .tint(.white)
                            .padding(.horizontal, 16)
                            .padding(.vertical, 8)
                            .background(
                                RoundedRectangle(cornerRadius: 16)
                                    .foregroundColor(
                                        isSigningUp
                                            ? Theme.colorSchema.outline
                                            : Theme.colorSchema.primary
                                    )
                            )
                    }
                    .disabled(isSigningUp)
                }
            )
            
            if isSigningUp {
                VStack(spacing: 6) {
                    Image(systemName: "app.fill")
                        .font(.system(size: 68))
                        .foregroundColor(Theme.colorSchema.primary)
                    Text("processing")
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
        .alert(
            "tips",
            isPresented: Binding(
                get: { errorMessage != nil },
                set: { if !$0 { errorMessage = nil } }
            )
        ) {
            Button("ok", role: .cancel) {
                errorMessage = nil
            }
        } message: {
            Text(errorMessage ?? "")
        }
    }
    
    private func requiredLabel(_ key: String) -> some View {
        Text("\(NSLocalizedString(key, comment: ""))*")
            .font(.system(size: 14, weight: .bold))
            .foregroundColor(Theme.colorSchema.onSurface)
            .padding(.vertical, 10)
            .frame(maxWidth: .infinity, alignment: .leading)
    }
    
    private func optionalLabel(_ key: String) -> some View {
        Text(NSLocalizedString(key, comment: ""))
            .font(.system(size: 14, weight: .bold))
            .foregroundColor(Theme.colorSchema.onSurface)
            .padding(.vertical, 10)
            .frame(maxWidth: .infinity, alignment: .leading)
    }
    
    private func inputField(
        text: Binding<String>,
        placeholder: String,
        keyboardType: UIKeyboardType = .default
    ) -> some View {
        TextField(NSLocalizedString(placeholder, comment: ""), text: text)
            .font(.system(size: 14))
            .keyboardType(keyboardType)
            .padding(16)
            .overlay(
                RoundedRectangle(cornerRadius: 32)
                    .stroke(Theme.colorSchema.outline, lineWidth: 1)
            )
    }
    
    private func secureInputField(text: Binding<String>, placeholder: String) -> some View {
        SecureField(NSLocalizedString(placeholder, comment: ""), text: text)
            .font(.system(size: 14))
            .padding(16)
            .overlay(
                RoundedRectangle(cornerRadius: 32)
                    .stroke(Theme.colorSchema.outline, lineWidth: 1)
            )
    }
    
    private func performSignUp() {
        guard !isSigningUp else {
            return
        }
        guard !account.isEmpty, !password.isEmpty else {
            errorMessage = NSLocalizedString("please_input_account_and_password", comment: "")
            return
        }
        guard selectedAvatarImage != nil else {
            errorMessage = NSLocalizedString("please_choose_avatar", comment: "")
            return
        }
        guard !name.isEmpty else {
            errorMessage = NSLocalizedString("please_input_name", comment: "")
            return
        }
        
        isSigningUp = true
        errorMessage = nil
        
        Task {
            let accountEncoded = MD5Helper.transform(account).outContent
            let passwordEncoded = MD5Helper.transform(password).outContent
            
            let canSignUp = await UserRepository.Instance.preSignUp(account: accountEncoded)
            if !canSignUp {
                DispatchQueue.main.async {
                    isSigningUp = false
                    errorMessage = NSLocalizedString("account_exists", comment: "")
                }
                return
            }
            
            var avatarUrlEndpoint: String? = nil
            if let avatarItem = selectedAvatarItem,
               let avatarData = try? await avatarItem.loadTransferable(type: Data.self) {
                let endpoint = UUID().uuidString
                let contentType = avatarItem.supportedContentTypes.first?.preferredMIMEType ?? "image/jpeg"
                let uploaded = await CosFileIO.shared.upload(
                    data: avatarData,
                    urlEndpoint: endpoint,
                    contentType: contentType
                )
                if uploaded {
                    avatarUrlEndpoint = endpoint
                }
            }
            
            guard let avatarUrlEndpoint = avatarUrlEndpoint else {
                DispatchQueue.main.async {
                    isSigningUp = false
                    errorMessage = NSLocalizedString("avatar_upload_failed", comment: "")
                }
                return
            }
            
            var params: [String: Any] = [
                "account": accountEncoded,
                "password": passwordEncoded,
                "name": name,
                "avatarUrl": avatarUrlEndpoint,
            ]
            if !brief.isEmpty { params["introduction"] = brief }
            if !tags.isEmpty { params["tags"] = tags }
            if !sex.isEmpty { params["sex"] = sex }
            if let ageValue = Int(age) { params["age"] = min(ageValue, 150) }
            if !phone.isEmpty { params["phone"] = phone }
            if !email.isEmpty { params["email"] = email }
            if !area.isEmpty { params["area"] = area }
            if !address.isEmpty { params["address"] = address }
            if !website.isEmpty { params["website"] = website }
            
            let success = await UserRepository.Instance.signUp(params: params)
            DispatchQueue.main.async {
                isSigningUp = false
                if success {
                    viewModel.navigationUseCase.navigationUp()
                } else {
                    errorMessage = NSLocalizedString("register_failed", comment: "")
                }
            }
        }
    }
}

#Preview {
    SignUpPage()
}
