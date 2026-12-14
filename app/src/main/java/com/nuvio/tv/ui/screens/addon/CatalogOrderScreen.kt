@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.addon

import com.nuvio.tv.ui.v2.components.ArcOwnButton
import com.nuvio.tv.ui.v2.components.arcSurfaceColor
import com.nuvio.tv.data.mediaserver.ServerCatalog
import com.nuvio.tv.ui.theme.NuvioMotion
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.screens.settings.SettingsPageAtmosphere
import com.nuvio.tv.ui.screens.settings.SettingsStandaloneScaffold
import com.nuvio.tv.ui.screens.settings.SettingsTogglePill
import com.nuvio.tv.ui.screens.settings.SettingsToggleRow
import com.nuvio.tv.ui.screens.settings.settingsItemShape
import com.nuvio.tv.ui.screens.settings.settingsSubmenuCardColor
import com.nuvio.tv.ui.screens.settings.settingsSubmenuSurface
import com.nuvio.tv.ui.screens.settings.isV2Settings
import com.nuvio.tv.ui.v2.components.NuvioActionPill
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.graphics.Color

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Switch
import androidx.tv.material3.SwitchDefaults
import androidx.tv.material3.Text
import com.nuvio.tv.ui.components.LoadingIndicator
import com.nuvio.tv.ui.components.TvReorderList
import com.nuvio.tv.ui.components.tvReorderDisabledFocusBorder
import com.nuvio.tv.ui.screens.settings.SettingsVerticalScrollIndicators
import androidx.compose.ui.res.stringResource
import com.nuvio.tv.R
import kotlinx.coroutines.delay

