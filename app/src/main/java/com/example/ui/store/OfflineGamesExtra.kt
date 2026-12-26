package com.example.ui.store

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.store.OfflineGameSaveStore.optIntList
import com.example.ui.store.OfflineGameSaveStore.optStringList
import com.example.ui.store.OfflineGameSaveStore.putIntList
import com.example.ui.store.OfflineGameSaveStore.putStringList
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

data class GameTopAction(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
    val active: Boolean = false,
    val requiresConfirm: Boolean = false,
    val confirmTitle: String = "",
    val confirmMessage: String = "",
    val confirmActionLabel: String = "Restart",
    val onClick: () -> Unit
)

enum class GameOutcomeKind { WIN, LOSE, DRAW }

data class GameOutcome(
    val kind: GameOutcomeKind,
    val title: String,
    val subtitle: String,
    val scoreSummary: String = "",
    val isNewRecord: Boolean = false,
    val recordLabel: String = "",
    val level: GameLevel = GameLevel.EASY,
    val onRestart: () -> Unit,
    val onNextLevel: (() -> Unit)? = null
)

@Stable
class GameTopBarState {
    var actions by mutableStateOf<List<GameTopAction>>(emptyList())
    var level by mutableStateOf(GameLevel.EASY)
    var levelChangeHandler by mutableStateOf<((GameLevel) -> Unit)?>(null)
    var outcome by mutableStateOf<GameOutcome?>(null)

    fun clearOutcome() {
        outcome = null
    }

    fun reportWin(
        subtitle: String,
        scoreSummary: String = "",
        isNewRecord: Boolean = false,
        recordLabel: String = "",
        onRestart: () -> Unit
    ) {
        val nextLevel = level.next()
        outcome = GameOutcome(
            kind = GameOutcomeKind.WIN,
            title = if (isNewRecord) "New Record!" else "Congratulations!",
            subtitle = subtitle,
            scoreSummary = scoreSummary,
            isNewRecord = isNewRecord,
            recordLabel = recordLabel,
            level = level,
            onRestart = {
                outcome = null
                onRestart()
            },
            onNextLevel = nextLevel?.let { target ->
                {
                    outcome = null
                    level = target
                    levelChangeHandler?.invoke(target)
                }
            }
        )
    }

    fun reportLose(
        subtitle: String,
        scoreSummary: String = "",
        isNewRecord: Boolean = false,
        recordLabel: String = "",
        onRestart: () -> Unit
    ) {
        outcome = GameOutcome(
            kind = GameOutcomeKind.LOSE,
            title = "Game Over",
            subtitle = subtitle,
            scoreSummary = scoreSummary,
            isNewRecord = isNewRecord,
            recordLabel = recordLabel,
            level = level,
            onRestart = {
                outcome = null
                onRestart()
            }
        )
    }

    fun reportDraw(
        subtitle: String,
        scoreSummary: String = "",
        onRestart: () -> Unit
    ) {
        outcome = GameOutcome(
            kind = GameOutcomeKind.DRAW,
            title = "Draw!",
            subtitle = subtitle,
            scoreSummary = scoreSummary,
            level = level,
            onRestart = {
                outcome = null
                onRestart()
            }
        )
    }
}

@Composable
fun OfflineGameHostDialog(
    game: OfflineGameId,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val topBar = remember(game) {
        GameTopBarState().apply {
            level = OfflineGameSaveStore.loadLevel(context, game)
        }
    }
    val saveRev = OfflineGameSaveStore.saveRevision
    val recordLabel = remember(saveRev, game) {
        OfflineGameSaveStore.getRecordLabel(context, game)
    }

    var showExitConfirm by remember(game) { mutableStateOf(false) }
    var pendingConfirmAction by remember(game) { mutableStateOf<GameTopAction?>(null) }

    BackHandler(enabled = !showExitConfirm && pendingConfirmAction == null) {
        showExitConfirm = true
    }

    Dialog(
        onDismissRequest = {
            if (pendingConfirmAction != null) {
                pendingConfirmAction = null
            } else {
                showExitConfirm = true
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top game chrome: Back + Title + Personal Record + all game menu controls
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { showExitConfirm = true },
                                modifier = Modifier.testTag("game_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back to games"
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(game.accentColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    game.icon,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = game.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${game.category} · Auto-saved offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (recordLabel != null) NomadTheme.colors.okContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (recordLabel != null) NomadTheme.colors.ok.copy(alpha = 0.6f)
                                    else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .testTag("game_personal_record_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EmojiEvents,
                                        contentDescription = "Personal record",
                                        tint = if (recordLabel != null) NomadTheme.colors.ok else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = recordLabel ?: "No record",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (recordLabel != null) NomadTheme.colors.ok else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            var levelPlaced = false
                            topBar.actions.forEach { action ->
                                GameTopActionChip(
                                    action = action,
                                    onTrigger = {
                                        if (action.requiresConfirm) {
                                            pendingConfirmAction = action
                                        } else {
                                            action.onClick()
                                        }
                                    }
                                )
                                if (action.id == "restart") {
                                    levelPlaced = true
                                    GameLevelDropdownChip(
                                        currentLevel = topBar.level,
                                        accentColor = game.accentColor,
                                        onSelectLevel = { lvl ->
                                            if (topBar.level != lvl) {
                                                topBar.level = lvl
                                                topBar.clearOutcome()
                                                OfflineGameSaveStore.saveLevel(context, game, lvl)
                                                topBar.levelChangeHandler?.invoke(lvl)
                                            }
                                        }
                                    )
                                }
                            }
                            if (!levelPlaced) {
                                GameLevelDropdownChip(
                                    currentLevel = topBar.level,
                                    accentColor = game.accentColor,
                                    onSelectLevel = { lvl ->
                                        if (topBar.level != lvl) {
                                            topBar.level = lvl
                                            topBar.clearOutcome()
                                            OfflineGameSaveStore.saveLevel(context, game, lvl)
                                            topBar.levelChangeHandler?.invoke(lvl)
                                        }
                                    }
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (game) {
                        OfflineGameId.SOLITAIRE -> SolitaireGameView(topBar)
                        OfflineGameId.MAHJONG -> MahjongGameView(topBar)
                        OfflineGameId.SUDOKU -> SudokuGameView(topBar)
                        OfflineGameId.REVERSI -> ReversiGameView(topBar)
                        OfflineGameId.LIGHTS_OUT -> LightsOutGameView(topBar)
                        OfflineGameId.SIMON_SIGNAL -> SimonGameView(topBar)
                        OfflineGameId.REACTION_TIMER -> ReactionTimerGameView(topBar)
                        OfflineGameId.CHESS -> ChessGameView(topBar)
                        OfflineGameId.CHECKERS -> CheckersGameView(topBar)
                        OfflineGameId.CONNECT_4 -> Connect4GameView(topBar)
                        OfflineGameId.FALLING_BLOCKS -> FallingBlocksGameView(topBar)
                        OfflineGameId.WORD_SCOUT -> WordScoutGameView(topBar)
                        OfflineGameId.MINESWEEPER -> MinesweeperGameView(topBar)
                        OfflineGameId.GAME_2048 -> Game2048View(topBar)
                        OfflineGameId.SNAKE -> SnakeGameView(topBar)
                        OfflineGameId.TIC_TAC_TOE -> TicTacToeGameView(topBar)
                        OfflineGameId.MEMORY_MATCH -> MemoryMatchGameView(topBar)
                        OfflineGameId.MORSE_TRAINER -> MorseTrainerGameView(topBar)
                        OfflineGameId.SLIDE_15 -> Slide15GameView(topBar)
                        OfflineGameId.FIELD_QUIZ -> SurvivalQuizGameView(topBar)
                    }
                }
            }
        }
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Leave ${game.title}?") },
            text = {
                Text("Your current progress and personal records are saved offline so you can resume anytime.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirm = false
                        onDismiss()
                    },
                    modifier = Modifier.testTag("game_confirm_exit_button")
                ) {
                    Text("Exit Game")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showExitConfirm = false },
                    modifier = Modifier.testTag("game_cancel_exit_button")
                ) {
                    Text("Keep Playing")
                }
            }
        )
    }

    pendingConfirmAction?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingConfirmAction = null },
            title = { Text(action.confirmTitle.ifBlank { "Restart ${game.title}?" }) },
            text = {
                Text(action.confirmMessage.ifBlank { "Your current board progress will be reset." })
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingConfirmAction = null
                        action.onClick()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("game_confirm_action_button")
                ) {
                    Text(action.confirmActionLabel.ifBlank { "Restart" })
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingConfirmAction = null },
                    modifier = Modifier.testTag("game_cancel_action_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    topBar.outcome?.let { result ->
        GameOutcomePopupDialog(
            game = game,
            outcome = result,
            onDismiss = { topBar.clearOutcome() }
        )
    }
}

