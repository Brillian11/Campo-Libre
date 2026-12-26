package com.example.ui.store

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.NomadTheme
import kotlinx.coroutines.delay
import org.json.JSONObject
import kotlin.math.abs

private data class ChessPos(val r: Int, val c: Int)

private data class ChessMove(val from: ChessPos, val to: ChessPos)

private data class ChessState(
    val board: List<Char>, // 64 squares: uppercase = White, lowercase = Black, '.' = empty
    val whiteTurn: Boolean = true,
    val capturedByWhite: String = "",
    val capturedByBlack: String = "",
    val lastMove: ChessMove? = null
)

private fun initialChessState(): ChessState {
    val rows = listOf(
        "rnbqkbnr",
        "pppppppp",
        "........",
        "........",
        "........",
        "........",
        "PPPPPPPP",
        "RNBQKBNR"
    )
    return ChessState(board = rows.joinToString("").toList())
}

private fun Char.isWhitePiece(): Boolean = this in 'A'..'Z'
private fun Char.isBlackPiece(): Boolean = this in 'a'..'z'
private fun Char.pieceColorIsWhite(): Boolean? = when {
    isWhitePiece() -> true
    isBlackPiece() -> false
    else -> null
}

private fun pieceGlyph(ch: Char): String = when (ch) {
    'K' -> "♔"
    'Q' -> "♕"
    'R' -> "♖"
    'B' -> "♗"
    'N' -> "♘"
    'P' -> "♙"
    'k' -> "♚"
    'q' -> "♛"
    'r' -> "♜"
    'b' -> "♝"
    'n' -> "♞"
    'p' -> "♟"
    else -> ""
}

private fun pieceValue(ch: Char): Int = when (ch.lowercaseChar()) {
    'p' -> 100
    'n' -> 320
    'b' -> 330
    'r' -> 500
    'q' -> 900
    'k' -> 20000
    else -> 0
}

private fun pseudoMovesFor(board: List<Char>, from: ChessPos): List<ChessPos> {
    val piece = board[from.r * 8 + from.c]
    val isWhite = piece.pieceColorIsWhite() ?: return emptyList()
    val out = mutableListOf<ChessPos>()

    fun inside(r: Int, c: Int) = r in 0..7 && c in 0..7
    fun addIfValid(r: Int, c: Int): Boolean {
        if (!inside(r, c)) return false
        val target = board[r * 8 + c]
        val tColor = target.pieceColorIsWhite()
        if (tColor == null) {
            out.add(ChessPos(r, c))
            return true
        }
        if (tColor != isWhite) {
            out.add(ChessPos(r, c))
        }
        return false
    }

    fun ray(dr: Int, dc: Int) {
        var nr = from.r + dr
        var nc = from.c + dc
        while (inside(nr, nc)) {
            if (!addIfValid(nr, nc)) break
            nr += dr
            nc += dc
        }
    }

    when (piece.lowercaseChar()) {
        'p' -> {
            val dir = if (isWhite) -1 else 1
            val startRow = if (isWhite) 6 else 1
            val one = from.r + dir
            if (inside(one, from.c) && board[one * 8 + from.c] == '.') {
                out.add(ChessPos(one, from.c))
                val two = from.r + 2 * dir
                if (from.r == startRow && inside(two, from.c) && board[two * 8 + from.c] == '.') {
                    out.add(ChessPos(two, from.c))
                }
            }
            for (dc in listOf(-1, 1)) {
                val nc = from.c + dc
                if (inside(one, nc)) {
                    val tColor = board[one * 8 + nc].pieceColorIsWhite()
                    if (tColor != null && tColor != isWhite) {
                        out.add(ChessPos(one, nc))
                    }
                }
            }
        }
        'n' -> {
            val jumps = listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
            for ((dr, dc) in jumps) addIfValid(from.r + dr, from.c + dc)
        }
        'b' -> {
            ray(-1, -1); ray(-1, 1); ray(1, -1); ray(1, 1)
        }
        'r' -> {
            ray(-1, 0); ray(1, 0); ray(0, -1); ray(0, 1)
        }
        'q' -> {
            ray(-1, -1); ray(-1, 1); ray(1, -1); ray(1, 1)
            ray(-1, 0); ray(1, 0); ray(0, -1); ray(0, 1)
        }
        'k' -> {
            for (dr in -1..1) for (dc in -1..1) {
                if (dr != 0 || dc != 0) addIfValid(from.r + dr, from.c + dc)
            }
        }
    }
    return out
}

