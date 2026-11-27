//
//  BackActionTopBar.swift
//  AppSets
//
//  Created by caiju Xu on 2023/12/25.
//

import SwiftUI
import UIKit

var DesignTopSafeAreaInset: CGFloat {
    let scenes = UIApplication.shared.connectedScenes.compactMap({ $0 as? UIWindowScene })
    guard let scene = scenes.first(where: { $0.activationState == .foregroundActive }) ?? scenes.first else {
        return 0
    }
    let window = scene.windows.first(where: { $0.isKeyWindow }) ?? scene.windows.first
    let windowInset = window?.safeAreaInsets.top ?? 0
    if windowInset > 0 {
        return windowInset
    }
    return scene.statusBarManager?.statusBarFrame.height ?? 20
}

var DesignTopBarHeight: CGFloat {
    DesignTopSafeAreaInset + 48
}

var DesignBottomSafeAreaInset: CGFloat {
    let scenes = UIApplication.shared.connectedScenes.compactMap({ $0 as? UIWindowScene })
    guard let scene = scenes.first(where: { $0.activationState == .foregroundActive }) ?? scenes.first else {
        return 0
    }
    let window = scene.windows.first(where: { $0.isKeyWindow }) ?? scene.windows.first
    return window?.safeAreaInsets.bottom ?? 0
}


/// Loads an asset-catalog symbol with an explicit symbol weight.
///
/// The custom symbols in this project (the `*.symbolset` assets) ship with
/// every weight variant, but SwiftUI ignores `.fontWeight` once the image is
/// marked `.resizable()`, so the icons always fall back to the regular
/// (heavier) artwork. Selecting the weight through `UIImage.SymbolConfiguration`
/// applies the lighter variant before SwiftUI scales the image.
func designSymbolImage(
    _ name: String,
    weight: UIImage.SymbolWeight = .thin
) -> Image {
    guard let image = UIImage(named: name) else {
        return Image(name)
    }
    // Only symbol assets are re-weighted. Regular images (for example the
    // coloured `ic_appsets_plus` artwork) must keep their original rendering
    // mode, otherwise they would lose their colours.
    guard image.isSymbolImage else {
        return Image(uiImage: image)
    }
    let configuration = UIImage.SymbolConfiguration(weight: weight)
    let configured = image.applyingSymbolConfiguration(configuration) ?? image
    return Image(uiImage: configured).renderingMode(.template)
}

struct BackActionTopBar<V, V2>: View where V: View, V2: View {
    
    let backButtonRightText : String?
    
    let onBackClickListener: () -> Void
    
    
    @ViewBuilder let customCenterContent: (()-> V)?
    
    @ViewBuilder let customEndContent: (()-> V2)?
    
    init(
        backText: String?,
        onBackClick: @escaping () -> Void,
        @ViewBuilder customCenterView centerView: @escaping (()-> V) = {VStack{}},
        @ViewBuilder customEndView endView: @escaping (()-> V2) = {VStack{}}
    ) {
        self.backButtonRightText = backText
        self.onBackClickListener = onBackClick
        self.customCenterContent = centerView
        self.customEndContent = endView
    }
    
    var body: some View {
        VStack(spacing: 12){
            HStack{
                HStack{
                    Spacer().frame(width: 12)
                    designSymbolImage("drawable/arrow_back-arrow_back_symbol")
                        .resizable()
                        .scaledToFit()
                        .frame(width: Theme.size.iconSizeNormal, height: Theme.size.iconSizeNormal)
                        .padding(12)
                        .overlay(
                            Circle().stroke(Theme.colorSchema.outline, lineWidth: 1)
                        )
                        .contentShape(Rectangle())
                        .onTapGesture {
                            onBackClickListener()
                        }
                    Spacer()
                }
                HStack{
                    Spacer()
                    if let endContent = customEndContent {
                        endContent()
                    }
                    Spacer().frame(width: 12)
                }
            }
        }
        .padding(.top, DesignTopSafeAreaInset)
        .zIndex(1)
    }
    
}

#Preview {
    BackActionTopBar(
        backText: "back",
        onBackClick: {
            print("click")
        },
        customCenterView: {
            VStack{}
        },
        customEndView: {
            Text("custom end view")
        })
}
