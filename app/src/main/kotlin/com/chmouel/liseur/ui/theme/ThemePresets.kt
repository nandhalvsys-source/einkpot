package com.chmouel.liseur.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.chmouel.liseur.data.settings.AppThemeStyle

internal fun shapesFor(style: AppThemeStyle): Shapes = when (style) {
    AppThemeStyle.NEO_BRUTALIST_SWISS,
    AppThemeStyle.SWISS_NEWSPAPER,
    AppThemeStyle.CYBER_DECK -> sharpShapes(0.dp)
    AppThemeStyle.INDUSTRIAL_FIELD -> sharpShapes(2.dp)
    AppThemeStyle.RETRO_HIFI,
    AppThemeStyle.OBSIDIAN_COBALT,
    AppThemeStyle.AMOLED_MONOCHROME,
    AppThemeStyle.GRAPHITE_STEEL -> sharpShapes(6.dp)
}

private fun sharpShapes(dpRadius: androidx.compose.ui.unit.Dp): Shapes = Shapes(
    extraSmall = RoundedCornerShape(dpRadius),
    small = RoundedCornerShape(dpRadius),
    medium = RoundedCornerShape(dpRadius),
    large = RoundedCornerShape(dpRadius),
    extraLarge = RoundedCornerShape(dpRadius),
)

internal fun presetPaletteFor(style: AppThemeStyle): PalettePair = when (style) {
    AppThemeStyle.NEO_BRUTALIST_SWISS -> NeoBrutalistSwissPalette
    AppThemeStyle.SWISS_NEWSPAPER -> SwissNewspaperPalette
    AppThemeStyle.INDUSTRIAL_FIELD -> IndustrialFieldPalette
    AppThemeStyle.RETRO_HIFI -> RetroHifiPalette
    AppThemeStyle.CYBER_DECK -> CyberDeckPalette
    AppThemeStyle.OBSIDIAN_COBALT -> ObsidianCobaltPalette
    AppThemeStyle.AMOLED_MONOCHROME -> AmoledMonochromePalette
    AppThemeStyle.GRAPHITE_STEEL -> GraphiteSteelPalette
}

internal fun presetHomePaletteFor(style: AppThemeStyle, dark: Boolean): HomePalette = when (style) {
    AppThemeStyle.NEO_BRUTALIST_SWISS -> if (dark) brutalistDarkHome else brutalistLightHome
    AppThemeStyle.SWISS_NEWSPAPER -> if (dark) newspaperDarkHome else newspaperLightHome
    AppThemeStyle.INDUSTRIAL_FIELD -> if (dark) fieldDarkHome else fieldLightHome
    AppThemeStyle.RETRO_HIFI -> if (dark) synthDarkHome else synthLightHome
    AppThemeStyle.CYBER_DECK -> if (dark) cyberDarkHome else cyberLightHome
    AppThemeStyle.OBSIDIAN_COBALT -> if (dark) obsidianDarkHome else obsidianLightHome
    AppThemeStyle.AMOLED_MONOCHROME -> if (dark) amoledDarkHome else amoledLightHome
    AppThemeStyle.GRAPHITE_STEEL -> if (dark) graphiteDarkHome else graphiteLightHome
}

