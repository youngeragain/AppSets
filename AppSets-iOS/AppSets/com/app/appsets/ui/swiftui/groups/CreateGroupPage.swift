import SwiftUI
import PhotosUI

struct CreateGroupPage: View {
    
    let onBackClickListener: () -> Void
    let onGroupCreatedListener: () -> Void
    
    @Environment(MainViewModel.self) var viewModel: MainViewModel
    
    @State private var groupName: String = ""
    @State private var groupIntroduction: String = ""
    @State private var isCreating: Bool = false
    @State private var errorMessage: String? = nil
    @State private var selectedIconItem: PhotosPickerItem?
    @State private var selectedIconImage: UIImage?
    
    init(onBackClick: @escaping () -> Void, onGroupCreated: @escaping () -> Void) {
        self.onBackClickListener = onBackClick
        self.onGroupCreatedListener = onGroupCreated
    }
    
    var body: some View {
        VStack(spacing: 0) {
            BackActionTopBar(
                backText: "create_group",
                onBackClick: onBackClickListener
            )
            .padding(.bottom, -DesignTopBarHeight)

            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    Spacer().frame(height: DesignTopBarHeight)
                    Spacer().frame(height: 16)

                    PhotosPicker(selection: $selectedIconItem, matching: .images) {
                        Group {
                            if let selectedIconImage = selectedIconImage {
                                Image(uiImage: selectedIconImage)
                                    .resizable()
                                    .scaledToFill()
                            } else {
                                ZStack {
                                    RoundedRectangle(cornerRadius: 32)
                                        .fill(Theme.colorSchema.surfaceContainerLow)
                                    Image(systemName: "photo.badge.plus")
                                        .font(.system(size: 32))
                                        .foregroundColor(Theme.colorSchema.onSurfaceVariant)
                                }
                            }
                        }
                        .frame(width: 120, height: 120)
                        .clipShape(RoundedRectangle(cornerRadius: 32))
                        .overlay(
                            RoundedRectangle(cornerRadius: 32)
                                .stroke(Theme.colorSchema.outline, lineWidth: 1)
                        )
                    }
                    .frame(maxWidth: .infinity, alignment: .center)
                    .onChange(of: selectedIconItem) { newItem in
                        Task {
                            if let data = try? await newItem?.loadTransferable(type: Data.self),
                               let image = UIImage(data: data) {
                                selectedIconImage = image
                            }
                        }
                    }
                    
                    VStack(alignment: .leading, spacing: 8) {
                        Text("Group Name")
                            .font(.system(size: 14, weight: .medium))
                        TextField("Enter group name", text: $groupName)
                            .font(.system(size: 14))
                            .padding(12)
                            .overlay(
                                RoundedRectangle(cornerRadius: 12)
                                    .stroke(Theme.colorSchema.outline, lineWidth: 1)
                            )
                    }
                    
                    VStack(alignment: .leading, spacing: 8) {
                        Text("Introduction")
                            .font(.system(size: 14, weight: .medium))
                        TextEditor(text: $groupIntroduction)
                            .font(.system(size: 14))
                            .frame(minHeight: 100)
                            .padding(8)
                            .overlay(
                                RoundedRectangle(cornerRadius: 12)
                                    .stroke(Theme.colorSchema.outline, lineWidth: 1)
                            )
                            .overlay(alignment: .topLeading) {
                                if groupIntroduction.isEmpty {
                                    Text("Group introduction (optional)")
                                        .font(.system(size: 14))
                                        .foregroundColor(.gray)
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 16)
                                }
                            }
                    }
                    
                    if let errorMessage = errorMessage {
                        Text(errorMessage)
                            .font(.system(size: 12))
                            .foregroundColor(.red)
                    }
                    
                    Button(action: {
                        createGroup()
                    }) {
                        HStack {
                            Spacer()
                            if isCreating {
                                ProgressView()
                                    .tint(.white)
                            } else {
                                Text("Create")
                                    .tint(.white)
                            }
                            Spacer()
                        }
                        .padding(.vertical, 12)
                        .background(
                            RoundedRectangle(cornerRadius: 16)
                                .foregroundColor(groupName.isEmpty ? .gray : Theme.colorSchema.primary)
                        )
                    }
                    .disabled(groupName.isEmpty || isCreating)
                    
                    Spacer().frame(height: 32)
                }
                .padding(.horizontal, 24)
            }
        }
        .frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity)
        .edgesIgnoringSafeArea(.all)
    }
    
    private func createGroup() {
        guard !groupName.isEmpty else { return }
        isCreating = true
        errorMessage = nil
        
        Task {
            var iconUrlEndpoint: String? = nil
            if let iconItem = selectedIconItem,
               let iconData = try? await iconItem.loadTransferable(type: Data.self) {
                let endpoint = UUID().uuidString
                let contentType = iconItem.supportedContentTypes.first?.preferredMIMEType ?? "image/jpeg"
                let uploaded = await CosFileIO.shared.upload(
                    data: iconData,
                    urlEndpoint: endpoint,
                    contentType: contentType
                )
                if uploaded {
                    iconUrlEndpoint = endpoint
                } else {
                    DispatchQueue.main.async {
                        isCreating = false
                        errorMessage = "Group icon upload failed"
                    }
                    return
                }
            }
            let success = await UserRepository.Instance.createChatGroup(
                name: groupName,
                introduction: groupIntroduction.isEmpty ? nil : groupIntroduction,
                iconUrl: iconUrlEndpoint
            )
            DispatchQueue.main.async {
                isCreating = false
                if success {
                    onGroupCreatedListener()
                } else {
                    errorMessage = "Failed to create group"
                }
            }
        }
    }
}

#Preview {
    CreateGroupPage(
        onBackClick: {},
        onGroupCreated: {}
    )
}
