package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.EqualizerState
import com.example.data.ReverbPreset
import com.example.playback.SonoraEqEngine
import com.example.ui.theme.SonoraDivider
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraSurfaceCard
import com.example.ui.theme.SonoraSurfacePill
import com.example.ui.theme.SonoraSurfacePillBorder
import com.example.ui.theme.SonoraSurfaceSheet
import com.example.ui.theme.SonoraTextMuted
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val EqConsoleBg = Color(0xFF060807)
private val EqConsoleWell = Color(0xFF141816)
private val EqConsolePill = Color(0xFF1C211E)
private val EqConsoleBorder = Color(0xFF2B322E)
private val EqNeonGreen = Color(0xFF22E03D)
private val EqNeonGreenGlow = Color(0xFF0C5F1B)
private val EqThumbBody = Color(0xFF2A2F2C)
private val EqThumbOutline = Color(0xFF474E4A)

private enum class EqSubTab(val label: String, val icon: ImageVector) {
    BANDS("EQ 10 bandas", Icons.Rounded.Tune),
    REVERB("Reverberación", Icons.Rounded.RadioButtonChecked),
    BALANCE("Balance L-R", Icons.Rounded.SurroundSound),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerScreen(
    equalizer: EqualizerState,
    onToggleEq: (Boolean) -> Unit,
    onSetBand: (Short, Short) -> Unit,
    onSetPreampDb: (Float) -> Unit,
    onSetToneEnabled: (Boolean) -> Unit,
    onSetBassBoost: (Int) -> Unit,
    onSetTrebleBoost: (Int) -> Unit,
    onSetLimiterEnabled: (Boolean) -> Unit,
    onSetVirtualizer: (Int) -> Unit,
    onSetReverbEnabled: (Boolean) -> Unit,
    onSetReverbPreset: (ReverbPreset) -> Unit,
    onSetReverbMix: (Int) -> Unit,
    onSetBalance: (Float) -> Unit,
    onSetMono: (Boolean) -> Unit,
    onSelectPreset: (Int) -> Unit,
    onSelectCustomPreset: (Int) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onDeleteCustomPreset: (Int) -> Unit,
    onResetEq: () -> Unit,
    isPlaying: Boolean = false,
    rhythmEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val reactiveState = com.example.ui.components.rememberAudioReactiveSnapshot(
        style = if (rhythmEnabled && isPlaying) com.example.data.AnimatedThemeStyle.NEON_SPECTRUM else com.example.data.AnimatedThemeStyle.NONE,
        isPlaying = isPlaying && rhythmEnabled,
        lowPowerMode = !rhythmEnabled,
    )
    var activeSubTab by remember { mutableStateOf(EqSubTab.BANDS) }
    var showPresetSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EqConsoleBg.copy(alpha = 0.88f))
            .padding(horizontal = 10.dp)
            .padding(top = 8.dp, bottom = 148.dp),
    ) {
        // Top 3 sub-tabs bar (EQ 10 bandas | Reverberación | Balance L-R)
        EqSubTabBar(
            activeTab = activeSubTab,
            onSelectTab = { activeSubTab = it },
        )

        Spacer(modifier = Modifier.height(10.dp))

        AnimatedContent(
            targetState = activeSubTab,
            transitionSpec = {
                fadeIn(tween(170, easing = FastOutSlowInEasing)) togetherWith
                    fadeOut(tween(130, easing = FastOutSlowInEasing))
            },
            label = "eq_subtab_transition",
            modifier = Modifier.weight(1f),
        ) { tab ->
            when (tab) {
                EqSubTab.BANDS -> {
                    EqTenBandConsole(
                        equalizer = equalizer,
                        showOverflowMenu = showOverflowMenu,
                        onToggleOverflow = { showOverflowMenu = it },
                        onToggleEq = onToggleEq,
                        onSetBand = onSetBand,
                        onSetPreampDb = onSetPreampDb,
                        onToggleTone = { onSetToneEnabled(!equalizer.toneEnabled) },
                        onToggleLimiter = { onSetLimiterEnabled(!equalizer.limiterEnabled) },
                        onSetBassBoost = onSetBassBoost,
                        onSetTrebleBoost = onSetTrebleBoost,
                        onOpenPresets = { showPresetSheet = true },
                        onOpenSaveDialog = {
                            presetNameInput = ""
                            showSaveDialog = true
                        },
                        onResetEq = onResetEq,
                        reactiveProvider = { reactiveState.value },
                    )
                }

                EqSubTab.REVERB -> {
                    EqReverbPanel(
                        equalizer = equalizer,
                        onSetReverbEnabled = onSetReverbEnabled,
                        onSetReverbPreset = onSetReverbPreset,
                        onSetReverbMix = onSetReverbMix,
                    )
                }

                EqSubTab.BALANCE -> {
                    EqBalancePanel(
                        equalizer = equalizer,
                        onSetBalance = onSetBalance,
                        onSetVirtualizer = onSetVirtualizer,
                        onSetMono = onSetMono,
                    )
                }
            }
        }
    }

    if (showPresetSheet) {
        EqPresetsSheet(
            equalizer = equalizer,
            onSelectBuiltIn = { idx ->
                onSelectPreset(idx)
                showPresetSheet = false
            },
            onSelectCustom = { idx ->
                onSelectCustomPreset(idx)
                showPresetSheet = false
            },
            onDeleteCustom = onDeleteCustomPreset,
            onOpenSave = {
                showPresetSheet = false
                presetNameInput = ""
                showSaveDialog = true
            },
            onResetFlat = {
                onResetEq()
                showPresetSheet = false
            },
            onDismiss = { showPresetSheet = false },
        )
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = SonoraSurfaceSheet,
            titleContentColor = SonoraTextPrimary,
            textContentColor = SonoraTextSecondary,
            title = { Text("Guardar preajuste") },
            text = {
                Column {
                    Text(
                        text = "Guarda la curva actual de 10 bandas, Preamp, Graves y Agudos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraTextSecondary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = presetNameInput,
                        onValueChange = { presetNameInput = it.take(28) },
                        placeholder = { Text("Ej. Mis audífonos") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("eq_save_preset_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (presetNameInput.isNotBlank()) {
                            onSaveCustomPreset(presetNameInput)
                            showSaveDialog = false
                        }
                    },
                    enabled = presetNameInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EqNeonGreen,
                        contentColor = Color(0xFF061508),
                    ),
                    modifier = Modifier.testTag("eq_save_preset_confirm"),
                ) {
                    Text("Guardar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancelar", color = SonoraTextSecondary)
                }
            },
        )
    }
}