private fun customPair(
    lightBg: Color,
    lightSurface: Color,
    lightSurfaceHigh: Color,
    lightInk: Color,
    lightMuted: Color,
    lightBorder: Color,
    lightPrimary: Color,
    lightOnPrimary: Color,
    lightSecondary: Color,
    lightOnSecondary: Color,
    darkBg: Color,
    darkSurface: Color,
    darkSurfaceHigh: Color,
    darkInk: Color,
    darkMuted: Color,
    darkBorder: Color,
    darkPrimary: Color,
    darkOnPrimary: Color,
    darkSecondary: Color,
    darkOnSecondary: Color,
): PalettePair = PalettePair(
    light = lightColorScheme(
        primary = lightPrimary,
        onPrimary = lightOnPrimary,
        primaryContainer = lightSurfaceHigh,
        onPrimaryContainer = lightInk,
        secondary = lightSecondary,
        onSecondary = lightOnSecondary,
        secondaryContainer = lightSurfaceHigh,
        onSecondaryContainer = lightInk,
        tertiary = lightSecondary,
        onTertiary = lightOnSecondary,
        background = lightBg,
        onBackground = lightInk,
        surface = lightBg,
        onSurface = lightInk,
        surfaceVariant = lightSurface,
        onSurfaceVariant = lightMuted,
        surfaceContainerLowest = lightSurface,
        surfaceContainerLow = lightSurface,
        surfaceContainer = lightSurface,
        surfaceContainerHigh = lightSurfaceHigh,
        surfaceContainerHighest = lightSurfaceHigh,
        outline = lightBorder,
        outlineVariant = lightBorder,
    ),
    dark = darkColorScheme(
        primary = darkPrimary,
        onPrimary = darkOnPrimary,
        primaryContainer = darkSurfaceHigh,
        onPrimaryContainer = darkInk,
        secondary = darkSecondary,
        onSecondary = darkOnSecondary,
        secondaryContainer = darkSurfaceHigh,
        onSecondaryContainer = darkInk,
        tertiary = darkSecondary,
        onTertiary = darkOnSecondary,
        background = darkBg,
        onBackground = darkInk,
        surface = darkBg,
        onSurface = darkInk,
        surfaceVariant = darkSurface,
        onSurfaceVariant = darkMuted,
        surfaceContainerLowest = darkBg,
        surfaceContainerLow = darkSurface,
        surfaceContainer = darkSurface,
        surfaceContainerHigh = darkSurfaceHigh,
        surfaceContainerHighest = darkSurfaceHigh,
        outline = darkBorder,
        outlineVariant = darkBorder,
    ),
)

private fun customHome(
    accent: Color,
    onAccent: Color,
    accent2: Color,
    bg: Color,
    card: Color,
    border: Color,
    ink: Color,
    muted: Color,
): HomePalette = HomePalette(
    accent = accent,
    onAccent = onAccent,
    progress = accent,
    track = border,
    pill = card,
    onPill = ink,
    card = card,
    cardBorder = border,
    heroWash = bg,
    reading = TileTint(card, border, accent),
    toRead = TileTint(card, border, accent2),
    series = TileTint(card, border, ink),
    finished = TileTint(card, border, muted),
    tabBar = bg,
    tabBarBorder = border,
    tabSelected = accent,
    onTabSelected = onAccent,
    onTab = muted,
)

// 1. Neo-Brutalist Swiss
private val NeoBrutalistSwissPalette = customPair(
    lightBg = Color(0xFFF4F4F0),
    lightSurface = Color(0xFFFFFFFF),
    lightSurfaceHigh = Color(0xFFEBEBE4),
    lightInk = Color(0xFF111111),
    lightMuted = Color(0xFF525252),
    lightBorder = Color(0xFF111111),
    lightPrimary = Color(0xFFE11D48),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightSecondary = Color(0xFF2563EB),
    lightOnSecondary = Color(0xFFFFFFFF),
    darkBg = Color(0xFF121212),
    darkSurface = Color(0xFF1C1C1C),
    darkSurfaceHigh = Color(0xFF262626),
    darkInk = Color(0xFFF4F4F0),
    darkMuted = Color(0xFFA3A3A3),
    darkBorder = Color(0xFFF4F4F0),
    darkPrimary = Color(0xFFF43F5E),
    darkOnPrimary = Color(0xFFFFFFFF),
    darkSecondary = Color(0xFF3B82F6),
    darkOnSecondary = Color(0xFFFFFFFF),
)
private val brutalistLightHome = customHome(
    accent = Color(0xFFE11D48),
    onAccent = Color.White,
    accent2 = Color(0xFF2563EB),
    bg = Color(0xFFF4F4F0),
    card = Color(0xFFFFFFFF),
    border = Color(0xFF111111),
    ink = Color(0xFF111111),
    muted = Color(0xFF525252),
)
private val brutalistDarkHome = customHome(
    accent = Color(0xFFF43F5E),
    onAccent = Color.White,
    accent2 = Color(0xFF3B82F6),
    bg = Color(0xFF121212),
    card = Color(0xFF1C1C1C),
    border = Color(0xFFF4F4F0),
    ink = Color(0xFFF4F4F0),
    muted = Color(0xFFA3A3A3),
)