@Composable
fun CatalogOrderScreen(
    viewModel: CatalogOrderViewModel = hiltViewModel(),
    onBackPress: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    // Live TV fork: adding and changing Live TV / Sports rows.
    val rowsSetup: com.nuvio.tv.livetv.home.HomeRowsSetupViewModel = hiltViewModel()
    var addingRow by remember { mutableStateOf(false) }
    var editingRowId by remember { mutableStateOf<String?>(null) }
    val liveRows by rowsSetup.rows.collectAsState()
    val emptyRowIds by rowsSetup.emptyRowIds.collectAsState()
    val playlistNames by rowsSetup.playlistNames.collectAsState()
    if (addingRow) {
        com.nuvio.tv.livetv.home.AddHomeRowDialog(viewModel = rowsSetup, onDismiss = { addingRow = false })
    }
    editingRowId?.let { id ->
        val row = liveRows.firstOrNull { it.id == id }
        if (row == null) editingRowId = null
        else com.nuvio.tv.livetv.home.HomeRowOptionsDialog(row = row, viewModel = rowsSetup, onDismiss = { editingRowId = null })
    }
    // Live TV fork: Add a row, and naming rows with their playlist, under the header.
    val liveRowHeaderExtras: @Composable () -> Unit = {
        AddLiveRowCard(onClick = { addingRow = true })
        Spacer(modifier = Modifier.height(NuvioTheme.spacing.sm))
        com.nuvio.tv.ui.screens.settings.SettingsToggleRow(
            title = stringResource(R.string.home_rows_playlist_names),
            subtitle = stringResource(R.string.home_rows_playlist_names_hint),
            checked = playlistNames,
            onToggle = { rowsSetup.setPlaylistNames(!playlistNames) }
        )
        Spacer(modifier = Modifier.height(NuvioTheme.spacing.lg))
    }
    val pinToMoveNotice = stringResource(R.string.catalog_order_pin_to_move_toast)
    var pinnedNoticeMessage by remember { mutableStateOf<String?>(null) }
    var pinnedNoticeNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(pinnedNoticeNonce) {
        if (pinnedNoticeMessage != null) {
            delay(3_000)
            pinnedNoticeMessage = null
        }
    }

    BackHandler(enabled = uiState.movingKey == null) {
        onBackPress()
    }

    SettingsPageAtmosphere()
    Box(modifier = Modifier.fillMaxSize()) {
        SettingsStandaloneScaffold(
            title = stringResource(R.string.catalog_order_title),
            subtitle = stringResource(R.string.catalog_order_subtitle)
        ) {
            when {
                uiState.isLoading -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        CatalogOrderHeader(
                            followAddonsOrder = uiState.followAddonsOrder,
                            movingKey = uiState.movingKey,
                            onToggleFollowAddons = viewModel::toggleFollowAddonsOrder,
                            onAddLiveRow = { addingRow = true },
                            playlistNames = playlistNames,
                            onTogglePlaylistNames = { rowsSetup.setPlaylistNames(!playlistNames) },
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            LoadingIndicator()
                        }
                    }
                }

                uiState.items.isEmpty() -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        CatalogOrderHeader(
                            followAddonsOrder = uiState.followAddonsOrder,
                            movingKey = uiState.movingKey,
                            onToggleFollowAddons = viewModel::toggleFollowAddonsOrder,
                            onAddLiveRow = { addingRow = true },
                            playlistNames = playlistNames,
                            onTogglePlaylistNames = { rowsSetup.setPlaylistNames(!playlistNames) },
                        )
                        Text(
                            text = stringResource(R.string.catalog_order_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            color = NuvioTheme.colors.TextSecondary,
                        )
                    }
                }

                else -> {
                    val reorderScrollState = rememberScrollState()
                    val movingItem = uiState.movingKey?.let { movingKey ->
                        uiState.items.firstOrNull { it.key == movingKey }
                    }
                    Box(modifier = Modifier.fillMaxSize()) {
                        TvReorderList(
                            items = uiState.items,
                            key = { it.key },
                            canMove = { it.canMove && uiState.movingKey == null },
                            movingKey = uiState.movingKey,
                            onStartMove = viewModel::enterMoveMode,
                            onMoveBy = viewModel::moveDuringDrag,
                            onConfirmMove = { viewModel.confirmMove() },
                            onCancelMove = { viewModel.cancelMove() },
                            modifier = Modifier.fillMaxSize(),
                            scrollState = reorderScrollState,
                            contentPadding = PaddingValues(
                                top = NuvioTheme.spacing.xs,
                                bottom = NuvioTheme.spacing.xl,
                            ),
                            header = {
                                CatalogOrderHeader(
                                    followAddonsOrder = uiState.followAddonsOrder,
                                    movingKey = uiState.movingKey,
                                    onToggleFollowAddons = viewModel::toggleFollowAddonsOrder,
                                    onAddLiveRow = { addingRow = true },
                                    playlistNames = playlistNames,
                                    onTogglePlaylistNames = { rowsSetup.setPlaylistNames(!playlistNames) },
                                )
                            },
                            useHeaderAwareBringIntoView = true,
                            scrollToTopOnEdgeItem = true,
                        ) { item, isMoving, onStartMove, onConfirmMove ->
                            CatalogOrderCard(
                                item = item,
                                isMoving = isMoving,
                                onStartMove = onStartMove,
                                onConfirmMove = onConfirmMove,
                                onPinnedMoveAttempt = {
                                    pinnedNoticeMessage = pinToMoveNotice
                                    pinnedNoticeNonce++
                                },
                                onToggleEnabled = { viewModel.toggleCatalogEnabled(item.disableKey) },
                                actionsEnabled = uiState.movingKey == null || isMoving,
                                onEdit = item.liveRow?.let { r -> { editingRowId = r.id } },
                                hiddenEmpty = item.liveRow?.id?.let { it in emptyRowIds } == true,
                            )
                        }
                        SettingsVerticalScrollIndicators(
                            state = reorderScrollState,
                            suppressBackward = movingItem != null && !movingItem.canMoveUp,
                            suppressForward = movingItem != null && !movingItem.canMoveDown,
                            forceBackward = movingItem?.canMoveUp == true,
                            forceForward = movingItem?.canMoveDown == true
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = pinnedNoticeMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = NuvioTheme.spacing.xxxl, vertical = NuvioTheme.spacing.xl),
        ) {
            val visibleMessage = pinnedNoticeMessage ?: return@AnimatedVisibility
            Surface(
                shape = settingsItemShape(NuvioTheme.radii.md),
                colors = SurfaceDefaults.colors(containerColor = arcSurfaceColor(NuvioTheme.colors.BackgroundElevated)),
                border = Border(
                    border = BorderStroke(NuvioTheme.spacing.hairline, NuvioTheme.colors.Border),
                    shape = settingsItemShape(NuvioTheme.radii.md),
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = NuvioTheme.spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = NuvioTheme.colors.Secondary,
                    )
                    Text(
                        text = visibleMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = NuvioTheme.colors.TextPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun CatalogOrderHeader(
    followAddonsOrder: Boolean,
    movingKey: String?,
    onToggleFollowAddons: (Boolean) -> Unit,
    onAddLiveRow: () -> Unit = {},
    playlistNames: Boolean = false,
    onTogglePlaylistNames: () -> Unit = {},
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.catalog_order_title),
            style = MaterialTheme.typography.headlineLarge,
            color = NuvioTheme.colors.TextPrimary,
        )
        Spacer(modifier = Modifier.height(NuvioTheme.spacing.sm))
        Text(
            text = stringResource(R.string.catalog_order_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = NuvioTheme.colors.TextSecondary,
        )
        Spacer(modifier = Modifier.height(NuvioTheme.spacing.lg))
        SettingsToggleRow(
            title = stringResource(R.string.catalog_order_follow_addons),
            subtitle = stringResource(R.string.catalog_order_follow_addons_desc),
            checked = followAddonsOrder,
            onToggle = {
                if (movingKey == null) {
                    onToggleFollowAddons(!followAddonsOrder)
                }
            }
        )
        // Live TV fork: add a Live TV or Sports row.
        Spacer(modifier = Modifier.height(NuvioTheme.spacing.lg))
        AddLiveRowCard(onClick = { if (movingKey == null) onAddLiveRow() })
        // Live TV fork: rows from a playlist's group or category, named with the playlist.
        Spacer(modifier = Modifier.height(NuvioTheme.spacing.sm))
        SettingsToggleRow(
            title = stringResource(R.string.home_rows_playlist_names),
            subtitle = stringResource(R.string.home_rows_playlist_names_hint),
            checked = playlistNames,
            onToggle = { if (movingKey == null) onTogglePlaylistNames() }
        )
        Spacer(modifier = Modifier.height(NuvioTheme.spacing.lg))
    }
}

@Composable
private fun CatalogOrderCard(
    item: CatalogOrderItem,
    isMoving: Boolean,
    onStartMove: () -> Unit,
    onConfirmMove: () -> Unit,
    onPinnedMoveAttempt: () -> Unit,
    onToggleEnabled: () -> Unit,
    actionsEnabled: Boolean,
    onEdit: (() -> Unit)? = null,
    /** Live TV fork: a row left off Home for now, having nothing to show. */
    hiddenEmpty: Boolean = false,
) {
    val v2 = isV2Settings()
    val cardShape = settingsItemShape(NuvioTheme.radii.md)
    val cardColor by animateColorAsState(
        targetValue = when {
            isMoving -> NuvioTheme.colors.FocusBackground
            v2 -> Color.Transparent
            else -> settingsSubmenuCardColor(NuvioTheme.colors.BackgroundCard)
        },
        animationSpec = NuvioMotion.focusTween(),
        label = "catalogOrderCardColor",
    )
    val cardBorder = if (isMoving) {
        BorderStroke(NuvioTheme.spacing.xxs, NuvioTheme.colors.FocusRing)
    } else {
        null
    }

    Card(
        modifier = Modifier.fillMaxWidth().settingsSubmenuSurface(NuvioTheme.radii.md),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = cardShape,
        border = cardBorder,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val live = item.liveRow
                val typeText = when (live?.kind) {
                    com.nuvio.tv.livetv.home.HomeLiveRow.KIND_SPORTS -> stringResource(R.string.home_rows_type_sports)
                    com.nuvio.tv.livetv.home.HomeLiveRow.KIND_CHANNELS -> stringResource(R.string.home_rows_type_live)
                    com.nuvio.tv.livetv.home.HomeLiveRow.KIND_VOD -> stringResource(R.string.home_rows_type_vod)
                    else -> item.typeLabel.toDisplayTypeLabel()
                }
                Text(
                    text = if (ServerCatalog.isServerKey(item.key)) {
                        item.catalogName
                    } else {
                        "${item.catalogName} - $typeText"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (item.isDisabled) NuvioTheme.colors.TextSecondary else NuvioTheme.colors.TextPrimary
                )
                Spacer(modifier = Modifier.height(NuvioTheme.spacing.xs))
                val subtitle = if (item.isPinnedToTop) {
                    "${item.addonName} • ${stringResource(R.string.catalog_order_pinned_to_top)}"
                } else when (live?.kind) {
                    com.nuvio.tv.livetv.home.HomeLiveRow.KIND_SPORTS -> stringResource(
                        R.string.home_rows_desc_sports,
                        stringResource(if (live.startingSoon) R.string.home_rows_pick_sports_all_hint else R.string.home_rows_type_sports),
                        live.limit
                    )
                    Spacer(modifier = Modifier.height(NuvioTheme.spacing.xs))
                    val subtitle = if (item.isPinnedToTop) {
                        "${item.addonName} • ${stringResource(R.string.catalog_order_pinned_to_top)}"
                    } else when (live?.kind) {
                        com.nuvio.tv.livetv.home.HomeLiveRow.KIND_SPORTS -> stringResource(
                            R.string.home_rows_desc_sports,
                            stringResource(if (live.startingSoon) R.string.home_rows_pick_sports_all_hint else R.string.home_rows_type_sports),
                            live.limit
                        )
                        com.nuvio.tv.livetv.home.HomeLiveRow.KIND_CHANNELS -> stringResource(
                            R.string.home_rows_desc_channels, stringResource(R.string.home_rows_type_live), live.limit
                        )
                        com.nuvio.tv.livetv.home.HomeLiveRow.KIND_VOD -> stringResource(
                            R.string.home_rows_desc_vod, stringResource(R.string.home_rows_type_vod), live.limit
                        )
                        com.nuvio.tv.livetv.home.HomeLiveRow.KIND_DOWNLOADS -> stringResource(R.string.home_rows_pick_downloads_hint)
                        com.nuvio.tv.livetv.home.HomeLiveRow.KIND_RECORDINGS -> stringResource(R.string.home_rows_pick_recordings_hint)
                        else -> item.addonName
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.catalog_order_disabled_on_home),
                            style = MaterialTheme.typography.labelSmall,
                            color = NuvioTheme.colors.Error,
                            maxLines = 1
                        )
                    }
                    if (hiddenEmpty && !item.isDisabled) {
                        Spacer(modifier = Modifier.height(NuvioTheme.spacing.xs))
                        Text(
                            text = stringResource(R.string.home_rows_hidden_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = NuvioTheme.colors.TextTertiary
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Live TV fork: a Live TV or Sports row's options.
                if (onEdit != null) {
                    CatalogOrderButton(
                        onClick = { if (actionsEnabled && !isMoving) onEdit() },
                        enabled = actionsEnabled && !isMoving
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = stringResource(R.string.home_rows_edit)
                        )
                    }
                }
                val toggleLabel = stringResource(
                    if (item.isDisabled) R.string.catalog_order_enable else R.string.catalog_order_disable
                )
                val toggleSemantics = Modifier.semantics {
                    role = Role.Switch
                    contentDescription = toggleLabel
                    toggleableState = if (item.isDisabled) ToggleableState.Off else ToggleableState.On
                }
                val onToggleClick: () -> Unit = {
                    if (actionsEnabled && !isMoving) onToggleEnabled()
                }
                if (v2) {
                    var toggleFocused by remember { mutableStateOf(false) }
                    NuvioActionPill(onClick = onToggleClick,
                        modifier = toggleSemantics.onFocusChanged { toggleFocused = it.isFocused }) {
                        SettingsTogglePill(checked = !item.isDisabled, enabled = true,
                            onPill = com.nuvio.tv.ui.v2.components.arcShowsPill(toggleFocused))
                    }
                } else {
                    Surface(
                        onClick = onToggleClick,
                        modifier = toggleSemantics,
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = Color.Transparent,
                            focusedContainerColor = NuvioTheme.colors.FocusBackground
                        ),
                        border = ClickableSurfaceDefaults.border(
                            focusedBorder = Border(
                                border = NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs),
                                shape = cardShape
                            )
                        ),
                        shape = ClickableSurfaceDefaults.shape(cardShape),
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Switch(
                                checked = !item.isDisabled,
                                onCheckedChange = null,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = NuvioTheme.colors.Secondary,
                                    checkedTrackColor = NuvioTheme.colors.Secondary.copy(alpha = 0.3f)
                                )
                            )
                        }
                    }
                }
                if (item.isPinnedToTop) {
                    CatalogOrderButton(
                        onClick = onPinnedMoveAttempt,
                        enabled = actionsEnabled
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = stringResource(R.string.catalog_order_pinned),
                        )
                    }
                } else {
                    CatalogOrderButton(
                        onClick = if (isMoving) onConfirmMove else onStartMove,
                        enabled = isMoving || (item.canMove && actionsEnabled),
                        highlighted = isMoving
                    ) {
                        Icon(
                            imageVector = Icons.Default.Reorder,
                            contentDescription = stringResource(R.string.cd_reorder)
                        )
                    }
                }
            }
        }
    }
}