@Composable
private fun EqSubTabBar(
    activeTab: EqSubTab,
    onSelectTab: (EqSubTab) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = EqConsoleWell,
        border = BorderStroke(1.dp, EqConsoleBorder.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EqSubTab.entries.forEach { tab ->
                val selected = tab == activeTab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (selected) EqConsolePill else Color.Transparent)
                        .clickable { onSelectTab(tab) }
                        .testTag("eq_subtab_${tab.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 6.dp),
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) SonoraTextPrimary else SonoraTextMuted,
                            modifier = Modifier.size(20.dp),
                        )
                        if (selected) {
                            Text(
                                text = when (tab) {
                                    EqSubTab.BANDS -> "EQ 10"
                                    EqSubTab.REVERB -> "Reverb"
                                    EqSubTab.BALANCE -> "L-R"
                                },
                                color = EqNeonGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EqTenBandConsole(
    equalizer: EqualizerState,
    showOverflowMenu: Boolean,
    onToggleOverflow: (Boolean) -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onSetBand: (Short, Short) -> Unit,
    onSetPreampDb: (Float) -> Unit,
    onToggleTone: () -> Unit,
    onToggleLimiter: () -> Unit,
    onSetBassBoost: (Int) -> Unit,
    onSetTrebleBoost: (Int) -> Unit,
    onOpenPresets: () -> Unit,
    onOpenSaveDialog: () -> Unit,
    onResetEq: () -> Unit,
    reactiveProvider: () -> com.example.ui.components.AudioReactiveSnapshot = { com.example.ui.components.AudioReactiveSnapshot() },
) {
    val activePresetLabel = remember(equalizer.currentPresetIndex, equalizer.presetNames, equalizer.customPresets) {
        when {
            equalizer.currentPresetIndex in equalizer.presetNames.indices ->
                equalizer.presetNames[equalizer.currentPresetIndex]
            equalizer.currentPresetIndex <= -100 -> {
                val cIdx = -(equalizer.currentPresetIndex + 100)
                equalizer.customPresets.getOrNull(cIdx)?.name ?: "Preajuste"
            }
            else -> "Personalizado"
        }
    }

    val bands = remember(equalizer.bands) {
        if (equalizer.bands.size == 10) equalizer.bands else List(10) { idx ->
            com.example.data.EqualizerBandUi(
                index = idx.toShort(),
                centerFreqHz = SonoraEqEngine.centerFrequenciesHz[idx],
                levelMb = 0,
                minMb = SonoraEqEngine.MIN_MB,
                maxMb = SonoraEqEngine.MAX_MB,
            )
        }
    }

    val shortLabels = SonoraEqEngine.bandShortLabels

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        // Vertical fader deck: Preamp + 10 bands
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(315.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            // Left vertical Preamp well (distinct Poweramp-style pill column)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = EqConsoleWell,
                border = BorderStroke(1.dp, EqConsoleBorder.copy(alpha = 0.65f)),
                modifier = Modifier
                    .width(50.dp)
                    .fillMaxHeight(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    VerticalFaderSlider(
                        valueFraction = ((equalizer.preampDb - SonoraEqEngine.MIN_PREAMP_DB) /
                            (SonoraEqEngine.MAX_PREAMP_DB - SonoraEqEngine.MIN_PREAMP_DB)).coerceIn(0f, 1f),
                        accentActive = abs(equalizer.preampDb) > 0.05f,
                        isEnabled = true,
                        onFractionChange = { f ->
                            val db = SonoraEqEngine.MIN_PREAMP_DB +
                                f * (SonoraEqEngine.MAX_PREAMP_DB - SonoraEqEngine.MIN_PREAMP_DB)
                            val snapped = (db * 2f).toInt() / 2f
                            onSetPreampDb(snapped)
                        },
                        onDoubleTapReset = { onSetPreampDb(0f) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("eq_preamp_slider"),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Preamp",
                        color = SonoraTextPrimary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    Text(
                        text = formatDbCompact(equalizer.preampDb),
                        color = if (abs(equalizer.preampDb) > 0.05f) EqNeonGreen else SonoraTextSecondary,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // 10-band graphic EQ columns
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                bands.forEachIndexed { idx, band ->
                    val frac = ((band.levelMb - band.minMb).toFloat() /
                        (band.maxMb - band.minMb).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                    val dbVal = band.levelMb / 100f
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        VerticalFaderSlider(
                            valueFraction = frac,
                            accentActive = equalizer.isEnabled,
                            isEnabled = equalizer.isEnabled,
                            onFractionChange = { f ->
                                val raw = band.minMb + f * (band.maxMb - band.minMb)
                                val rounded50 = ((raw / 50f).toInt() * 50)
                                    .coerceIn(band.minMb.toInt(), band.maxMb.toInt())
                                    .toShort()
                                onSetBand(band.index, rounded50)
                            },
                            onDoubleTapReset = { onSetBand(band.index, 0) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .testTag("eq_band_slider_$idx"),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = shortLabels.getOrElse(idx) { "${band.centerFreqHz}" },
                            color = SonoraTextPrimary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Text(
                            text = formatDbCompact(dbVal),
                            color = if (equalizer.isEnabled && band.levelMb.toInt() != 0) EqNeonGreen else SonoraTextSecondary,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.5.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Live frequency response curve bar
        val bandsMb = remember(bands) { bands.map { it.levelMb.toInt() } }
        EqResponseCurveBar(
            bandsMb = bandsMb,
            eqEnabled = equalizer.isEnabled,
            toneEnabled = equalizer.toneEnabled,
            bassPercent = equalizer.bassBoost,
            treblePercent = equalizer.trebleBoost,
            preampDb = equalizer.preampDb,
            reactiveProvider = reactiveProvider,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Active engine badge pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = EqConsoleWell,
                border = BorderStroke(1.dp, EqConsoleBorder.copy(alpha = 0.6f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BadgeToken("DSP", true)
                    BadgeToken("EQ 10", equalizer.isEnabled)
                    BadgeToken("TONO", equalizer.toneEnabled)
                    BadgeToken("LMT", equalizer.limiterEnabled)
                    if (equalizer.reverbEnabled && equalizer.reverbPreset != ReverbPreset.OFF) {
                        BadgeToken("RVB", true)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Controls row: Ecu/Tono/Límite pills | Preajuste button | Overflow menu + Graves & Agudos knobs
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Left vertical pill switches (Ecu, Tono, Límite)
            Column(
                modifier = Modifier.width(86.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EqTogglePill(
                    label = "Ecu",
                    active = equalizer.isEnabled,
                    onClick = { onToggleEq(!equalizer.isEnabled) },
                    testTag = "eq_toggle_ecu",
                )
                EqTogglePill(
                    label = "Tono",
                    active = equalizer.toneEnabled,
                    onClick = onToggleTone,
                    testTag = "eq_toggle_tone",
                )
                EqTogglePill(
                    label = "Límite",
                    active = equalizer.limiterEnabled,
                    onClick = onToggleLimiter,
                    testTag = "eq_toggle_limiter",
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Right section: Preajuste + Overflow on top, Graves % and Agudos % rotary knobs below
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = EqConsoleWell,
                        border = BorderStroke(1.dp, EqConsoleBorder),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .clickable(onClick = onOpenPresets)
                            .testTag("eq_preset_button"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp),
                        ) {
                            Text(
                                text = activePresetLabel,
                                color = SonoraTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Box {
                        Surface(
                            shape = CircleShape,
                            color = EqConsoleWell,
                            border = BorderStroke(1.dp, EqConsoleBorder),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { onToggleOverflow(true) }
                                .testTag("eq_overflow_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = "Más opciones del ecualizador",
                                    tint = SonoraTextPrimary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { onToggleOverflow(false) },
                            containerColor = SonoraSurfaceSheet,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Guardar preajuste…", color = SonoraTextPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Save, contentDescription = null, tint = EqNeonGreen)
                                },
                                onClick = {
                                    onToggleOverflow(false)
                                    onOpenSaveDialog()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Restablecer a plano", color = SonoraTextPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.RestartAlt, contentDescription = null, tint = SonoraTextSecondary)
                                },
                                onClick = {
                                    onToggleOverflow(false)
                                    onResetEq()
                                },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Rotary Knobs: Graves % and Agudos %
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RotaryToneKnob(
                        label = "Graves",
                        percent = equalizer.bassBoost,
                        active = equalizer.toneEnabled,
                        onPercentChange = onSetBassBoost,
                        onDoubleTapReset = { onSetBassBoost(0) },
                        energyProvider = {
                            val s = reactiveProvider()
                            if (s.isSilent) 0f else (s.subBass * 0.6f + s.bass * 0.4f).coerceIn(0f, 1f)
                        },
                        modifier = Modifier.testTag("eq_knob_bass"),
                    )
                    RotaryToneKnob(
                        label = "Agudos",
                        percent = equalizer.trebleBoost,
                        active = equalizer.toneEnabled,
                        onPercentChange = onSetTrebleBoost,
                        onDoubleTapReset = { onSetTrebleBoost(0) },
                        energyProvider = {
                            val s = reactiveProvider()
                            if (s.isSilent) 0f else s.treble.coerceIn(0f, 1f)
                        },
                        modifier = Modifier.testTag("eq_knob_treble"),
                    )
                }
            }
        }
    }
}

@Composable
private fun BadgeToken(label: String, active: Boolean) {
    Text(
        text = label,
        color = if (active) EqNeonGreen else SonoraTextMuted.copy(alpha = 0.55f),
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp,
    )
}

@Composable
private fun EqTogglePill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (active) EqConsolePill else EqConsoleWell.copy(alpha = 0.7f),
        border = BorderStroke(
            width = if (active) 1.5.dp else 1.dp,
            color = if (active) EqNeonGreen.copy(alpha = 0.85f) else EqConsoleBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (active) EqNeonGreen else SonoraTextMuted.copy(alpha = 0.4f)),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = if (active) SonoraTextPrimary else SonoraTextSecondary,
                fontSize = 13.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun VerticalFaderSlider(
    valueFraction: Float,
    accentActive: Boolean,
    isEnabled: Boolean,
    onFractionChange: (Float) -> Unit,
    onDoubleTapReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestCallback by rememberUpdatedState(onFractionChange)
    val latestReset by rememberUpdatedState(onDoubleTapReset)

    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { latestReset() },
                    onTap = { offset ->
                        val pad = 16.dp.toPx()
                        val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                        val frac = (1f - ((offset.y - pad) / usable)).coerceIn(0f, 1f)
                        latestCallback(frac)
                    },
                )
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        val pad = 16.dp.toPx()
                        val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                        val frac = (1f - ((change.position.y - pad) / usable)).coerceIn(0f, 1f)
                        latestCallback(frac)
                    },
                )
            },
    ) {
        val cx = size.width * 0.5f
        val pad = 16.dp.toPx()
        val topY = pad
        val bottomY = size.height - pad
        val usable = (bottomY - topY).coerceAtLeast(1f)
        val thumbY = topY + (1f - valueFraction.coerceIn(0f, 1f)) * usable

        // Subtle side ticks at top & bottom (Poweramp detail)
        val tickColor = Color(0xFF4F5752)
        val tickHalf = (size.width * 0.28f).coerceAtMost(9.dp.toPx())
        drawLine(tickColor, Offset(cx - tickHalf, topY + 2.dp.toPx()), Offset(cx - tickHalf * 0.45f, topY + 2.dp.toPx()), strokeWidth = 1.dp.toPx())
        drawLine(tickColor, Offset(cx + tickHalf * 0.45f, topY + 2.dp.toPx()), Offset(cx + tickHalf, topY + 2.dp.toPx()), strokeWidth = 1.dp.toPx())
        drawLine(tickColor, Offset(cx - tickHalf, bottomY - 2.dp.toPx()), Offset(cx - tickHalf * 0.45f, bottomY - 2.dp.toPx()), strokeWidth = 1.dp.toPx())
        drawLine(tickColor, Offset(cx + tickHalf * 0.45f, bottomY - 2.dp.toPx()), Offset(cx + tickHalf, bottomY - 2.dp.toPx()), strokeWidth = 1.dp.toPx())

        // Inactive vertical rail (full height)
        drawLine(
            color = Color(0xFF3E4541),
            start = Offset(cx, topY),
            end = Offset(cx, bottomY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Glowing green active bar from bottom to thumb
        if (accentActive && thumbY < bottomY) {
            drawLine(
                color = EqNeonGreenGlow.copy(alpha = if (isEnabled) 0.72f else 0.3f),
                start = Offset(cx, thumbY),
                end = Offset(cx, bottomY),
                strokeWidth = 7.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = if (isEnabled) EqNeonGreen else EqNeonGreen.copy(alpha = 0.4f),
                start = Offset(cx, thumbY),
                end = Offset(cx, bottomY),
                strokeWidth = 2.8.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Rounded capsule pill thumb with horizontal dash
        val thumbW = (size.width * 0.76f).coerceIn(22.dp.toPx(), 28.dp.toPx())
        val thumbH = 30.dp.toPx()
        val thumbLeft = cx - thumbW * 0.5f
        val thumbTop = thumbY - thumbH * 0.5f
        drawRoundRect(
            color = EqThumbBody,
            topLeft = Offset(thumbLeft, thumbTop),
            size = Size(thumbW, thumbH),
            cornerRadius = CornerRadius(thumbW * 0.5f, thumbW * 0.5f),
        )
        drawRoundRect(
            color = if (accentActive && isEnabled) EqThumbOutline else Color(0xFF343A37),
            topLeft = Offset(thumbLeft, thumbTop),
            size = Size(thumbW, thumbH),
            cornerRadius = CornerRadius(thumbW * 0.5f, thumbW * 0.5f),
            style = Stroke(width = 1.dp.toPx()),
        )
        val dashHalf = thumbW * 0.24f
        drawLine(
            color = if (isEnabled) SonoraTextPrimary else SonoraTextMuted,
            start = Offset(cx - dashHalf, thumbY),
            end = Offset(cx + dashHalf, thumbY),
            strokeWidth = 2.4.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun EqResponseCurveBar(
    bandsMb: List<Int>,
    eqEnabled: Boolean,
    toneEnabled: Boolean,
    bassPercent: Int,
    treblePercent: Int,
    preampDb: Float,
    reactiveProvider: () -> com.example.ui.components.AudioReactiveSnapshot = { com.example.ui.components.AudioReactiveSnapshot() },
    modifier: Modifier = Modifier,
) {
    val linePath = remember { Path() }
    val fillPath = remember { Path() }
    val lineColor = remember(eqEnabled, toneEnabled) {
        if (eqEnabled || toneEnabled) EqNeonGreen else EqNeonGreen.copy(alpha = 0.45f)
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = EqConsoleWell,
        border = BorderStroke(1.dp, EqConsoleBorder.copy(alpha = 0.65f)),
        modifier = modifier,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 4.dp)) {
            val w = size.width
            val h = size.height
            val midY = h * 0.5f
            val snap = reactiveProvider()

            // Live 20-bar real-time spectrum behind the EQ response curve (zero allocation)
            if (!snap.isSilent) {
                val barCount = 20
                val slotW = w / barCount
                val barW = slotW * 0.56f
                val corner = CornerRadius(barW / 2f, barW / 2f)
                for (i in 0 until barCount) {
                    val fx = i.toFloat() / (barCount - 1)
                    val bandEnergy = when {
                        fx < 0.25f -> snap.subBass * 0.65f + snap.bass * 0.35f + snap.beat * 0.25f
                        fx < 0.65f -> snap.mid * 0.85f + snap.volume * 0.25f
                        else -> snap.treble * 0.90f + snap.volume * 0.20f
                    }
                    val shimmer = 0.78f + 0.22f * kotlin.math.sin(snap.phase * 2.1f + i * 0.9f)
                    val bh = (h * (bandEnergy * shimmer).coerceIn(0.06f, 0.96f)).coerceAtLeast(3.dp.toPx())
                    drawRoundRect(
                        color = EqNeonGreen.copy(alpha = (0.12f + (bandEnergy * 0.26f)).coerceAtMost(0.42f)),
                        topLeft = Offset(i * slotW + (slotW - barW) * 0.5f, h - bh),
                        size = Size(barW, bh),
                        cornerRadius = corner,
                    )
                }
            }

            // Center 0dB reference line
            drawLine(
                color = Color(0xFF282E2B),
                start = Offset(0f, midY),
                end = Offset(w, midY),
                strokeWidth = 1.dp.toPx(),
            )

            val n = bandsMb.size.coerceAtLeast(2)
            linePath.reset()
            var prevX = 0f
            var prevY = midY
            for (i in 0 until n) {
                val x = (i.toFloat() / (n - 1).toFloat()) * w
                val bandDb = if (eqEnabled) bandsMb[i] / 100f else 0f
                val bassAdd = if (toneEnabled && i <= 2) (bassPercent / 100f) * 6f * (1f - i / 3f) else 0f
                val trebleAdd = if (toneEnabled && i >= n - 3) (treblePercent / 100f) * 5.5f * ((i - (n - 3) + 1) / 3f) else 0f
                val totalDb = (bandDb + bassAdd + trebleAdd + preampDb * 0.35f).coerceIn(-16f, 16f)
                val y = midY - (totalDb / 16f) * (h * 0.42f)
                if (i == 0) {
                    linePath.moveTo(x, y)
                } else {
                    val cx = (prevX + x) * 0.5f
                    linePath.cubicTo(cx, prevY, cx, y, x, y)
                }
                prevX = x
                prevY = y
            }

            fillPath.reset()
            fillPath.addPath(linePath)
            fillPath.lineTo(prevX, h)
            fillPath.lineTo(0f, h)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent),
                ),
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
private fun RotaryToneKnob(
    label: String,
    percent: Int,
    active: Boolean,
    onPercentChange: (Int) -> Unit,
    onDoubleTapReset: () -> Unit,
    energyProvider: () -> Float = { 0f },
    modifier: Modifier = Modifier,
) {
    val latestChange by rememberUpdatedState(onPercentChange)
    val latestReset by rememberUpdatedState(onDoubleTapReset)
    val latestPercent by rememberUpdatedState(percent)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = label,
                    color = SonoraTextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    text = "$percent%",
                    color = if (active && percent > 0) EqNeonGreen else SonoraTextSecondary,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1,
                )
            }

            Canvas(
                modifier = Modifier
                    .size(72.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = { latestReset() },
                        )
                    }
                    .pointerInput(Unit) {
                        var dragFraction = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dragFraction = latestPercent / 100f },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val delta = -dragAmount / 180f
                                dragFraction = (dragFraction + delta).coerceIn(0f, 1f)
                                latestChange((dragFraction * 100f).toInt().coerceIn(0, 100))
                            },
                        )
                    },
            ) {
                val radius = size.minDimension * 0.44f
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val arcSize = Size(radius * 2f + 6.dp.toPx(), radius * 2f + 6.dp.toPx())
                val arcTopLeft = Offset(center.x - arcSize.width * 0.5f, center.y - arcSize.height * 0.5f)
                val liveEnergy = energyProvider()
                if (liveEnergy > 0.04f) {
                    drawCircle(
                        color = (if (active) EqNeonGreen else SonoraMintAccent).copy(alpha = (liveEnergy * 0.28f).coerceAtMost(0.32f)),
                        radius = radius + 4.dp.toPx() + liveEnergy * 5.dp.toPx(),
                        center = center,
                    )
                }

                // Outer background track arc (135° to 405°)
                drawArc(
                    color = Color(0xFF282E2B),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )

                // Active neon green arc
                if (percent > 0) {
                    drawArc(
                        color = if (active) EqNeonGreen else EqNeonGreen.copy(alpha = 0.35f),
                        startAngle = 135f,
                        sweepAngle = 270f * (percent / 100f),
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                // Knob disc body
                drawCircle(
                    color = Color(0xFF1F2421),
                    radius = radius,
                    center = center,
                )
                drawCircle(
                    color = if (active) EqThumbOutline else Color(0xFF2D3330),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx()),
                )

                // Indicator pill tick rotating from 135° (0%) to 405° (100%)
                val angleDeg = 135f + 270f * (percent / 100f)
                val rad = angleDeg * (PI / 180.0)
                val rStart = radius * 0.54f
                val rEnd = radius * 0.80f
                val p1 = Offset(
                    center.x + (cos(rad) * rStart).toFloat(),
                    center.y + (sin(rad) * rStart).toFloat(),
                )
                val p2 = Offset(
                    center.x + (cos(rad) * rEnd).toFloat(),
                    center.y + (sin(rad) * rEnd).toFloat(),
                )
                drawLine(
                    color = if (active && percent > 0) EqNeonGreen else SonoraTextPrimary,
                    start = p1,
                    end = p2,
                    strokeWidth = 3.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
private fun EqReverbPanel(
    equalizer: EqualizerState,
    onSetReverbEnabled: (Boolean) -> Unit,
    onSetReverbPreset: (ReverbPreset) -> Unit,
    onSetReverbMix: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = EqConsoleWell,
            border = BorderStroke(
                1.dp,
                if (equalizer.reverbEnabled) EqNeonGreen.copy(alpha = 0.55f) else EqConsoleBorder,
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
                            text = "Reverberación acústica",
                            style = MaterialTheme.typography.titleMedium,
                            color = SonoraTextPrimary,
                        )
                        Text(
                            text = if (equalizer.reverbEnabled && equalizer.reverbPreset != ReverbPreset.OFF) {
                                "Activa: ${equalizer.reverbPreset.displayName} • ${equalizer.reverbMix}%"
                            } else {
                                "Desactivada (cero uso de CPU)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (equalizer.reverbEnabled) EqNeonGreen else SonoraTextSecondary,
                        )
                    }
                    Switch(
                        checked = equalizer.reverbEnabled,
                        onCheckedChange = onSetReverbEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = SonoraTextPrimary,
                            checkedTrackColor = EqNeonGreen.copy(alpha = 0.72f),
                        ),
                        modifier = Modifier.testTag("eq_reverb_switch"),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Acoustic decay visual bars
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EqConsoleBg,
                    border = BorderStroke(1.dp, EqConsoleBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                        val bars = 18
                        val step = size.width / bars
                        val active = equalizer.reverbEnabled && equalizer.reverbPreset != ReverbPreset.OFF && equalizer.reverbMix > 0
                        val room = if (active) equalizer.reverbPreset.roomSize else 0.08f
                        val mixFactor = if (active) (equalizer.reverbMix / 100f) else 0.1f
                        for (i in 0 until bars) {
                            val t = i.toFloat() / bars.toFloat()
                            val decay = kotlin.math.exp((-t * (2.6f - room * 1.9f)).toDouble()).toFloat()
                            val barH = (size.height * decay * (0.28f + mixFactor * 0.72f)).coerceAtLeast(4.dp.toPx())
                            drawRoundRect(
                                color = if (active) EqNeonGreen.copy(alpha = 0.35f + 0.65f * decay) else Color(0xFF2B322E),
                                topLeft = Offset(i * step + 2.dp.toPx(), size.height - barH),
                                size = Size((step - 4.dp.toPx()).coerceAtLeast(2f), barH),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Tipo de sala",
                    style = MaterialTheme.typography.labelLarge,
                    color = SonoraTextSecondary,
                )
                Spacer(modifier = Modifier.height(8.dp))

                val presets = ReverbPreset.entries
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowItems.forEach { preset ->
                                val selected = equalizer.reverbPreset == preset &&
                                    (preset == ReverbPreset.OFF || equalizer.reverbEnabled)
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (selected) EqConsolePill else EqConsoleBg,
                                    border = BorderStroke(
                                        if (selected) 1.5.dp else 1.dp,
                                        if (selected) EqNeonGreen else EqConsoleBorder,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onSetReverbPreset(preset) }
                                        .testTag("eq_reverb_${preset.name.lowercase()}"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = preset.displayName,
                                            color = if (selected) EqNeonGreen else SonoraTextPrimary,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 13.sp,
                                        )
                                    }
                                }
                            }
                            if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Mezcla (Seco / Húmedo)", color = SonoraTextPrimary, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${equalizer.reverbMix}%",
                        color = if (equalizer.reverbEnabled) EqNeonGreen else SonoraTextSecondary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Slider(
                    value = equalizer.reverbMix.toFloat(),
                    onValueChange = { onSetReverbMix(it.toInt()) },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = EqNeonGreen,
                        activeTrackColor = EqNeonGreen,
                        inactiveTrackColor = EqConsoleBorder,
                    ),
                    modifier = Modifier.testTag("eq_reverb_mix_slider"),
                )
            }
        }
    }
}

@Composable
private fun EqBalancePanel(
    equalizer: EqualizerState,
    onSetBalance: (Float) -> Unit,
    onSetVirtualizer: (Int) -> Unit,
    onSetMono: (Boolean) -> Unit,
) {
    val balPercent = (equalizer.balance * 100f).toInt()
    val balLabel = when {
        balPercent < -2 -> "Izquierda ${-balPercent}%"
        balPercent > 2 -> "Derecha $balPercent%"
        else -> "Centro (0%)"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = EqConsoleWell,
            border = BorderStroke(1.dp, EqConsoleBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Balance L — R",
                            style = MaterialTheme.typography.titleMedium,
                            color = SonoraTextPrimary,
                        )
                        Text(
                            text = balLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (abs(balPercent) > 2) EqNeonGreen else SonoraTextSecondary,
                        )
                    }
                    OutlinedButton(
                        onClick = { onSetBalance(0f) },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, EqConsoleBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("eq_balance_center_button"),
                    ) {
                        Text("Centrar", color = SonoraTextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // L / R gain visual meter
                val gainL = if (equalizer.balance > 0f) (1f - equalizer.balance) else 1f
                val gainR = if (equalizer.balance < 0f) (1f + equalizer.balance) else 1f
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("L ${(gainL * 100).toInt()}%", color = SonoraTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(EqConsoleBg),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(gainL.coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .background(EqNeonGreen),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "R ${(gainR * 100).toInt()}%",
                            color = SonoraTextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.End),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(EqConsoleBg),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(gainR.coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .align(Alignment.CenterEnd)
                                    .background(EqNeonGreen),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Slider(
                    value = equalizer.balance,
                    onValueChange = { raw ->
                        val snapped = if (abs(raw) < 0.04f) 0f else raw
                        onSetBalance(snapped)
                    },
                    valueRange = -1f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = EqNeonGreen,
                        activeTrackColor = EqNeonGreen,
                        inactiveTrackColor = EqConsoleBorder,
                    ),
                    modifier = Modifier.testTag("eq_balance_slider"),
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = EqConsoleWell,
            border = BorderStroke(1.dp, EqConsoleBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Expansión estéreo",
                        style = MaterialTheme.typography.titleMedium,
                        color = SonoraTextPrimary,
                    )
                    Text(
                        text = "${equalizer.virtualizer}%",
                        color = if (equalizer.virtualizer > 0 && !equalizer.monoEnabled) EqNeonGreen else SonoraTextSecondary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = "Amplía la escena sonora en audífonos y altavoces estéreo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SonoraTextSecondary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Slider(
                    value = equalizer.virtualizer.toFloat(),
                    onValueChange = { onSetVirtualizer(it.toInt()) },
                    valueRange = 0f..100f,
                    enabled = !equalizer.monoEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = EqNeonGreen,
                        activeTrackColor = EqNeonGreen,
                        inactiveTrackColor = EqConsoleBorder,
                    ),
                    modifier = Modifier.testTag("eq_virtualizer_slider"),
                )

                HorizontalDivider(color = EqConsoleBorder, modifier = Modifier.padding(vertical = 8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Audio Mono",
                            style = MaterialTheme.typography.bodyLarge,
                            color = SonoraTextPrimary,
                        )
                        Text(
                            text = "Combina L + R por igual (ideal si usas un solo auricular)",
                            style = MaterialTheme.typography.bodySmall,
                            color = SonoraTextSecondary,
                        )
                    }
                    Switch(
                        checked = equalizer.monoEnabled,
                        onCheckedChange = onSetMono,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = SonoraTextPrimary,
                            checkedTrackColor = EqNeonGreen.copy(alpha = 0.72f),
                        ),
                        modifier = Modifier.testTag("eq_mono_switch"),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EqPresetsSheet(
    equalizer: EqualizerState,
    onSelectBuiltIn: (Int) -> Unit,
    onSelectCustom: (Int) -> Unit,
    onDeleteCustom: (Int) -> Unit,
    onOpenSave: () -> Unit,
    onResetFlat: () -> Unit,
    onDismiss: () -> Unit,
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.GraphicEq, contentDescription = null, tint = EqNeonGreen)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Preajustes EQ", style = MaterialTheme.typography.titleLarge, color = SonoraTextPrimary)
                }
                TextButton(onClick = onOpenSave) {
                    Icon(Icons.Outlined.Save, contentDescription = null, tint = EqNeonGreen, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Guardar", color = EqNeonGreen)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (equalizer.customPresets.isNotEmpty()) {
                    item {
                        Text(
                            text = "Guardados por ti",
                            style = MaterialTheme.typography.labelMedium,
                            color = EqNeonGreen,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                    itemsIndexed(equalizer.customPresets) { idx, custom ->
                        val selected = equalizer.currentPresetIndex == -(100 + idx)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) EqNeonGreen.copy(alpha = 0.14f) else SonoraSurfaceCard,
                            border = BorderStroke(1.dp, if (selected) EqNeonGreen else SonoraDivider),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectCustom(idx) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = custom.name,
                                    color = SonoraTextPrimary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                )
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = EqNeonGreen, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                IconButton(
                                    onClick = { onDeleteCustom(idx) },
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Eliminar preajuste",
                                        tint = SonoraTextMuted,
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Integrados",
                            style = MaterialTheme.typography.labelMedium,
                            color = SonoraTextSecondary,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                }

                itemsIndexed(equalizer.presetNames) { idx, name ->
                    val selected = equalizer.currentPresetIndex == idx
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) EqNeonGreen.copy(alpha = 0.14f) else SonoraSurfacePill,
                        border = BorderStroke(
                            1.dp,
                            if (selected) EqNeonGreen else SonoraSurfacePillBorder,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectBuiltIn(idx) }
                            .testTag("eq_preset_item_$idx"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = name,
                                color = if (selected) EqNeonGreen else SonoraTextPrimary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = EqNeonGreen, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onResetFlat,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, SonoraDivider),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text("Restablecer plano", color = SonoraTextPrimary)
            }
        }
    }
}

private fun formatDbCompact(db: Float): String {
    if (abs(db) < 0.05f) return "0.0"
    val sign = if (db > 0f) "+" else ""
    return "$sign${String.format(Locale.US, "%.1f", db)}"
}
