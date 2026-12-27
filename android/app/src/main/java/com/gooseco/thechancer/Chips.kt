package com.gooseco.thechancer

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.widget.TextView

/**
 * Poker-chip avatars: a coloured disc with a dashed edge, showing the first
 * letter of the player's name, or their number while they have no name.
 */
object Chips {
    private val colors = intArrayOf(
        0xFFD4B06A.toInt(), // brass
        0xFF5FA8D3.toInt(), // blue
        0xFFB07CC6.toInt(), // purple
        0xFFE3DDC8.toInt(), // ivory
        0xFFD9534F.toInt(), // red
        0xFF4FB3A9.toInt(), // teal
        0xFFE08A4B.toInt(), // orange
        0xFFD88BB0.toInt(), // pink
    )

    fun color(player: Int): Int = colors[(player - 1).mod(colors.size)]

    /** Dark text on light chips, ivory on the darker ones. */
    fun textColor(player: Int): Int {
        val c = color(player)
        val lum = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
        return if (lum > 150) 0xFF14201A.toInt() else 0xFFFFFFFF.toInt()
    }

    fun label(player: Int, name: String?): String {
        val n = name?.trim().orEmpty()
        if (n.isEmpty()) return player.toString()
        val cp = n.codePointAt(0)
        return String(Character.toChars(cp)).uppercase()
    }

    fun background(player: Int, density: Float, sizePx: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color(player))
            val w = (sizePx / 18f).coerceAtLeast(2f * density)
            setStroke(w.toInt(), 0xCCFFFFFF.toInt(), w * 1.6f, w * 1.1f)
        }

    /** Styles [view] (a square TextView) as [player]'s chip. [name] null or blank shows the number. */
    fun style(view: TextView, player: Int, name: String?) {
        val d = view.resources.displayMetrics.density
        val size = view.layoutParams?.width?.takeIf { it > 0 } ?: (48 * d).toInt()
        view.background = background(player, d, size)
        view.text = label(player, name)
        view.setTextColor(textColor(player))
    }
}
