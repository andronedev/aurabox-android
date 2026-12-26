package dev.androne.aurabox.drawing

import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.Picture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MOST_UNDONE = 50

data class DrawingState(
    val picture: Picture,
    /** The last one first. */
    val kept: List<Picture>,
    val canUndo: Boolean = false,
) {
    val isKept get() = picture in kept
}

/** A dot of the screen, or a place past its edges. */
data class Dot(
    val x: Int,
    val y: Int,
)

/** What stays on the phone: the drawing under way first, then those kept. */
interface DrawingsMemory {
    var pictures: List<Picture>
}

class PreferencesDrawingsMemory(
    context: Context,
) : DrawingsMemory {
    private val preferences = context.getSharedPreferences("drawings", Context.MODE_PRIVATE)

    @OptIn(ExperimentalStdlibApi::class)
    override var pictures: List<Picture>
        get() =
            preferences
                .getString("pictures", null)
                .orEmpty()
                .split(' ')
                .mapNotNull { Picture.unpack(it.hexToByteArray()) }
        set(value) =
            preferences.edit { putString("pictures", value.joinToString(" ") { it.pack().toHexString() }) }
}

/** @param show gives the box each new picture, as fast as the finger goes. */
class DrawingViewModel(
    private val memory: DrawingsMemory,
    private val show: (Picture) -> Unit,
) : ViewModel() {
    private val undone = ArrayDeque<Picture>()
    private var beforeStroke: Picture? = null

    private val mutableState =
        MutableStateFlow(
            memory.pictures.let { DrawingState(it.firstOrNull() ?: Picture.BLACK, it.drop(1)) },
        )
    val state: StateFlow<DrawingState> = mutableState.asStateFlow()

    /** Shows the drawing under way. An empty one would only switch the screen off. */
    fun open() {
        if (state.value.picture != Picture.BLACK) show(state.value.picture)
    }

    /** From where the finger was to where it is, or on one dot when it lands. */
    fun paint(
        from: Dot?,
        to: Dot,
        color: LedColor,
    ) {
        if (from == null) beforeStroke = state.value.picture
        val picture = state.value.picture.withLine(from ?: to, to, color)
        if (picture == state.value.picture) return
        beforeStroke?.let(::remember)
        beforeStroke = null
        become(picture)
    }

    fun undo() {
        become(undone.removeLastOrNull() ?: return)
    }

    fun clear() = replace(Picture.BLACK)

    fun replace(picture: Picture) {
        if (picture != state.value.picture) remember(state.value.picture)
        become(picture)
    }

    /** Keeps the drawing, or no longer. It stays under the finger either way. */
    fun toggleKept() {
        val now = state.value
        if (now.picture == Picture.BLACK) return
        save(now.copy(kept = if (now.isKept) now.kept - now.picture else listOf(now.picture) + now.kept))
    }

    private fun remember(picture: Picture) {
        undone += picture
        if (undone.size > MOST_UNDONE) undone.removeFirst()
    }

    private fun become(picture: Picture) {
        save(state.value.copy(picture = picture, canUndo = undone.isNotEmpty()))
        show(picture)
    }

    private fun save(state: DrawingState) {
        mutableState.value = state
        memory.pictures = listOf(state.picture) + state.kept
    }
}

/** A fast finger skips dots: the line between two of its places does not. */
private fun Picture.withLine(
    from: Dot,
    to: Dot,
    color: LedColor,
): Picture {
    val steps = maxOf(abs(to.x - from.x), abs(to.y - from.y)).coerceAtLeast(1)
    val line =
        (0..steps).mapTo(mutableSetOf()) {
            val share = it.toFloat() / steps
            Dot(from.x + ((to.x - from.x) * share).roundToInt(), from.y + ((to.y - from.y) * share).roundToInt())
        }
    return Picture { x, y -> if (Dot(x, y) in line) color else this[x, y] }
}
