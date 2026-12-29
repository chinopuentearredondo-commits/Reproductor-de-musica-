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
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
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
import kotlin.math.roundToInt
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
import com.example.data.AnimatedThemeStyle
import com.example.data.AppThemeStyle
import com.example.data.AudioTrack
import com.example.data.FloatingBubbleConfig
import com.example.data.ListeningStatsSummary
import com.example.data.PerformanceConfig
import com.example.data.PlaybackUiState
import com.example.data.RamCacheProfile
import com.example.data.RefreshRateMode
import com.example.data.ScreenEdgeShape
import com.example.ui.components.CircularSpinningBubble
import com.example.ui.components.SonoraCategoryBadge
import com.example.ui.components.UpdateCheckerCard
import com.example.ui.components.formatClockHms
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatListeningHuman
import com.example.ui.components.rememberDetectedScreenSummary
import com.example.updates.UpdateUiState
import com.example.ui.theme.SonoraAmberStar
import com.example.ui.theme.SonoraBgForestMid
import com.example.ui.theme.SonoraCoralAlert
import com.example.ui.theme.SonoraDivider
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraPalettes
import com.example.ui.theme.SonoraSpotifyGreen
import com.example.ui.theme.SonoraSurfaceCard
import com.example.ui.theme.SonoraSurfacePill
import com.example.ui.theme.SonoraSurfacePillBorder
import com.example.ui.theme.SonoraTextMuted
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary
import com.example.ui.theme.SonoraYouTubeRed

/**
 * Dedicated Settings / Ajustes hub containing everything moved out of the old Control tab:
 * AI Assistant, Themes & Animated Backgrounds, Game Mode & Performance, Floating Bubble,
 * Listening Statistics, Sleep Timer, and Library / Lyrics quick actions.
 */
