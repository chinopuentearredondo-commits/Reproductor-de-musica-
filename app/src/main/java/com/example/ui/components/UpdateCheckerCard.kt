package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.SonoraCoralAlert
import com.example.ui.theme.SonoraDivider
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraOnAccentDark
import com.example.ui.theme.SonoraSurfaceCard
import com.example.ui.theme.SonoraSurfacePill
import com.example.ui.theme.SonoraSurfacePillBorder
import com.example.ui.theme.SonoraTextMuted
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary
import com.example.updates.UpdateChecker
import com.example.updates.UpdateInfo
import com.example.updates.UpdateStatus
import com.example.updates.UpdateUiState

@Composable
fun UpdateCheckerCard(
    state: UpdateUiState,
    onSaveRepo: (String) -> Unit,
    onCheckNow: () -> Unit,
    onToggleAutoCheck: (Boolean) -> Unit,
    onOpenRelease: (String) -> Unit,
    onRefreshHistory: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var repoDraft by remember(state.githubRepo) { mutableStateOf(state.githubRepo) }
    var historyExpanded by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (historyExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "updates_history_chevron",
    )
    val status = state.status
    val hasUpdate = status is UpdateStatus.UpdateAvailable
    val isChecking = status is UpdateStatus.Checking
    val historyCount = state.releasesHistory.size

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = SonoraSurfaceCard.copy(alpha = if (SonoraSurfaceCard == androidx.compose.ui.graphics.Color.Black) 1f else 0.94f),
        border = BorderStroke(
            1.dp,
            if (hasUpdate) SonoraMintAccent.copy(alpha = 0.7f) else SonoraDivider,
        ),
        modifier = modifier.fillMaxWidth(),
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
                            if (hasUpdate) SonoraMintAccent.copy(alpha = 0.22f)
                            else SonoraSurfacePill,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SystemUpdate,
                        contentDescription = null,
                        tint = if (hasUpdate) SonoraMintAccent else SonoraIndigoBadge,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.updates_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = SonoraTextPrimary,
                    )
                    Text(
                        text = "Versión ${state.installedVersionName} · código ${state.installedVersionCode}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraTextSecondary,
                    )
                }
                when (status) {
                    is UpdateStatus.Checking -> CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = SonoraMintAccent,
                        strokeWidth = 2.dp,
                    )
                    is UpdateStatus.UpToDate -> Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Al día",
                        tint = SonoraMintAccent,
                        modifier = Modifier.size(22.dp),
                    )
                    is UpdateStatus.Error -> Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = "Error",
                        tint = SonoraCoralAlert,
                        modifier = Modifier.size(22.dp),
                    )
                    else -> {}
                }
            }

            when (status) {
                is UpdateStatus.UpdateAvailable -> {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SonoraMintAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, SonoraMintAccent.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Nueva versión disponible: ${status.info.tagName}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = SonoraMintAccent,
                            )
                            if (status.info.notes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = status.info.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SonoraTextPrimary,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { onOpenRelease(status.info.releaseUrl) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SonoraMintAccent,
                                    contentColor = SonoraOnAccentDark,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_update_download_button"),
                            ) {
                                Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Abrir descarga en GitHub", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                is UpdateStatus.UpToDate -> {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Estás al día con la última versión publicada en GitHub.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraMintAccent,
                    )
                }
                is UpdateStatus.Error -> {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = status.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraCoralAlert,
                    )
                }
                else -> {}
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = repoDraft,
                onValueChange = {
                    repoDraft = it
                    onSaveRepo(it)
                },
                label = { Text("Repositorio GitHub (usuario/repositorio)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SonoraMintAccent,
                    unfocusedBorderColor = SonoraSurfacePillBorder,
                    focusedTextColor = SonoraTextPrimary,
                    unfocusedTextColor = SonoraTextPrimary,
                    focusedLabelColor = SonoraMintAccent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_update_repo_input"),
            )

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    onSaveRepo(repoDraft)
                    onCheckNow()
                },
                enabled = !isChecking,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, SonoraMintAccent.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("settings_update_check_button"),
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, tint = SonoraMintAccent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isChecking) "Buscando…" else "Buscar actualización",
                    color = SonoraMintAccent,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SonoraSurfacePill.copy(alpha = if (SonoraSurfacePill == androidx.compose.ui.graphics.Color.Black) 1f else 0.55f),
                border = BorderStroke(1.dp, SonoraSurfacePillBorder.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                val next = !historyExpanded
                                historyExpanded = next
                                if (next && (state.releasesHistory.isEmpty() || state.historyFromCache)) {
                                    onRefreshHistory()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("settings_update_changelog_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = SonoraIndigoBadge,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Novedades y versiones",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = SonoraTextPrimary,
                            )
                            Text(
                                text = when {
                                    state.isLoadingHistory -> "Cargando historial de GitHub…"
                                    historyCount > 0 && state.historyFromCache -> "$historyCount versiones (caché offline)"
                                    historyCount > 0 -> "$historyCount versiones disponibles"
                                    else -> "Ver qué cambió en cada actualización"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = SonoraTextSecondary,
                            )
                        }
                        if (historyCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SonoraMintAccent.copy(alpha = 0.16f),
                                border = BorderStroke(0.8.dp, SonoraMintAccent.copy(alpha = 0.4f)),
                            ) {
                                Text(
                                    text = "$historyCount",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = SonoraMintAccent,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = if (historyExpanded) "Ocultar novedades" else "Mostrar novedades",
                            tint = SonoraTextSecondary,
                            modifier = Modifier
                                .size(22.dp)
                                .rotate(chevronRotation),
                        )
                    }

                    AnimatedVisibility(
                        visible = historyExpanded,
                        enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                        exit = fadeOut(tween(150)) + shrinkVertically(tween(180)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                        ) {
                            HorizontalDivider(color = SonoraDivider)
                            Spacer(modifier = Modifier.height(10.dp))

                            if (state.isLoadingHistory && historyCount == 0) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = SonoraMintAccent,
                                        strokeWidth = 2.dp,
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Consultando lanzamientos…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SonoraTextSecondary,
                                    )
                                }
                            } else if (historyCount == 0) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = state.historyError
                                            ?: "Aún no hay notas de versiones guardadas.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (state.historyError != null) SonoraCoralAlert else SonoraTextMuted,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    TextButton(
                                        onClick = { onRefreshHistory() },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("settings_update_changelog_retry"),
                                    ) {
                                        Icon(
                                            Icons.Outlined.Refresh,
                                            contentDescription = null,
                                            tint = SonoraMintAccent,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Reintentar carga", color = SonoraMintAccent)
                                    }
                                }
                            } else {
                                if (state.historyError != null) {
                                    Text(
                                        text = state.historyError,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SonoraTextMuted,
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 310.dp)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    state.releasesHistory.forEach { release ->
                                        ReleaseHistoryEntry(
                                            release = release,
                                            installedVersion = state.installedVersionName,
                                            onOpenRelease = onOpenRelease,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Avisar automáticamente",
                        style = MaterialTheme.typography.bodyLarge,
                        color = SonoraTextPrimary,
                    )
                    Text(
                        text = "Comprueba cada 12 h al abrir Ajustes",
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraTextMuted,
                    )
                }
                Switch(
                    checked = state.autoCheckEnabled,
                    onCheckedChange = onToggleAutoCheck,
                    modifier = Modifier.testTag("settings_update_auto_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SonoraTextPrimary,
                        checkedTrackColor = SonoraMintAccent.copy(alpha = 0.7f),
                    ),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.updates_play_safe_note),
                style = MaterialTheme.typography.labelSmall,
                color = SonoraTextMuted,
            )
        }
    }
}

