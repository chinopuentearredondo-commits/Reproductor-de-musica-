package com.example.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.example.data.AppThemeStyle

data class SonoraPalette(
    val style: AppThemeStyle,
    val bgObsidian: Color,
    val bgForestTop: Color,
    val bgForestMid: Color,
    val surfaceCard: Color,
    val surfaceCardActive: Color,
    val surfaceSheet: Color,
    val surfacePill: Color,
    val surfacePillBorder: Color,
    val navBarBg: Color,
    val indigoBadge: Color,
    val indigoSoft: Color,
    val mintAccent: Color,
    val amberStar: Color,
    val coralAlert: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val divider: Color,
    val glowEmerald: Color,
    val glowIndigo: Color,
)

object SonoraPalettes {
    val EmeraldForest = SonoraPalette(
        style = AppThemeStyle.EMERALD_FOREST,
        bgObsidian = Color(0xFF0B100D),
        bgForestTop = Color(0xFF1D3324),
        bgForestMid = Color(0xFF111A14),
        surfaceCard = Color(0xFF1B231E),
        surfaceCardActive = Color(0xFF232C26),
        surfaceSheet = Color(0xFF1A201C),
        surfacePill = Color(0xFF2C342F),
        surfacePillBorder = Color(0xFF3E4842),
        navBarBg = Color(0xFF0D110E),
        indigoBadge = Color(0xFF7786E0),
        indigoSoft = Color(0xFF9AA7F0),
        mintAccent = Color(0xFF6FE3A8),
        amberStar = Color(0xFFF6C25B),
        coralAlert = Color(0xFFF27D72),
        textPrimary = Color(0xFFF1F5F2),
        textSecondary = Color(0xFFA0ACA3),
        textMuted = Color(0xFF78847B),
        divider = Color(0xFF2A322D),
        glowEmerald = Color(0xFF2B5237),
        glowIndigo = Color(0xFF2E365F),
    )

    val MidnightIndigo = SonoraPalette(
        style = AppThemeStyle.MIDNIGHT_INDIGO,
        bgObsidian = Color(0xFF080A14),
        bgForestTop = Color(0xFF1E2247),
        bgForestMid = Color(0xFF101326),
        surfaceCard = Color(0xFF161A2E),
        surfaceCardActive = Color(0xFF202642),
        surfaceSheet = Color(0xFF14182B),
        surfacePill = Color(0xFF262C47),
        surfacePillBorder = Color(0xFF3A4369),
        navBarBg = Color(0xFF090B16),
        indigoBadge = Color(0xFF9575FF),
        indigoSoft = Color(0xFFC1AEFF),
        mintAccent = Color(0xFF65D9FF),
        amberStar = Color(0xFFFFCF6E),
        coralAlert = Color(0xFFFF7A90),
        textPrimary = Color(0xFFF2F3FA),
        textSecondary = Color(0xFFA3A9C7),
        textMuted = Color(0xFF767D9E),
        divider = Color(0xFF252B45),
        glowEmerald = Color(0xFF243B59),
        glowIndigo = Color(0xFF382D69),
    )

    val AmberVinyl = SonoraPalette(
        style = AppThemeStyle.AMBER_VINYL,
        bgObsidian = Color(0xFF0E0A07),
        bgForestTop = Color(0xFF362515),
        bgForestMid = Color(0xFF1C130C),
        surfaceCard = Color(0xFF221A14),
        surfaceCardActive = Color(0xFF2D231B),
        surfaceSheet = Color(0xFF201812),
        surfacePill = Color(0xFF362B22),
        surfacePillBorder = Color(0xFF4D3E31),
        navBarBg = Color(0xFF100B08),
        indigoBadge = Color(0xFFE08D4B),
        indigoSoft = Color(0xFFF5B784),
        mintAccent = Color(0xFFF6C25B),
        amberStar = Color(0xFFFFD670),
        coralAlert = Color(0xFFEF6F5E),
        textPrimary = Color(0xFFFAF3EB),
        textSecondary = Color(0xFFC2B2A1),
        textMuted = Color(0xFF918070),
        divider = Color(0xFF362B22),
        glowEmerald = Color(0xFF4D391F),
        glowIndigo = Color(0xFF4A2E1B),
    )

    val CyberNeon = SonoraPalette(
        style = AppThemeStyle.CYBER_NEON,
        bgObsidian = Color(0xFF07090D),
        bgForestTop = Color(0xFF0E2C3A),
        bgForestMid = Color(0xFF0A1620),
        surfaceCard = Color(0xFF101922),
        surfaceCardActive = Color(0xFF162431),
        surfaceSheet = Color(0xFF0F1720),
        surfacePill = Color(0xFF1D2C3A),
        surfacePillBorder = Color(0xFF2E4559),
        navBarBg = Color(0xFF070A0F),
        indigoBadge = Color(0xFFFF59A7),
        indigoSoft = Color(0xFFFF96C7),
        mintAccent = Color(0xFF36F0FF),
        amberStar = Color(0xFFFFD84D),
        coralAlert = Color(0xFFFF5E7E),
        textPrimary = Color(0xFFEDF8FA),
        textSecondary = Color(0xFF93B3C2),
        textMuted = Color(0xFF668494),
        divider = Color(0xFF1F3240),
        glowEmerald = Color(0xFF104954),
        glowIndigo = Color(0xFF4E1D3D),
    )