// 2. Swiss Newspaper
private val SwissNewspaperPalette = customPair(
    lightBg = Color(0xFFF5F2EB),
    lightSurface = Color(0xFFFCFBF7),
    lightSurfaceHigh = Color(0xFFEAE5D9),
    lightInk = Color(0xFF111111),
    lightMuted = Color(0xFF57534E),
    lightBorder = Color(0xFF111111),
    lightPrimary = Color(0xFFB91C1C),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightSecondary = Color(0xFF1D4ED8),
    lightOnSecondary = Color(0xFFFFFFFF),
    darkBg = Color(0xFF171614),
    darkSurface = Color(0xFF211F1C),
    darkSurfaceHigh = Color(0xFF2B2824),
    darkInk = Color(0xFFF5F2EB),
    darkMuted = Color(0xFFA8A29E),
    darkBorder = Color(0xFF57534E),
    darkPrimary = Color(0xFFEF4444),
    darkOnPrimary = Color(0xFFFFFFFF),
    darkSecondary = Color(0xFF60A5FA),
    darkOnSecondary = Color(0xFF09090B),
)
private val newspaperLightHome = customHome(
    accent = Color(0xFFB91C1C),
    onAccent = Color.White,
    accent2 = Color(0xFF1D4ED8),
    bg = Color(0xFFF5F2EB),
    card = Color(0xFFFCFBF7),
    border = Color(0xFF111111),
    ink = Color(0xFF111111),
    muted = Color(0xFF57534E),
)
private val newspaperDarkHome = customHome(
    accent = Color(0xFFEF4444),
    onAccent = Color.White,
    accent2 = Color(0xFF60A5FA),
    bg = Color(0xFF171614),
    card = Color(0xFF211F1C),
    border = Color(0xFF57534E),
    ink = Color(0xFFF5F2EB),
    muted = Color(0xFFA8A29E),
)

// 3. Industrial Field
private val IndustrialFieldPalette = customPair(
    lightBg = Color(0xFFE7E5E0),
    lightSurface = Color(0xFFF2F0EC),
    lightSurfaceHigh = Color(0xFFD6D3CD),
    lightInk = Color(0xFF161616),
    lightMuted = Color(0xFF57534E),
    lightBorder = Color(0xFF78716C),
    lightPrimary = Color(0xFFFF4F00),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightSecondary = Color(0xFF292524),
    lightOnSecondary = Color(0xFFFFFFFF),
    darkBg = Color(0xFF161616),
    darkSurface = Color(0xFF202020),
    darkSurfaceHigh = Color(0xFF2A2A2A),
    darkInk = Color(0xFFF5F5F4),
    darkMuted = Color(0xFFA8A29E),
    darkBorder = Color(0xFF363636),
    darkPrimary = Color(0xFFFF4F00),
    darkOnPrimary = Color(0xFFFFFFFF),
    darkSecondary = Color(0xFFD6D3D1),
    darkOnSecondary = Color(0xFF161616),
)
private val fieldLightHome = customHome(
    accent = Color(0xFFFF4F00),
    onAccent = Color.White,
    accent2 = Color(0xFF292524),
    bg = Color(0xFFE7E5E0),
    card = Color(0xFFF2F0EC),
    border = Color(0xFF78716C),
    ink = Color(0xFF161616),
    muted = Color(0xFF57534E),
)
private val fieldDarkHome = customHome(
    accent = Color(0xFFFF4F00),
    onAccent = Color.White,
    accent2 = Color(0xFFD6D3D1),
    bg = Color(0xFF161616),
    card = Color(0xFF202020),
    border = Color(0xFF363636),
    ink = Color(0xFFF5F5F4),
    muted = Color(0xFFA8A29E),
)

