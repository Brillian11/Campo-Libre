package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.GovernorState
import com.example.core.HardwareSnapshot
import com.example.core.LocalAppStrings

data class HeaderMenuAction(
    val label: String,
    val icon: ImageVector,
    val dividerBefore: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Dynamic global app header containing:
 * - App logo
 * - App name ("Campo Libre"), which smoothly hides while typing in the search bar
 * - Integrated search bar (shown on every page except Chat)
 * - Three-dot overflow menu with RAM/engine governor, theme toggle, and page-specific actions
 */
@Composable
fun DynamicNomadTopBar(
    showSearchBar: Boolean,
    searchQuery: String,
    searchPlaceholder: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    governorState: GovernorState,
    hardware: HardwareSnapshot,
    darkTheme: Boolean,
    isBusy: Boolean,
    busyLabel: String,
    onOpenGovernor: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenWidgets: () -> Unit = {},
    onOpenGames: () -> Unit = {},
    isServerRunning: Boolean = false,
    serverUrlLabel: String = "",
    connectedPeerName: String? = null,
    onToggleServer: () -> Unit = {},
    onOpenConnectServer: () -> Unit = {},
    showFilterButton: Boolean = false,
    activeFilterCount: Int = 0,
    onOpenFilter: () -> Unit = {},
    trailingBeforeMenu: (@Composable () -> Unit)? = null,
    extraMenuActions: List<HeaderMenuAction> = emptyList(),
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var showMenu by remember { mutableStateOf(false) }
    var isSearchExpanded by remember(searchPlaceholder) { mutableStateOf(searchQuery.isNotEmpty()) }
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val interactionSource = remember { MutableInteractionSource() }
    val isSearchFocused by interactionSource.collectIsFocusedAsState()
    val effectiveExpanded = showSearchBar && (isSearchExpanded || searchQuery.isNotEmpty())
    val showAppName = !effectiveExpanded

    BackHandler(enabled = effectiveExpanded) {
        onSearchQueryChange("")
        isSearchExpanded = false
        focusManager.clearFocus()
    }

    LaunchedEffect(isSearchExpanded, showSearchBar) {
        if (showSearchBar && isSearchExpanded) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val usedRamMb = (hardware.totalRamMb - hardware.availRamMb).coerceAtLeast(0L)
    val usedPct = ((usedRamMb.toFloat() / hardware.totalRamMb.coerceAtLeast(1L)) * 100f)
        .toInt()
        .coerceIn(0, 100)
    val engineSummary = governorState.activeSlot.displayName

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .padding(start = 12.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // App Logo (always visible)
            Image(
                painter = painterResource(id = R.drawable.ic_nomad_icon_1797788884076),
                contentDescription = stringResource(R.string.cd_app_logo),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
            )

            // App Name (collapses smoothly when search extends/is typed in)
            AnimatedVisibility(
                visible = showAppName,
                enter = expandHorizontally(expandFrom = Alignment.Start) + fadeIn(),
                exit = shrinkHorizontally(shrinkTowards = Alignment.Start) + fadeOut()
            ) {
                Text(
                    text = "Campo Libre",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 4.dp, end = 2.dp)
                )
            }

            if (!effectiveExpanded && trailingBeforeMenu == null) {
                Spacer(modifier = Modifier.weight(1f))
            }

            // Expandable Search Bar (hidden on Chat; sticks next to 3-dot menu as an icon until tapped)
            if (showSearchBar) {
                AnimatedVisibility(
                    visible = effectiveExpanded,
                    enter = expandHorizontally(expandFrom = Alignment.End) + fadeIn(),
                    exit = shrinkHorizontally(shrinkTowards = Alignment.End) + fadeOut(),
                    modifier = if (effectiveExpanded) Modifier.weight(1f) else Modifier
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp)
                            .heightIn(min = 42.dp)
                            .testTag("global_header_search_container"),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSearchFocused) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = if (isSearchFocused) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = searchPlaceholder,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    interactionSource = interactionSource,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = {
                                            onSearchSubmit()
                                            focusManager.clearFocus()
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester)
                                        .testTag("global_header_search_input")
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (searchQuery.isNotEmpty()) {
                                        onSearchQueryChange("")
                                    } else {
                                        isSearchExpanded = false
                                        focusManager.clearFocus()
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("global_header_search_clear")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = if (searchQuery.isNotEmpty()) s.clearSearch else s.closeSearch,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (!effectiveExpanded) {
                    IconButton(
                        onClick = { isSearchExpanded = true },
                        modifier = Modifier.testTag("global_header_search_icon")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = s.search,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Games shortcut right next to Search when there is no trailing pill (non-Ask tabs)
            if (trailingBeforeMenu == null) {
                AnimatedVisibility(
                    visible = !effectiveExpanded,
                    enter = expandHorizontally(expandFrom = Alignment.End) + fadeIn(),
                    exit = shrinkHorizontally(shrinkTowards = Alignment.End) + fadeOut()
                ) {
                    IconButton(
                        onClick = onOpenGames,
                        modifier = Modifier.testTag("global_header_games")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = s.openGames,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Optional Filter icon button right next to Search (used on Store)
            if (showFilterButton) {
                IconButton(
                    onClick = onOpenFilter,
                    modifier = Modifier.testTag("global_header_filter_icon")
                ) {
                    Box {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = s.openFilters,
                            tint = if (activeFilterCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        if (activeFilterCount > 0) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .align(Alignment.TopEnd)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }

            // Optional contextual action right before the three-dot menu (e.g., AI model picker on Ask)
            // Keep the Games button tucked directly next to the model dropdown pill with no gap.
            if (trailingBeforeMenu != null) {
                Row(
                    modifier = if (!effectiveExpanded) Modifier.weight(1f) else Modifier,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.End)
                ) {
                    AnimatedVisibility(
                        visible = !effectiveExpanded,
                        enter = expandHorizontally(expandFrom = Alignment.End) + fadeIn(),
                        exit = shrinkHorizontally(shrinkTowards = Alignment.End) + fadeOut()
                    ) {
                        IconButton(
                            onClick = onOpenGames,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("global_header_games")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SportsEsports,
                                contentDescription = s.openGames,
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Box(
                        modifier = Modifier.weight(1f, fill = false),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        trailingBeforeMenu()
                    }
                }
            }

            // Three-dot overflow menu at the end (fixed 48.dp slot so long trailing pills never shrink it)
            Box(modifier = Modifier.width(48.dp)) {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("global_header_more_menu")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = s.moreOptions,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(s.engineAndRam, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "$engineSummary · $usedPct% RAM",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        leadingIcon = { Icon(Icons.Rounded.Memory, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onOpenGovernor()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (darkTheme) s.lightMode else s.darkMode) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            showMenu = false
                            onToggleTheme()
                        }
                    )
                    if (extraMenuActions.isNotEmpty()) {
                        HorizontalDivider()
                        extraMenuActions.forEach { action ->
                            if (action.dividerBefore) {
                                HorizontalDivider()
                            }
                            DropdownMenuItem(
                                text = { Text(action.label) },
                                leadingIcon = { Icon(action.icon, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    action.onClick()
                                }
                            )
                        }
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    if (isServerRunning) s.stopFieldServer else s.startFieldServer,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    if (isServerRunning) serverUrlLabel.ifBlank { s.sharingOnWifi }
                                    else s.shareLibraryOnWifi,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isServerRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.WifiTethering,
                                contentDescription = null,
                                tint = if (isServerRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = {
                            showMenu = false
                            onToggleServer()
                        },
                        modifier = Modifier.testTag("global_header_toggle_server")
                    )
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(s.connectToServer, style = MaterialTheme.typography.bodyMedium)
                                if (!connectedPeerName.isNullOrBlank()) {
                                    Text(
                                        "${s.connectedPrefix}$connectedPeerName",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Wifi,
                                contentDescription = null,
                                tint = if (!connectedPeerName.isNullOrBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = {
                            showMenu = false
                            onOpenConnectServer()
                        },
                        modifier = Modifier.testTag("global_header_connect_server")
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Widgets") },
                        leadingIcon = { Icon(Icons.Rounded.Widgets, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onOpenWidgets()
                        },
                        modifier = Modifier.testTag("global_header_widgets_item")
                    )
                    DropdownMenuItem(
                        text = { Text(s.settingsTitle) },
                        leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onOpenSettings()
                        },
                        modifier = Modifier.testTag("global_header_settings_item")
                    )
                }
            }
        }

        if (isBusy) {
            Column {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary
                )
                if (busyLabel.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = busyLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        } else {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
