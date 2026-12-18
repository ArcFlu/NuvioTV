package com.nuvio.tv.ui.theme

import androidx.compose.ui.graphics.Color
import com.nuvio.tv.domain.model.AppTheme
import com.nuvio.tv.domain.model.CustomThemeColors

data class ThemeColorPalette(
    val secondary: Color,
    val secondaryVariant: Color,
    val onSecondary: Color = NuvioPrimitives.white,
    val onSecondaryVariant: Color = NuvioPrimitives.white,
    val accentGradient: List<Color> = listOf(secondary),
    val focusRing: Color,
    val focusRingGradient: List<Color> = listOf(focusRing),
    val focusBackground: Color,
    val background: Color = NuvioPrimitives.neutral950,
    val backgroundElevated: Color = NuvioPrimitives.neutral900,
    val backgroundCard: Color = NuvioPrimitives.neutral825,
    val surface: Color = NuvioPrimitives.neutral875,
    val surfaceVariant: Color = NuvioPrimitives.neutral800,
    val panel: Color = NuvioPrimitives.neutral900,
    val overlay: Color = Color(0xD9000000),
    val field: Color = NuvioPrimitives.neutral850,
    val menu: Color = NuvioPrimitives.neutral875,
    val modal: Color = NuvioPrimitives.neutral900,
    val playerOverlay: Color = Color(0xCC000000),
    val textPrimary: Color = NuvioPrimitives.white,
    val textSecondary: Color = NuvioPrimitives.neutral400,
    val textTertiary: Color = NuvioPrimitives.neutral600,
    val textDisabled: Color = NuvioPrimitives.neutral700,
    val divider: Color = NuvioPrimitives.neutral750
)

object ThemeColors {
    val Crimson = ThemeColorPalette(
        secondary = NuvioPrimitives.red500,
        secondaryVariant = NuvioPrimitives.red600,
        focusRing = NuvioPrimitives.red300,
        focusBackground = Color(0xFF3D1A1A),
        backgroundCard = Color(0xFF241A1A)
    )

    val Ocean = ThemeColorPalette(
        secondary = NuvioPrimitives.blue500,
        secondaryVariant = NuvioPrimitives.blue700,
        focusRing = NuvioPrimitives.blue300,
        focusBackground = Color(0xFF1A2D3D),
        background = Color(0xFF0D0D0F),
        backgroundElevated = Color(0xFF1A1A1E),
        backgroundCard = Color(0xFF1A1F24)
    )

    val Violet = ThemeColorPalette(
        secondary = NuvioPrimitives.violet500,
        secondaryVariant = NuvioPrimitives.violet700,
        focusRing = NuvioPrimitives.violet300,
        focusBackground = Color(0xFF2D1A3D),
        background = Color(0xFF0D0D0F),
        backgroundElevated = Color(0xFF1A1A1E),
        backgroundCard = Color(0xFF1F1A24)
    )

    val Emerald = ThemeColorPalette(
        secondary = NuvioPrimitives.green500,
        secondaryVariant = NuvioPrimitives.green700,
        focusRing = NuvioPrimitives.green300,
        focusBackground = Color(0xFF1A3D1E),
        backgroundCard = Color(0xFF1A241A)
    )

    val Amber = ThemeColorPalette(
        secondary = NuvioPrimitives.amber500,
        secondaryVariant = NuvioPrimitives.amber700,
        focusRing = NuvioPrimitives.amber300,
        focusBackground = Color(0xFF3D2D1A),
        background = Color(0xFF0F0D0D),
        backgroundElevated = Color(0xFF1E1A1A),
        backgroundCard = Color(0xFF24201A)
    )

    val Rose = ThemeColorPalette(
        secondary = NuvioPrimitives.rose500,
        secondaryVariant = NuvioPrimitives.rose700,
        focusRing = NuvioPrimitives.rose300,
        focusBackground = Color(0xFF3D1A2D),
        backgroundCard = Color(0xFF241A1F)
    )

    val White = ThemeColorPalette(
        secondary = NuvioPrimitives.neutral100,
        secondaryVariant = NuvioPrimitives.neutral200,
        onSecondary = NuvioPrimitives.neutral925,
        onSecondaryVariant = NuvioPrimitives.neutral925,
        focusRing = NuvioPrimitives.white,
        focusBackground = Color(0xFF303030),
        backgroundCard = NuvioPrimitives.neutral850
    )