private fun applyChessBoardMove(board: List<Char>, move: ChessMove): List<Char> {
    val next = board.toMutableList()
    val moving = next[move.from.r * 8 + move.from.c]
    next[move.from.r * 8 + move.from.c] = '.'
    val promoted = when {
        moving == 'P' && move.to.r == 0 -> 'Q'
        moving == 'p' && move.to.r == 7 -> 'q'
        else -> moving
    }
    next[move.to.r * 8 + move.to.c] = promoted
    return next
}

private fun isKingInCheck(board: List<Char>, whiteKing: Boolean): Boolean {
    val targetKing = if (whiteKing) 'K' else 'k'
    val kIdx = board.indexOf(targetKing)
    if (kIdx < 0) return true
    val kPos = ChessPos(kIdx / 8, kIdx % 8)
    for (r in 0..7) {
        for (c in 0..7) {
            val ch = board[r * 8 + c]
            val cWhite = ch.pieceColorIsWhite() ?: continue
            if (cWhite != whiteKing) {
                if (pseudoMovesFor(board, ChessPos(r, c)).any { it == kPos }) return true
            }
        }
    }
    return false
}

private fun legalMovesForSquare(board: List<Char>, from: ChessPos, whiteTurn: Boolean): List<ChessPos> {
    val ch = board[from.r * 8 + from.c]
    if (ch.pieceColorIsWhite() != whiteTurn) return emptyList()
    return pseudoMovesFor(board, from).filter { to ->
        val next = applyChessBoardMove(board, ChessMove(from, to))
        !isKingInCheck(next, whiteTurn)
    }
}

private fun allLegalMoves(board: List<Char>, whiteTurn: Boolean): List<ChessMove> {
    val moves = mutableListOf<ChessMove>()
    for (r in 0..7) {
        for (c in 0..7) {
            val from = ChessPos(r, c)
            if (board[r * 8 + c].pieceColorIsWhite() == whiteTurn) {
                legalMovesForSquare(board, from, whiteTurn).forEach { to ->
                    moves.add(ChessMove(from, to))
                }
            }
        }
    }
    return moves
}

private fun applyChessStateMove(state: ChessState, move: ChessMove): ChessState {
    val captured = state.board[move.to.r * 8 + move.to.c]
    val nextBoard = applyChessBoardMove(state.board, move)
    val capW = if (state.whiteTurn && captured != '.') state.capturedByWhite + pieceGlyph(captured) else state.capturedByWhite
    val capB = if (!state.whiteTurn && captured != '.') state.capturedByBlack + pieceGlyph(captured) else state.capturedByBlack
    return ChessState(
        board = nextBoard,
        whiteTurn = !state.whiteTurn,
        capturedByWhite = capW,
        capturedByBlack = capB,
        lastMove = move
    )
}

private fun pickBestBlackMove(state: ChessState, level: GameLevel = GameLevel.MEDIUM): ChessMove? {
    val legal = allLegalMoves(state.board, false)
    if (legal.isEmpty()) return null
    if (level == GameLevel.EASY) {
        val captures = legal.filter { state.board[it.to.r * 8 + it.to.c] != '.' }
        return if (captures.isNotEmpty() && Math.random() < 0.45) captures.random() else legal.random()
    }
    val scored = legal.map { move ->
        val cap = state.board[move.to.r * 8 + move.to.c]
        val nextBoard = applyChessBoardMove(state.board, move)
        var score = pieceValue(cap)
        // Prefer center control slightly
        score += (3.5 - abs(move.to.r - 3.5)).toInt() * 6
        score += (3.5 - abs(move.to.c - 3.5)).toInt() * 6
        // Small bonus for putting White in check
        val givesCheck = isKingInCheck(nextBoard, true)
        if (givesCheck) score += if (level == GameLevel.HARD) 60 else 35
        // Avoid leaving moved piece captured immediately for free
        val enemyReplies = allLegalMoves(nextBoard, true)
        if (givesCheck && enemyReplies.isEmpty()) {
            score += 100000 // immediate checkmate
        }
        val movedPieceVal = pieceValue(nextBoard[move.to.r * 8 + move.to.c])
        val worstRecapture = enemyReplies
            .filter { it.to == move.to }
            .maxOfOrNull { movedPieceVal } ?: 0
        val penaltyWeight = if (level == GameLevel.HARD) 0.95 else 0.7
        score -= (worstRecapture * penaltyWeight).toInt()
        if (level == GameLevel.HARD) {
            // Slight bonus for advancing pieces toward opponent and defending own king
            val movingCh = state.board[move.from.r * 8 + move.from.c]
            if (movingCh == 'p') score += move.to.r * 4
            if (isKingInCheck(state.board, false)) score += 20
        }
        move to score
    }
    val topScore = scored.maxOf { it.second }
    val tolerance = if (level == GameLevel.HARD) 5 else 15
    return scored.filter { it.second >= topScore - tolerance }.random().first
}