    val CrimsonStudio = SonoraPalette(
        style = AppThemeStyle.CRIMSON_STUDIO,
        bgObsidian = Color(0xFF0E080A),
        bgForestTop = Color(0xFF3B1620),
        bgForestMid = Color(0xFF1C0D12),
        surfaceCard = Color(0xFF211418),
        surfaceCardActive = Color(0xFF2D1B21),
        surfaceSheet = Color(0xFF1E1216),
        surfacePill = Color(0xFF362228),
        surfacePillBorder = Color(0xFF4E333B),
        navBarBg = Color(0xFF10090B),
        indigoBadge = Color(0xFFE55C73),
        indigoSoft = Color(0xFFF595A5),
        mintAccent = Color(0xFFFF8F7A),
        amberStar = Color(0xFFF7C96A),
        coralAlert = Color(0xFFFF6161),
        textPrimary = Color(0xFFFAF0F2),
        textSecondary = Color(0xFFC4A7AE),
        textMuted = Color(0xFF94777E),
        divider = Color(0xFF382329),
        glowEmerald = Color(0xFF4D232A),
        glowIndigo = Color(0xFF4A1B2B),
    )

    val OledMinimal = SonoraPalette(
        style = AppThemeStyle.OLED_MINIMAL,
        bgObsidian = Color(0xFF000000),
        bgForestTop = Color(0xFF121214),
        bgForestMid = Color(0xFF08080A),
        surfaceCard = Color(0xFF121214),
        surfaceCardActive = Color(0xFF1C1C20),
        surfaceSheet = Color(0xFF111113),
        surfacePill = Color(0xFF242429),
        surfacePillBorder = Color(0xFF38383F),
        navBarBg = Color(0xFF000000),
        indigoBadge = Color(0xFF9DA5B4),
        indigoSoft = Color(0xFFCDD3DF),
        mintAccent = Color(0xFFE8ECF2),
        amberStar = Color(0xFFF6C25B),
        coralAlert = Color(0xFFF27D72),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFB0B4BC),
        textMuted = Color(0xFF7B808A),
        divider = Color(0xFF242429),
        glowEmerald = Color(0xFF25272C),
        glowIndigo = Color(0xFF282A30),
    )

    val PaperMint = SonoraPalette(
        style = AppThemeStyle.PAPER_MINT,
        bgObsidian = Color(0xFFF4F7F5),
        bgForestTop = Color(0xFFD6ECE0),
        bgForestMid = Color(0xFFE8F2EC),
        surfaceCard = Color(0xFFFFFFFF),
        surfaceCardActive = Color(0xFFE7F2EC),
        surfaceSheet = Color(0xFFF9FBFA),
        surfacePill = Color(0xFFE3EBE6),
        surfacePillBorder = Color(0xFFC8D6CE),
        navBarBg = Color(0xFFFFFFFF),
        indigoBadge = Color(0xFF4F5FC4),
        indigoSoft = Color(0xFF38469E),
        mintAccent = Color(0xFF159B62),
        amberStar = Color(0xFFD68D0B),
        coralAlert = Color(0xFFD94A3D),
        textPrimary = Color(0xFF131C16),
        textSecondary = Color(0xFF4B5B51),
        textMuted = Color(0xFF6B7B70),
        divider = Color(0xFFD7E2DC),
        glowEmerald = Color(0xFFCDEBD9),
        glowIndigo = Color(0xFFDDE2FA),
    )

    fun forStyle(style: AppThemeStyle): SonoraPalette = when (style) {
        AppThemeStyle.EMERALD_FOREST -> EmeraldForest
        AppThemeStyle.MIDNIGHT_INDIGO -> MidnightIndigo
        AppThemeStyle.AMBER_VINYL -> AmberVinyl
        AppThemeStyle.CYBER_NEON -> CyberNeon
        AppThemeStyle.CRIMSON_STUDIO -> CrimsonStudio
        AppThemeStyle.OLED_MINIMAL -> OledMinimal
        AppThemeStyle.PAPER_MINT -> PaperMint
    }
}

/** Reactive active palette — updates instantly across all composables when style changes. */
var activeSonoraPalette by mutableStateOf(SonoraPalettes.EmeraldForest)

val SonoraBgObsidian: Color get() = activeSonoraPalette.bgObsidian
val SonoraBgForestTop: Color get() = activeSonoraPalette.bgForestTop
val SonoraBgForestMid: Color get() = activeSonoraPalette.bgForestMid
val SonoraSurfaceCard: Color get() = activeSonoraPalette.surfaceCard
val SonoraSurfaceCardActive: Color get() = activeSonoraPalette.surfaceCardActive
val SonoraSurfaceSheet: Color get() = activeSonoraPalette.surfaceSheet
val SonoraSurfacePill: Color get() = activeSonoraPalette.surfacePill
val SonoraSurfacePillBorder: Color get() = activeSonoraPalette.surfacePillBorder
val SonoraNavBarBg: Color get() = activeSonoraPalette.navBarBg

val SonoraIndigoBadge: Color get() = activeSonoraPalette.indigoBadge
val SonoraIndigoSoft: Color get() = activeSonoraPalette.indigoSoft
val SonoraMintAccent: Color get() = activeSonoraPalette.mintAccent
val SonoraAmberStar: Color get() = activeSonoraPalette.amberStar
val SonoraCoralAlert: Color get() = activeSonoraPalette.coralAlert

val SonoraTextPrimary: Color get() = activeSonoraPalette.textPrimary
val SonoraTextSecondary: Color get() = activeSonoraPalette.textSecondary
val SonoraTextMuted: Color get() = activeSonoraPalette.textMuted
val SonoraDivider: Color get() = activeSonoraPalette.divider
val SonoraGlowEmerald: Color get() = activeSonoraPalette.glowEmerald
val SonoraGlowIndigo: Color get() = activeSonoraPalette.glowIndigo

val SonoraSpotifyGreen = Color(0xFF1DB954)
val SonoraYouTubeRed = Color(0xFFFF5A5F)
val SonoraOnAccentDark = Color(0xFF0A140F)

