package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.AnimatedThemeStyle
import com.example.data.AppThemeStyle
import com.example.data.BackgroundConfig
import com.example.data.BackgroundPreset
import com.example.data.NowPlayingStyle
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraPalettes
import com.example.ui.theme.SonoraSurfaceCard
import com.example.ui.theme.SonoraSurfacePill
import com.example.ui.theme.SonoraSurfacePillBorder
import com.example.ui.theme.SonoraSurfaceSheet
import com.example.ui.theme.SonoraTextMuted
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeStyleBottomSheet(
    currentStyle: AppThemeStyle,
    currentAnimatedTheme: AnimatedThemeStyle = AnimatedThemeStyle.BASS_PULSE,
    backgroundConfig: BackgroundConfig,
    nowPlayingStyle: NowPlayingStyle = NowPlayingStyle.COMPACT_WAVE,
    onSelectStyle: (AppThemeStyle) -> Unit,
    onSelectAnimatedTheme: (AnimatedThemeStyle) -> Unit = {},
    onSelectNowPlayingStyle: (NowPlayingStyle) -> Unit = {},
    onSelectBackgroundPreset: (BackgroundPreset) -> Unit,
    onPickCustomBackground: () -> Unit,
    onUpdateBackgroundConfig: ((BackgroundConfig) -> BackgroundConfig) -> Unit,
    onResetBackground: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val activePalette = SonoraPalettes.forStyle(currentStyle)
    val customFile = remember(backgroundConfig.customImagePath) {
        backgroundConfig.customImagePath?.takeIf { it.isNotBlank() }?.let { path ->
            File(path).takeIf { it.exists() && it.length() > 0L }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SonoraSurfaceSheet,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Palette,
                    contentDescription = null,
                    tint = SonoraMintAccent,
                    modifier = Modifier.size(26.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Estilos y fondos",
                        style = MaterialTheme.typography.titleLarge,
                        color = SonoraTextPrimary,
                    )
                    Text(
                        text = "Personaliza el tema y la imagen de fondo de Music 3000",
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraTextSecondary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // QUICK CUSTOM IMAGE PICKER (prominent right at top of Temas)
                item(key = "custom_bg_quick_card") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (backgroundConfig.preset == BackgroundPreset.CUSTOM && customFile != null) {
                            SonoraIndigoBadge.copy(alpha = 0.22f)
                        } else {
                            SonoraSurfaceCard
                        },
                        border = BorderStroke(
                            width = if (backgroundConfig.preset == BackgroundPreset.CUSTOM && customFile != null) 1.5.dp else 1.dp,
                            color = SonoraMintAccent.copy(alpha = 0.6f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onPickCustomBackground)
                            .testTag("theme_custom_image_quick_card"),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SonoraMintAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (customFile != null) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(customFile)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = "Imagen personalizada actual",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.AddPhotoAlternate,
                                        contentDescription = null,
                                        tint = SonoraMintAccent,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (customFile != null) "Imagen personalizada activa" else "Imagen personalizada",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = SonoraTextPrimary,
                                )
                                Text(
                                    text = if (customFile != null) {
                                        "Toca para cambiar tu foto de fondo"
                                    } else {
                                        "Pon cualquier foto de tu galería como fondo"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SonoraTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (customFile != null) {
                                TextButton(
                                    onClick = onResetBackground,
                                    modifier = Modifier.testTag("theme_custom_image_remove"),
                                ) {
                                    Text("Quitar", color = SonoraTextMuted)
                                }
                            } else {
                                Text(
                                    text = "Elegir",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = SonoraMintAccent,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                            }
                        }
                    }
                }

                // SECTION 0: Audio-reactive animated themes (incl. full RGB Gamer)
                item(key = "animated_themes_section") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = SonoraSurfaceCard,
                        border = BorderStroke(1.dp, SonoraSurfacePillBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoFixHigh,
                                    contentDescription = null,
                                    tint = SonoraMintAccent,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Temas animados al ritmo",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = SonoraTextPrimary,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Reaccionan a bajos, silencios y subidas de volumen en tiempo real",
                                style = MaterialTheme.typography.bodySmall,
                                color = SonoraTextSecondary,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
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
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (selected) SonoraIndigoBadge.copy(alpha = 0.25f) else SonoraSurfacePill,
                                        border = BorderStroke(
                                            if (selected) 1.8.dp else 1.dp,
                                            if (selected) SonoraMintAccent else SonoraSurfacePillBorder,
                                        ),
                                        modifier = Modifier
                                            .width(120.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { onSelectAnimatedTheme(style) }
                                            .testTag("anim_theme_${style.name.lowercase()}"),
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(34.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(swatchBrush),
                                                contentAlignment = Alignment.TopEnd,
                                            ) {
                                                if (selected) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.CheckCircle,
                                                        contentDescription = "Activo",
                                                        tint = Color.White,
                                                        modifier = Modifier.padding(4.dp).size(16.dp),
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = style.displayName,
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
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
                        }
                    }
                }

                // SECTION 1: Customizable Background Wallpapers & Photo Picker
                item(key = "bg_section") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = SonoraSurfaceCard,
                        border = BorderStroke(1.dp, SonoraSurfacePillBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.Image,
                                        contentDescription = null,
                                        tint = SonoraMintAccent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Fondo de pantalla",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = SonoraTextPrimary,
                                    )
                                }
                                if (backgroundConfig.preset != BackgroundPreset.NONE) {
                                    TextButton(
                                        onClick = onResetBackground,
                                        modifier = Modifier.testTag("reset_background_button"),
                                    ) {
                                        Text("Quitar", color = SonoraTextMuted)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(BackgroundPreset.entries, key = { it.name }) { preset ->
                                    val isSelected = backgroundConfig.preset == preset
                                    val previewRes = when (preset) {
                                        BackgroundPreset.NEBULA -> R.drawable.img_bg_preset_nebula
                                        BackgroundPreset.WAVES -> R.drawable.img_bg_preset_waves
                                        BackgroundPreset.VINYL -> R.drawable.img_bg_preset_vinyl
                                        BackgroundPreset.NONE, BackgroundPreset.CUSTOM -> null
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(78.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                if (preset == BackgroundPreset.CUSTOM && customFile == null) {
                                                    onPickCustomBackground()
                                                } else {
                                                    onSelectBackgroundPreset(preset)
                                                }
                                            }
                                            .testTag("bg_preset_${preset.name.lowercase()}"),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 78.dp, height = 102.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .border(
                                                    width = if (isSelected) 2.5.dp else 1.dp,
                                                    color = if (isSelected) SonoraMintAccent else SonoraSurfacePillBorder,
                                                    shape = RoundedCornerShape(16.dp),
                                                )
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(activePalette.bgForestTop, activePalette.bgObsidian),
                                                    ),
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            when {
                                                previewRes != null -> {
                                                    Image(
                                                        painter = painterResource(id = previewRes),
                                                        contentDescription = preset.displayName,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize(),
                                                    )
                                                }
                                                preset == BackgroundPreset.CUSTOM && customFile != null -> {
                                                    AsyncImage(
                                                        model = ImageRequest.Builder(context)
                                                            .data(customFile)
                                                            .crossfade(true)
                                                            .build(),
                                                        contentDescription = preset.displayName,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize(),
                                                    )
                                                }
                                                preset == BackgroundPreset.CUSTOM -> {
                                                    Icon(
                                                        imageVector = Icons.Outlined.AddPhotoAlternate,
                                                        contentDescription = "Elegir foto de fondo",
                                                        tint = SonoraMintAccent,
                                                        modifier = Modifier.size(30.dp),
                                                    )
                                                }
                                                else -> {
                                                    // Theme gradient swatch
                                                    Box(
                                                        modifier = Modifier
                                                            .size(28.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                Brush.linearGradient(
                                                                    listOf(activePalette.indigoBadge, activePalette.mintAccent),
                                                                ),
                                                            ),
                                                    )
                                                }
                                            }

                                            if (isSelected) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(6.dp)
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.Black.copy(alpha = 0.6f)),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.CheckCircle,
                                                        contentDescription = "Fondo activo",
                                                        tint = SonoraMintAccent,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = preset.displayName,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            color = if (isSelected) SonoraMintAccent else SonoraTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedButton(
                                onClick = onPickCustomBackground,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("pick_custom_background_button"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, SonoraMintAccent.copy(alpha = 0.55f)),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = SonoraMintAccent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (customFile != null) "Cambiar mi imagen de fondo" else "Elegir imagen de mi galería",
                                    color = SonoraMintAccent,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }

                            if (backgroundConfig.preset != BackgroundPreset.NONE) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Oscurecimiento",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SonoraTextSecondary,
                                    )
                                    Text(
                                        text = "${(backgroundConfig.dimOverlay * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SonoraMintAccent,
                                    )
                                }
                                Slider(
                                    value = backgroundConfig.dimOverlay,
                                    onValueChange = { valDim ->
                                        onUpdateBackgroundConfig { it.copy(dimOverlay = valDim) }
                                    },
                                    valueRange = 0.1f..0.9f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = SonoraMintAccent,
                                        activeTrackColor = SonoraMintAccent,
                                    ),
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "Desenfoque" else "Suavizado de fondo",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SonoraTextSecondary,
                                    )
                                    Text(
                                        text = "${backgroundConfig.blurDp.toInt()} dp",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SonoraIndigoBadge,
                                    )
                                }
                                Slider(
                                    value = backgroundConfig.blurDp,
                                    onValueChange = { valBlur ->
                                        onUpdateBackgroundConfig { it.copy(blurDp = valBlur) }
                                    },
                                    valueRange = 0f..24f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = SonoraIndigoBadge,
                                        activeTrackColor = SonoraIndigoBadge,
                                    ),
                                )
                            }
                        }
                    }
                }

                // SECTION 1.5: Now Playing layout selector (Clásico / Onda)
                item(key = "player_layout_section") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = SonoraSurfaceCard,
                        border = BorderStroke(1.dp, SonoraSurfacePillBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Diseño del reproductor",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = SonoraTextPrimary,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                NowPlayingStyle.entries.forEach { styleOption ->
                                    val selected = styleOption == nowPlayingStyle
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) SonoraIndigoBadge.copy(alpha = 0.25f) else SonoraSurfacePill,
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) SonoraMintAccent else SonoraSurfacePillBorder,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { onSelectNowPlayingStyle(styleOption) }
                                            .testTag("player_layout_${styleOption.name.lowercase()}"),
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                                            Text(
                                                text = styleOption.displayName,
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                ),
                                                color = if (selected) SonoraMintAccent else SonoraTextPrimary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // SECTION 2: Theme color palettes header
                item(key = "styles_header") {
                    Text(
                        text = "Estilos de color",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = SonoraTextPrimary,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                    )
                }

                items(AppThemeStyle.entries, key = { it.name }) { style ->
                    val palette = SonoraPalettes.forStyle(style)
                    val selected = style == currentStyle
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onSelectStyle(style) }
                            .testTag("theme_style_${style.name.lowercase()}"),
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) SonoraIndigoBadge.copy(alpha = 0.16f) else SonoraSurfaceCard,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) SonoraMintAccent else SonoraSurfacePillBorder,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 56.dp, height = 44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(palette.bgForestTop, palette.bgObsidian),
                                        ),
                                    )
                                    .border(1.dp, palette.surfacePillBorder, RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(palette.indigoBadge),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(palette.mintAccent),
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = style.displayName,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    ),
                                    color = SonoraTextPrimary,
                                )
                                Text(
                                    text = style.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SonoraTextSecondary,
                                )
                            }

                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Estilo activo",
                                    tint = SonoraMintAccent,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SonoraSurfacePill,
                    contentColor = SonoraTextPrimary,
                ),
            ) {
                Text("Listo")
            }
        }
    }
}
