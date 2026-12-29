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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AudioTrack
import com.example.data.BubbleRingColor
import com.example.data.FloatingBubbleConfig
import com.example.ui.components.CircularSpinningBubble
import com.example.ui.theme.SonoraDivider
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraSurfaceCard
import com.example.ui.theme.SonoraSurfacePill
import com.example.ui.theme.SonoraSurfaceSheet
import com.example.ui.theme.SonoraTextMuted
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BubbleCustomizerBottomSheet(
    config: FloatingBubbleConfig,
    currentTrack: AudioTrack?,
    isPlaying: Boolean,
    progress: Float,
    onUpdateConfig: ((FloatingBubbleConfig) -> FloatingBubbleConfig) -> Unit,
    onResetConfig: () -> Unit,
    onDismiss: () -> Unit,
    rhythmReactive: Boolean = true,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SonoraSurfaceSheet,
        contentColor = SonoraTextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Tune, contentDescription = null, tint = SonoraMintAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Personalizar burbuja",
                        style = MaterialTheme.typography.titleLarge,
                        color = SonoraTextPrimary,
                    )
                }
                TextButton(onClick = onResetConfig) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = SonoraTextSecondary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Restablecer", color = SonoraTextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Live animated preview box simulating another app behind the circular bubble
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF0E1511),
                border = BorderStroke(1.dp, SonoraDivider),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0xFF1F3026), Color(0xFF0C120E)),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Vista previa en vivo",
                        style = MaterialTheme.typography.labelSmall,
                        color = SonoraTextMuted,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                    )
                    if (config.locked) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = SonoraMintAccent, modifier = Modifier.size(14.dp))
                            Text("Fija", style = MaterialTheme.typography.labelSmall, color = SonoraMintAccent)
                        }
                    }

                    CircularSpinningBubble(
                        track = currentTrack,
                        isPlaying = true, // always animate live inside preview
                        progress = if (progress > 0f) progress else 0.65f,
                        config = config,
                        rhythmReactive = rhythmReactive && config.rhythmEnabled,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 1. Spin speed
            SliderRowHeader(
                label = "Velocidad de giro",
                valueText = if (config.spinSpeed <= 0.01f) "Sin giro"
                else String.format("%.1fx", config.spinSpeed),
            )
            Slider(
                value = config.spinSpeed,
                onValueChange = { v -> onUpdateConfig { it.copy(spinSpeed = v) } },
                valueRange = 0f..3f,
                colors = SliderDefaults.colors(
                    thumbColor = SonoraMintAccent,
                    activeTrackColor = SonoraMintAccent,
                ),
                modifier = Modifier.testTag("bubble_spin_slider"),
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val speeds = listOf(0f to "Sin giro", 0.5f to "Lento", 1.0f to "Normal", 2.0f to "Rápido", 3.0f to "Turbo")
                items(speeds) { (spd, label) ->
                    val selected = kotlin.math.abs(config.spinSpeed - spd) < 0.12f
                    FilterChip(
                        selected = selected,
                        onClick = { onUpdateConfig { it.copy(spinSpeed = spd) } },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = SonoraSurfacePill,
                            selectedContainerColor = SonoraIndigoBadge.copy(alpha = 0.4f),
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 2. Transparency / opacity
            SliderRowHeader(
                label = "Opacidad (transparencia)",
                valueText = "${(config.opacity * 100).roundToInt()}%",
            )
            Slider(
                value = config.opacity,
                onValueChange = { v -> onUpdateConfig { it.copy(opacity = v) } },
                valueRange = 0.2f..1.0f,
                colors = SliderDefaults.colors(
                    thumbColor = SonoraMintAccent,
                    activeTrackColor = SonoraMintAccent,
                ),
                modifier = Modifier.testTag("bubble_opacity_slider"),
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 3. Size
            SliderRowHeader(
                label = "Tamaño",
                valueText = "${config.sizeDp} dp",
            )
            Slider(
                value = config.sizeDp.toFloat(),
                onValueChange = { v -> onUpdateConfig { it.copy(sizeDp = v.roundToInt()) } },
                valueRange = 46f..96f,
                colors = SliderDefaults.colors(
                    thumbColor = SonoraIndigoBadge,
                    activeTrackColor = SonoraIndigoBadge,
                ),
                modifier = Modifier.testTag("bubble_size_slider"),
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 4. Border thickness
            SliderRowHeader(
                label = "Grosor del anillo",
                valueText = String.format("%.1f dp", config.borderWidthDp),
            )
            Slider(
                value = config.borderWidthDp,
                onValueChange = { v -> onUpdateConfig { it.copy(borderWidthDp = v) } },
                valueRange = 0f..5f,
                colors = SliderDefaults.colors(
                    thumbColor = SonoraIndigoBadge,
                    activeTrackColor = SonoraIndigoBadge,
                ),
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 5. Ring color swatches
            Text(
                text = "Color del anillo",
                style = MaterialTheme.typography.titleSmall,
                color = SonoraTextPrimary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(BubbleRingColor.entries) { colorOpt ->
                    val selected = config.ringColor == colorOpt
                    val swatchColor = if (colorOpt == BubbleRingColor.NONE) Color.Transparent
                    else Color(android.graphics.Color.parseColor(colorOpt.hex))
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (colorOpt == BubbleRingColor.NONE) SonoraSurfacePill else swatchColor)
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                shape = CircleShape,
                            )
                            .clickable { onUpdateConfig { it.copy(ringColor = colorOpt) } },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (colorOpt == BubbleRingColor.NONE) {
                            Icon(Icons.Rounded.Block, contentDescription = colorOpt.label, tint = SonoraTextSecondary, modifier = Modifier.size(20.dp))
                        } else if (selected) {
                            Icon(Icons.Rounded.Check, contentDescription = colorOpt.label, tint = Color(0xFF0A140F), modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = SonoraDivider)
            Spacer(modifier = Modifier.height(10.dp))

            // 6. Toggles
            BubbleSwitchRow(
                title = "Ritmo en la burbuja",
                subtitle = "Pulso y brillo al compás de la música (se pausa en Modo Juego)",
                checked = config.rhythmEnabled,
                onCheckedChange = { v -> onUpdateConfig { it.copy(rhythmEnabled = v) } },
                tag = "bubble_rhythm_switch",
            )
            Spacer(modifier = Modifier.height(6.dp))
            SliderRowHeader(
                label = "Sensibilidad de graves (burbuja)",
                valueText = String.format("%.2fx", config.bassSensitivity),
            )
            Slider(
                value = config.bassSensitivity,
                onValueChange = { v -> onUpdateConfig { it.copy(bassSensitivity = v.coerceIn(0.5f, 2.5f)) } },
                valueRange = 0.5f..2.5f,
                enabled = config.rhythmEnabled,
                colors = SliderDefaults.colors(
                    thumbColor = SonoraMintAccent,
                    activeTrackColor = SonoraMintAccent,
                ),
                modifier = Modifier.testTag("bubble_bass_sensitivity_slider"),
            )
            Spacer(modifier = Modifier.height(6.dp))
            BubbleSwitchRow(
                title = "Glow luminoso",
                subtitle = "Halo brillante reactivo al ritmo en ambas burbujas",
                checked = config.glowEnabled,
                onCheckedChange = { v -> onUpdateConfig { it.copy(glowEnabled = v) } },
                tag = "bubble_glow_switch",
            )
            Spacer(modifier = Modifier.height(4.dp))
            SliderRowHeader(
                label = "Intensidad de glow",
                valueText = "${(config.glowIntensity * 100f).toInt()}%",
            )
            Slider(
                value = config.glowIntensity,
                onValueChange = { v -> onUpdateConfig { it.copy(glowIntensity = v.coerceIn(0.2f, 2.0f)) } },
                valueRange = 0.2f..2.0f,
                enabled = config.glowEnabled,
                colors = SliderDefaults.colors(
                    thumbColor = SonoraMintAccent,
                    activeTrackColor = SonoraMintAccent,
                ),
                modifier = Modifier.testTag("bubble_glow_intensity_slider"),
            )
            Spacer(modifier = Modifier.height(8.dp))
            BubbleSwitchRow(
                title = "Bloquear posición (que no se mueva)",
                subtitle = "Evita mover la burbuja por accidente",
                checked = config.locked,
                onCheckedChange = { v -> onUpdateConfig { it.copy(locked = v) } },
                tag = "bubble_lock_switch",
            )
            BubbleSwitchRow(
                title = "Ajustar al borde al soltar",
                subtitle = "Si está desactivado, déjala libre en cualquier punto",
                checked = config.snapToEdge,
                onCheckedChange = { v -> onUpdateConfig { it.copy(snapToEdge = v) } },
            )
            BubbleSwitchRow(
                title = "Anillo de progreso",
                subtitle = "Muestra cuánto lleva la canción alrededor del círculo",
                checked = config.showProgressRing,
                onCheckedChange = { v -> onUpdateConfig { it.copy(showProgressRing = v) } },
            )
            BubbleSwitchRow(
                title = "Estilo disco de vinilo",
                subtitle = "Agrega un agujero central clásico mientras gira",
                checked = config.vinylHole,
                onCheckedChange = { v -> onUpdateConfig { it.copy(vinylHole = v) } },
            )
            BubbleSwitchRow(
                title = "Usar ventana PiP si falta permiso",
                subtitle = "Desactivado para evitar la ventana grande sobre otras apps",
                checked = config.usePipFallback,
                onCheckedChange = { v -> onUpdateConfig { it.copy(usePipFallback = v) } },
            )

            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SonoraMintAccent,
                    contentColor = Color(0xFF0A140F),
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("bubble_customizer_done"),
            ) {
                Text("Guardar y cerrar", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SliderRowHeader(label: String, valueText: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.titleSmall, color = SonoraTextPrimary)
        Surface(shape = RoundedCornerShape(10.dp), color = SonoraSurfacePill) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = SonoraMintAccent,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun BubbleSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = SonoraTextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = SonoraTextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = SonoraTextPrimary,
                checkedTrackColor = SonoraMintAccent.copy(alpha = 0.7f),
            ),
            modifier = if (tag != null) Modifier.testTag(tag) else Modifier,
        )
    }
}