@Composable
private fun ReleaseHistoryEntry(
    release: UpdateInfo,
    installedVersion: String,
    onOpenRelease: (String) -> Unit,
) {
    val comparison = remember(release.tagName, installedVersion) {
        UpdateChecker.compareVersions(release.tagName, installedVersion)
    }
    val isInstalled = comparison == 0
    val isNewer = comparison > 0
    val formattedNotes = remember(release.notes) {
        release.notes
            .lineSequence()
            .map { line ->
                val trimmed = line.trim()
                when {
                    trimmed.startsWith("- ") -> "• ${trimmed.removePrefix("- ").trim()}"
                    trimmed.startsWith("* ") -> "• ${trimmed.removePrefix("* ").trim()}"
                    else -> trimmed
                }
            }
            .filter { it.isNotEmpty() }
            .joinToString(separator = "\n")
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SonoraSurfaceCard,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                isNewer -> SonoraMintAccent.copy(alpha = 0.55f)
                isInstalled -> SonoraIndigoBadge.copy(alpha = 0.55f)
                else -> SonoraDivider
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = release.tagName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = SonoraTextPrimary,
                )
                if (isNewer || isInstalled) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isNewer) SonoraMintAccent.copy(alpha = 0.18f) else SonoraIndigoBadge.copy(alpha = 0.2f),
                    ) {
                        Text(
                            text = if (isNewer) "Nueva" else "Instalada",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isNewer) SonoraMintAccent else SonoraIndigoBadge,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                if (!release.publishedAt.isNullOrBlank()) {
                    Text(
                        text = release.publishedAt,
                        style = MaterialTheme.typography.labelSmall,
                        color = SonoraTextMuted,
                    )
                }
            }

            if (release.title.isNotBlank() && !release.title.equals(release.tagName, ignoreCase = true)) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = release.title,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = SonoraTextSecondary,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = formattedNotes.ifBlank { "Sin notas detalladas para esta versión." },
                style = MaterialTheme.typography.bodySmall,
                color = if (formattedNotes.isNotBlank()) SonoraTextPrimary else SonoraTextMuted,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = { onOpenRelease(release.releaseUrl) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInNew,
                        contentDescription = null,
                        tint = SonoraMintAccent,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Ver en GitHub",
                        style = MaterialTheme.typography.labelMedium,
                        color = SonoraMintAccent,
                    )
                }
            }
        }
    }
}