// 4. Retro Hi-Fi
private val RetroHifiPalette = customPair(
    lightBg = Color(0xFFF5F3FF),
    lightSurface = Color(0xFFFFFFFF),
    lightSurfaceHigh = Color(0xFFEDE9FE),
    lightInk = Color(0xFF1E1B4B),
    lightMuted = Color(0xFF5B21B6),
    lightBorder = Color(0xFFC4B5FD),
    lightPrimary = Color(0xFFD97706),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightSecondary = Color(0xFF7C3AED),
    lightOnSecondary = Color(0xFFFFFFFF),
    darkBg = Color(0xFF0B0816),
    darkSurface = Color(0xFF141026),
    darkSurfaceHigh = Color(0xFF1F193A),
    darkInk = Color(0xFFF5F3FF),
    darkMuted = Color(0xFFA78BFA),
    darkBorder = Color(0xFF2E2552),
    darkPrimary = Color(0xFFFFB000),
    darkOnPrimary = Color(0xFF0B0816),
    darkSecondary = Color(0xFF8B5CF6),
    darkOnSecondary = Color(0xFFFFFFFF),
)
private val synthLightHome = customHome(
    accent = Color(0xFFD97706),
    onAccent = Color.White,
    accent2 = Color(0xFF7C3AED),
    bg = Color(0xFFF5F3FF),
    card = Color(0xFFFFFFFF),
    border = Color(0xFFC4B5FD),
    ink = Color(0xFF1E1B4B),
    muted = Color(0xFF5B21B6),
)
private val synthDarkHome = customHome(
    accent = Color(0xFFFFB000),
    onAccent = Color(0xFF0B0816),
    accent2 = Color(0xFF8B5CF6),
    bg = Color(0xFF0B0816),
    card = Color(0xFF141026),
    border = Color(0xFF2E2552),
    ink = Color(0xFFF5F3FF),
    muted = Color(0xFFA78BFA),
)

// 5. Cyber-Deck
private val CyberDeckPalette = customPair(
    lightBg = Color(0xFFECFEFF),
    lightSurface = Color(0xFFFFFFFF),
    lightSurfaceHigh = Color(0xFFCFFAFE),
    lightInk = Color(0xFF083344),
    lightMuted = Color(0xFF0E7490),
    lightBorder = Color(0xFF06B6D4),
    lightPrimary = Color(0xFF0284C7),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightSecondary = Color(0xFF65A30D),
    lightOnSecondary = Color(0xFFFFFFFF),
    darkBg = Color(0xFF07090E),
    darkSurface = Color(0xFF0D111A),
    darkSurfaceHigh = Color(0xFF131B29),
    darkInk = Color(0xFFECFEFF),
    darkMuted = Color(0xFF67E8F9),
    darkBorder = Color(0xFF164E63),
    darkPrimary = Color(0xFF00F0FF),
    darkOnPrimary = Color(0xFF042F2E),
    darkSecondary = Color(0xFFA3E635),
    darkOnSecondary = Color(0xFF052E16),
)
private val cyberLightHome = customHome(
    accent = Color(0xFF0284C7),
    onAccent = Color.White,
    accent2 = Color(0xFF65A30D),
    bg = Color(0xFFECFEFF),
    card = Color(0xFFFFFFFF),
    border = Color(0xFF06B6D4),
    ink = Color(0xFF083344),
    muted = Color(0xFF0E7490),
)
private val cyberDarkHome = customHome(
    accent = Color(0xFF00F0FF),
    onAccent = Color(0xFF042F2E),
    accent2 = Color(0xFFA3E635),
    bg = Color(0xFF07090E),
    card = Color(0xFF0D111A),
    border = Color(0xFF164E63),
    ink = Color(0xFFECFEFF),
    muted = Color(0xFF67E8F9),
)

// 6. Obsidian & Cobalt
private val ObsidianCobaltPalette = customPair(
    lightBg = Color(0xFFF8FAFC),
    lightSurface = Color(0xFFFFFFFF),
    lightSurfaceHigh = Color(0xFFE2E8F0),
    lightInk = Color(0xFF0F172A),
    lightMuted = Color(0xFF475569),
    lightBorder = Color(0xFFCBD5E1),
    lightPrimary = Color(0xFF2563EB),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightSecondary = Color(0xFF0284C7),
    lightOnSecondary = Color(0xFFFFFFFF),
    darkBg = Color(0xFF0F172A),
    darkSurface = Color(0xFF1E293B),
    darkSurfaceHigh = Color(0xFF273549),
    darkInk = Color(0xFFF8FAFC),
    darkMuted = Color(0xFF94A3B8),
    darkBorder = Color(0xFF334155),
    darkPrimary = Color(0xFF3B82F6),
    darkOnPrimary = Color(0xFFFFFFFF),
    darkSecondary = Color(0xFF38BDF8),
    darkOnSecondary = Color(0xFF0F172A),
)
private val obsidianLightHome = customHome(
    accent = Color(0xFF2563EB),
    onAccent = Color.White,
    accent2 = Color(0xFF0284C7),
    bg = Color(0xFFF8FAFC),
    card = Color(0xFFFFFFFF),
    border = Color(0xFFCBD5E1),
    ink = Color(0xFF0F172A),
    muted = Color(0xFF475569),
)
private val obsidianDarkHome = customHome(
    accent = Color(0xFF3B82F6),
    onAccent = Color.White,
    accent2 = Color(0xFF38BDF8),
    bg = Color(0xFF0F172A),
    card = Color(0xFF1E293B),
    border = Color(0xFF334155),
    ink = Color(0xFFF8FAFC),
    muted = Color(0xFF94A3B8),
)

