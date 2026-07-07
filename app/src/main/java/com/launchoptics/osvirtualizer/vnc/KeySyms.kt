package com.launchoptics.osvirtualizer.vnc

/**
 * A small subset of the X11 keysym table — enough to drive a desktop
 * install wizard and general typing. Printable ASCII keysyms are numerically
 * identical to their Unicode code point, which covers most typing; the rest
 * are the handful of control keys every OS installer/login screen needs.
 */
object KeySyms {
    const val BACKSPACE = 0xff08
    const val TAB = 0xff09
    const val RETURN = 0xff0d
    const val ESCAPE = 0xff1b
    const val DELETE = 0xffff
    const val HOME = 0xff50
    const val LEFT = 0xff51
    const val UP = 0xff52
    const val RIGHT = 0xff53
    const val DOWN = 0xff54
    const val END = 0xff57
    const val SHIFT_L = 0xffe1
    const val CONTROL_L = 0xffe3
    const val ALT_L = 0xffe9
    const val SUPER_L = 0xffeb

    /** Maps a typed Unicode character to its RFB keysym, or null if unsupported. */
    fun forChar(c: Char): Int? {
        val code = c.code
        return if (code in 0x20..0x7e) code else null
    }
}
