package com.floatingtasbih.app

import android.graphics.Color

data class DhikrItem(
    val id: String,
    val text: String,
    val target: Int, // 0 means unlimited
    val totalCount: Int = 0
)

enum class OverlaySize(val key: String, val scale: Float) {
    SMALL("small", 0.85f),
    MEDIUM("medium", 1.0f),
    LARGE("large", 1.18f);

    companion object {
        fun fromKey(key: String?): OverlaySize =
            values().firstOrNull { it.key == key } ?: MEDIUM
    }
}

enum class FloatingMode(val key: String) {
    DEVICE("device"),
    BUBBLE("bubble");

    companion object {
        fun fromKey(key: String?): FloatingMode =
            values().firstOrNull { it.key == key } ?: DEVICE
    }
}

enum class CounterShape(
    val key: String,
    val mainCornerDp: Float,
    val overlayCornerDp: Float,
    val bubbleCornerDp: Float
) {
    CLASSIC("classic", 42f, 28f, 36f),
    CIRCLE("circle", 145f, 92f, 36f),
    CAPSULE("capsule", 86f, 52f, 36f),
    SQUIRCLE("squircle", 20f, 14f, 18f);

    companion object {
        fun fromKey(key: String?): CounterShape =
            values().firstOrNull { it.key == key } ?: CLASSIC
    }
}

enum class ThemePalette(
    val key: String,
    val shellTop: Int,
    val shellBottom: Int,
    val shellStroke: Int,
    val lcdTop: Int,
    val lcdBottom: Int,
    val lcdStroke: Int,
    val accentBright: Int,
    val accentPrimary: Int,
    val accentDark: Int,
    val buttonText: Int,
    val smallBtnBg: Int,
    val ringOuter: Int
) {
    GOLD(
        key = "gold",
        shellTop = Color.parseColor("#3B3326"),
        shellBottom = Color.parseColor("#14110D"),
        shellStroke = Color.parseColor("#D4AF37"),
        lcdTop = Color.parseColor("#1A211B"),
        lcdBottom = Color.parseColor("#0D120F"),
        lcdStroke = Color.parseColor("#9C7B26"),
        accentBright = Color.parseColor("#F8DF90"),
        accentPrimary = Color.parseColor("#D4AF37"),
        accentDark = Color.parseColor("#8D6D1C"),
        buttonText = Color.parseColor("#191306"),
        smallBtnBg = Color.parseColor("#2A241B"),
        ringOuter = Color.parseColor("#55D4AF37")
    ),
    EMERALD(
        key = "emerald",
        shellTop = Color.parseColor("#173B30"),
        shellBottom = Color.parseColor("#0B1A15"),
        shellStroke = Color.parseColor("#47B88A"),
        lcdTop = Color.parseColor("#0E2019"),
        lcdBottom = Color.parseColor("#07120E"),
        lcdStroke = Color.parseColor("#2E8563"),
        accentBright = Color.parseColor("#8BE8BF"),
        accentPrimary = Color.parseColor("#3FB887"),
        accentDark = Color.parseColor("#1E6F50"),
        buttonText = Color.parseColor("#061710"),
        smallBtnBg = Color.parseColor("#142C24"),
        ringOuter = Color.parseColor("#5547B88A")
    ),
    ROYAL(
        key = "royal",
        shellTop = Color.parseColor("#362042"),
        shellBottom = Color.parseColor("#150D1A"),
        shellStroke = Color.parseColor("#C78AE8"),
        lcdTop = Color.parseColor("#1C1324"),
        lcdBottom = Color.parseColor("#0F0A14"),
        lcdStroke = Color.parseColor("#8750A6"),
        accentBright = Color.parseColor("#E5B8FF"),
        accentPrimary = Color.parseColor("#B56FE0"),
        accentDark = Color.parseColor("#6D3991"),
        buttonText = Color.parseColor("#16081F"),
        smallBtnBg = Color.parseColor("#271832"),
        ringOuter = Color.parseColor("#55C78AE8")
    ),
    SILVER(
        key = "silver",
        shellTop = Color.parseColor("#353B42"),
        shellBottom = Color.parseColor("#15181C"),
        shellStroke = Color.parseColor("#C8D1DC"),
        lcdTop = Color.parseColor("#161B21"),
        lcdBottom = Color.parseColor("#0C0F13"),
        lcdStroke = Color.parseColor("#7E8A99"),
        accentBright = Color.parseColor("#F0F4F8"),
        accentPrimary = Color.parseColor("#BFC9D6"),
        accentDark = Color.parseColor("#6E7987"),
        buttonText = Color.parseColor("#11151A"),
        smallBtnBg = Color.parseColor("#252A30"),
        ringOuter = Color.parseColor("#55C8D1DC")
    );

    companion object {
        fun fromKey(key: String?): ThemePalette =
            values().firstOrNull { it.key == key } ?: GOLD
    }
}
