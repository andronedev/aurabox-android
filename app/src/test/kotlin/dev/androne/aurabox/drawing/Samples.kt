package dev.androne.aurabox.drawing

import dev.androne.aurabox.protocol.LedColor
import dev.androne.aurabox.protocol.Picture

private const val COLORS = ".RGYBMCW"

private fun picture(vararg rows: String) = Picture { x, y -> LedColor.entries[COLORS.indexOf(rows[y][x])] }

/** A sun that sets over the sea. */
internal val SUNSET =
    picture(
        "BBBBBBBBBB",
        "BBMMMMMMBB",
        "MMMMYYMMMM",
        "MMMYYYYMMM",
        "RRYYYYYYRR",
        "RRYYYYYYRR",
        "CCCCYYCCCC",
        "BBBCYYCBBB",
        "BBBBCCBBBB",
        "BBBBBBBBBB",
    )

internal val WAVE =
    picture(
        "..........",
        "..........",
        "...CCC....",
        "..CWWCC...",
        ".CCW..CC..",
        ".CC....C..",
        "CCB.......",
        "CBB....CCC",
        "BBBBBBBBBB",
        "BBBBBBBBBB",
    )

internal val HEART =
    picture(
        "..........",
        "..RR..RR..",
        ".RMMRRRRR.",
        ".RMRRRRRR.",
        ".RRRRRRRR.",
        "..RRRRRR..",
        "...RRRR...",
        "....RR....",
        "..........",
        "..........",
    )