// 7. AMOLED Monochrome
private val AmoledMonochromePalette = customPair(
    lightBg = Color(0xFFFFFFFF),
    lightSurface = Color(0xFFFAFAFA),
    lightSurfaceHigh = Color(0xFFF4F4F5),
    lightInk = Color(0xFF09090B),
    lightMuted = Color(0xFF52525B),
    lightBorder = Color(0xFFD4D4D8),
    lightPrimary = Color(0xFFD97706),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightSecondary = Color(0xFF18181B),
    lightOnSecondary = Color(0xFFFFFFFF),
    darkBg = Color(0xFF000000),
    darkSurface = Color(0xFF111113),
    darkSurfaceHigh = Color(0xFF1C1C1F),
    darkInk = Color(0xFFFAFAFA),
    darkMuted = Color(0xFFA1A1AA),
    darkBorder = Color(0xFF27272A),
    darkPrimary = Color(0xFFF59E0B),
    darkOnPrimary = Color(0xFF09090B),
    darkSecondary = Color(0xFFE4E4E7),
    darkOnSecondary = Color(0xFF09090B),
)
private val amoledLightHome = customHome(
    accent = Color(0xFFD97706),
    onAccent = Color.White,
    accent2 = Color(0xFF18181B),
    bg = Color(0xFFFFFFFF),
    card = Color(0xFFFAFAFA),
    border = Color(0xFFD4D4D8),
    ink = Color(0xFF09090B),
    muted = Color(0xFF52525B),
)
private val amoledDarkHome = customHome(
    accent = Color(0xFFF59E0B),
    onAccent = Color(0xFF09090B),
    accent2 = Color(0xFFE4E4E7),
    bg = Color(0xFF000000),
    card = Color(0xFF111113),
    border = Color(0xFF27272A),
    ink = Color(0xFFFAFAFA),
    muted = Color(0xFFA1A1AA),
)

// 8. Graphite & Steel
private val GraphiteSteelPalette = customPair(
    lightBg = Color(0xFFF4F4F5),
    lightSurface = Color(0xFFFFFFFF),
    lightSurfaceHigh = Color(0xFFE4E4E7),
    lightInk = Color(0xFF18181B),
    lightMuted = Color(0xFF52525B),
    lightBorder = Color(0xFFD4D4D8),
    lightPrimary = Color(0xFF059669),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightSecondary = Color(0xFF3F3F46),
    lightOnSecondary = Color(0xFFFFFFFF),
    darkBg = Color(0xFF18181B),
    darkSurface = Color(0xFF222226),
    darkSurfaceHigh = Color(0xFF2D2D32),
    darkInk = Color(0xFFF4F4F5),
    darkMuted = Color(0xFFA1A1AA),
    darkBorder = Color(0xFF3F3F46),
    darkPrimary = Color(0xFF10B981),
    darkOnPrimary = Color(0xFF052E16),
    darkSecondary = Color(0xFFD4D4D8),
    darkOnSecondary = Color(0xFF18181B),
)
private val graphiteLightHome = customHome(
    accent = Color(0xFF059669),
    onAccent = Color.White,
    accent2 = Color(0xFF3F3F46),
    bg = Color(0xFFF4F4F5),
    card = Color(0xFFFFFFFF),
    border = Color(0xFFD4D4D8),
    ink = Color(0xFF18181B),
    muted = Color(0xFF52525B),
)
private val graphiteDarkHome = customHome(
    accent = Color(0xFF10B981),
    onAccent = Color(0xFF052E16),
    accent2 = Color(0xFFD4D4D8),
    bg = Color(0xFF18181B),
    card = Color(0xFF222226),
    border = Color(0xFF3F3F46),
    ink = Color(0xFFF4F4F5),
    muted = Color(0xFFA1A1AA),
)
