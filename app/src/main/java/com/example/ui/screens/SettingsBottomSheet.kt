package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.BubbleChart
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AnimatedThemeStyle
import com.example.data.AppThemeStyle
import com.example.data.NowPlayingStyle
import com.example.data.PerformanceConfig
import com.example.ui.theme.SonoraAmberStar
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraSurfaceCard
import com.example.ui.theme.SonoraSurfacePill
import com.example.ui.theme.SonoraSurfacePillBorder
import com.example.ui.theme.SonoraSurfaceSheet
import com.example.ui.theme.SonoraTextMuted
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary

/**
 * Clean, organized Settings hub for Music 3000 grouping Appearance & Reactive Themes,
 * Audio & Playback, Floating Bubble, Performance / Game Mode, and Library management.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    currentThemeStyle: AppThemeStyle,
    currentAnimatedTheme: AnimatedThemeStyle,
    nowPlayingStyle: NowPlayingStyle,
    eqEnabled: Boolean,
    sleepTimerActive: Boolean,
    autoFloatingBubble: Boolean,
    hasOverlayPermission: Boolean,
    performanceConfig: PerformanceConfig,
    onSelectAnimatedTheme: (AnimatedThemeStyle) -> Unit,
    onSelectNowPlayingStyle: (NowPlayingStyle) -> Unit,
    onOpenThemesAndBackgrounds: () -> Unit,
    onOpenDisplaySettings: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenLyrics: () -> Unit = {},
    onToggleAutoBubble: (Boolean) -> Unit,
    onCustomizeBubble: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onToggleGameMode: (Boolean) -> Unit,
    onTogglePerformanceMode: (Boolean) -> Unit = {},
    onToggleAutoOptimizeOnExit: (Boolean) -> Unit,
    onOpenAppBatterySettings: () -> Unit,
    onOpenFolders: () -> Unit,
    onRescanLibrary: () -> Unit,
    onOpenMostPlayed: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SonoraSurfaceSheet,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SonoraIndigoBadge.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = null,
                        tint = SonoraMintAccent,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Configuración",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = SonoraTextPrimary,
                    )
                    Text(
                        text = "Todo organizado en un solo lugar",
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraTextSecondary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 540.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. APARIENCIA Y TEMAS ANIMADOS
                item(key = "sec_appearance") {
                    SettingsGroupCard(title = "Apariencia y temas animados", icon = Icons.Outlined.AutoFixHigh) {
                        Text(
                            text = "Tema animado al ritmo de la música",
                            style = MaterialTheme.typography.labelMedium,
                            color = SonoraTextSecondary,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AnimatedThemeStyle.entries, key = { it.name }) { style ->
                                val selected = style == currentAnimatedTheme
                                val swatchBrush = when (style) {
                                    AnimatedThemeStyle.NONE -> Brush.linearGradient(listOf(SonoraSurfacePill, SonoraSurfacePillBorder))
                                    AnimatedThemeStyle.BASS_PULSE -> Brush.linearGradient(listOf(Color(0xFF00D09C), Color(0xFF536DFE)))
                                    AnimatedThemeStyle.SONIC_AURORA -> Brush.linearGradient(listOf(Color(0xFF38F9D7), Color(0xFF43E97B), Color(0xFF667EEA)))
                                    AnimatedThemeStyle.NEON_SPECTRUM -> Brush.linearGradient(listOf(Color(0xFF00F2FE), Color(0xFF4FACFE), Color(0xFF7B2FF7)))
                                    AnimatedThemeStyle.RGB_FULL -> Brush.linearGradient(listOf(Color(0xFFFF3366), Color(0xFFFFCC00), Color(0xFF00FFAA), Color(0xFF3399FF), Color(0xFFCC33FF)))
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) SonoraIndigoBadge.copy(alpha = 0.24f) else SonoraSurfacePill,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) SonoraMintAccent else SonoraSurfacePillBorder,
                                    ),
                                    modifier = Modifier
                                        .width(126.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelectAnimatedTheme(style) }
                                        .testTag("settings_anim_theme_${style.name.lowercase()}"),
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(swatchBrush)
                                                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                                            )
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = "Activo",
                                                    tint = SonoraMintAccent,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = style.displayName,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = SonoraTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = style.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SonoraTextMuted,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Diseño del reproductor",
                            style = MaterialTheme.typography.labelMedium,
                            color = SonoraTextSecondary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            NowPlayingStyle.entries.forEach { option ->
                                val selected = option == nowPlayingStyle
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) SonoraIndigoBadge.copy(alpha = 0.28f) else SonoraSurfacePill,
                                    border = BorderStroke(
                                        if (selected) 1.5.dp else 1.dp,
                                        if (selected) SonoraMintAccent else SonoraSurfacePillBorder,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectNowPlayingStyle(option) },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = option.displayName,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) SonoraMintAccent else SonoraTextPrimary,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        SettingsNavRow(
                            icon = Icons.Outlined.Palette,
                            title = "Colores y fondos de pantalla",
                            subtitle = "Actual: ${currentThemeStyle.displayName}",
                            onClick = {
                                onDismiss()
                                onOpenThemesAndBackgrounds()
                            },
                            testTag = "settings_themes_row",
                        )
                        SettingsNavRow(
                            icon = Icons.Outlined.ViewAgenda,
                            title = "Opciones de vista de listas",
                            subtitle = "Miniaturas, insignias y clips cortos",
                            onClick = {
                                onDismiss()
                                onOpenDisplaySettings()
                            },
                            testTag = "settings_display_row",
                        )
                    }
                }

                // 2. AUDIO Y REPRODUCCIÓN
                item(key = "sec_audio") {
                    SettingsGroupCard(title = "Audio y reproducción", icon = Icons.Outlined.GraphicEq) {
                        SettingsNavRow(
                            icon = Icons.Outlined.Tune,
                            title = "Ecualizador DSP",
                            subtitle = if (eqEnabled) "Activado en tiempo real" else "Desactivado (paso directo)",
                            accentTint = if (eqEnabled) SonoraMintAccent else SonoraTextSecondary,
                            onClick = {
                                onDismiss()
                                onOpenEqualizer()
                            },
                            testTag = "settings_eq_row",
                        )
                        SettingsNavRow(
                            icon = Icons.Outlined.Bedtime,
                            title = "Temporizador para dormir",
                            subtitle = if (sleepTimerActive) "Temporizador en marcha" else "Apagar música automáticamente",
                            accentTint = if (sleepTimerActive) SonoraMintAccent else SonoraIndigoBadge,
                            onClick = {
                                onDismiss()
                                onOpenSleepTimer()
                            },
                            testTag = "settings_sleep_row",
                        )
                        SettingsNavRow(
                            icon = Icons.Outlined.Lyrics,
                            title = "Letra sincronizada",
                            subtitle = "Buscar, ver en tiempo real o importar archivo .lrc",
                            accentTint = SonoraMintAccent,
                            onClick = {
                                onDismiss()
                                onOpenLyrics()
                            },
                            testTag = "settings_lyrics_row",
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SonoraSurfacePill.copy(alpha = 0.55f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Swipe,
                                contentDescription = null,
                                tint = SonoraMintAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Gestos: deslizar portada ← siguiente / → anterior • arrastrar onda para adelantar",
                                style = MaterialTheme.typography.bodySmall,
                                color = SonoraTextSecondary,
                            )
                        }
                    }
                }

                // 3. BURBUJA FLOTANTE
                item(key = "sec_bubble") {
                    SettingsGroupCard(title = "Burbuja flotante", icon = Icons.Outlined.BubbleChart) {
                        SettingsToggleRow(
                            title = "Mostrar al salir de la app",
                            subtitle = if (hasOverlayPermission) "Permiso concedido" else "Requiere permiso sobre otras apps",
                            checked = autoFloatingBubble,
                            onCheckedChange = onToggleAutoBubble,
                            testTag = "settings_auto_bubble_switch",
                        )
                        if (!hasOverlayPermission) {
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onRequestOverlayPermission()
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, SonoraAmberStar.copy(alpha = 0.65f)),
                            ) {
                                Text("Activar permiso de superposición", color = SonoraAmberStar)
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        SettingsNavRow(
                            icon = Icons.Outlined.BubbleChart,
                            title = "Personalizar burbuja",
                            subtitle = "Tamaño, opacidad, giro y color del anillo",
                            onClick = {
                                onDismiss()
                                onCustomizeBubble()
                            },
                            testTag = "settings_bubble_custom_row",
                        )
                    }
                }

                // 4. RENDIMIENTO Y BATERÍA
                item(key = "sec_performance") {
                    SettingsGroupCard(title = "Rendimiento y batería", icon = Icons.Outlined.Speed) {
                        SettingsToggleRow(
                            title = "Modo rendimiento",
                            subtitle = "Desactiva fondo animado, desenfoque y sombras para scroll fluido",
                            checked = performanceConfig.performanceModeEnabled,
                            onCheckedChange = onTogglePerformanceMode,
                            testTag = "settings_sheet_performance_mode_switch",
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        SettingsToggleRow(
                            title = "Modo Juego",
                            subtitle = "Baja FPS de efectos y desenfoque para no afectar juegos",
                            checked = performanceConfig.gameModeEnabled,
                            onCheckedChange = onToggleGameMode,
                            testTag = "settings_game_mode_switch",
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        SettingsToggleRow(
                            title = "Optimizar automáticamente al salir",
                            subtitle = "Reduce consumo de RAM y sondeos en segundo plano",
                            checked = performanceConfig.autoOptimizeOnExit,
                            onCheckedChange = onToggleAutoOptimizeOnExit,
                            testTag = "settings_auto_opt_switch",
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        SettingsNavRow(
                            icon = Icons.Outlined.OpenInNew,
                            title = "Ajustes de batería del sistema",
                            subtitle = "Evitar que el móvil cierre la música mientras juegas",
                            onClick = {
                                onDismiss()
                                onOpenAppBatterySettings()
                            },
                            testTag = "settings_battery_row",
                        )
                    }
                }

                // 5. BIBLIOTECA Y HERRAMIENTAS
                item(key = "sec_library") {
                    SettingsGroupCard(title = "Biblioteca y herramientas", icon = Icons.Outlined.LibraryMusic) {
                        SettingsNavRow(
                            icon = Icons.Outlined.FolderOpen,
                            title = "Carpetas y archivos de audio",
                            subtitle = "Elegir carpetas o importar música manual",
                            onClick = {
                                onDismiss()
                                onOpenFolders()
                            },
                            testTag = "settings_folders_row",
                        )
                        SettingsNavRow(
                            icon = Icons.Outlined.Refresh,
                            title = "Volver a escanear biblioteca",
                            subtitle = "Buscar canciones nuevas en el dispositivo",
                            onClick = {
                                onDismiss()
                                onRescanLibrary()
                            },
                            testTag = "settings_rescan_row",
                        )
                        SettingsNavRow(
                            icon = Icons.Outlined.TrendingUp,
                            title = "Más escuchadas",
                            subtitle = "Abrir tu ranking de reproducciones",
                            onClick = {
                                onDismiss()
                                onOpenMostPlayed()
                            },
                            testTag = "settings_most_played_row",
                        )
                        SettingsNavRow(
                            icon = Icons.Outlined.AutoAwesome,
                            title = "Asistente Musical IA",
                            subtitle = "Listas inteligentes y consejos de ecualización",
                            accentTint = SonoraIndigoBadge,
                            onClick = {
                                onDismiss()
                                onOpenAiAssistant()
                            },
                            testTag = "settings_ai_row",
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SonoraSurfacePill,
                    contentColor = SonoraTextPrimary,
                ),
            ) {
                Text("Cerrar")
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SonoraSurfaceCard,
        border = BorderStroke(1.dp, SonoraSurfacePillBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SonoraMintAccent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = SonoraTextPrimary,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
    accentTint: Color = SonoraMintAccent,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentTint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = SonoraTextPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SonoraTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = SonoraTextMuted,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = SonoraTextPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SonoraTextMuted,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = SonoraTextPrimary,
                checkedTrackColor = SonoraMintAccent.copy(alpha = 0.72f),
            ),
        )
    }
}