private data class ChessSaved(val state: ChessState, val vsBot: Boolean)

private fun saveChessState(context: Context, state: ChessState, vsBot: Boolean, gameOutcome: String?) {
    val resumable = gameOutcome == null && state.board != initialChessState().board
    val obj = JSONObject().apply {
        put("board", state.board.joinToString(""))
        put("whiteTurn", state.whiteTurn)
        put("capW", state.capturedByWhite)
        put("capB", state.capturedByBlack)
        put("vsBot", vsBot)
        state.lastMove?.let { m ->
            put("lastMove", "${m.from.r},${m.from.c},${m.to.r},${m.to.c}")
        }
    }
    OfflineGameSaveStore.save(context, OfflineGameId.CHESS, obj, resumable)
}

private fun loadChessState(context: Context): ChessSaved? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.CHESS) ?: return null
    val boardStr = obj.optString("board", "")
    if (boardStr.length != 64) return null
    val lmParts = obj.optString("lastMove", "").split(',').mapNotNull { it.toIntOrNull() }
    val lastMove = if (lmParts.size == 4 && lmParts.all { it in 0..7 }) {
        ChessMove(ChessPos(lmParts[0], lmParts[1]), ChessPos(lmParts[2], lmParts[3]))
    } else null
    return ChessSaved(
        state = ChessState(
            board = boardStr.toList(),
            whiteTurn = obj.optBoolean("whiteTurn", true),
            capturedByWhite = obj.optString("capW", ""),
            capturedByBlack = obj.optString("capB", ""),
            lastMove = lastMove
        ),
        vsBot = obj.optBoolean("vsBot", true)
    )
}

