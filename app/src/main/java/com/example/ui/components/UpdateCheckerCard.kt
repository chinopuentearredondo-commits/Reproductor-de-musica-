package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.updates.UpdateStatus
import com.example.updates.UpdateUiState

@Composable
fun UpdateCheckerCard(
    state: UpdateUiState,
    onSaveRepo: (String) -> Unit,
    onCheckNow: () -> Unit,
    onToggleAutoCheck: (Boolean) -> Unit,
    onOpenRelease: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var repoDraft by remember(state.githubRepo) { mutableStateOf(state.githubRepo) }
    val status = state.status
    val hasUpdate = status is UpdateStatus.UpdateAvailable
    val isChecking = status is UpdateStatus.Checking

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = SonoraSurfaceCard.copy(alpha = 0.94f),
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