@Composable
private fun GameOutcomePopupDialog(
    game: OfflineGameId,
    outcome: GameOutcome,
    onDismiss: () -> Unit
) {
    val isWin = outcome.kind == GameOutcomeKind.WIN
    val isLose = outcome.kind == GameOutcomeKind.LOSE
    val accent = when {
        outcome.isNewRecord -> Color(0xFFFFB300)
        isWin -> NomadTheme.colors.ok
        isLose -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    val headline = when {
        isWin && outcome.isNewRecord -> "Congratulations! New Record!"
        isWin -> "Congratulations!"
        isLose -> "Game Over"
        else -> "It's a Draw!"
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("game_outcome_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            isWin || outcome.isNewRecord -> Icons.Rounded.EmojiEvents
                            isLose -> Icons.Rounded.Refresh
                            else -> game.icon
                        },
                        contentDescription = headline,
                        tint = accent,
                        modifier = Modifier.size(34.dp)
                    )
                }

                if (outcome.isNewRecord) {
                    Surface(
                        color = Color(0xFFFFB300).copy(alpha = 0.18f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, Color(0xFFFFB300).copy(alpha = 0.75f))
                    ) {
                        Text(
                            text = if (outcome.recordLabel.isNotBlank()) "★ NEW RECORD · ${outcome.recordLabel}" else "★ NEW PERSONAL RECORD",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFFFCA28),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = outcome.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = outcome.level.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (outcome.scoreSummary.isNotBlank()) {
                            Text(
                                text = outcome.scoreSummary,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                if (isWin && outcome.onNextLevel != null) {
                    Button(
                        onClick = outcome.onNextLevel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("game_outcome_next_level"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = Color.Black
                        )
                    ) {
                        Text("Play ${outcome.level.next()?.shortLabel ?: "Next"}")
                    }
                }

                Button(
                    onClick = outcome.onRestart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("game_outcome_restart"),
                    colors = if (isWin && outcome.onNextLevel != null) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    } else {
                        ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = if (outcome.isNewRecord) Color.Black else MaterialTheme.colorScheme.onPrimary
                        )
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restart Game")
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("game_outcome_dismiss")
                ) {
                    Text("View Board")
                }
            }
        }
    }
}