/** Live TV fork: the Add a row button at the top of the list. */
@Composable
private fun AddLiveRowCard(onClick: () -> Unit) {
    androidx.tv.material3.Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = androidx.tv.material3.CardDefaults.colors(
            containerColor = NuvioTheme.colors.BackgroundCard,
            focusedContainerColor = NuvioTheme.colors.FocusBackground
        ),
        border = androidx.tv.material3.CardDefaults.border(
            focusedBorder = Border(
                border = NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs),
                shape = RoundedCornerShape(NuvioTheme.radii.md)
            )
        ),
        shape = androidx.tv.material3.CardDefaults.shape(RoundedCornerShape(NuvioTheme.radii.md)),
        scale = androidx.tv.material3.CardDefaults.scale(focusedScale = 1f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = null, tint = NuvioTheme.colors.Primary)
            Spacer(modifier = Modifier.width(NuvioTheme.spacing.md))
            Column {
                Text(
                    text = stringResource(R.string.home_rows_add_button),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = NuvioTheme.colors.TextPrimary
                )
                Text(
                    text = stringResource(R.string.home_rows_add_button_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = NuvioTheme.colors.TextSecondary
                )
            }
        }
    }
}

private fun String.toDisplayTypeLabel(): String {
    return replaceFirstChar { ch ->
        if (ch.isLowerCase()) ch.titlecase() else ch.toString()
    }
}

@Composable
private fun CatalogOrderButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    if (isV2Settings()) {
        NuvioActionPill(
            onClick = onClick,
            enabled = enabled,
            containerColor = if (highlighted) NuvioTheme.colors.Secondary.copy(alpha = 0.24f) else null,
            content = content
        )
    } else {
        val shape = settingsItemShape(NuvioTheme.radii.md)
        ArcOwnButton(
            onClick = onClick,
            enabled = enabled,
            rest = if (highlighted) NuvioTheme.colors.Secondary else NuvioTheme.colors.BackgroundCard,
            ink = if (highlighted) NuvioTheme.colors.OnSecondary else NuvioTheme.colors.TextSecondary,
            focusedRest = if (highlighted) NuvioTheme.colors.SecondaryVariant else NuvioTheme.colors.FocusBackground,
            focusedInk = if (highlighted) NuvioTheme.colors.OnSecondary else NuvioTheme.colors.Primary,
            filled = highlighted,
            border = ButtonDefaults.border(
                focusedBorder = Border(
                    border = NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs),
                    shape = shape
                ),
                focusedDisabledBorder = tvReorderDisabledFocusBorder(shape)
            ),
            shape = shape,
            content = content
        )
    }
}