@Composable
fun ChessGameView(topBar: GameTopBarState) {
    val context = LocalContext.current
    val initialSaved = remember { loadChessState(context) }
    var state by remember { mutableStateOf(initialSaved?.state ?: initialChessState()) }
    var history by remember { mutableStateOf(listOf<ChessState>()) }
    var selected by remember { mutableStateOf<ChessPos?>(null) }
    var vsBot by remember { mutableStateOf(initialSaved?.vsBot ?: true) }

    val legalTargets = remember(state, selected) {
        selected?.let { legalMovesForSquare(state.board, it, state.whiteTurn) }.orEmpty().toSet()
    }
    val allMoves = remember(state) { allLegalMoves(state.board, state.whiteTurn) }
    val inCheck = remember(state) { isKingInCheck(state.board, state.whiteTurn) }
    val gameOutcome = remember(allMoves, inCheck, state.whiteTurn) {
        when {
            allMoves.isNotEmpty() -> null
            inCheck -> if (state.whiteTurn) "BLACK WINS" else "WHITE WINS"
            else -> "STALEMATE"
        }
    }
    var winRecorded by remember { mutableStateOf(gameOutcome != null) }

    fun resetChess() {
        state = initialChessState()
        history = emptyList()
        selected = null
        winRecorded = false
        topBar.clearOutcome()
    }

    LaunchedEffect(gameOutcome) {
        if (gameOutcome != null && !winRecorded) {
            winRecorded = true
            val capSummary = "White ${state.capturedByWhite.length} · Black ${state.capturedByBlack.length}"
            when (gameOutcome) {
                "WHITE WINS" -> {
                    val isNew = OfflineGameSaveStore.recordWin(context, OfflineGameId.CHESS)
                    val rec = OfflineGameSaveStore.getRecordLabel(context, OfflineGameId.CHESS).orEmpty()
                    topBar.reportWin(
                        subtitle = "Checkmate! White wins on ${topBar.level.label}.",
                        scoreSummary = capSummary,
                        isNewRecord = isNew,
                        recordLabel = rec,
                        onRestart = ::resetChess
                    )
                }
                "BLACK WINS" -> {
                    if (vsBot) {
                        topBar.reportLose(
                            subtitle = "Checkmate! Black Bot wins on ${topBar.level.label}.",
                            scoreSummary = capSummary,
                            onRestart = ::resetChess
                        )
                    } else {
                        topBar.reportWin(
                            subtitle = "Checkmate! Black wins this 2-player match.",
                            scoreSummary = capSummary,
                            onRestart = ::resetChess
                        )
                    }
                }
                else -> {
                    topBar.reportDraw(
                        subtitle = "Stalemate — no legal moves remaining.",
                        scoreSummary = capSummary,
                        onRestart = ::resetChess
                    )
                }
            }
        }
    }

    LaunchedEffect(state, vsBot, gameOutcome) {
        saveChessState(context, state, vsBot, gameOutcome)
    }
    DisposableEffect(Unit) {
        topBar.levelChangeHandler = { nextLevel ->
            OfflineGameSaveStore.saveLevel(context, OfflineGameId.CHESS, nextLevel)
            resetChess()
        }
        onDispose {
            topBar.levelChangeHandler = null
            saveChessState(context, state, vsBot, gameOutcome)
        }
    }

    LaunchedEffect(history.size, vsBot, gameOutcome, state) {
        val inProgress = gameOutcome == null && state.board != initialChessState().board
        topBar.actions = listOf(
            GameTopAction(
                id = "undo",
                label = "Undo",
                icon = Icons.Rounded.Undo,
                enabled = history.isNotEmpty(),
                onClick = {
                    val stepsBack = if (vsBot && state.whiteTurn && history.size >= 2) 2 else 1
                    if (history.size >= stepsBack) {
                        state = history[history.size - stepsBack]
                        history = history.dropLast(stepsBack)
                        selected = null
                        winRecorded = false
                    }
                }
            ),
            GameTopAction(
                id = "mode",
                label = if (vsBot) "vs Bot" else "2-Player",
                icon = if (vsBot) Icons.Rounded.SmartToy else Icons.Rounded.Group,
                active = vsBot,
                requiresConfirm = inProgress,
                confirmTitle = "Switch Game Mode?",
                confirmMessage = "Switching to ${if (vsBot) "2-Player" else "vs Bot"} will start a new chess match.",
                confirmActionLabel = "Switch",
                onClick = {
                    vsBot = !vsBot
                    resetChess()
                }
            ),
            GameTopAction(
                id = "restart",
                label = "New Game",
                icon = Icons.Rounded.Refresh,
                requiresConfirm = true,
                confirmTitle = "Restart Field Chess?",
                confirmMessage = "Reset all pieces back to the opening position?",
                confirmActionLabel = "Restart",
                onClick = { resetChess() }
            )
        )
    }

    LaunchedEffect(state, vsBot, gameOutcome, topBar.level) {
        if (vsBot && !state.whiteTurn && gameOutcome == null) {
            delay(360)
            val botMove = pickBestBlackMove(state, topBar.level)
            if (botMove != null) {
                history = history + state
                state = applyChessStateMove(state, botMove)
                selected = null
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameStatStrip(
            leftLabel = "TURN",
            leftValue = if (state.whiteTurn) "WHITE" else "BLACK",
            centerLabel = "MODE",
            centerValue = if (vsBot) "VS BOT" else "2-PLAYER",
            rightLabel = "STATUS",
            rightValue = gameOutcome ?: if (inCheck) "CHECK!" else "ACTIVE",
            accent = when {
                gameOutcome != null -> NomadTheme.colors.ok
                inCheck -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
            }
        )

        // Captured strip (Black's captures shown above)
        Text(
            text = "Black captured: ${state.capturedByBlack.ifEmpty { "—" }}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )

        // 8x8 Chessboard
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF2B2118))
                .padding(4.dp)
        ) {
            for (r in 0..7) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    for (c in 0..7) {
                        val pos = ChessPos(r, c)
                        val ch = state.board[r * 8 + c]
                        val isLight = (r + c) % 2 == 0
                        val isSelected = selected == pos
                        val isTarget = pos in legalTargets
                        val isLast = state.lastMove?.from == pos || state.lastMove?.to == pos
                        val isCheckedKing = inCheck && ch == (if (state.whiteTurn) 'K' else 'k')
                        val sqBg = when {
                            isCheckedKing -> Color(0xFFB71C1C)
                            isSelected -> Color(0xFF558B2F)
                            isLast -> if (isLight) Color(0xFFDCE775) else Color(0xFF9E9D24)
                            isLight -> Color(0xFFE6D5B8)
                            else -> Color(0xFF7B5B3E)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(sqBg)
                                .clickable(enabled = gameOutcome == null && (!vsBot || state.whiteTurn)) {
                                    val sel = selected
                                    if (sel != null && pos in legalTargets) {
                                        history = history + state
                                        state = applyChessStateMove(state, ChessMove(sel, pos))
                                        selected = null
                                    } else if (ch.pieceColorIsWhite() == state.whiteTurn) {
                                        selected = pos
                                    } else {
                                        selected = null
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isTarget && ch == '.') {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.28f))
                                )
                            } else if (isTarget) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(2.dp)
                                        .clip(CircleShape)
                                        .background(Color.Red.copy(alpha = 0.28f))
                                )
                            }
                            if (ch != '.') {
                                Text(
                                    text = pieceGlyph(ch),
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (ch.isWhitePiece()) Color(0xFFFFF8E1) else Color(0xFF14110F)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Captured strip (White's captures shown below)
        Text(
            text = "White captured: ${state.capturedByWhite.ifEmpty { "—" }}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
