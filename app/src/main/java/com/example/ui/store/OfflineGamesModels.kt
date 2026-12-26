package com.example.ui.store

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Abc
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Grid4x4
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Help
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

enum class OfflineGameId(
    val title: String,
    val developer: String,
    val category: String,
    val subTag: String,
    val badge: String,
    val rating: String,
    val sizeLabel: String,
    val accentColor: Color,
    val secondaryColor: Color,
    val icon: ImageVector,
    val description: String
) {
    SOLITAIRE(
        title = "Camp Solitaire",
        developer = "Campo Libre Arcade",
        category = "Card",
        subTag = "Klondike · Undo",
        badge = "New",
        rating = "4.9",
        sizeLabel = "Built-in",
        accentColor = Color(0xFF1B5E20),
        secondaryColor = Color(0xFF0A3216),
        icon = Icons.Rounded.Style,
        description = "Full 52-card Klondike Solitaire with draw/recycle, foundation auto-move, undo, and crisp cards."
    ),
    MAHJONG(
        title = "Mahjong Pairs",
        developer = "Campo Libre Arcade",
        category = "Tile",
        subTag = "3-Layer · Hint",
        badge = "New",
        rating = "4.9",
        sizeLabel = "Built-in",
        accentColor = Color(0xFFB71C1C),
        secondaryColor = Color(0xFF4E342E),
        icon = Icons.Rounded.Dashboard,
        description = "3-layer pyramid Mahjong Solitaire with free-tile blocking rules, hint highlight, shuffle, and undo."
    ),
    CHESS(
        title = "Camp Chess",
        developer = "Campo Libre Arcade",
        category = "Board",
        subTag = "vs Bot · 2P",
        badge = "Popular",
        rating = "4.9",
        sizeLabel = "Built-in",
        accentColor = Color(0xFF6D4C41),
        secondaryColor = Color(0xFF3E2723),
        icon = Icons.Rounded.Casino,
        description = "Full 8x8 chess with legal moves, check & checkmate detection, undo, AI bot, and 2-player mode."
    ),
    SNAKE(
        title = "Trail Snake",
        developer = "Campo Libre Arcade",
        category = "Arcade",
        subTag = "Swipe · D-Pad",
        badge = "Popular",
        rating = "4.8",
        sizeLabel = "Built-in",
        accentColor = Color(0xFF00838F),
        secondaryColor = Color(0xFF004D40),
        icon = Icons.Rounded.SportsEsports,
        description = "Guide your trail scout across the grid with swipe or D-pad controls, collect beacons, and beat your best score."
    ),
    SUDOKU(
        title = "Classic Sudoku",
        developer = "Campo Libre Arcade",
        category = "Logic",
        subTag = "9x9 · Hints",
        badge = "New",
        rating = "4.8",
        sizeLabel = "Built-in",
        accentColor = Color(0xFF1565C0),
        secondaryColor = Color(0xFF0D47A1),
        icon = Icons.Rounded.GridOn,
        description = "9x9 Sudoku with row/column/box highlights, live conflict checks, number pad, and hints."
    ),
    REVERSI(
        title = "Field Reversi",
        developer = "Campo Libre Arcade",
        category = "Board",
        subTag = "Othello · Bot",
        badge = "New",
        rating = "4.7",
        sizeLabel = "Built-in",
        accentColor = Color(0xFF2E7D32),
        secondaryColor = Color(0xFF1B5E20),
        icon = Icons.Rounded.Apps,
        description = "Classic 8x8 disc-flipping strategy game with legal move dots, corner-smart bot, and 2-player mode."
    ),
    CHECKERS(
        title = "Field Checkers",
        developer = "Campo Libre Arcade",
        category = "Board",
        subTag = "vs Bot · 2P",
        badge = "Offline",
        rating = "4.7",
        sizeLabel = "Built-in",
        accentColor = Color(0xFF5D4037),
        secondaryColor = Color(0xFF263238),
        icon = Icons.Rounded.Apps,
        description = "Classic 8x8 draughts with forced captures, King promotion, smart bot, and pass-and-play."
    ),
    CONNECT_4(
        title = "Camp Four",
        developer = "Campo Libre Arcade",
        category = "Strategy",
        subTag = "4-in-a-row",
        badge = "Offline",
        rating = "4.8",
        sizeLabel = "Built-in",
        accentColor = Color(0xFF0277BD),
        secondaryColor = Color(0xFF01579B),
        icon = Icons.Rounded.GridOn,
        description = "Drop amber and teal discs to link four in a row before the blocking AI bot beats you."
    ),
    FALLING_BLOCKS(
        title = "Trail Blocks",
        developer = "Campo Libre Arcade",
        category = "Arcade",
        subTag = "Stack & clear",
        badge = "Offline",
        rating = "4.8",
        sizeLabel = "Built-in",
        accentColor = Color(0xFF7B1FA2),
        secondaryColor = Color(0xFF4A148C),
        icon = Icons.Rounded.Extension,
        description = "Rotate and drop falling blocks to clear horizontal lines as the pace speeds up."
    ),
    LIGHTS_OUT(
        title = "Lights Out",
        developer = "Campo Libre Arcade",
        category = "Logic",
        subTag = "5x5 lanterns",
        badge = "New",
        rating = "4.6",
        sizeLabel = "Built-in",
        accentColor = Color(0xFFF9A825),
        secondaryColor = Color(0xFFE65100),
        icon = Icons.Rounded.Lightbulb,
        description = "Toggle every camp lantern off using neighbor-flipping logic from guaranteed solvable boards."
    ),
    SIMON_SIGNAL(
        title = "Simon Signal",
        developer = "Campo Libre Comms",
        category = "Memory",
        subTag = "Light & sound",
        badge = "New",
        rating = "4.7",
        sizeLabel = "Built-in",
        accentColor = Color(0xFFC2185B),
        secondaryColor = Color(0xFF4A148C),
        icon = Icons.Rounded.MusicNote,
        description = "Repeat growing light-and-tone signal sequences with real audio feedback and streak tracking."
    ),
    REACTION_TIMER(
        title = "Reflex Lab",
        developer = "Campo Libre",
        category = "Skill",
        subTag = "ms Timer",
        badge = "New",
        rating = "4.6",
        sizeLabel = "Built-in",
        accentColor = Color(0xFFD84315),
        secondaryColor = Color(0xFF3E2723),
        icon = Icons.Rounded.Timer,
        description = "Measure your tap reaction speed in milliseconds with false-start detection and rolling averages."
    ),
    GAME_2048(
        title = "Basecamp 2048",
        developer = "Campo Libre Arcade",
        category = "Puzzle",
        subTag = "Number merge",
        badge = "Popular",
        rating = "4.9",
        sizeLabel = "Built-in",
        accentColor = Color(0xFFE65100),
        secondaryColor = Color(0xFFBF360C),
        icon = Icons.Rounded.Grid4x4,
        description = "Slide tiles to combine matching rations and reach 2048. Swipe or use the directional pad."
    ),
    MINESWEEPER(
        title = "Field Sweep",
        developer = "Campo Libre Arcade",
        category = "Puzzle",
        subTag = "Tactical grid",
        badge = "Offline",
        rating = "4.8",
        sizeLabel = "Built-in",
        accentColor = Color(0xFF2E7D32),
        secondaryColor = Color(0xFF1B5E20),
        icon = Icons.Rounded.GridOn,
        description = "Clear the camp sector without triggering buried hazards. Switch between Reveal and Flag modes."
    ),
    WORD_SCOUT(
        title = "Word Scout",
        developer = "Campo Libre",
        category = "Word",
        subTag = "Survival vocab",
        badge = "Offline",
        rating = "4.7",
        sizeLabel = "Built-in",
        accentColor = Color(0xFF2E7D32),
        secondaryColor = Color(0xFF004D40),
        icon = Icons.Rounded.Abc,
        description = "Guess hidden outdoor, radio, first-aid, and survival terms before you run out of lives."
    ),
    TIC_TAC_TOE(
        title = "Tactics X/O",
        developer = "Campo Libre Arcade",
        category = "Board",
        subTag = "vs Bot · 2P",
        badge = "2-Player",
        rating = "4.6",
        sizeLabel = "Built-in",
        accentColor = Color(0xFF5E35B1),
        secondaryColor = Color(0xFF311B92),
        icon = Icons.Rounded.ViewModule,
        description = "Quick strategy match against a smart field bot or pass-and-play with a partner around camp."
    ),
    MEMORY_MATCH(
        title = "Gear Match",
        developer = "Campo Libre Arcade",
        category = "Memory",
        subTag = "Pack pairs",
        badge = "Brain",
        rating = "4.7",
        sizeLabel = "Built-in",
        accentColor = Color(0xFFC2185B),
        secondaryColor = Color(0xFF880E4F),
        icon = Icons.Rounded.Style,
        description = "Sharpen recall by matching identical field essentials in as few flips as possible."
    ),
    MORSE_TRAINER(
        title = "Morse Key Lab",
        developer = "Campo Libre Comms",
        category = "Field Skill",
        subTag = "Audio & Quiz",
        badge = "Audio",
        rating = "4.9",
        sizeLabel = "Built-in",
        accentColor = Color(0xFF1565C0),
        secondaryColor = Color(0xFF0D47A1),
        icon = Icons.Rounded.Radio,
        description = "Key real dot/dash tones, broadcast SOS with audio beeps, and practice decoding letters offline."
    ),
    SLIDE_15(
        title = "15-Tile Slide",
        developer = "Campo Libre Arcade",
        category = "Puzzle",
        subTag = "Classic logic",
        badge = "Offline",
        rating = "4.6",
        sizeLabel = "Built-in",
        accentColor = Color(0xFF00695C),
        secondaryColor = Color(0xFF004D40),
        icon = Icons.Rounded.Psychology,
        description = "Reorder numbered supply crates from 1 to 15 with the single open slot."
    ),
    FIELD_QUIZ(
        title = "Survival Quiz",
        developer = "Campo Libre",
        category = "Trivia",
        subTag = "First aid · Nav",
        badge = "Offline",
        rating = "4.8",
        sizeLabel = "Built-in",
        accentColor = Color(0xFFF9A825),
        secondaryColor = Color(0xFFE65100),
        icon = Icons.Rounded.Help,
        description = "Test real-world outdoor survival, water safety, first aid, knots, and radio prowords offline."
    )
}
