package dev.androne.aurabox.home

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.MutatorMutex
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.Picture
import dev.androne.aurabox.protocol.View
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/** Those a finger goes through. [View.COUNTDOWN] stays at zero with our firmware. */
internal val SWIPED_VIEWS = View.entries - View.COUNTDOWN

/** From one view to the next, in dots: the screen, and a dark column between them. */
private const val PAGE = Picture.SIZE + 1

/** How far a finger has to go for the next view, in dots, and how fast without going that far. */
private const val ENOUGH = 3.5f
private const val FAST = 25f

/** The views side by side, moving under the LEDs, which stay in place. */
@Stable
internal class ViewSwipe(
    view: View?,
) {
    var view by mutableStateOf(view)
        private set

    /** In dots, positive towards the next view. */
    private var offset by mutableFloatStateOf(0f)

    /** How far this finger went, which may start while the last view still moves. */
    private var dragged = 0f

    /** A finger stops the motion that was going on. */
    private val motion = MutatorMutex()

    /** In whole dots, since a LED cannot move. */
    val shift by derivedStateOf { offset.roundToInt() }

    /** The view that shows the most. */
    val nearest by derivedStateOf { if (abs(shift) * 2 > PAGE) neighbour(shift.sign) else this.view }

    fun picture(draw: (View?) -> Picture): Picture {
        val here = draw(view)
        val shift = shift
        if (shift == 0) return here
        val there = draw(neighbour(shift.sign))
        return Picture { x, y ->
            val from = x + shift
            val beyond = from - PAGE * shift.sign
            when {
                from in 0 until Picture.SIZE -> here[from, y]
                beyond in 0 until Picture.SIZE -> there[beyond, y]
                else -> LedColor.BLACK
            }
        }
    }

    suspend fun hold() = motion.mutate(MutatePriority.UserInput) {}

    fun drag(dots: Float) {
        dragged -= dots
        offset = (offset - dots).coerceIn(-PAGE.toFloat(), PAGE.toFloat())
    }

    /** The new view when the finger went far or fast enough, else null. [settle] comes after. */
    fun release(velocity: Float): View? {
        val way =
            when {
                abs(velocity) > FAST -> if (velocity.sign != dragged.sign) -velocity.sign else 0f
                abs(dragged) > ENOUGH -> dragged.sign
                else -> 0f
            }
        dragged = 0f
        return if (way == 0f) null else turn(way.toInt())
    }

    /** To a neighbour, at once. Nothing moves yet: it is the place it is seen from that changes. */
    fun turn(way: Int): View {
        val next = neighbour(way)
        view = next
        offset = (offset - way * PAGE).coerceIn(-PAGE.toFloat(), PAGE.toFloat())
        return next
    }

    /** Brings [view] in front. */
    suspend fun settle(spec: AnimationSpec<Float>) =
        motion.mutate { animate(offset, 0f, animationSpec = spec) { value, _ -> offset = value } }

    fun jump(view: View?) {
        this.view = view
        offset = 0f
    }

    private fun neighbour(way: Int): View {
        val at = SWIPED_VIEWS.indexOf(view)
        if (at < 0) return if (way > 0) SWIPED_VIEWS.first() else SWIPED_VIEWS.last()
        return SWIPED_VIEWS[(at + way).mod(SWIPED_VIEWS.size)]
    }
}

@Composable
internal fun rememberViewSwipe(view: View?): ViewSwipe {
    val swipe = remember { ViewSwipe(view) }
    LaunchedEffect(view) { if (swipe.view != view) swipe.jump(view) }
    return swipe
}