    val Muji = ThemeColorPalette(
        secondary = Color(0xFF8FA68A),
        secondaryVariant = Color(0xFFC08F73),
        onSecondary = Color(0xFF3A3834),
        onSecondaryVariant = Color(0xFFFFFFFF),
        focusRing = Color(0xFF8FA68A),
        focusBackground = Color(0xFFDDD6C6),
        background = Color(0xFFF4F0E8),
        backgroundElevated = Color(0xFFEEE9DE),
        backgroundCard = Color(0xFFEAE4D8),
        surface = Color(0xFFEAE4D8),
        surfaceVariant = Color(0xFFDFD8CA),
        panel = Color(0xFFEEE9DE),
        overlay = Color(0xD9F4F0E8),
        field = Color(0xFFE2DBCD),
        menu = Color(0xFFEAE4D8),
        modal = Color(0xFFEEE9DE),
        textPrimary = Color(0xFF3A3834),
        textSecondary = Color(0xFF8A857B),
        textTertiary = Color(0xFFA9A499),
        textDisabled = Color(0xFFC4BFB4),
        divider = Color(0xFFD3CCBC)
    )

    val Acnh = ThemeColorPalette(
        secondary = Color(0xFF6DBE6A),
        secondaryVariant = Color(0xFFA67C52),
        onSecondary = Color(0xFF1F3A22),
        onSecondaryVariant = Color(0xFFFFFFFF),
        focusRing = Color(0xFF8CCBEB),
        focusBackground = Color(0xFFE6EDC8),
        background = Color(0xFFFBF4DC),
        backgroundElevated = Color(0xFFF7EED1),
        backgroundCard = Color(0xFFF3E9C6),
        surface = Color(0xFFF3E9C6),
        surfaceVariant = Color(0xFFE9DDB0),
        panel = Color(0xFFF7EED1),
        overlay = Color(0xD9FBF4DC),
        field = Color(0xFFEDE1B7),
        menu = Color(0xFFF3E9C6),
        modal = Color(0xFFF7EED1),
        textPrimary = Color(0xFF5B4636),
        textSecondary = Color(0xFF7E6A57),
        textTertiary = Color(0xFFA38F78),
        textDisabled = Color(0xFFC6B89C),
        divider = Color(0xFFDCCB9A)
    )

    val DarkForest = ThemeColorPalette(
        secondary = Color(0xFF9DB496),
        secondaryVariant = Color(0xFFC9A27E),
        onSecondary = Color(0xFF1B211A),
        onSecondaryVariant = Color(0xFF23211E),
        focusRing = Color(0xFF9DB496),
        focusBackground = Color(0xFF39402F),
        background = Color(0xFF23211E),
        backgroundElevated = Color(0xFF2A2825),
        backgroundCard = Color(0xFF2E2B27),
        surface = Color(0xFF2E2B27),
        surfaceVariant = Color(0xFF38342F),
        panel = Color(0xFF2A2825),
        field = Color(0xFF33302B),
        menu = Color(0xFF2E2B27),
        modal = Color(0xFF2A2825),
        textPrimary = Color(0xFFEFE8D8),
        textSecondary = Color(0xFFB9B2A0),
        textTertiary = Color(0xFF857F70),
        textDisabled = Color(0xFF5E5A50),
        divider = Color(0xFF3F3B35)
    )

    fun getColorPalette(
        theme: AppTheme,
        customColors: CustomThemeColors = CustomThemeColors.Default
    ): ThemeColorPalette {
        return when (theme) {
            AppTheme.CUSTOM -> customColors.toColorPalette()
            AppTheme.GOLD -> SupporterThemeColors.Gold
            AppTheme.JADE -> SupporterThemeColors.Jade
            AppTheme.ROSE_GOLD -> SupporterThemeColors.RoseGold
            AppTheme.ARCTIC_BLUE -> SupporterThemeColors.ArcticBlue
            AppTheme.GRAPHITE -> SupporterThemeColors.Graphite
            AppTheme.CRIMSON -> Crimson
            AppTheme.OCEAN -> Ocean
            AppTheme.VIOLET -> Violet
            AppTheme.EMERALD -> Emerald
            AppTheme.AMBER -> Amber
            AppTheme.ROSE -> Rose
            AppTheme.WHITE -> White
            AppTheme.MUJI -> Muji
            AppTheme.ACNH -> Acnh
            AppTheme.DARK_FOREST -> DarkForest
        }
    }
}