@Composable
fun SettingsScreen(
    stats: ListeningStatsSummary,
    allTracks: List<AudioTrack>,
    playback: PlaybackUiState,
    autoFloatingBubble: Boolean,
    bubbleConfig: FloatingBubbleConfig,
    currentThemeStyle: AppThemeStyle,
    currentAnimatedTheme: AnimatedThemeStyle,
    performanceConfig: PerformanceConfig = PerformanceConfig(),
    hasOverlayPermission: Boolean,
    onSelectThemeStyle: (AppThemeStyle) -> Unit,
    onOpenThemesSheet: () -> Unit,
    onOpenMostPlayed: () -> Unit,
    onToggleGameMode: (Boolean) -> Unit,
    onTogglePerformanceMode: (Boolean) -> Unit = {},
    onToggleAutoOptimizeOnExit: (Boolean) -> Unit,
    onSelectRefreshRateMode: (RefreshRateMode) -> Unit = {},
    onSelectRamCacheProfile: (RamCacheProfile) -> Unit = {},
    onSetListPreloadCount: (Int) -> Unit = {},
    onSelectScreenEdgeShape: (ScreenEdgeShape) -> Unit = {},
    onOpenAppBatterySettings: () -> Unit,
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
    onOpenAiAssistant: () -> Unit,
    onOpenConnections: () -> Unit,
    spotifyConnected: Boolean = false,
    youtubeConnected: Boolean = false,
    ytdlnisInstalled: Boolean = false,
    pendingSharedCount: Int = 0,
    updateState: UpdateUiState = UpdateUiState(),
    onSaveUpdateRepo: (String) -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onToggleAutoUpdateCheck: (Boolean) -> Unit = {},
    onOpenUpdateRelease: (String) -> Unit = {},
    onCheckUpdatesIfDue: () -> Unit = {},
    onRefreshUpdateHistory: () -> Unit = {},
    onOpenFolders: () -> Unit,
    onRescanLibrary: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenDisplaySettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.runtime.LaunchedEffect(Unit) {
        onCheckUpdatesIfDue()
    }
    var customMinutesInput by remember { mutableStateOf("20") }
    val sleep = playback.sleepTimer

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 152.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SonoraCategoryBadge(size = 44.dp, icon = Icons.Outlined.Settings)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ajustes",
                        style = MaterialTheme.typography.headlineMedium,
                        color = SonoraTextPrimary,
                    )
                    Text(
                        text = "Temas, rendimiento, burbuja, IA y estadísticas",
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraTextSecondary,
                    )
                }
            }
        }

        // 1. ASISTENTE MUSICAL IA (FIREBASE AI LOGIC)
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = SonoraSurfaceCard.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, SonoraIndigoBadge.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenAiAssistant)
                    .testTag("settings_ai_card"),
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

        // 1b. CONEXIONES (SPOTIFY, YOUTUBE Y YTDLNIS)
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = SonoraSurfaceCard.copy(alpha = 0.94f),
                border = BorderStroke(
                    1.dp,
                    if (pendingSharedCount > 0 || spotifyConnected || youtubeConnected) {
                        SonoraMintAccent.copy(alpha = 0.58f)
                    } else {
                        SonoraDivider
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(onClick = onOpenConnections)
                    .testTag("settings_connections_card"),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(SonoraMintAccent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Hub,
                                contentDescription = null,
                                tint = SonoraMintAccent,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.connections_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = SonoraTextPrimary,
                            )
                            Text(
                                text = stringResource(R.string.connections_card_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = SonoraTextSecondary,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ConnectionMiniBadge(
                            label = if (spotifyConnected) "Spotify · OK" else "Spotify",
                            accent = SonoraSpotifyGreen,
                            active = spotifyConnected,
                        )
                        ConnectionMiniBadge(
                            label = if (youtubeConnected) "YouTube · OK" else "YouTube",
                            accent = SonoraYouTubeRed,
                            active = youtubeConnected,
                        )
                        ConnectionMiniBadge(
                            label = if (ytdlnisInstalled) "YTDLnis · Listo" else "YTDLnis",
                            accent = SonoraMintAccent,
                            active = ytdlnisInstalled,
                        )
                    }
                }
            }
        }

        // 1c. ACTUALIZACIONES DESDE GITHUB
        item {
            UpdateCheckerCard(
                state = updateState,
                onSaveRepo = onSaveUpdateRepo,
                onCheckNow = onCheckForUpdates,
                onToggleAutoCheck = onToggleAutoUpdateCheck,
                onOpenRelease = onOpenUpdateRelease,
                onRefreshHistory = onRefreshUpdateHistory,
            )
        }

        // 2. ESTILOS, TEMAS ANIMADOS Y FONDOS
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
                                    text = "${currentThemeStyle.displayName} • ${currentAnimatedTheme.displayName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SonoraTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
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
                                    .testTag("settings_style_chip_${style.name.lowercase()}"),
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

        // 3. MODO JUEGO Y RENDIMIENTO
        item {
            val perfActive = performanceConfig.gameModeEnabled || performanceConfig.performanceModeEnabled
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = SonoraSurfaceCard.copy(alpha = 0.94f),
                border = BorderStroke(
                    1.dp,
                    if (perfActive) SonoraMintAccent.copy(alpha = 0.65f) else SonoraDivider,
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
                                    if (perfActive) SonoraMintAccent.copy(alpha = 0.22f)
                                    else SonoraSurfacePill,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Speed,
                                contentDescription = null,
                                tint = if (perfActive) SonoraMintAccent else SonoraIndigoBadge,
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
                                text = when {
                                    performanceConfig.performanceModeEnabled && performanceConfig.gameModeEnabled ->
                                        "Rendimiento + Juego activos: máxima fluidez"
                                    performanceConfig.performanceModeEnabled ->
                                        "Modo rendimiento activo: sin efectos pesados"
                                    performanceConfig.gameModeEnabled ->
                                        "Activo: bajo consumo de CPU, GPU y RAM"
                                    else ->
                                        "Optimizado para jugar sin tirones ni cierres"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (perfActive) SonoraMintAccent else SonoraTextSecondary,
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
                                "Modo rendimiento",
                                style = MaterialTheme.typography.bodyLarge,
                                color = SonoraTextPrimary,
                            )
                            Text(
                                "Desactiva fondo animado, desenfoque y sombras para un scroll fluido",
                                style = MaterialTheme.typography.bodySmall,
                                color = SonoraTextMuted,
                            )
                        }
                        Switch(
                            checked = performanceConfig.performanceModeEnabled,
                            onCheckedChange = onTogglePerformanceMode,
                            modifier = Modifier.testTag("settings_performance_mode_switch"),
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
                            Text("Modo Juego", style = MaterialTheme.typography.bodyLarge, color = SonoraTextPrimary)
                            Text(
                                "Reduce FPS de la burbuja, animaciones y desenfoque",
                                style = MaterialTheme.typography.bodySmall,
                                color = SonoraTextMuted,
                            )
                        }
                        Switch(
                            checked = performanceConfig.gameModeEnabled,
                            onCheckedChange = onToggleGameMode,
                            modifier = Modifier.testTag("settings_game_mode_switch"),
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
                                "Optimizar automáticamente al salir",
                                style = MaterialTheme.typography.bodyLarge,
                                color = SonoraTextPrimary,
                            )
                            Text(
                                "Pausa sondeos y libera RAM al abrir otras apps",
                                style = MaterialTheme.typography.bodySmall,
                                color = SonoraTextMuted,
                            )
                        }
                        Switch(
                            checked = performanceConfig.autoOptimizeOnExit,
                            onCheckedChange = onToggleAutoOptimizeOnExit,
                            modifier = Modifier.testTag("settings_auto_optimize_switch"),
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
                            .testTag("settings_battery_button"),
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
                        Text("Ajustes de batería (evitar cierre en juegos)", color = SonoraTextPrimary)
                    }
                }
            }
        }

        // 4. BURBUJA CIRCULAR AL SALIR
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
                                .testTag("settings_grant_overlay_button"),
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
                                .testTag("settings_launch_bubble_button"),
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
                            .testTag("settings_customize_bubble_button"),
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
                            .testTag("settings_test_bubble_button"),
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

        // 4b. PANTALLA, FLUIDEZ Y MEMORIA (Hz, caché RAM, precarga de portadas y bordes RGB)
        item(key = "settings_display_perf_card") {
            val detectedScreen = rememberDetectedScreenSummary()
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = SonoraSurfaceCard.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, SonoraDivider),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_perf_memory_card"),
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
                                .background(SonoraIndigoBadge.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = null,
                                tint = SonoraMintAccent,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pantalla, fluidez y memoria",
                                style = MaterialTheme.typography.titleMedium,
                                color = SonoraTextPrimary,
                            )
                            Text(
                                text = "Ajusta Hz, RAM, precarga de portadas y bordes RGB según tu equipo",
                                style = MaterialTheme.typography.bodySmall,
                                color = SonoraTextSecondary,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Tasa de refresco
                    Text(
                        text = "Tasa de refresco",
                        style = MaterialTheme.typography.titleSmall,
                        color = SonoraTextPrimary,
                    )
                    Text(
                        text = performanceConfig.refreshRateMode.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraTextMuted,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(RefreshRateMode.entries) { mode ->
                            val selected = performanceConfig.refreshRateMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectRefreshRateMode(mode) },
                                label = { Text(mode.displayName) },
                                modifier = Modifier.testTag("perf_hz_${mode.name.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = SonoraSurfacePill,
                                    selectedContainerColor = SonoraIndigoBadge.copy(alpha = 0.42f),
                                    selectedLabelColor = SonoraTextPrimary,
                                ),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Perfil de memoria RAM
                    Text(
                        text = "Memoria RAM para portadas y ondas",
                        style = MaterialTheme.typography.titleSmall,
                        color = SonoraTextPrimary,
                    )
                    Text(
                        text = performanceConfig.ramCacheProfile.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraTextMuted,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(RamCacheProfile.entries) { profile ->
                            val selected = performanceConfig.ramCacheProfile == profile
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectRamCacheProfile(profile) },
                                label = { Text(profile.displayName) },
                                modifier = Modifier.testTag("perf_ram_${profile.name.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = SonoraSurfacePill,
                                    selectedContainerColor = SonoraMintAccent.copy(alpha = 0.25f),
                                    selectedLabelColor = SonoraMintAccent,
                                ),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Precarga de portadas al bajar por la lista
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Precarga de portadas en listas",
                            style = MaterialTheme.typography.titleSmall,
                            color = SonoraTextPrimary,
                        )
                        Surface(shape = RoundedCornerShape(10.dp), color = SonoraSurfacePill) {
                            Text(
                                text = "${performanceConfig.listPreloadCount} canciones",
                                style = MaterialTheme.typography.labelMedium,
                                color = SonoraMintAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = if (performanceConfig.listPreloadCount == 0) {
                            "Desactivada: carga cada portada al aparecer en pantalla"
                        } else {
                            "Precarga ${performanceConfig.listPreloadCount} canciones hacia abajo para evitar retrasos al deslizar rápido"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraTextMuted,
                    )
                    androidx.compose.material3.Slider(
                        value = performanceConfig.listPreloadCount.toFloat(),
                        onValueChange = { onSetListPreloadCount(it.roundToInt().coerceIn(0, 30)) },
                        valueRange = 0f..30f,
                        steps = 29,
                        modifier = Modifier.testTag("perf_preload_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = SonoraMintAccent,
                            activeTrackColor = SonoraMintAccent,
                        ),
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Detección de tipo de pantalla para bordes RGB
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Tipo de pantalla (bordes RGB)",
                            style = MaterialTheme.typography.titleSmall,
                            color = SonoraTextPrimary,
                        )
                        Surface(shape = RoundedCornerShape(10.dp), color = SonoraIndigoBadge.copy(alpha = 0.22f)) {
                            Text(
                                text = detectedScreen,
                                style = MaterialTheme.typography.labelSmall,
                                color = SonoraMintAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = performanceConfig.screenEdgeShape.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraTextMuted,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ScreenEdgeShape.entries) { shape ->
                            val selected = performanceConfig.screenEdgeShape == shape
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectScreenEdgeShape(shape) },
                                label = { Text(shape.displayName) },
                                modifier = Modifier.testTag("perf_edge_${shape.name.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = SonoraSurfacePill,
                                    selectedContainerColor = SonoraIndigoBadge.copy(alpha = 0.42f),
                                    selectedLabelColor = SonoraTextPrimary,
                                ),
                            )
                        }
                    }
                }
            }
        }

        // 5. BIBLIOTECA, LETRAS Y VISUALIZACIÓN
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = SonoraSurfaceCard.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, SonoraDivider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Biblioteca y visualización",
                        style = MaterialTheme.typography.titleMedium,
                        color = SonoraTextPrimary,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    SettingsActionRow(
                        icon = Icons.Outlined.FolderOpen,
                        title = "Carpetas de música",
                        subtitle = "Elegir carpetas o agregar archivos locales",
                        onClick = onOpenFolders,
                        testTag = "settings_folders_row",
                    )
                    SettingsActionRow(
                        icon = Icons.Outlined.Refresh,
                        title = "Volver a escanear biblioteca",
                        subtitle = "Actualiza tus canciones recientes",
                        onClick = onRescanLibrary,
                        testTag = "settings_rescan_row",
                    )
                    SettingsActionRow(
                        icon = Icons.Outlined.Lyrics,
                        title = "Letra sincronizada",
                        subtitle = "Buscar e importar archivos .lrc",
                        onClick = onOpenLyrics,
                        testTag = "settings_lyrics_row",
                    )
                    SettingsActionRow(
                        icon = Icons.Outlined.Tune,
                        title = "Opciones de lista y portadas",
                        subtitle = "Estilo de miniaturas, insignias y filtros",
                        onClick = onOpenDisplaySettings,
                        testTag = "settings_display_row",
                    )
                }
            }
        }

        // 6. TIEMPO ESCUCHADO Y ESTADÍSTICAS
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
                        SettingsStatMiniCard(
                            label = stringResource(R.string.listening_today),
                            value = formatListeningHuman(stats.todayMs),
                            accent = SonoraMintAccent,
                            modifier = Modifier.weight(1f),
                        )
                        SettingsStatMiniCard(
                            label = stringResource(R.string.listening_week),
                            value = formatListeningHuman(stats.weekMs),
                            accent = SonoraIndigoBadge,
                            modifier = Modifier.weight(1f),
                        )
                        SettingsStatMiniCard(
                            label = stringResource(R.string.listening_total),
                            value = formatListeningHuman(stats.totalMs),
                            accent = SonoraAmberStar,
                            modifier = Modifier.weight(1f),
                        )
                    }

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

        // 7. TEMPORIZADOR PARA DORMIR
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
                                modifier = Modifier.testTag("settings_sleep_preset_${mins}m"),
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
    }
}

@Composable
private fun SettingsActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SonoraSurfacePill,
        border = BorderStroke(1.dp, SonoraSurfacePillBorder),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = SonoraMintAccent, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = SonoraTextPrimary)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = SonoraTextSecondary)
            }
        }
    }
}

@Composable
private fun SettingsStatMiniCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SonoraSurfacePill,
        border = BorderStroke(1.dp, SonoraSurfacePillBorder),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = SonoraTextMuted, maxLines = 1)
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

@Composable
private fun ConnectionMiniBadge(
    label: String,
    accent: Color,
    active: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (active) accent.copy(alpha = 0.2f) else SonoraSurfacePill,
        border = BorderStroke(
            1.dp,
            if (active) accent.copy(alpha = 0.65f) else SonoraSurfacePillBorder,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (active) accent else SonoraTextMuted),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (active) SonoraTextPrimary else SonoraTextSecondary,
                maxLines = 1,
            )
        }
    }
}

