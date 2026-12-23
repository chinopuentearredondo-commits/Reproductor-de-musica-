package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.BubbleChart
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppThemeStyle
import com.example.data.AudioTrack
import com.example.data.EqualizerState
import com.example.data.FloatingBubbleConfig
import com.example.data.ListeningStatsSummary
import com.example.data.PerformanceConfig
import com.example.data.PlaybackUiState
import com.example.ui.components.CircularSpinningBubble
import com.example.ui.components.SonoraCategoryBadge
import com.example.ui.components.formatClockHms
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatListeningHuman
import com.example.ui.theme.SonoraAmberStar
import com.example.ui.theme.SonoraBgForestMid
import com.example.ui.theme.SonoraCoralAlert
import com.example.ui.theme.SonoraDivider
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraPalettes
import com.example.ui.theme.SonoraSurfaceCard
import com.example.ui.theme.SonoraSurfacePill
import com.example.ui.theme.SonoraSurfacePillBorder
import com.example.ui.theme.SonoraTextMuted
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary

@Composable
fun ControlStudioScreen(
    stats: ListeningStatsSummary,
    allTracks: List<AudioTrack>,
    playback: PlaybackUiState,
    equalizer: EqualizerState,
    autoFloatingBubble: Boolean,
    bubbleConfig: FloatingBubbleConfig,
    currentThemeStyle: AppThemeStyle,
    performanceConfig: PerformanceConfig = PerformanceConfig(),
    hasOverlayPermission: Boolean,
    onSelectThemeStyle: (AppThemeStyle) -> Unit,
    onOpenThemesSheet: () -> Unit,
    onOpenMostPlayed: () -> Unit,
    onToggleGameMode: (Boolean) -> Unit = {},
    onToggleAutoOptimizeOnExit: (Boolean) -> Unit = {},
    onOpenAppBatterySettings: () -> Unit = {},
    onToggleAutoBubble: (Boolean) -> Unit,
    onCustomizeBubble: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onLaunchSystemBubbleNow: () -> Unit,
    onMinimizeInAppBubble: () -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onSleepEndOfTrack: () -> Unit,
    onCancelSleepTimer: () -> Unit,
    onToggleSleepFadeOut: (Boolean) -> Unit,
    onResetStats: () -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onSetEqBand: (Short, Short) -> Unit,
    onSetEqBassBoost: (Int) -> Unit,
    onSetEqPreampDb: (Float) -> Unit,
    onSetEqVirtualizer: (Int) -> Unit,
    onSelectEqPreset: (Int) -> Unit,
    onResetEq: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var customMinutesInput by remember { mutableStateOf("20") }
    val sleep = playback.sleepTimer

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 150.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SonoraCategoryBadge(size = 44.dp, icon = Icons.Outlined.GraphicEq)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Control y Estadísticas",
                        style = MaterialTheme.typography.headlineMedium,
                        color = SonoraTextPrimary,
                    )
                    Text(
                        text = "Audio, temas animados y ajustes",
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraTextSecondary,
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("control_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Configuración",
                        tint = SonoraMintAccent,
                    )
                }
            }
        }

        // 0. ASISTENTE MUSICAL IA (GEMINI)
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = SonoraSurfaceCard.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, SonoraIndigoBadge.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenAiAssistant)
                    .testTag("control_ai_card"),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(SonoraIndigoBadge, SonoraMintAccent))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFF0A140F),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Asistente Musical IA",
                            style = MaterialTheme.typography.titleMedium,
                            color = SonoraTextPrimary,
                        )
                        Text(
                            text = "Crea listas inteligentes, analiza tu escucha y pide consejos de EQ",
                            style = MaterialTheme.typography.bodySmall,
                            color = SonoraTextSecondary,
                        )
                    }
                }
            }
        }

        // 0.5 ESTILOS Y TEMAS
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = SonoraSurfaceCard.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, SonoraDivider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Palette, contentDescription = null, tint = SonoraMintAccent)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Estilos y fondos",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SonoraTextPrimary,
                                )
                                Text(
                                    text = "Tema: ${currentThemeStyle.displayName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SonoraTextSecondary,
                                )
                            }
                        }
                        TextButton(onClick = onOpenThemesSheet) {
                            Text("Personalizar", color = SonoraMintAccent)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AppThemeStyle.entries) { style ->
                            val palette = SonoraPalettes.forStyle(style)
                            val active = style == currentThemeStyle
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (active) SonoraIndigoBadge.copy(alpha = 0.25f) else SonoraSurfacePill,
                                border = BorderStroke(
                                    if (active) 1.5.dp else 1.dp,
                                    if (active) SonoraMintAccent else SonoraSurfacePillBorder,
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelectThemeStyle(style) }
                                    .testTag("style_chip_${style.name.lowercase()}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(listOf(palette.indigoBadge, palette.mintAccent)),
                                            ),
                                    )
                                    Text(
                                        text = style.displayName.substringBefore(" "),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SonoraTextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 0.75 MODO JUEGO Y RENDIMIENTO
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = SonoraSurfaceCard.copy(alpha = 0.94f),
                border = BorderStroke(
                    1.dp,
                    if (performanceConfig.gameModeEnabled) SonoraMintAccent.copy(alpha = 0.65f) else SonoraDivider,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(
                                    if (performanceConfig.gameModeEnabled) SonoraMintAccent.copy(alpha = 0.22f)
                                    else SonoraSurfacePill,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Speed,
                                contentDescription = null,
                                tint = if (performanceConfig.gameModeEnabled) SonoraMintAccent else SonoraIndigoBadge,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Modo Juego y Rendimiento",
                                style = MaterialTheme.typography.titleMedium,
                                color = SonoraTextPrimary,
                            )
                            Text(
                                text = if (performanceConfig.gameModeEnabled) {
                                    "Activo: bajo consumo de CPU, GPU y RAM"
                                } else {
                                    "Optimizado para jugar sin tirones ni cierres"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (performanceConfig.gameModeEnabled) SonoraMintAccent else SonoraTextSecondary,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Modo Juego",
                                style = MaterialTheme.typography.bodyLarge,
                                color = SonoraTextPrimary,
                            )
                            Text(
                                text = "Reduce FPS de la burbuja, animaciones y desenfoque",
                                style = MaterialTheme.typography.bodySmall,
                                color = SonoraTextMuted,
                            )
                        }
                        Switch(
                            checked = performanceConfig.gameModeEnabled,
                            onCheckedChange = onToggleGameMode,
                            modifier = Modifier.testTag("game_mode_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = SonoraTextPrimary,
                                checkedTrackColor = SonoraMintAccent.copy(alpha = 0.7f),
                            ),
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Optimizar automáticamente al salir",
                                style = MaterialTheme.typography.bodyLarge,
                                color = SonoraTextPrimary,
                            )
                            Text(
                                text = "Pausa sondeos y libera RAM al abrir otras apps",
                                style = MaterialTheme.typography.bodySmall,
                                color = SonoraTextMuted,
                            )
                        }
                        Switch(
                            checked = performanceConfig.autoOptimizeOnExit,
                            onCheckedChange = onToggleAutoOptimizeOnExit,
                            modifier = Modifier.testTag("auto_optimize_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = SonoraTextPrimary,
                                checkedTrackColor = SonoraIndigoBadge.copy(alpha = 0.75f),
                            ),
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = onOpenAppBatterySettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("app_battery_settings_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SonoraSurfacePillBorder),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInNew,
                            contentDescription = null,
                            tint = SonoraTextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Ajustes de batería (evitar cierre en juegos)",
                            color = SonoraTextPrimary,
                        )
                    }
                }
            }
        }

        // 1. BURBUJA FLOTANTE SOBRE OTRAS APPS
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = SonoraSurfaceCard.copy(alpha = 0.94f),
                border = BorderStroke(
                    1.dp,
                    if (hasOverlayPermission && autoFloatingBubble) SonoraMintAccent.copy(alpha = 0.45f)
                    else SonoraDivider,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val previewProgress = if (playback.durationMs > 0L) {
                            (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
                        } else 0.65f
                        CircularSpinningBubble(
                            track = playback.currentTrack,
                            isPlaying = true,
                            progress = previewProgress,
                            config = bubbleConfig.copy(sizeDp = 50),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Burbuja circular al salir",
                                style = MaterialTheme.typography.titleMedium,
                                color = SonoraTextPrimary,
                            )
                            Text(
                                text = if (hasOverlayPermission) "Lista sobre otras apps • ${bubbleConfig.sizeDp}dp • ${(bubbleConfig.opacity * 100).toInt()}%"
                                else "Activa el permiso para que flote como círculo sobre otras apps",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasOverlayPermission) SonoraMintAccent else SonoraAmberStar,
                            )
                        }
                        if (hasOverlayPermission) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = SonoraMintAccent,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Solo flota un círculo con la foto de la canción que puedes mover libremente por toda la pantalla. Al tocarlo aparecen los controles rápidos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraTextSecondary,
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.floating_bubble_auto),
                            style = MaterialTheme.typography.bodyLarge,
                            color = SonoraTextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = autoFloatingBubble,
                            onCheckedChange = onToggleAutoBubble,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = SonoraTextPrimary,
                                checkedTrackColor = SonoraMintAccent.copy(alpha = 0.7f),
                            ),
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    if (!hasOverlayPermission) {
                        Button(
                            onClick = onRequestOverlayPermission,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("grant_overlay_permission_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SonoraIndigoBadge,
                                contentColor = SonoraTextPrimary,
                            ),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Permitir mostrar sobre otras apps")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    } else {
                        Button(
                            onClick = onLaunchSystemBubbleNow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("launch_system_bubble_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SonoraMintAccent,
                                contentColor = Color(0xFF0A140F),
                            ),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(Icons.Outlined.BubbleChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Activar burbuja flotante ahora", fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    OutlinedButton(
                        onClick = onCustomizeBubble,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("customize_bubble_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SonoraMintAccent.copy(alpha = 0.6f)),
                    ) {
                        Text(
                            text = "Personalizar burbuja (giro, opacidad, fija…)",
                            color = SonoraMintAccent,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = onMinimizeInAppBubble,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("test_in_app_bubble_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SonoraSurfacePillBorder),
                        enabled = playback.currentTrack != null,
                    ) {
                        Text(
                            text = if (playback.currentTrack != null) "Probar burbuja dentro de la app"
                            else "Reproduce una pista para probar la burbuja",
                            color = SonoraTextPrimary,
                        )
                    }
                }
            }
        }

        // 2. CONTADOR DE TIEMPO ESCUCHADO
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = SonoraSurfaceCard.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, SonoraDivider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Schedule, contentDescription = null, tint = SonoraMintAccent)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.listening_stats_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = SonoraTextPrimary,
                            )
                        }
                        TextButton(onClick = onResetStats) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = SonoraTextMuted)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reiniciar", color = SonoraTextMuted)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Big live session counter
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SonoraBgForestMid,
                        border = BorderStroke(1.dp, SonoraDivider),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = stringResource(R.string.listening_session).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = SonoraMintAccent,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatClockHms(stats.sessionMs),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = MaterialTheme.typography.labelMedium.fontFamily,
                                ),
                                color = SonoraTextPrimary,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatMiniCard(
                            label = stringResource(R.string.listening_today),
                            value = formatListeningHuman(stats.todayMs),
                            accent = SonoraMintAccent,
                            modifier = Modifier.weight(1f),
                        )
                        StatMiniCard(
                            label = stringResource(R.string.listening_week),
                            value = formatListeningHuman(stats.weekMs),
                            accent = SonoraIndigoBadge,
                            modifier = Modifier.weight(1f),
                        )
                        StatMiniCard(
                            label = stringResource(R.string.listening_total),
                            value = formatListeningHuman(stats.totalMs),
                            accent = SonoraAmberStar,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // 7-day listening activity bars
                    if (stats.dailyBars.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        val maxMs = (stats.dailyBars.maxOfOrNull { it.durationMs } ?: 1L).coerceAtLeast(1L)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(82.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            stats.dailyBars.forEachIndexed { idx, bar ->
                                val frac = (bar.durationMs.toFloat() / maxMs.toFloat()).coerceIn(0.06f, 1f)
                                val isToday = idx == stats.dailyBars.lastIndex
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(18.dp)
                                            .height((54f * frac).dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (bar.durationMs == 0L) SonoraSurfacePill
                                                else if (isToday) SonoraMintAccent
                                                else SonoraIndigoBadge.copy(alpha = 0.78f),
                                            ),
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = bar.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isToday) SonoraTextPrimary else SonoraTextMuted,
                                    )
                                }
                            }
                        }
                    }

                    // Top played songs
                    val topTracks = allTracks
                        .filter { it.playCount > 0 || it.totalListenedMs > 0L }
                        .sortedWith(compareByDescending<AudioTrack> { it.playCount }.thenByDescending { it.totalListenedMs })
                        .take(5)
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Más escuchadas",
                            style = MaterialTheme.typography.labelLarge,
                            color = SonoraTextSecondary,
                        )
                        TextButton(onClick = onOpenMostPlayed) {
                            Text("Ver lista completa", color = SonoraMintAccent)
                        }
                    }
                    if (topTracks.isNotEmpty()) {
                        topTracks.forEachIndexed { idx, t ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${idx + 1}. ${t.title}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SonoraTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${t.playCount}× • ${formatListeningHuman(t.totalListenedMs)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SonoraMintAccent,
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Reproduce tus canciones favoritas para ver tu ranking aquí.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SonoraTextMuted,
                        )
                    }
                }
            }
        }

        // 3. TEMPORIZADOR PARA DORMIR
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = SonoraSurfaceCard.copy(alpha = 0.94f),
                border = BorderStroke(
                    1.dp,
                    if (sleep.isActive) SonoraIndigoBadge.copy(alpha = 0.6f) else SonoraDivider,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Bedtime, contentDescription = null, tint = SonoraIndigoBadge)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.sleep_timer_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = SonoraTextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        if (sleep.isActive) {
                            IconButton(onClick = onCancelSleepTimer) {
                                Icon(Icons.Rounded.Stop, contentDescription = "Cancelar temporizador", tint = SonoraCoralAlert)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (sleep.isActive) {
                        val ringProgress = if (!sleep.stopAtEndOfTrack && sleep.totalMs > 0L) {
                            (sleep.remainingMs.toFloat() / sleep.totalMs.toFloat()).coerceIn(0f, 1f)
                        } else 1f
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(64.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawArc(
                                        color = SonoraSurfacePill,
                                        startAngle = -90f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
                                    )
                                    drawArc(
                                        color = SonoraIndigoBadge,
                                        startAngle = -90f,
                                        sweepAngle = 360f * ringProgress,
                                        useCenter = false,
                                        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
                                    )
                                }
                                Icon(Icons.Outlined.Bedtime, contentDescription = null, tint = SonoraMintAccent)
                            }
                            Column {
                                Text(
                                    text = if (sleep.stopAtEndOfTrack) stringResource(R.string.sleep_timer_end_track)
                                    else stringResource(R.string.sleep_timer_active, formatDurationMs(sleep.remainingMs)),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SonoraTextPrimary,
                                )
                                Text(
                                    text = if (sleep.fadeOutEnabled) "Con atenuación suave de volumen" else "Pausa directa",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SonoraTextSecondary,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    val presets = listOf(5, 10, 15, 30, 45, 60)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(presets) { mins ->
                            FilterChip(
                                selected = false,
                                onClick = { onStartSleepTimer(mins) },
                                label = { Text("${mins} min") },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = SonoraSurfacePill,
                                    labelColor = SonoraTextPrimary,
                                ),
                                modifier = Modifier.testTag("sleep_preset_${mins}m"),
                            )
                        }
                        item {
                            FilterChip(
                                selected = sleep.stopAtEndOfTrack,
                                onClick = onSleepEndOfTrack,
                                label = { Text("Fin de pista") },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = SonoraSurfacePill,
                                    labelColor = SonoraTextPrimary,
                                    selectedContainerColor = SonoraIndigoBadge.copy(alpha = 0.4f),
                                ),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = customMinutesInput,
                            onValueChange = { value ->
                                customMinutesInput = value.filter { it.isDigit() }.take(3)
                            },
                            label = { Text("Minutos") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        )
                        Button(
                            onClick = {
                                val mins = customMinutesInput.toIntOrNull() ?: 0
                                if (mins > 0) onStartSleepTimer(mins)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SonoraIndigoBadge),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.heightIn(min = 52.dp),
                        ) {
                            Text("Iniciar")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.sleep_timer_fade_out),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SonoraTextPrimary,
                        )
                        Switch(
                            checked = sleep.fadeOutEnabled,
                            onCheckedChange = onToggleSleepFadeOut,
                        )
                    }
                }
            }
        }

        // 4. ECUALIZADOR DSP EN TIEMPO REAL
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = SonoraSurfaceCard.copy(alpha = 0.94f),
                border = BorderStroke(
                    1.dp,
                    if (equalizer.isEnabled) SonoraMintAccent.copy(alpha = 0.5f) else SonoraDivider,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.eq_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = SonoraTextPrimary,
                            )
                            Text(
                                text = if (equalizer.isEnabled) "DSP activo en tiempo real"
                                else "Desactivado • pulsa para ecualizar",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (equalizer.isEnabled) SonoraMintAccent else SonoraTextSecondary,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = onResetEq) {
                                Text("Plano", color = SonoraTextMuted)
                            }
                            Switch(
                                checked = equalizer.isEnabled,
                                onCheckedChange = onToggleEq,
                                modifier = Modifier.testTag("eq_enable_switch"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    if (equalizer.presetNames.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(equalizer.presetNames.size) { idx ->
                                val name = equalizer.presetNames[idx]
                                FilterChip(
                                    selected = equalizer.currentPresetIndex == idx,
                                    onClick = { onSelectEqPreset(idx) },
                                    label = { Text(name) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = SonoraSurfacePill,
                                        labelColor = SonoraTextPrimary,
                                        selectedContainerColor = SonoraIndigoBadge.copy(alpha = 0.45f),
                                        selectedLabelColor = SonoraTextPrimary,
                                    ),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    equalizer.bands.forEach { band ->
                        val hzLabel = if (band.centerFreqHz >= 1000) "${band.centerFreqHz / 1000}kHz" else "${band.centerFreqHz}Hz"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = hzLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = SonoraTextSecondary,
                                modifier = Modifier.width(48.dp),
                            )
                            Slider(
                                value = band.levelMb.toFloat(),
                                onValueChange = { onSetEqBand(band.index, it.toInt().toShort()) },
                                valueRange = band.minMb.toFloat()..band.maxMb.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = SonoraMintAccent,
                                    activeTrackColor = SonoraMintAccent,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            val dbVal = band.levelMb / 100
                            Text(
                                text = if (dbVal > 0) "+${dbVal}dB" else "${dbVal}dB",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (dbVal != 0) SonoraMintAccent else SonoraTextMuted,
                                modifier = Modifier.width(44.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Efectos extra",
                        style = MaterialTheme.typography.labelLarge,
                        color = SonoraTextSecondary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Bajos",
                            style = MaterialTheme.typography.labelSmall,
                            color = SonoraTextSecondary,
                            modifier = Modifier.width(48.dp),
                        )
                        Slider(
                            value = equalizer.bassBoost.toFloat(),
                            onValueChange = { onSetEqBassBoost(it.toInt()) },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = SonoraIndigoBadge,
                                activeTrackColor = SonoraIndigoBadge,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${equalizer.bassBoost}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (equalizer.bassBoost > 0) SonoraIndigoBadge else SonoraTextMuted,
                            modifier = Modifier.width(44.dp),
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "3D",
                            style = MaterialTheme.typography.labelSmall,
                            color = SonoraTextSecondary,
                            modifier = Modifier.width(48.dp),
                        )
                        Slider(
                            value = equalizer.virtualizer.toFloat(),
                            onValueChange = { onSetEqVirtualizer(it.toInt()) },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = SonoraIndigoBadge,
                                activeTrackColor = SonoraIndigoBadge,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${equalizer.virtualizer}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (equalizer.virtualizer > 0) SonoraIndigoBadge else SonoraTextMuted,
                            modifier = Modifier.width(44.dp),
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Preamp",
                            style = MaterialTheme.typography.labelSmall,
                            color = SonoraTextSecondary,
                            modifier = Modifier.width(48.dp),
                        )
                        Slider(
                            value = equalizer.preampDb,
                            onValueChange = { onSetEqPreampDb(it) },
                            valueRange = -6f..6f,
                            colors = SliderDefaults.colors(
                                thumbColor = SonoraAmberStar,
                                activeTrackColor = SonoraAmberStar,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        val p = equalizer.preampDb.toInt()
                        Text(
                            text = if (p > 0) "+${p}dB" else "${p}dB",
                            style = MaterialTheme.typography.labelSmall,
                            color = SonoraTextMuted,
                            modifier = Modifier.width(44.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMiniCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = SonoraSurfacePill.copy(alpha = 0.5f),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = SonoraTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
            )
        }
    }
}
