package com.example.ui.store

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import org.json.JSONArray
import org.json.JSONObject

private enum class Suit(val symbol: String, val isRed: Boolean) {
    SPADES("♠", false),
    HEARTS("♥", true),
    DIAMONDS("♦", true),
    CLUBS("♣", false)
}

private data class PlayingCard(
    val suit: Suit,
    val rank: Int, // 1=A .. 13=K
    val faceUp: Boolean = false
) {
    val rankLabel: String
        get() = when (rank) {
            1 -> "A"; 11 -> "J"; 12 -> "Q"; 13 -> "K"; else -> rank.toString()
        }
}

private sealed class SolitaireSelection {
    data object Waste : SolitaireSelection()
    data class Tableau(val col: Int, val cardIndex: Int) : SolitaireSelection()
    data class Foundation(val suitIdx: Int) : SolitaireSelection()
}

private data class SolitaireState(
    val stock: List<PlayingCard>,
    val waste: List<PlayingCard>,
    val foundations: List<List<PlayingCard>>, // 4 suits
    val tableau: List<List<PlayingCard>>,     // 7 columns
    val moves: Int = 0,
    val score: Int = 0
)

private fun newKlondikeState(): SolitaireState {
    val deck = Suit.entries.flatMap { s -> (1..13).map { r -> PlayingCard(s, r, false) } }.shuffled()
    var cursor = 0
    val tableau = (0..6).map { col ->
        val size = col + 1
        val pile = deck.subList(cursor, cursor + size).mapIndexed { idx, c ->
            c.copy(faceUp = idx == size - 1)
        }
        cursor += size
        pile
    }
    val stock = deck.subList(cursor, deck.size)
    return SolitaireState(
        stock = stock,
        waste = emptyList(),
        foundations = List(4) { emptyList() },
        tableau = tableau
    )
}

private fun canPlaceOnFoundation(card: PlayingCard, pile: List<PlayingCard>): Boolean =
    if (pile.isEmpty()) card.rank == 1
    else pile.last().suit == card.suit && card.rank == pile.last().rank + 1

private fun canPlaceOnTableau(card: PlayingCard, dest: List<PlayingCard>): Boolean =
    if (dest.isEmpty()) card.rank == 13
    else dest.last().faceUp &&
        dest.last().suit.isRed != card.suit.isRed &&
        dest.last().rank == card.rank + 1

private fun flipTopIfNeeded(col: List<PlayingCard>): List<PlayingCard> =
    if (col.isNotEmpty() && !col.last().faceUp) {
        col.dropLast(1) + col.last().copy(faceUp = true)
    } else col

private fun tryMoveToFoundation(state: SolitaireState, sel: SolitaireSelection, fIdx: Int): SolitaireState? {
    val targetPile = state.foundations[fIdx]
    return when (sel) {
        SolitaireSelection.Waste -> {
            val card = state.waste.lastOrNull() ?: return null
            if (!canPlaceOnFoundation(card, targetPile)) return null
            val nextF = state.foundations.toMutableList().also { it[fIdx] = it[fIdx] + card }
            state.copy(waste = state.waste.dropLast(1), foundations = nextF, moves = state.moves + 1, score = state.score + 10)
        }
        is SolitaireSelection.Tableau -> {
            val col = state.tableau[sel.col]
            if (sel.cardIndex != col.lastIndex) return null
            val card = col.last()
            if (!card.faceUp || !canPlaceOnFoundation(card, targetPile)) return null
            val nextF = state.foundations.toMutableList().also { it[fIdx] = it[fIdx] + card }
            val nextT = state.tableau.toMutableList().also { it[sel.col] = flipTopIfNeeded(col.dropLast(1)) }
            state.copy(foundations = nextF, tableau = nextT, moves = state.moves + 1, score = state.score + 10)
        }
        is SolitaireSelection.Foundation -> null
    }
}

