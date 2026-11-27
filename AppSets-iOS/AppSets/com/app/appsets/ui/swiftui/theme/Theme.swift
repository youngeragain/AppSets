//
//  Theme.swift
//  AppSets
//
//  Created by caiju Xu on 2025/3/4.
//
import SwiftUI
import UIKit

// Android overrides the Material outline colours with translucent greys
// (Color.kt: colorLightOutline / colorLightOutlineVariant).
let LightColorPalette = ColorScheme(
    outline: Color(UIColor(r: 234, g: 234, b: 234, a: 209.0 / 255.0)),
    outlineVariant: Color(UIColor(r: 218, g: 218, b: 218, a: 209.0 / 255.0))
)

// Material 3 baseline dark scheme, matching Compose `darkColorScheme()`
// with the same outline overrides used on Android.
let DarkColorPalette = ColorScheme(
    primary: Color(UIColor(r: 208, g: 188, b: 255)),
    onPrimary: Color(UIColor(r: 56, g: 30, b: 114)),
    primaryContainer: Color(UIColor(r: 79, g: 55, b: 139)),
    onPrimaryContainer: Color(UIColor(r: 234, g: 221, b: 255)),
    inversePrimary: Color(UIColor(r: 103, g: 80, b: 164)),
    secondary: Color(UIColor(r: 204, g: 194, b: 220)),
    onSecondary: Color(UIColor(r: 51, g: 45, b: 65)),
    secondaryContainer: Color(UIColor(r: 74, g: 68, b: 88)),
    onSecondaryContainer: Color(UIColor(r: 232, g: 222, b: 248)),
    tertiary: Color(UIColor(r: 239, g: 184, b: 200)),
    onTertiary: Color(UIColor(r: 73, g: 37, b: 50)),
    tertiaryContainer: Color(UIColor(r: 99, g: 59, b: 72)),
    onTertiaryContainer: Color(UIColor(r: 255, g: 216, b: 228)),
    background: Color(UIColor(r: 20, g: 18, b: 24)),
    onBackground: Color(UIColor(r: 230, g: 224, b: 233)),
    surface: Color(UIColor(r: 20, g: 18, b: 24)),
    onSurface: Color(UIColor(r: 230, g: 224, b: 233)),
    surfaceVariant: Color(UIColor(r: 73, g: 69, b: 79)),
    onSurfaceVariant: Color(UIColor(r: 202, g: 196, b: 208)),
    surfaceTint: Color(UIColor(r: 208, g: 188, b: 255)),
    inverseSurface: Color(UIColor(r: 230, g: 224, b: 233)),
    inverseOnSurface: Color(UIColor(r: 49, g: 48, b: 51)),
    error: Color(UIColor(r: 242, g: 184, b: 181)),
    onError: Color(UIColor(r: 96, g: 20, b: 16)),
    errorContainer: Color(UIColor(r: 140, g: 29, b: 24)),
    onErrorContainer: Color(UIColor(r: 249, g: 222, b: 220)),
    outline: Color(UIColor(r: 54, g: 54, b: 54, a: 122.0 / 255.0)),
    outlineVariant: Color(UIColor(r: 40, g: 40, b: 40, a: 122.0 / 255.0)),
    scrim: Color.black,
    surfaceBright: Color(UIColor(r: 59, g: 56, b: 62)),
    surfaceDim: Color(UIColor(r: 20, g: 18, b: 24)),
    surfaceContainer: Color(UIColor(r: 33, g: 31, b: 38)),
    surfaceContainerHigh: Color(UIColor(r: 43, g: 41, b: 48)),
    surfaceContainerHighest: Color(UIColor(r: 54, g: 52, b: 59)),
    surfaceContainerLow: Color(UIColor(r: 29, g: 27, b: 32)),
    surfaceContainerLowest: Color(UIColor(r: 15, g: 13, b: 19))
)

