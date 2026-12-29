package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.LauncherUiState
import com.example.model.PackageStatus
import com.example.ui.components.ArchiveContentsSheet
import com.example.ui.components.HeroBanner
import com.example.ui.components.PackageStatusCard
import com.example.ui.components.RuntimeRequiredSheet

@Composable
fun LauncherScreen(
    uiState: LauncherUiState,
    onImportClick: () -> Unit,
    onStartGameClick: () -> Unit,
    onInspectArchiveClick: () -> Unit,
    onRescanArchiveClick: () -> Unit,
    onClearPackageClick: () -> Unit,
    onOpenRuntimeInfoClick: () -> Unit,
    onDismissRuntimeSheet: () -> Unit,
    onDismissArchiveSheet: () -> Unit,
    onArchiveSearchQueryChanged: (String) -> Unit
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
    val glowPrimary = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    val glowSecondary = MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f)

    val (statusLabel, accentColor, isPulsing) = when (uiState.status) {
        PackageStatus.Empty -> Triple(
            stringResource(R.string.status_chip_awaiting),
            MaterialTheme.colorScheme.primary,
            false
        )
        PackageStatus.Validating -> Triple(
            stringResource(R.string.status_chip_validating),
            MaterialTheme.colorScheme.primary,
            true
        )
        is PackageStatus.Imported -> Triple(
            stringResource(R.string.status_chip_ready),
            MaterialTheme.colorScheme.secondary,
            false
        )
        is PackageStatus.Error -> Triple(
            stringResource(R.string.status_chip_error),
            MaterialTheme.colorScheme.error,
            false
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Subtle tactical blueprint grid & ambient radial lighting
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(glowPrimary, Color.Transparent),
                    center = Offset(size.width * 0.2f, size.height * 0.08f),
                    radius = size.width * 0.9f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(glowSecondary, Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.65f),
                    radius = size.width * 0.8f
                )
            )
            val step = 36.dp.toPx()
            var x = 0f
            while (x <= size.width) {
                drawLine(
                    color = gridColor,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1f
                )
                x += step
            }
            var y = 0f
            while (y <= size.height) {
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f
                )
                y += step
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val isWideScreen = maxWidth >= 720.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val maxContentWidth = if (isWideScreen) 960.dp else 560.dp

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = maxContentWidth),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Top Command Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(
                                        color = accentColor,
                                        shape = MaterialTheme.shapes.extraSmall
                                    )
                            )
                            Text(
                                text = stringResource(R.string.header_brand_title),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Surface(
                                shape = MaterialTheme.shapes.extraSmall,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Text(
                                    text = stringResource(R.string.header_brand_subtitle),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = onOpenRuntimeInfoClick,
                            modifier = Modifier.testTag("runtime_info_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = stringResource(R.string.cd_runtime_info),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    if (isWideScreen) {
                        // Two-pane layout for tablets & unfolded foldables
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(1.05f),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                HeroBanner(
                                    statusLabel = statusLabel,
                                    accentColor = accentColor,
                                    isPulsing = isPulsing
                                )
                                ActionDock(
                                    hasPackage = uiState.activePackage != null,
                                    isValidating = uiState.status is PackageStatus.Validating,
                                    canStartGame = uiState.canStartGame,
                                    runtimeNotice = uiState.runtimeNotice,
                                    onImportClick = onImportClick,
                                    onStartGameClick = onStartGameClick
                                )
                                SpecFooter()
                            }
                            PackageStatusCard(
                                status = uiState.status,
                                onInspectArchive = onInspectArchiveClick,
                                onRescanArchive = onRescanArchiveClick,
                                onClearPackage = onClearPackageClick,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        // Compact single-column layout for phones
                        HeroBanner(
                            statusLabel = statusLabel,
                            accentColor = accentColor,
                            isPulsing = isPulsing
                        )

                        PackageStatusCard(
                            status = uiState.status,
                            onInspectArchive = onInspectArchiveClick,
                            onRescanArchive = onRescanArchiveClick,
                            onClearPackage = onClearPackageClick
                        )

                        ActionDock(
                            hasPackage = uiState.activePackage != null,
                            isValidating = uiState.status is PackageStatus.Validating,
                            canStartGame = uiState.canStartGame,
                            runtimeNotice = uiState.runtimeNotice,
                            onImportClick = onImportClick,
                            onStartGameClick = onStartGameClick
                        )

                        SpecFooter()
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }

    val activePackage = uiState.activePackage
    val inspection = activePackage?.inspection
    if (uiState.showArchiveSheet && activePackage != null && inspection != null) {
        ArchiveContentsSheet(
            packageName = activePackage.displayName,
            inspection = inspection,
            searchQuery = uiState.archiveSearchQuery,
            onSearchQueryChanged = onArchiveSearchQueryChanged,
            onDismiss = onDismissArchiveSheet
        )
    }

    if (uiState.showRuntimeSheet) {
        RuntimeRequiredSheet(
            activePackage = activePackage,
            onDismiss = onDismissRuntimeSheet
        )
    }
}

@Composable
private fun ActionDock(
    hasPackage: Boolean,
    isValidating: Boolean,
    canStartGame: Boolean,
    runtimeNotice: String?,
    onImportClick: () -> Unit,
    onStartGameClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Inline runtime notice when START GAME has been tapped
        AnimatedVisibility(
            visible = runtimeNotice != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut()
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = runtimeNotice.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.testTag("runtime_notice_text")
                    )
                }
            }
        }

        if (!hasPackage) {
            Button(
                onClick = onImportClick,
                enabled = !isValidating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("import_game_data_button"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.FileUpload,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_import_game_data),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            OutlinedButton(
                onClick = onStartGameClick,
                enabled = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("start_game_button"),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_start_game),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        } else {
            Button(
                onClick = onStartGameClick,
                enabled = canStartGame,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("start_game_button"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_start_game),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            OutlinedButton(
                onClick = onImportClick,
                enabled = !isValidating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("import_game_data_button"),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Icon(
                    imageVector = Icons.Filled.FileUpload,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_replace_game_data),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun SpecFooter() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FooterToken(text = stringResource(R.string.footer_saf))
        FooterDot()
        FooterToken(text = stringResource(R.string.footer_max_size))
        FooterDot()
        FooterToken(text = stringResource(R.string.footer_format))
    }
}

@Composable
private fun FooterToken(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun FooterDot() {
    Text(
        text = "  ·  ",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    )
}