private fun tryMoveToTableau(state: SolitaireState, sel: SolitaireSelection, destCol: Int): SolitaireState? {
    val dest = state.tableau[destCol]
    return when (sel) {
        SolitaireSelection.Waste -> {
            val card = state.waste.lastOrNull() ?: return null
            if (!canPlaceOnTableau(card, dest)) return null
            val nextT = state.tableau.toMutableList().also { it[destCol] = dest + card }
            state.copy(waste = state.waste.dropLast(1), tableau = nextT, moves = state.moves + 1, score = state.score + 5)
        }
        is SolitaireSelection.Tableau -> {
            if (sel.col == destCol) return null
            val src = state.tableau[sel.col]
            if (sel.cardIndex !in src.indices) return null
            val stack = src.subList(sel.cardIndex, src.size)
            if (!stack.first().faceUp || !canPlaceOnTableau(stack.first(), dest)) return null
            val nextT = state.tableau.toMutableList().also {
                it[sel.col] = flipTopIfNeeded(src.subList(0, sel.cardIndex))
                it[destCol] = dest + stack
            }
            state.copy(tableau = nextT, moves = state.moves + 1, score = state.score + 5)
        }
        is SolitaireSelection.Foundation -> {
            val card = state.foundations[sel.suitIdx].lastOrNull() ?: return null
            if (!canPlaceOnTableau(card, dest)) return null
            val nextF = state.foundations.toMutableList().also { it[sel.suitIdx] = it[sel.suitIdx].dropLast(1) }
            val nextT = state.tableau.toMutableList().also { it[destCol] = dest + card }
            state.copy(foundations = nextF, tableau = nextT, moves = state.moves + 1, score = (state.score - 5).coerceAtLeast(0))
        }
    }
}

private fun autoMoveOneToFoundation(state: SolitaireState): SolitaireState? {
    val wasteCard = state.waste.lastOrNull()
    if (wasteCard != null) {
        state.foundations.indices.firstOrNull { canPlaceOnFoundation(wasteCard, state.foundations[it]) }?.let { fIdx ->
            return tryMoveToFoundation(state, SolitaireSelection.Waste, fIdx)
        }
    }
    for (c in state.tableau.indices) {
        val top = state.tableau[c].lastOrNull() ?: continue
        if (!top.faceUp) continue
        state.foundations.indices.firstOrNull { canPlaceOnFoundation(top, state.foundations[it]) }?.let { fIdx ->
            return tryMoveToFoundation(state, SolitaireSelection.Tableau(c, state.tableau[c].lastIndex), fIdx)
        }
    }
    return null
}

private fun encodeCardList(cards: List<PlayingCard>): JSONArray = JSONArray().apply {
    cards.forEach { c -> put("${c.suit.ordinal}:${c.rank}:${if (c.faceUp) 1 else 0}") }
}

private fun decodeCardList(arr: JSONArray?): List<PlayingCard>? {
    arr ?: return null
    val out = ArrayList<PlayingCard>(arr.length())
    for (i in 0 until arr.length()) {
        val parts = arr.optString(i, "").split(':')
        if (parts.size != 3) return null
        val suitIdx = parts[0].toIntOrNull() ?: return null
        val rank = parts[1].toIntOrNull() ?: return null
        val suit = Suit.entries.getOrNull(suitIdx) ?: return null
        if (rank !in 1..13) return null
        out.add(PlayingCard(suit = suit, rank = rank, faceUp = parts[2] == "1"))
    }
    return out
}

private fun saveSolitaireState(context: Context, state: SolitaireState) {
    val totalInFoundations = state.foundations.sumOf { it.size }
    val won = totalInFoundations == 52
    val resumable = !won && (state.moves > 0 || state.waste.isNotEmpty() || totalInFoundations > 0)
    val obj = JSONObject().apply {
        put("stock", encodeCardList(state.stock))
        put("waste", encodeCardList(state.waste))
        put("foundations", JSONArray().apply { state.foundations.forEach { put(encodeCardList(it)) } })
        put("tableau", JSONArray().apply { state.tableau.forEach { put(encodeCardList(it)) } })
        put("moves", state.moves)
        put("score", state.score)
    }
    OfflineGameSaveStore.save(context, OfflineGameId.SOLITAIRE, obj, resumable)
}