@Composable
private fun GameTopActionChip(
    action: GameTopAction,
    onTrigger: () -> Unit
) {
    val bg = when {
        action.active -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val border = when {
        action.active -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val contentColor = when {
        action.active -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .alpha(if (action.enabled) 1f else 0.42f)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = action.enabled, onClick = onTrigger)
            .testTag("game_top_${action.id}"),
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = action.label,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = action.label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun GameLevelDropdownChip(
    currentLevel: GameLevel,
    accentColor: Color,
    onSelectLevel: (GameLevel) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable { expanded = true }
                .testTag("game_level_dropdown_button"),
            shape = RoundedCornerShape(10.dp),
            color = accentColor.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.75f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Select level",
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = currentLevel.shortLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            GameLevel.entries.forEach { lvl ->
                val selected = currentLevel == lvl
                DropdownMenuItem(
                    text = {
                        Text(
                            text = lvl.label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        )
                    },
                    trailingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selected",
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        expanded = false
                        onSelectLevel(lvl)
                    },
                    modifier = Modifier.testTag("game_level_${lvl.name.lowercase()}")
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 4. TACTICS X/O (Tic-Tac-Toe vs Smart Bot or 2P)
// ---------------------------------------------------------------------------
private val WinLines = listOf(
    listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
    listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
    listOf(0, 4, 8), listOf(2, 4, 6)
)

private fun checkWinner(board: List<String>): String? {
    for (line in WinLines) {
        val a = board[line[0]]
        if (a.isNotEmpty() && a == board[line[1]] && a == board[line[2]]) return a
    }
    return if (board.none { it.isEmpty() }) "DRAW" else null
}

private fun pickBotMove(board: List<String>, level: GameLevel): Int {
    val empties = board.indices.filter { board[it].isEmpty() }
    if (empties.isEmpty()) return -1
    if (level == GameLevel.EASY) {
        for (line in WinLines) {
            val vals = line.map { board[it] }
            if (vals.count { it == "O" } == 2 && vals.count { it.isEmpty() } == 1) {
                return line[vals.indexOf("")]
            }
        }
        return empties.random()
    }
    for (line in WinLines) {
        val vals = line.map { board[it] }
        if (vals.count { it == "O" } == 2 && vals.count { it.isEmpty() } == 1) {
            return line[vals.indexOf("")]
        }
    }
    for (line in WinLines) {
        val vals = line.map { board[it] }
        if (vals.count { it == "X" } == 2 && vals.count { it.isEmpty() } == 1) {
            return line[vals.indexOf("")]
        }
    }
    if (level == GameLevel.MEDIUM) {
        return if (board[4].isEmpty() && (0..1).random() == 0) 4 else empties.random()
    }
    if (board[4].isEmpty()) return 4
    val corners = listOf(0, 2, 6, 8).filter { board[it].isEmpty() }
    if (corners.isNotEmpty()) return corners.random()
    return empties.first()
}

private data class TicTacToeSaved(
    val board: List<String>,
    val xTurn: Boolean,
    val vsBot: Boolean,
    val xWins: Int,
    val oWins: Int
)

private fun saveTicTacToeState(
    context: Context,
    board: List<String>,
    xTurn: Boolean,
    vsBot: Boolean,
    xWins: Int,
    oWins: Int,
    winner: String?
) {
    val resumable = winner == null && board.any { it.isNotEmpty() }
    val obj = JSONObject()
        .putStringList("board", board)
        .put("xTurn", xTurn)
        .put("vsBot", vsBot)
        .put("xWins", xWins)
        .put("oWins", oWins)
    OfflineGameSaveStore.save(context, OfflineGameId.TIC_TAC_TOE, obj, resumable)
}

private fun loadTicTacToeState(context: Context): TicTacToeSaved? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.TIC_TAC_TOE) ?: return null
    val board = obj.optStringList("board", expectedSize = 9) ?: return null
    return TicTacToeSaved(
        board = board,
        xTurn = obj.optBoolean("xTurn", true),
        vsBot = obj.optBoolean("vsBot", true),
        xWins = obj.optInt("xWins", 0).coerceAtLeast(0),
        oWins = obj.optInt("oWins", 0).coerceAtLeast(0)
    )
}

@Composable
private fun TicTacToeGameView(topBar: GameTopBarState) {
    val context = LocalContext.current
    val saved = remember { loadTicTacToeState(context) }
    var board by remember { mutableStateOf(saved?.board ?: List(9) { "" }) }
    var history by remember { mutableStateOf(listOf<List<String>>()) }
    var xTurn by remember { mutableStateOf(saved?.xTurn ?: true) }
    var vsBot by remember { mutableStateOf(saved?.vsBot ?: true) }
    var xWins by remember { mutableIntStateOf(saved?.xWins ?: 0) }
    var oWins by remember { mutableIntStateOf(saved?.oWins ?: 0) }
    val winner = checkWinner(board)

    fun resetTtt() {
        board = List(9) { "" }
        history = emptyList()
        xTurn = true
        topBar.clearOutcome()
    }

    LaunchedEffect(board, xTurn, vsBot, xWins, oWins, winner) {
        saveTicTacToeState(context, board, xTurn, vsBot, xWins, oWins, winner)
    }
    DisposableEffect(Unit) {
        topBar.levelChangeHandler = { resetTtt() }
        onDispose {
            topBar.levelChangeHandler = null
            saveTicTacToeState(context, board, xTurn, vsBot, xWins, oWins, winner)
        }
    }

    LaunchedEffect(history.size, vsBot, board, xTurn, winner) {
        val hasMoves = board.any { it.isNotEmpty() }
        topBar.actions = listOf(
            GameTopAction(
                id = "undo",
                label = "Undo",
                icon = Icons.Rounded.Undo,
                enabled = history.isNotEmpty() && winner == null,
                onClick = {
                    val stepsBack = if (vsBot && xTurn && history.size >= 2) 2 else 1
                    if (history.size >= stepsBack) {
                        board = history[history.size - stepsBack]
                        history = history.dropLast(stepsBack)
                        xTurn = if (vsBot) true else !xTurn
                        topBar.clearOutcome()
                    }
                }
            ),
            GameTopAction(
                id = "mode",
                label = if (vsBot) "vs Bot" else "2-Player",
                icon = if (vsBot) Icons.Rounded.SmartToy else Icons.Rounded.Group,
                active = vsBot,
                requiresConfirm = hasMoves && winner == null,
                confirmTitle = "Switch Game Mode?",
                confirmMessage = "Switching to ${if (vsBot) "2-Player" else "vs Bot"} will start a fresh round.",
                confirmActionLabel = "Switch",
                onClick = {
                    vsBot = !vsBot
                    resetTtt()
                }
            ),
            GameTopAction(
                id = "restart",
                label = "New Round",
                icon = Icons.Rounded.Refresh,
                requiresConfirm = true,
                confirmTitle = "Start New Round?",
                confirmMessage = "Clear the current grid and start a fresh round?",
                confirmActionLabel = "New Round",
                onClick = ::resetTtt
            )
        )
    }

    LaunchedEffect(board, xTurn, vsBot, winner, topBar.level) {
        if (vsBot && !xTurn && winner == null) {
            delay(300)
            val idx = pickBotMove(board, topBar.level)
            if (idx >= 0) {
                history = history + listOf(board)
                val next = board.toMutableList().also { it[idx] = "O" }
                board = next
                val w = checkWinner(next)
                if (w == "O") {
                    oWins++
                    topBar.reportLose(
                        subtitle = "The bot completed three in a row.",
                        scoreSummary = "X $xWins · Bot $oWins",
                        onRestart = ::resetTtt
                    )
                } else if (w == "DRAW") {
                    topBar.reportDraw(
                        subtitle = "Nobody got three in a row.",
                        scoreSummary = "X $xWins · Bot $oWins",
                        onRestart = ::resetTtt
                    )
                }
                xTurn = true
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameStatStrip(
            leftLabel = "PLAYER X",
            leftValue = "$xWins",
            centerLabel = if (vsBot) "BOT O" else "PLAYER O",
            centerValue = "$oWins",
            rightLabel = "TURN",
            rightValue = when (winner) {
                "X" -> "X WINS"
                "O" -> "O WINS"
                "DRAW" -> "DRAW"
                else -> if (xTurn) "X" else "O"
            },
            accent = if (winner != null) NomadTheme.colors.ok else MaterialTheme.colorScheme.primary
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            for (r in 0 until 3) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (c in 0 until 3) {
                        val idx = r * 3 + c
                        val mark = board[idx]
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable(enabled = winner == null && mark.isEmpty() && (!vsBot || xTurn)) {
                                    val played = if (xTurn) "X" else "O"
                                    history = history + listOf(board)
                                    val next = board.toMutableList().also { it[idx] = played }
                                    board = next
                                    val w = checkWinner(next)
                                    if (w == "X") {
                                        xWins++
                                        val isNew = if (vsBot) OfflineGameSaveStore.recordWin(context, OfflineGameId.TIC_TAC_TOE) else false
                                        topBar.reportWin(
                                            subtitle = if (vsBot) "You beat the bot with three in a row!" else "Player X wins!",
                                            scoreSummary = "X $xWins · O $oWins",
                                            isNewRecord = isNew,
                                            onRestart = ::resetTtt
                                        )
                                    } else if (w == "O") {
                                        oWins++
                                        topBar.reportWin(
                                            subtitle = "Player O wins!",
                                            scoreSummary = "X $xWins · O $oWins",
                                            onRestart = ::resetTtt
                                        )
                                    } else if (w == "DRAW") {
                                        topBar.reportDraw(
                                            subtitle = "Nobody got three in a row.",
                                            scoreSummary = "X $xWins · O $oWins",
                                            onRestart = ::resetTtt
                                        )
                                    }
                                    xTurn = !xTurn
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mark,
                                fontSize = 44.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (mark == "X") MaterialTheme.colorScheme.primary else NomadTheme.colors.warn
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 5. GEAR MATCH (Memory 4x4)
// ---------------------------------------------------------------------------
private data class MemoryMatchSaved(val deck: List<Int>, val matched: Set<Int>, val moves: Int)

private fun saveMemoryMatchState(context: Context, deck: List<Int>, matched: Set<Int>, moves: Int) {
    val resumable = matched.size < 16 && (matched.isNotEmpty() || moves > 0)
    val obj = JSONObject()
        .putIntList("deck", deck)
        .putIntList("matched", matched.toList())
        .put("moves", moves)
    OfflineGameSaveStore.save(context, OfflineGameId.MEMORY_MATCH, obj, resumable)
}

private fun loadMemoryMatchState(context: Context): MemoryMatchSaved? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.MEMORY_MATCH) ?: return null
    val deck = obj.optIntList("deck", expectedSize = 16)?.takeIf { d -> d.all { it in 0..7 } } ?: return null
    val matched = obj.optIntList("matched").orEmpty().filter { it in 0..15 }.toSet()
    val moves = obj.optInt("moves", 0).coerceAtLeast(0)
    return MemoryMatchSaved(deck = deck, matched = matched, moves = moves)
}

@Composable
private fun MemoryMatchGameView(topBar: GameTopBarState) {
    val context = LocalContext.current
    val icons = remember {
        listOf(
            Icons.Rounded.Explore,
            Icons.Rounded.LocalFireDepartment,
            Icons.Rounded.LocalHospital,
            Icons.Rounded.Terrain,
            Icons.Rounded.Radio,
            Icons.Rounded.Map,
            Icons.Rounded.WaterDrop,
            Icons.Rounded.FlashlightOn
        )
    }
    val moveBudget = when (topBar.level) {
        GameLevel.EASY -> 24
        GameLevel.MEDIUM -> 18
        GameLevel.HARD -> 13
    }
    val saved = remember { loadMemoryMatchState(context) }
    var deck by remember { mutableStateOf(saved?.deck ?: (0..7).flatMap { listOf(it, it) }.shuffled()) }
    var matched by remember { mutableStateOf(saved?.matched ?: emptySet()) }
    var flipped by remember { mutableStateOf(listOf<Int>()) }
    var moves by remember { mutableIntStateOf(saved?.moves ?: 0) }
    val outOfMoves = matched.size < 16 && moves >= moveBudget

    fun shuffleDeck() {
        deck = (0..7).flatMap { listOf(it, it) }.shuffled()
        matched = emptySet()
        flipped = emptyList()
        moves = 0
        topBar.clearOutcome()
    }

    LaunchedEffect(deck, matched, moves) {
        saveMemoryMatchState(context, deck, matched, moves)
    }
    DisposableEffect(Unit) {
        topBar.levelChangeHandler = { shuffleDeck() }
        onDispose {
            topBar.levelChangeHandler = null
            saveMemoryMatchState(context, deck, matched, moves)
        }
    }

    LaunchedEffect(Unit) {
        topBar.actions = listOf(
            GameTopAction(
                id = "restart",
                label = "Shuffle Deck",
                icon = Icons.Rounded.Refresh,
                requiresConfirm = true,
                confirmTitle = "Shuffle Gear Deck?",
                confirmMessage = "Start a fresh shuffled board? Current pairs and move count will reset.",
                confirmActionLabel = "Shuffle",
                onClick = ::shuffleDeck
            )
        )
    }

    LaunchedEffect(flipped, moveBudget) {
        if (flipped.size == 2) {
            delay(550)
            val (a, b) = flipped
            if (deck[a] == deck[b]) {
                val nextMatched = matched + a + b
                matched = nextMatched
                if (nextMatched.size == 16) {
                    val m = moves.coerceAtLeast(1)
                    val isNew = OfflineGameSaveStore.recordWin(
                        context = context,
                        game = OfflineGameId.MEMORY_MATCH,
                        metricValue = m.toLong(),
                        lowerIsBetter = true
                    ) { w, bestMoves ->
                        if (bestMoves > 0L) "${w}W · ${bestMoves}m" else "${w}W"
                    }
                    topBar.reportWin(
                        subtitle = "All 8 field gear pairs matched!",
                        scoreSummary = "$m/$moveBudget moves",
                        isNewRecord = isNew,
                        recordLabel = "$m moves",
                        onRestart = ::shuffleDeck
                    )
                }
            } else if (moves >= moveBudget) {
                topBar.reportLose(
                    subtitle = "Out of moves ($moveBudget max for ${topBar.level.shortLabel}).",
                    scoreSummary = "${matched.size / 2}/8 pairs",
                    onRestart = ::shuffleDeck
                )
            }
            flipped = emptyList()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameStatStrip(
            leftLabel = "MOVES",
            leftValue = "$moves/$moveBudget",
            centerLabel = "PAIRS",
            centerValue = "${matched.size / 2}/8",
            rightLabel = "STATUS",
            rightValue = when {
                matched.size == 16 -> "CLEARED"
                outOfMoves -> "OUT"
                else -> "MATCH"
            },
            accent = when {
                matched.size == 16 -> NomadTheme.colors.ok
                outOfMoves -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
            }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (r in 0 until 4) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (c in 0 until 4) {
                        val idx = r * 4 + c
                        val shown = idx in flipped || idx in matched
                        val done = idx in matched
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                            shape = RoundedCornerShape(14.dp),
                            color = when {
                                done -> NomadTheme.colors.okContainer
                                shown -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            border = BorderStroke(
                                1.dp,
                                if (done) NomadTheme.colors.ok else MaterialTheme.colorScheme.outlineVariant
                            ),
                            onClick = {
                                if (!shown && !outOfMoves && flipped.size < 2) {
                                    flipped = flipped + idx
                                    if (flipped.size == 2) moves++
                                }
                            }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (shown) {
                                    Icon(
                                        imageVector = icons[deck[idx]],
                                        contentDescription = null,
                                        tint = if (done) NomadTheme.colors.ok else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                } else {
                                    Text("?", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 6. MORSE KEY LAB (Real ToneGenerator audio!)
// ---------------------------------------------------------------------------
private val MorseMap = mapOf(
    'A' to ".-", 'B' to "-...", 'C' to "-.-.", 'D' to "-..", 'E' to ".",
    'F' to "..-.", 'G' to "--.", 'H' to "....", 'I' to "..", 'J' to ".---",
    'K' to "-.-", 'L' to ".-..", 'M' to "--", 'N' to "-.", 'O' to "---",
    'P' to ".--.", 'Q' to "--.-", 'R' to ".-.", 'S' to "...", 'T' to "-",
    'U' to "..-", 'V' to "...-", 'W' to ".--", 'X' to "-..-", 'Y' to "-.--", 'Z' to "--.."
)

private data class MorseSaved(val targetLetter: Char, val keyed: String, val feedback: String, val streak: Int)

private fun saveMorseState(
    context: Context,
    targetLetter: Char,
    keyed: String,
    feedback: String,
    streak: Int
) {
    val resumable = keyed.isNotEmpty() || streak > 0
    val obj = JSONObject()
        .put("targetLetter", targetLetter.toString())
        .put("keyed", keyed)
        .put("feedback", feedback)
        .put("streak", streak)
    OfflineGameSaveStore.save(context, OfflineGameId.MORSE_TRAINER, obj, resumable)
}

private fun loadMorseState(context: Context): MorseSaved? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.MORSE_TRAINER) ?: return null
    val letter = obj.optString("targetLetter", "S").firstOrNull()?.takeIf { it in MorseMap } ?: 'S'
    val keyed = obj.optString("keyed", "").filter { it == '.' || it == '-' }
    val feedback = obj.optString("feedback", "").ifEmpty { "Tap Dot (.) and Dash (-) to match the letter" }
    val streak = obj.optInt("streak", 0).coerceAtLeast(0)
    return MorseSaved(targetLetter = letter, keyed = keyed, feedback = feedback, streak = streak)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MorseTrainerGameView(topBar: GameTopBarState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val targetStreak = when (topBar.level) {
        GameLevel.EASY -> 3
        GameLevel.MEDIUM -> 5
        GameLevel.HARD -> 8
    }
    val letterPool = remember(topBar.level) {
        when (topBar.level) {
            GameLevel.EASY -> listOf('E', 'T', 'I', 'A', 'N', 'M', 'S', 'O')
            GameLevel.MEDIUM -> MorseMap.keys.toList()
            GameLevel.HARD -> MorseMap.keys.filter { (MorseMap[it]?.length ?: 0) >= 3 }
        }
    }
    val saved = remember { loadMorseState(context) }
    var keyed by remember { mutableStateOf(saved?.keyed ?: "") }
    var targetLetter by remember { mutableStateOf(saved?.targetLetter ?: 'S') }
    var feedback by remember { mutableStateOf(saved?.feedback ?: "Tap Dot (.) and Dash (-) to match the letter") }
    var streak by remember { mutableIntStateOf(saved?.streak ?: 0) }
    var runStartBest by remember {
        mutableStateOf(OfflineGameSaveStore.loadRecord(context, OfflineGameId.MORSE_TRAINER)?.bestValue ?: 0L)
    }
    val toneGen = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 65) }.getOrNull()
    }

    fun resetMorse(pool: List<Char> = letterPool) {
        streak = 0
        keyed = ""
        targetLetter = pool.random()
        runStartBest = OfflineGameSaveStore.loadRecord(context, OfflineGameId.MORSE_TRAINER)?.bestValue ?: 0L
        feedback = "Tap Dot (.) and Dash (-) to match the letter"
        topBar.clearOutcome()
    }

    LaunchedEffect(Unit) {
        if ((saved?.streak ?: 0) > 0) {
            OfflineGameSaveStore.recordBestHigh(
                context,
                OfflineGameId.MORSE_TRAINER,
                saved!!.streak.toLong()
            ) { "Streak $it" }
        }
    }

    LaunchedEffect(targetLetter, keyed, feedback, streak) {
        saveMorseState(context, targetLetter, keyed, feedback, streak)
    }
    DisposableEffect(Unit) {
        topBar.levelChangeHandler = { lvl ->
            val p = when (lvl) {
                GameLevel.EASY -> listOf('E', 'T', 'I', 'A', 'N', 'M', 'S', 'O')
                GameLevel.MEDIUM -> MorseMap.keys.toList()
                GameLevel.HARD -> MorseMap.keys.filter { (MorseMap[it]?.length ?: 0) >= 3 }
            }
            resetMorse(p)
        }
        onDispose {
            topBar.levelChangeHandler = null
            saveMorseState(context, targetLetter, keyed, feedback, streak)
            toneGen?.release()
        }
    }

    fun beep(durationMs: Int) {
        runCatching { toneGen?.startTone(ToneGenerator.TONE_DTMF_1, durationMs) }
    }

    fun playPattern(pattern: String) {
        scope.launch {
            for (ch in pattern) {
                when (ch) {
                    '.' -> { beep(95); delay(160) }
                    '-' -> { beep(260); delay(330) }
                    ' ' -> delay(260)
                }
            }
        }
    }

    LaunchedEffect(targetLetter, keyed, streak) {
        topBar.actions = listOf(
            GameTopAction(
                id = "hear",
                label = "Hear",
                icon = Icons.Rounded.VolumeUp,
                onClick = { playPattern(MorseMap[targetLetter].orEmpty()) }
            ),
            GameTopAction(
                id = "sos",
                label = "Play SOS",
                icon = Icons.Rounded.Radio,
                onClick = { playPattern("... --- ...") }
            ),
            GameTopAction(
                id = "next",
                label = "Next Letter",
                icon = Icons.Rounded.SkipNext,
                requiresConfirm = keyed.isNotEmpty(),
                confirmTitle = "Skip Current Letter?",
                confirmMessage = "Clear your current dots/dashes and draw a new letter?",
                confirmActionLabel = "Skip",
                onClick = {
                    targetLetter = MorseMap.keys.filter { it != targetLetter }.random()
                    keyed = ""
                    feedback = "Tap Dot (.) and Dash (-) to match the letter"
                }
            ),
            GameTopAction(
                id = "restart",
                label = "Reset",
                icon = Icons.Rounded.Refresh,
                requiresConfirm = true,
                confirmTitle = "Reset Morse Session?",
                confirmMessage = "Reset your current streak to 0 and start fresh?",
                confirmActionLabel = "Reset",
                onClick = {
                    streak = 0
                    keyed = ""
                    targetLetter = 'S'
                    feedback = "Tap Dot (.) and Dash (-) to match the letter"
                }
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameStatStrip(
            leftLabel = "TARGET",
            leftValue = targetLetter.toString(),
            centerLabel = "STREAK",
            centerValue = "$streak",
            rightLabel = "CODE",
            rightValue = MorseMap[targetLetter].orEmpty(),
            accent = MaterialTheme.colorScheme.primary
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = keyed.ifEmpty { "Tap . or -" },
                    fontFamily = MonoFontFamily,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = feedback,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            keyed += "."
                            beep(95)
                        },
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("DOT  •", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = {
                            keyed += "-"
                            beep(260)
                        },
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("DASH  —", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val expected = MorseMap[targetLetter].orEmpty()
                            if (keyed == expected) {
                                streak++
                                val isNew = OfflineGameSaveStore.recordBestHigh(
                                    context,
                                    OfflineGameId.MORSE_TRAINER,
                                    streak.toLong()
                                ) { "Streak $it" } || streak.toLong() > runStartBest
                                feedback = "Correct! $targetLetter is $expected"
                                if (streak >= targetStreak) {
                                    topBar.reportWin(
                                        subtitle = "Keyed $targetStreak Morse letters in a row!",
                                        scoreSummary = "Streak $streak",
                                        isNewRecord = isNew,
                                        recordLabel = "Streak $streak",
                                        onRestart = { resetMorse() }
                                    )
                                }
                                targetLetter = letterPool.filter { it != targetLetter }.ifEmpty { letterPool }.random()
                            } else {
                                val prevStreak = streak
                                streak = 0
                                feedback = "Got '$keyed', expected '$expected'. Try again."
                                topBar.reportLose(
                                    subtitle = "$targetLetter is '$expected' (you keyed '$keyed').",
                                    scoreSummary = "Streak $prevStreak",
                                    onRestart = { resetMorse() }
                                )
                            }
                            keyed = ""
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Check") }
                    OutlinedButton(
                        onClick = { keyed = "" },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Clear") }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Quick Reference", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MorseMap.forEach { (ch, code) ->
                        Surface(
                            onClick = { playPattern(code) },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = "$ch $code",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 7. 15-TILE SLIDE
// ---------------------------------------------------------------------------
private fun solvableShuffle15(steps: Int = 120): List<Int> {
    var board = (1..15).toList() + 0
    var empty = 15
    repeat(steps) {
        val r = empty / 4
        val c = empty % 4
        val neighbors = buildList {
            if (r > 0) add(empty - 4)
            if (r < 3) add(empty + 4)
            if (c > 0) add(empty - 1)
            if (c < 3) add(empty + 1)
        }
        val swap = neighbors.random()
        board = board.toMutableList().also {
            it[empty] = it[swap]
            it[swap] = 0
        }
        empty = swap
    }
    if (board == ((1..15).toList() + 0)) {
        return board.toMutableList().also { it[15] = it[14]; it[14] = 0 }
    }
    return board
}

private data class Slide15Saved(val tiles: List<Int>, val moves: Int)

private fun saveSlide15State(context: Context, tiles: List<Int>, moves: Int, solved: Boolean) {
    val resumable = !solved && moves > 0
    val obj = JSONObject()
        .putIntList("tiles", tiles)
        .put("moves", moves)
    OfflineGameSaveStore.save(context, OfflineGameId.SLIDE_15, obj, resumable)
}

private fun loadSlide15State(context: Context): Slide15Saved? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.SLIDE_15) ?: return null
    val tiles = obj.optIntList("tiles", expectedSize = 16)?.takeIf { t -> t.toSet() == (0..15).toSet() } ?: return null
    return Slide15Saved(tiles = tiles, moves = obj.optInt("moves", 0).coerceAtLeast(0))
}

@Composable
private fun Slide15GameView(topBar: GameTopBarState) {
    val context = LocalContext.current
    val shuffleSteps = when (topBar.level) {
        GameLevel.EASY -> 16
        GameLevel.MEDIUM -> 48
        GameLevel.HARD -> 120
    }
    val saved = remember { loadSlide15State(context) }
    var tiles by remember { mutableStateOf(saved?.tiles ?: solvableShuffle15(shuffleSteps)) }
    var history by remember { mutableStateOf(listOf<List<Int>>()) }
    var moves by remember { mutableIntStateOf(saved?.moves ?: 0) }
    val solved = tiles == ((1..15).toList() + 0)

    fun reshuffle(lvl: GameLevel = topBar.level) {
        val steps = when (lvl) {
            GameLevel.EASY -> 16
            GameLevel.MEDIUM -> 48
            GameLevel.HARD -> 120
        }
        tiles = solvableShuffle15(steps)
        history = emptyList()
        moves = 0
        topBar.clearOutcome()
    }

    LaunchedEffect(tiles, moves, solved) {
        saveSlide15State(context, tiles, moves, solved)
    }
    DisposableEffect(Unit) {
        topBar.levelChangeHandler = { lvl -> reshuffle(lvl) }
        onDispose {
            topBar.levelChangeHandler = null
            saveSlide15State(context, tiles, moves, solved)
        }
    }

    LaunchedEffect(history.size, solved) {
        topBar.actions = listOf(
            GameTopAction(
                id = "undo",
                label = "Undo",
                icon = Icons.Rounded.Undo,
                enabled = history.isNotEmpty() && !solved,
                onClick = {
                    if (history.isNotEmpty()) {
                        tiles = history.last()
                        history = history.dropLast(1)
                        moves = (moves - 1).coerceAtLeast(0)
                    }
                }
            ),
            GameTopAction(
                id = "restart",
                label = "Shuffle",
                icon = Icons.Rounded.Refresh,
                requiresConfirm = true,
                confirmTitle = "Shuffle 15-Tile Slide?",
                confirmMessage = "Deal a fresh puzzle? Current tile positions and move count will reset.",
                confirmActionLabel = "Shuffle",
                onClick = { reshuffle() }
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameStatStrip(
            leftLabel = "MOVES",
            leftValue = "$moves",
            centerLabel = "GOAL",
            centerValue = "1 → 15",
            rightLabel = "STATE",
            rightValue = if (solved) "SOLVED" else "ACTIVE",
            accent = if (solved) NomadTheme.colors.ok else MaterialTheme.colorScheme.primary
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (r in 0 until 4) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (c in 0 until 4) {
                        val idx = r * 4 + c
                        val v = tiles[idx]
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (v == 0) Color.Transparent
                                    else if (v == idx + 1) NomadTheme.colors.okContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .clickable(enabled = v != 0 && !solved) {
                                    val empty = tiles.indexOf(0)
                                    val er = empty / 4
                                    val ec = empty % 4
                                    if (kotlin.math.abs(r - er) + kotlin.math.abs(c - ec) == 1) {
                                        history = (history + listOf(tiles)).takeLast(40)
                                        val nextTiles = tiles.toMutableList().also {
                                            it[empty] = v
                                            it[idx] = 0
                                        }
                                        val nextMoves = moves + 1
                                        tiles = nextTiles
                                        moves = nextMoves
                                        if (nextTiles == ((1..15).toList() + 0)) {
                                            val isNew = OfflineGameSaveStore.recordWin(
                                                context = context,
                                                game = OfflineGameId.SLIDE_15,
                                                metricValue = nextMoves.toLong(),
                                                lowerIsBetter = true
                                            ) { w, bestMoves ->
                                                if (bestMoves > 0L) "${w}W · ${bestMoves}m" else "${w}W"
                                            }
                                            topBar.reportWin(
                                                subtitle = "Crates ordered 1 to 15!",
                                                scoreSummary = "$nextMoves moves",
                                                isNewRecord = isNew,
                                                recordLabel = "$nextMoves moves",
                                                onRestart = { reshuffle() }
                                            )
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (v != 0) {
                                Text(
                                    "$v",
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp,
                                    color = if (v == idx + 1) NomadTheme.colors.ok else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 8. SURVIVAL QUIZ (Real offline field trivia)
// ---------------------------------------------------------------------------
private data class QuizQuestion(
    val topic: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

private val FieldQuizBank = listOf(
    QuizQuestion(
        "Rule of Threes",
        "In typical survival conditions, what can a person survive the longest without?",
        listOf("Air", "Shelter (harsh weather)", "Water", "Food"),
        3,
        "Rule of Threes: 3 minutes without air, 3 hours without shelter, 3 days without water, 3 weeks without food."
    ),
    QuizQuestion(
        "Water Safety",
        "How long should you maintain a rolling boil to disinfect water at sea level?",
        listOf("10 seconds", "1 full minute", "15 minutes", "30 minutes"),
        1,
        "CDC recommends a full rolling boil for 1 minute (3 minutes above 6,500 ft / 2,000 m)."
    ),
    QuizQuestion(
        "Radio Comms",
        "In Morse code, what is the international distress signal?",
        listOf("... --- ...", "--- ... ---", ".-. .-. .-.", "..--.."),
        0,
        "SOS is sent continuously as 3 dots, 3 dashes, 3 dots (...---...)."
    ),
    QuizQuestion(
        "First Aid",
        "What is the first priority for severe arterial bleeding on a limb?",
        listOf("Give water", "Direct firm pressure", "Cold compress only", "Wait for swelling"),
        1,
        "Apply immediate direct firm pressure with clean cloth; escalate to a tourniquet if life-threatening bleeding continues."
    ),
    QuizQuestion(
        "Navigation",
        "In the Northern Hemisphere, which star marks true north?",
        listOf("Sirius", "Betelgeuse", "Polaris", "Vega"),
        2,
        "Polaris sits almost directly above the North Pole; locate it using the pointer stars of the Big Dipper."
    ),
    QuizQuestion(
        "Hypothermia",
        "Which sign indicates advancing hypothermia rather than mild shivering?",
        listOf("Fast speech", "Slurred speech & clumsiness", "Sweating heavily", "Strong hunger"),
        1,
        "Confusion, fumbling hands, slurred speech, or stopped shivering signal moderate-to-severe hypothermia."
    ),
    QuizQuestion(
        "Knots",
        "Which knot forms a fixed, non-slipping loop that stays easy to untie after heavy load?",
        listOf("Overhand knot", "Bowline", "Granny knot", "Half hitch"),
        1,
        "The bowline creates a reliable fixed loop and breaks open easily once tension is removed."
    ),
    QuizQuestion(
        "Woodworking",
        "Why should you leave wood acclimated before final glue-up?",
        listOf("To add color", "Prevent warping & gaps", "Soften knots", "Reduce tool weight"),
        1,
        "Allowing lumber to reach ambient moisture equilibrium stops cupping, cracking, and joint stress."
    )
)

private data class QuizSaved(val index: Int, val score: Int, val picked: Int?)

private fun saveQuizState(context: Context, index: Int, score: Int, picked: Int?) {
    val resumable = index > 0 || picked != null
    val obj = JSONObject()
        .put("index", index)
        .put("score", score)
        .put("picked", picked ?: -1)
    OfflineGameSaveStore.save(context, OfflineGameId.FIELD_QUIZ, obj, resumable)
}

private fun loadQuizState(context: Context): QuizSaved? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.FIELD_QUIZ) ?: return null
    val idx = obj.optInt("index", 0).coerceIn(0, FieldQuizBank.lastIndex)
    val score = obj.optInt("score", 0).coerceAtLeast(0)
    val picked = obj.optInt("picked", -1).takeIf { it >= 0 }
    return QuizSaved(index = idx, score = score, picked = picked)
}

@Composable
private fun SurvivalQuizGameView(topBar: GameTopBarState) {
    val context = LocalContext.current
    val passScore = when (topBar.level) {
        GameLevel.EASY -> 4
        GameLevel.MEDIUM -> 6
        GameLevel.HARD -> 7
    }
    val saved = remember { loadQuizState(context) }
    var index by remember { mutableIntStateOf(saved?.index ?: 0) }
    var score by remember { mutableIntStateOf(saved?.score ?: 0) }
    var runStartBest by remember {
        mutableStateOf(OfflineGameSaveStore.loadRecord(context, OfflineGameId.FIELD_QUIZ)?.bestValue ?: 0L)
    }
    var picked by remember { mutableStateOf(saved?.picked) }
    val q = FieldQuizBank[index % FieldQuizBank.size]

    fun restartQuiz() {
        index = 0
        score = 0
        picked = null
        runStartBest = OfflineGameSaveStore.loadRecord(context, OfflineGameId.FIELD_QUIZ)?.bestValue ?: 0L
        topBar.clearOutcome()
    }

    LaunchedEffect(Unit) {
        if ((saved?.score ?: 0) > 0) {
            OfflineGameSaveStore.recordBestHigh(
                context,
                OfflineGameId.FIELD_QUIZ,
                saved!!.score.toLong()
            ) { "Best $it/${FieldQuizBank.size}" }
        }
        topBar.actions = listOf(
            GameTopAction(
                id = "restart",
                label = "Restart Quiz",
                icon = Icons.Rounded.Refresh,
                requiresConfirm = true,
                confirmTitle = "Restart Field Quiz?",
                confirmMessage = "Return to Question 1 and reset your current score?",
                confirmActionLabel = "Restart",
                onClick = ::restartQuiz
            )
        )
    }

    LaunchedEffect(index, score, picked) {
        saveQuizState(context, index, score, picked)
    }
    DisposableEffect(Unit) {
        topBar.levelChangeHandler = { restartQuiz() }
        onDispose {
            topBar.levelChangeHandler = null
            saveQuizState(context, index, score, picked)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GameStatStrip(
            leftLabel = "QUESTION",
            leftValue = "${index + 1}/${FieldQuizBank.size}",
            centerLabel = "SCORE",
            centerValue = "$score",
            rightLabel = "TOPIC",
            rightValue = q.topic.uppercase().take(8),
            accent = MaterialTheme.colorScheme.primary
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(q.topic, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(q.question, style = MaterialTheme.typography.titleMedium)
                q.options.forEachIndexed { idx, opt ->
                    val isPicked = picked == idx
                    val isCorrect = idx == q.correctIndex
                    val bg = when {
                        picked == null -> MaterialTheme.colorScheme.surfaceContainerHigh
                        isCorrect -> NomadTheme.colors.okContainer
                        isPicked -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                    }
                    Surface(
                        onClick = {
                            if (picked == null) {
                                picked = idx
                                var nextScore = score
                                if (idx == q.correctIndex) {
                                    nextScore = score + 1
                                    score = nextScore
                                    OfflineGameSaveStore.recordBestHigh(
                                        context,
                                        OfflineGameId.FIELD_QUIZ,
                                        nextScore.toLong()
                                    ) { "Best $it/${FieldQuizBank.size}" }
                                }
                                if (index + 1 >= FieldQuizBank.size) {
                                    val isNew = nextScore.toLong() > runStartBest && nextScore > 0
                                    if (nextScore >= passScore) {
                                        topBar.reportWin(
                                            subtitle = "Passed the survival quiz (needed $passScore/${FieldQuizBank.size})!",
                                            scoreSummary = "$nextScore/${FieldQuizBank.size}",
                                            isNewRecord = isNew,
                                            recordLabel = "Best $nextScore/${FieldQuizBank.size}",
                                            onRestart = ::restartQuiz
                                        )
                                    } else {
                                        topBar.reportLose(
                                            subtitle = "Needed $passScore/${FieldQuizBank.size} correct to pass.",
                                            scoreSummary = "$nextScore/${FieldQuizBank.size}",
                                            isNewRecord = isNew,
                                            recordLabel = "Best $nextScore/${FieldQuizBank.size}",
                                            onRestart = ::restartQuiz
                                        )
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = bg,
                        border = BorderStroke(
                            1.dp,
                            when {
                                picked != null && isCorrect -> NomadTheme.colors.ok
                                isPicked -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = opt,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                        )
                    }
                }
                if (picked != null) {
                    Text(
                        text = q.explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (index + 1 < FieldQuizBank.size) {
                        Button(
                            onClick = {
                                index++
                                picked = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Next Question")
                        }
                    } else {
                        Surface(
                            color = NomadTheme.colors.okContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, NomadTheme.colors.ok.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Quiz complete: $score/${FieldQuizBank.size} correct. Tap Restart Quiz in the top bar to play again.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NomadTheme.colors.ok,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

