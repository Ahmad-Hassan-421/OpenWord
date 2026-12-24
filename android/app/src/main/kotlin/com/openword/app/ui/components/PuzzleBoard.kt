package com.openword.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import com.openword.app.core.audio.LocalSounds
import com.openword.app.core.audio.Sound
import com.openword.app.ui.art.avatarImage
import com.openword.app.ui.theme.LocalOpenWordColors
import kotlinx.coroutines.delay

private const val SIDE = 3
const val PUZZLE_PIECES = SIDE * SIDE

/** The order in which pieces are laid, so the picture grows from all sides and the face comes last. */
private val LAYING_ORDER = intArrayOf(6, 2, 8, 0, 5, 3, 7, 1, 4)

/** One jigsaw piece of a board that is [board] pixels wide, with round tabs shared with its neighbours. */
private fun pieceShape(index: Int, board: Float): Path {
    val cell = board / SIDE
    val column = index % SIDE
    val row = index / SIDE
    val knob = cell * 0.13f
    fun circle(x: Float, y: Float) = Path().apply { addOval(Rect(Offset(x, y), knob)) }
    var shape = Path().apply { addRect(Rect(column * cell, row * cell, (column + 1) * cell, (row + 1) * cell)) }
    fun join(tab: Path, isMine: Boolean) {
        shape = Path.combine(if (isMine) PathOperation.Union else PathOperation.Difference, shape, tab)
    }
    // The tab between two pieces belongs to one of them and leaves a hole in the other.
    fun leftOwnsTab(c: Int, r: Int) = (c + r) % 2 == 0
    fun upperOwnsTab(c: Int, r: Int) = (c + r) % 2 == 1
    val middleX = (column + 0.5f) * cell
    val middleY = (row + 0.5f) * cell
    val out = knob * 0.6f
    fun horizontalTab(c: Int) = (c + 1) * cell + if (leftOwnsTab(c, row)) out else -out
    fun verticalTab(r: Int) = (r + 1) * cell + if (upperOwnsTab(column, r)) out else -out
    if (column < SIDE - 1) join(circle(horizontalTab(column), middleY), leftOwnsTab(column, row))
    if (column > 0) join(circle(horizontalTab(column - 1), middleY), !leftOwnsTab(column - 1, row))
    if (row < SIDE - 1) join(circle(middleX, verticalTab(row)), upperOwnsTab(column, row))
    if (row > 0) join(circle(middleX, verticalTab(row - 1)), !upperOwnsTab(column, row - 1))
    return shape
}

/**
 * An avatar as a jigsaw of nine pieces, [pieces] of them found. Pieces after [piecesBefore] fly in one by
 * one, then [onLaid] is called.
 */
@Composable
fun PuzzleBoard(
    avatarId: Int,
    pieces: Int,
    modifier: Modifier = Modifier,
    piecesBefore: Int = pieces,
    onLaid: () -> Unit = {},
) {
    val colors = LocalOpenWordColors.current
    val sounds = LocalSounds.current
    val context = LocalContext.current
    val picture = remember(avatarId) { ImageBitmap.imageResource(context.resources, avatarImage(avatarId)) }
    val flights = remember(avatarId, pieces, piecesBefore) {
        List(PUZZLE_PIECES) { Animatable(if (it < piecesBefore) 1f else 0f) }
    }
    LaunchedEffect(flights) {
        if (piecesBefore < pieces) delay(350)
        for (step in piecesBefore until pieces.coerceAtMost(PUZZLE_PIECES)) {
            flights[step].animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 190f))
            sounds?.play(Sound.PIECE, 1f + step * 0.03f)
        }
        if (piecesBefore < pieces) onLaid()
    }
    val shapes = remember { HashMap<Float, List<Path>>() }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .semantics { contentDescription = "Avatar puzzle, $pieces of $PUZZLE_PIECES pieces found" },
    ) {
        val board = size.minDimension
        val outlines = shapes.getOrPut(board) { List(PUZZLE_PIECES) { pieceShape(it, board) } }
        val frame = Path().apply {
            addRoundRect(RoundRect(Rect(Offset.Zero, Size(board, board)), CornerRadius(board * 0.07f)))
        }
        clipPath(frame) {
            drawRect(colors.bgInteractive, size = Size(board, board))
            outlines.forEach { drawPath(it, Color.White.copy(alpha = 0.09f), style = Stroke(board * 0.006f)) }
        }
        val isComplete = flights.all { it.value >= 1f }
        LAYING_ORDER.forEachIndexed { step, index ->
            val flight = flights[step].value
            if (flight <= 0.001f) return@forEachIndexed
            withTransform({
                val centre = Offset((index % SIDE + 0.5f) * board / SIDE, (index / SIDE + 0.5f) * board / SIDE)
                translate(0f, (1f - flight) * board * 0.9f)
                rotate((1f - flight) * 70f, centre)
                val zoom = 1f + (1f - flight) * 0.35f
                scale(zoom, zoom, centre)
                if (flight >= 1f) clipPath(frame)
            }) { piece(outlines[index], picture, board, isComplete) }
        }
    }
}

private fun DrawScope.piece(shape: Path, picture: ImageBitmap, board: Float, isComplete: Boolean) {
    clipPath(shape) { drawImage(picture, dstSize = IntSize(board.toInt(), board.toInt())) }
    val seam = if (isComplete) 0.16f else 0.55f
    drawPath(shape, Color.Black.copy(alpha = seam), style = Stroke(board * 0.006f))
}
