package com.example.core

/**
 * Standard USB HID Usage IDs (Usage Page 0x07 Keyboard/Keypad & 0x0C Consumer Control)
 * and mouse button masks for Bluetooth HID and Wi-Fi input engine.
 */
object HidKeyCodes {
    // Mouse button bitmasks (Report ID 1)
    const val MOUSE_LEFT = 0x01
    const val MOUSE_RIGHT = 0x02
    const val MOUSE_MIDDLE = 0x04
    const val MOUSE_BACK = 0x08
    const val MOUSE_FORWARD = 0x10

    // Keyboard modifier bitmasks (Report ID 2, byte 0)
    const val MOD_LEFT_CTRL = 0x01
    const val MOD_LEFT_SHIFT = 0x02
    const val MOD_LEFT_ALT = 0x04
    const val MOD_LEFT_GUI = 0x08
    const val MOD_RIGHT_CTRL = 0x10
    const val MOD_RIGHT_SHIFT = 0x20
    const val MOD_RIGHT_ALT = 0x40
    const val MOD_RIGHT_GUI = 0x80

    // Letters A..Z (0x04..0x1D)
    const val KEY_A = 0x04
    const val KEY_B = 0x05
    const val KEY_C = 0x06
    const val KEY_D = 0x07
    const val KEY_E = 0x08
    const val KEY_F = 0x09
    const val KEY_G = 0x0A
    const val KEY_H = 0x0B
    const val KEY_I = 0x0C
    const val KEY_J = 0x0D
    const val KEY_K = 0x0E
    const val KEY_L = 0x0F
    const val KEY_M = 0x10
    const val KEY_N = 0x11
    const val KEY_O = 0x12
    const val KEY_P = 0x13
    const val KEY_Q = 0x14
    const val KEY_R = 0x15
    const val KEY_S = 0x16
    const val KEY_T = 0x17
    const val KEY_U = 0x18
    const val KEY_V = 0x19
    const val KEY_W = 0x1A
    const val KEY_X = 0x1B
    const val KEY_Y = 0x1C
    const val KEY_Z = 0x1D

    // Numbers 1..0 (0x1E..0x27)
    const val KEY_1 = 0x1E
    const val KEY_2 = 0x1F
    const val KEY_3 = 0x20
    const val KEY_4 = 0x21
    const val KEY_5 = 0x22
    const val KEY_6 = 0x23
    const val KEY_7 = 0x24
    const val KEY_8 = 0x25
    const val KEY_9 = 0x26
    const val KEY_0 = 0x27

    // Control & editing
    const val KEY_ENTER = 0x28
    const val KEY_ESC = 0x29
    const val KEY_BACKSPACE = 0x2A
    const val KEY_TAB = 0x2B
    const val KEY_SPACE = 0x2C
    const val KEY_MINUS = 0x2D
    const val KEY_EQUAL = 0x2E
    const val KEY_LEFT_BRACE = 0x2F
    const val KEY_RIGHT_BRACE = 0x30
    const val KEY_BACKSLASH = 0x31
    const val KEY_SEMICOLON = 0x33
    const val KEY_APOSTROPHE = 0x34
    const val KEY_GRAVE = 0x35
    const val KEY_COMMA = 0x36
    const val KEY_PERIOD = 0x37
    const val KEY_SLASH = 0x38
    const val KEY_CAPS_LOCK = 0x39

    // Function keys F1..F12
    const val KEY_F1 = 0x3A
    const val KEY_F2 = 0x3B
    const val KEY_F3 = 0x3C
    const val KEY_F4 = 0x3D
    const val KEY_F5 = 0x3E
    const val KEY_F6 = 0x3F
    const val KEY_F7 = 0x40
    const val KEY_F8 = 0x41
    const val KEY_F9 = 0x42
    const val KEY_F10 = 0x43
    const val KEY_F11 = 0x44
    const val KEY_F12 = 0x45

    // Navigation
    const val KEY_PRINT_SCREEN = 0x46
    const val KEY_INSERT = 0x49
    const val KEY_HOME = 0x4A
    const val KEY_PAGE_UP = 0x4B
    const val KEY_DELETE = 0x4C
    const val KEY_END = 0x4D
    const val KEY_PAGE_DOWN = 0x4E
    const val KEY_RIGHT_ARROW = 0x4F
    const val KEY_LEFT_ARROW = 0x50
    const val KEY_DOWN_ARROW = 0x51
    const val KEY_UP_ARROW = 0x52

    // Numeric Keypad
    const val KEY_NUM_LOCK = 0x53
    const val KEY_KP_DIVIDE = 0x54
    const val KEY_KP_MULTIPLY = 0x55
    const val KEY_KP_MINUS = 0x56
    const val KEY_KP_PLUS = 0x57
    const val KEY_KP_ENTER = 0x58
    const val KEY_KP_1 = 0x59
    const val KEY_KP_2 = 0x5A
    const val KEY_KP_3 = 0x5B
    const val KEY_KP_4 = 0x5C
    const val KEY_KP_5 = 0x5D
    const val KEY_KP_6 = 0x5E
    const val KEY_KP_7 = 0x5F
    const val KEY_KP_8 = 0x60
    const val KEY_KP_9 = 0x61
    const val KEY_KP_0 = 0x62
    const val KEY_KP_DOT = 0x63
    const val KEY_MENU = 0x65