private fun loadSolitaireState(context: Context): SolitaireState? {
    val obj = OfflineGameSaveStore.load(context, OfflineGameId.SOLITAIRE) ?: return null
    return runCatching {
        val stock = decodeCardList(obj.optJSONArray("stock")) ?: return null
        val waste = decodeCardList(obj.optJSONArray("waste")) ?: return null
        val fArr = obj.optJSONArray("foundations") ?: return null
        val tArr = obj.optJSONArray("tableau") ?: return null
        if (fArr.length() != 4 || tArr.length() != 7) return null
        val foundations = (0 until 4).map { decodeCardList(fArr.optJSONArray(it)) ?: return null }
        val tableau = (0 until 7).map { decodeCardList(tArr.optJSONArray(it)) ?: return null }
        val totalCards = stock.size + waste.size + foundations.sumOf { it.size } + tableau.sumOf { it.size }
        if (totalCards != 52) return null
        SolitaireState(
            stock = stock,
            waste = waste,
            foundations = foundations,
            tableau = tableau,
            moves = obj.optInt("moves", 0),
            score = obj.optInt("score", 0)
        )
    }.getOrNull()
}

@Composable
fun SolitaireGameView(topBar: GameTopBarState) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(loadSolitaireState(context) ?: newKlondikeState()) }
    var history by remember { mutableStateOf(listOf<SolitaireState>()) }
    var selection by remember { mutableStateOf<SolitaireSelection?>(null) }

    val totalInFoundations = state.foundations.sumOf { it.size }
    val won = totalInFoundations == 52
    var winRecorded by remember { mutableStateOf(won) }
    var runStartBest by remember {
        mutableStateOf(OfflineGameSaveStore.loadRecord(context, OfflineGameId.SOLITAIRE)?.bestValue ?: 0L)
    }
    val drawCount = when (topBar.level) {
        GameLevel.EASY -> 1
        GameLevel.MEDIUM -> 2
        GameLevel.HARD -> 3
    }

    fun resetSolitaire() {
        state = newKlondikeState()
        history = emptyList()
        selection = null
        winRecorded = false
        runStartBest = OfflineGameSaveStore.loadRecord(context, OfflineGameId.SOLITAIRE)?.bestValue ?: 0L
        topBar.clearOutcome()
    }

    LaunchedEffect(state.score) {
        if (state.score > 0) {
            val existingWins = OfflineGameSaveStore.loadRecord(context, OfflineGameId.SOLITAIRE)?.wins ?: 0
            OfflineGameSaveStore.recordBestHigh(
                context = context,
                game = OfflineGameId.SOLITAIRE,
                score = state.score.toLong()
            ) { bestScore ->
                if (existingWins > 0) "${existingWins}W · Best $bestScore" else "Best $bestScore"
            }
        }
    }

    LaunchedEffect(won) {
        if (won && !winRecorded) {
            winRecorded = true
            val isNewRecord = OfflineGameSaveStore.recordWin(
                context = context,
                game = OfflineGameId.SOLITAIRE,
                metricValue = state.score.toLong(),
                higherIsBetter = true
            ) { w, bestScore ->
                if (bestScore > 0L) "${w}W · Best $bestScore" else "${w}W"
            } || state.score.toLong() > runStartBest
            val rec = OfflineGameSaveStore.getRecordLabel(context, OfflineGameId.SOLITAIRE).orEmpty()
            topBar.reportWin(
                subtitle = "All 52 cards stacked on ${topBar.level.label} (Draw $drawCount)!",
                scoreSummary = "Score ${state.score} · ${state.moves} moves",
                isNewRecord = isNewRecord,
                recordLabel = rec,
                onRestart = ::resetSolitaire
            )
        }
    }

    LaunchedEffect(state) {
        saveSolitaireState(context, state)
    }
    DisposableEffect(Unit) {
        topBar.levelChangeHandler = { nextLevel ->
            OfflineGameSaveStore.saveLevel(context, OfflineGameId.SOLITAIRE, nextLevel)
            resetSolitaire()
        }
        onDispose {
            topBar.levelChangeHandler = null
            saveSolitaireState(context, state)
        }
    }

    fun pushState(next: SolitaireState) {
        history = (history + state).takeLast(40)
        state = next
        selection = null
    }

    LaunchedEffect(history.size, state, won) {
        topBar.actions = listOf(
            GameTopAction(
                id = "undo",
                label = "Undo",
                icon = Icons.Rounded.Undo,
                enabled = history.isNotEmpty() && !won,
                onClick = {
                    if (history.isNotEmpty()) {
                        state = history.last()
                        history = history.dropLast(1)
                        selection = null
                    }
                }
            ),
            GameTopAction(
                id = "auto",
                label = "Auto",
                icon = Icons.Rounded.AutoFixHigh,
                enabled = !won,
                onClick = {
                    var cur = state
                    var changed = false
                    while (true) {
                        val nxt = autoMoveOneToFoundation(cur) ?: break
                        if (!changed) history = (history + state).takeLast(40)
                        cur = nxt
                        changed = true
                    }
                    if (changed) {
                        state = cur
                        selection = null
                    }
                }
            ),
            GameTopAction(
                id = "restart",
                label = "Deal New",
                icon = Icons.Rounded.Refresh,
                requiresConfirm = true,
                confirmTitle = "Deal New Solitaire Hand?",
                confirmMessage = "Shuffle all 52 cards and deal a new hand?",
                confirmActionLabel = "Deal New",
                onClick = { resetSolitaire() }
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E2A1E))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GameStatStrip(
            leftLabel = "SCORE",
            leftValue = "${state.score}",
            centerLabel = "DRAW $drawCount · MOVES",
            centerValue = "${state.moves}",
            rightLabel = "FOUNDATION",
            rightValue = if (won) "YOU WIN!" else "$totalInFoundations/52",
            accent = if (won) NomadTheme.colors.ok else MaterialTheme.colorScheme.primary
        )

        // Stock, Waste & 4 Foundations row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Stock pile
            CardSlotBox(
                modifier = Modifier.weight(1f),
                highlight = false,
                onClick = {
                    if (state.stock.isNotEmpty()) {
                        val takeCount = minOf(drawCount, state.stock.size)
                        val drawn = state.stock.takeLast(takeCount).reversed().map { it.copy(faceUp = true) }
                        pushState(state.copy(stock = state.stock.dropLast(takeCount), waste = state.waste + drawn, moves = state.moves + 1))
                    } else if (state.waste.isNotEmpty()) {
                        val recycled = state.waste.reversed().map { it.copy(faceUp = false) }
                        pushState(state.copy(stock = recycled, waste = emptyList(), moves = state.moves + 1))
                    }
                }
            ) {
                if (state.stock.isNotEmpty()) {
                    CardBackFace(label = "${state.stock.size}")
                } else {
                    Text("↻", color = Color(0xFF90A4AE), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Waste pile
            val wasteTop = state.waste.lastOrNull()
            val wasteSelected = selection == SolitaireSelection.Waste
            CardSlotBox(
                modifier = Modifier.weight(1f),
                highlight = wasteSelected,
                onClick = {
                    if (wasteTop != null) {
                        if (wasteSelected) {
                            // Double tap auto-send to foundation if legal
                            val auto = state.foundations.indices.firstNotNullOfOrNull { fIdx ->
                                tryMoveToFoundation(state, SolitaireSelection.Waste, fIdx)
                            }
                            if (auto != null) pushState(auto) else selection = null
                        } else {
                            selection = SolitaireSelection.Waste
                        }
                    }
                }
            ) {
                if (wasteTop != null) PlayingCardMini(wasteTop, selected = wasteSelected)
            }

            Spacer(Modifier.width(6.dp))

            // 4 Foundations
            Suit.entries.forEachIndexed { fIdx, suit ->
                val pile = state.foundations[fIdx]
                val top = pile.lastOrNull()
                val isSelected = selection == SolitaireSelection.Foundation(fIdx)
                CardSlotBox(
                    modifier = Modifier.weight(1f),
                    highlight = isSelected,
                    onClick = {
                        val sel = selection
                        if (sel != null && sel !is SolitaireSelection.Foundation) {
                            val moved = tryMoveToFoundation(state, sel, fIdx)
                            if (moved != null) {
                                pushState(moved)
                                return@CardSlotBox
                            }
                        }
                        selection = if (top != null && !isSelected) SolitaireSelection.Foundation(fIdx) else null
                    }
                ) {
                    if (top != null) PlayingCardMini(top, selected = isSelected)
                    else Text(
                        suit.symbol,
                        fontSize = 18.sp,
                        color = if (suit.isRed) Color(0xFFE57373).copy(alpha = 0.7f) else Color(0xFFB0BEC5).copy(alpha = 0.7f)
                    )
                }
            }
        }

        // 7 Tableau columns
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 36.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                state.tableau.forEachIndexed { colIdx, col ->
                    val colHeight = (68 + (col.size - 1).coerceAtLeast(0) * 26).dp
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(colHeight.coerceAtLeast(72.dp))
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = if (col.isEmpty()) 0.08f else 0f))
                            .clickable(enabled = col.isEmpty() && selection != null) {
                                val sel = selection ?: return@clickable
                                tryMoveToTableau(state, sel, colIdx)?.let(::pushState)
                            }
                    ) {
                        col.forEachIndexed { cardIdx, card ->
                            val isSelected = selection == SolitaireSelection.Tableau(colIdx, cardIdx)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(66.dp)
                                    .offset(y = (cardIdx * 24).dp)
                                    .clickable {
                                        val sel = selection
                                        if (sel != null) {
                                            if (sel == SolitaireSelection.Tableau(colIdx, cardIdx)) {
                                                // Second tap tries foundation
                                                val fMoved = state.foundations.indices.firstNotNullOfOrNull { fIdx ->
                                                    tryMoveToFoundation(state, sel, fIdx)
                                                }
                                                if (fMoved != null) pushState(fMoved) else selection = null
                                                return@clickable
                                            }
                                            val tMoved = tryMoveToTableau(state, sel, colIdx)
                                            if (tMoved != null) {
                                                pushState(tMoved)
                                                return@clickable
                                            }
                                        }
                                        if (card.faceUp) {
                                            selection = SolitaireSelection.Tableau(colIdx, cardIdx)
                                        }
                                    }
                            ) {
                                if (card.faceUp) {
                                    PlayingCardMini(card, selected = isSelected, compactTop = true)
                                } else {
                                    CardBackFace()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CardSlotBox(
    modifier: Modifier = Modifier,
    highlight: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(64.dp),
        shape = RoundedCornerShape(8.dp),
        color = Color.White.copy(alpha = 0.1f),
        border = BorderStroke(
            width = if (highlight) 2.dp else 1.dp,
            color = if (highlight) Color(0xFFFFD54F) else Color.White.copy(alpha = 0.25f)
        )
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun CardBackFace(label: String = "") {
    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(7.dp),
        color = Color(0xFF1F4E79),
        border = BorderStroke(1.dp, Color(0xFF90CAF9).copy(alpha = 0.55f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (label.isNotEmpty()) {
                Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun PlayingCardMini(
    card: PlayingCard,
    selected: Boolean,
    compactTop: Boolean = false
) {
    val ink = if (card.suit.isRed) Color(0xFFC62828) else Color(0xFF1A1F24)
    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(7.dp),
        color = if (selected) Color(0xFFFFF8E1) else Color(0xFFFDFBF7),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) Color(0xFFF9A825) else Color(0xFFB0BEC5)
        ),
        shadowElevation = 2.dp
    ) {
        if (compactTop) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 3.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(card.rankLabel, color = ink, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 12.sp)
                    Text(card.suit.symbol, color = ink, fontSize = 11.sp, lineHeight = 12.sp)
                }
                Text(
                    card.suit.symbol,
                    color = ink.copy(alpha = 0.85f),
                    fontSize = 19.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                Spacer(Modifier.height(2.dp))
            }
        } else {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "${card.rankLabel}${card.suit.symbol}",
                    color = ink,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}