/// Builds a `Color` that resolves to `light` or `dark` depending on the
/// current `UITraitCollection`. Because every theme colour is adaptive, the
/// whole app follows the system appearance without any view-level changes.
private func adaptiveColor(_ light: Color, _ dark: Color) -> Color {
    Color(UIColor { traitCollection in
        traitCollection.userInterfaceStyle == .dark ? UIColor(dark) : UIColor(light)
    })
}

extension ColorScheme {
    static func adaptive(light: ColorScheme, dark: ColorScheme) -> ColorScheme {
        ColorScheme(
            primary: adaptiveColor(light.primary, dark.primary),
            onPrimary: adaptiveColor(light.onPrimary, dark.onPrimary),
            primaryContainer: adaptiveColor(light.primaryContainer, dark.primaryContainer),
            onPrimaryContainer: adaptiveColor(light.onPrimaryContainer, dark.onPrimaryContainer),
            inversePrimary: adaptiveColor(light.inversePrimary, dark.inversePrimary),
            secondary: adaptiveColor(light.secondary, dark.secondary),
            onSecondary: adaptiveColor(light.onSecondary, dark.onSecondary),
            secondaryContainer: adaptiveColor(light.secondaryContainer, dark.secondaryContainer),
            onSecondaryContainer: adaptiveColor(light.onSecondaryContainer, dark.onSecondaryContainer),
            tertiary: adaptiveColor(light.tertiary, dark.tertiary),
            onTertiary: adaptiveColor(light.onTertiary, dark.onTertiary),
            tertiaryContainer: adaptiveColor(light.tertiaryContainer, dark.tertiaryContainer),
            onTertiaryContainer: adaptiveColor(light.onTertiaryContainer, dark.onTertiaryContainer),
            background: adaptiveColor(light.background, dark.background),
            onBackground: adaptiveColor(light.onBackground, dark.onBackground),
            surface: adaptiveColor(light.surface, dark.surface),
            onSurface: adaptiveColor(light.onSurface, dark.onSurface),
            surfaceVariant: adaptiveColor(light.surfaceVariant, dark.surfaceVariant),
            onSurfaceVariant: adaptiveColor(light.onSurfaceVariant, dark.onSurfaceVariant),
            surfaceTint: adaptiveColor(light.surfaceTint, dark.surfaceTint),
            inverseSurface: adaptiveColor(light.inverseSurface, dark.inverseSurface),
            inverseOnSurface: adaptiveColor(light.inverseOnSurface, dark.inverseOnSurface),
            error: adaptiveColor(light.error, dark.error),
            onError: adaptiveColor(light.onError, dark.onError),
            errorContainer: adaptiveColor(light.errorContainer, dark.errorContainer),
            onErrorContainer: adaptiveColor(light.onErrorContainer, dark.onErrorContainer),
            outline: adaptiveColor(light.outline, dark.outline),
            outlineVariant: adaptiveColor(light.outlineVariant, dark.outlineVariant),
            scrim: adaptiveColor(light.scrim, dark.scrim),
            surfaceBright: adaptiveColor(light.surfaceBright, dark.surfaceBright),
            surfaceDim: adaptiveColor(light.surfaceDim, dark.surfaceDim),
            surfaceContainer: adaptiveColor(light.surfaceContainer, dark.surfaceContainer),
            surfaceContainerHigh: adaptiveColor(light.surfaceContainerHigh, dark.surfaceContainerHigh),
            surfaceContainerHighest: adaptiveColor(light.surfaceContainerHighest, dark.surfaceContainerHighest),
            surfaceContainerLow: adaptiveColor(light.surfaceContainerLow, dark.surfaceContainerLow),
            surfaceContainerLowest: adaptiveColor(light.surfaceContainerLowest, dark.surfaceContainerLowest)
        )
    }
}

let Theme: SwiftUITheme = SwiftUITheme(
    colorSchema: .adaptive(light: LightColorPalette, dark: DarkColorPalette),
    shapes: SwiftUIShapes(),
    typography: SwiftUITypography(),
    size: SwiftUISize()
)