    // Consumer Control usages (Usage Page 0x0C, 16-bit)
    const val CONSUMER_PLAY_PAUSE = 0x00CD
    const val CONSUMER_STOP = 0x00B7
    const val CONSUMER_NEXT_TRACK = 0x00B5
    const val CONSUMER_PREV_TRACK = 0x00B6
    const val CONSUMER_FAST_FORWARD = 0x00B3
    const val CONSUMER_REWIND = 0x00B4
    const val CONSUMER_MUTE = 0x00E2
    const val CONSUMER_VOLUME_UP = 0x00E9
    const val CONSUMER_VOLUME_DOWN = 0x00EA
    const val CONSUMER_POWER = 0x0030
    const val CONSUMER_CHANNEL_UP = 0x009C
    const val CONSUMER_CHANNEL_DOWN = 0x009D
    const val CONSUMER_HOME = 0x0223
    const val CONSUMER_BACK = 0x0224
    const val CONSUMER_MENU = 0x0040

    data class KeyMapping(val modifier: Int, val usage: Int)

    fun mapAsciiChar(ch: Char): KeyMapping? {
        return when (ch) {
            in 'a'..'z' -> KeyMapping(0, KEY_A + (ch - 'a'))
            in 'A'..'Z' -> KeyMapping(MOD_LEFT_SHIFT, KEY_A + (ch - 'A'))
            in '1'..'9' -> KeyMapping(0, KEY_1 + (ch - '1'))
            '0' -> KeyMapping(0, KEY_0)
            '\n' -> KeyMapping(0, KEY_ENTER)
            '\t' -> KeyMapping(0, KEY_TAB)
            ' ' -> KeyMapping(0, KEY_SPACE)
            '-' -> KeyMapping(0, KEY_MINUS)
            '_' -> KeyMapping(MOD_LEFT_SHIFT, KEY_MINUS)
            '=' -> KeyMapping(0, KEY_EQUAL)
            '+' -> KeyMapping(MOD_LEFT_SHIFT, KEY_EQUAL)
            '[' -> KeyMapping(0, KEY_LEFT_BRACE)
            '{' -> KeyMapping(MOD_LEFT_SHIFT, KEY_LEFT_BRACE)
            ']' -> KeyMapping(0, KEY_RIGHT_BRACE)
            '}' -> KeyMapping(MOD_LEFT_SHIFT, KEY_RIGHT_BRACE)
            '\\' -> KeyMapping(0, KEY_BACKSLASH)
            '|' -> KeyMapping(MOD_LEFT_SHIFT, KEY_BACKSLASH)
            ';' -> KeyMapping(0, KEY_SEMICOLON)
            ':' -> KeyMapping(MOD_LEFT_SHIFT, KEY_SEMICOLON)
            '\'' -> KeyMapping(0, KEY_APOSTROPHE)
            '"' -> KeyMapping(MOD_LEFT_SHIFT, KEY_APOSTROPHE)
            '`' -> KeyMapping(0, KEY_GRAVE)
            '~' -> KeyMapping(MOD_LEFT_SHIFT, KEY_GRAVE)
            ',' -> KeyMapping(0, KEY_COMMA)
            '<' -> KeyMapping(MOD_LEFT_SHIFT, KEY_COMMA)
            '.' -> KeyMapping(0, KEY_PERIOD)
            '>' -> KeyMapping(MOD_LEFT_SHIFT, KEY_PERIOD)
            '/' -> KeyMapping(0, KEY_SLASH)
            '?' -> KeyMapping(MOD_LEFT_SHIFT, KEY_SLASH)
            '!' -> KeyMapping(MOD_LEFT_SHIFT, KEY_1)
            '@' -> KeyMapping(MOD_LEFT_SHIFT, KEY_2)
            '#' -> KeyMapping(MOD_LEFT_SHIFT, KEY_3)
            '$' -> KeyMapping(MOD_LEFT_SHIFT, KEY_4)
            '%' -> KeyMapping(MOD_LEFT_SHIFT, KEY_5)
            '^' -> KeyMapping(MOD_LEFT_SHIFT, KEY_6)
            '&' -> KeyMapping(MOD_LEFT_SHIFT, KEY_7)
            '*' -> KeyMapping(MOD_LEFT_SHIFT, KEY_8)
            '(' -> KeyMapping(MOD_LEFT_SHIFT, KEY_9)
            ')' -> KeyMapping(MOD_LEFT_SHIFT, KEY_0)
            else -> null
        }
    }

    fun labelForUsage(usage: Int): String = when (usage) {
        in KEY_A..KEY_Z -> ('A' + (usage - KEY_A)).toString()
        in KEY_1..KEY_9 -> ('1' + (usage - KEY_1)).toString()
        KEY_0 -> "0"
        KEY_ENTER -> "Enter"
        KEY_ESC -> "Esc"
        KEY_BACKSPACE -> "Backspace"
        KEY_TAB -> "Tab"
        KEY_SPACE -> "Space"
        in KEY_F1..KEY_F12 -> "F${usage - KEY_F1 + 1}"
        KEY_HOME -> "Home"
        KEY_END -> "End"
        KEY_INSERT -> "Ins"
        KEY_DELETE -> "Del"
        KEY_PAGE_UP -> "PgUp"
        KEY_PAGE_DOWN -> "PgDn"
        KEY_UP_ARROW -> "Up"
        KEY_DOWN_ARROW -> "Down"
        KEY_LEFT_ARROW -> "Left"
        KEY_RIGHT_ARROW -> "Right"
        else -> "Key($usage)"
    }
}
