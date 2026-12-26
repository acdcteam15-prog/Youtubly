package com.youtubly.app.look

/** Every colour of one theme in one mode, as Android colour ints. What each one is for: see the comments. */
class ThemeColors internal constructor(private val v: Map<String, Int>) {
    operator fun get(token: String): Int = v.getValue(token)
    val tokens: Set<String> get() = v.keys

    val kPrimary: Int get() = v.getValue("kPrimary")   // Header band and status bar
    val kPrimaryDark: Int get() = v.getValue("kPrimaryDark")
    val kPrimaryLight: Int get() = v.getValue("kPrimaryLight")
    val kBrand: Int get() = v.getValue("kBrand")   // Main buttons
    val kOnBrand: Int get() = v.getValue("kOnBrand")   // Text on main buttons
    val kAccent: Int get() = v.getValue("kAccent")   // Highlights, switches, selected items
    val kAccentDark: Int get() = v.getValue("kAccentDark")   // The accent as text or icon on the page; the notification colour
    val kSuccess: Int get() = v.getValue("kSuccess")
    val kBackground: Int get() = v.getValue("kBackground")   // Page and navigation bar
    val kSurface: Int get() = v.getValue("kSurface")   // Sheets and menus
    val kCardBg: Int get() = v.getValue("kCardBg")   // Cards
    val kSurfaceVariant: Int get() = v.getValue("kSurfaceVariant")   // Tinted tiles
    val kSkeleton: Int get() = v.getValue("kSkeleton")   // Loading placeholders
    val kTextPrimary: Int get() = v.getValue("kTextPrimary")
    val kTextSecondary: Int get() = v.getValue("kTextSecondary")
    val kTextOnAccent: Int get() = v.getValue("kTextOnAccent")   // Text on kAccent
    val kProgressTrack: Int get() = v.getValue("kProgressTrack")
    val kDivider: Int get() = v.getValue("kDivider")
    val kOnPrimary: Int get() = v.getValue("kOnPrimary")   // Text and icons on kPrimary
    val kOnPrimarySoft: Int get() = v.getValue("kOnPrimarySoft")
    val kOnPrimaryFaint: Int get() = v.getValue("kOnPrimaryFaint")
    val kHeroStart: Int get() = v.getValue("kHeroStart")   // Hero card gradient
    val kHeroEnd: Int get() = v.getValue("kHeroEnd")
    val kScrim: Int get() = v.getValue("kScrim")   // Overlays over video and pictures, from solid to clear
    val kScrimHi: Int get() = v.getValue("kScrimHi")
    val kScrimMid: Int get() = v.getValue("kScrimMid")
    val kScrimLo: Int get() = v.getValue("kScrimLo")
    val kScrimHud: Int get() = v.getValue("kScrimHud")
    val kScrimSheet: Int get() = v.getValue("kScrimSheet")
    val kScrimClear: Int get() = v.getValue("kScrimClear")
    val kTextOnDark: Int get() = v.getValue("kTextOnDark")

    /** The same colours with the five accent tokens replaced. */
    internal fun with(accent: Map<String, Int>): ThemeColors = ThemeColors(v + accent)

    companion object {
        val TOKENS = listOf(
            "kPrimary", "kPrimaryDark", "kPrimaryLight", "kBrand", "kOnBrand",
            "kAccent", "kAccentDark", "kSuccess", "kBackground", "kSurface",
            "kCardBg", "kSurfaceVariant", "kSkeleton", "kTextPrimary", "kTextSecondary",
            "kTextOnAccent", "kProgressTrack", "kDivider", "kOnPrimary", "kOnPrimarySoft",
            "kOnPrimaryFaint", "kHeroStart", "kHeroEnd", "kScrim", "kScrimHi",
            "kScrimMid", "kScrimLo", "kScrimHud", "kScrimSheet", "kScrimClear",
            "kTextOnDark"
        )
    }
}

/** A colour theme. [key] never changes: it is what is saved, and what Booky uses for the same theme. */
class ThemeEntry internal constructor(val key: String, private val en: String, private val ar: String) {
    fun label(arabic: Boolean): String = if (arabic) ar else en
}

/** An accent colour laid over any theme. An empty key means the theme's own. */
class AccentEntry internal constructor(val key: String, private val en: String, private val ar: String) {
    fun label(arabic: Boolean): String = if (arabic) ar else en
}

/** All themes and accents. Pure Kotlin (no Android), so it is unit-tested. */
object ThemeCatalog {
    const val DEFAULT = "booky"

    val themes: List<ThemeEntry> = listOf(
        ThemeEntry("booky", "Booky", "بوكي"),
        ThemeEntry("classic", "Classic", "كلاسيكي"),
        ThemeEntry("paper", "Paper", "ورقي"),
        ThemeEntry("sky", "Sky", "سماوي"),
        ThemeEntry("mint", "Mint", "نعناعي"),
        ThemeEntry("ocean", "Ocean", "محيطي"),
        ThemeEntry("forest", "Forest", "غابي"),
        ThemeEntry("rose", "Rose", "وردي"),
        ThemeEntry("graphite", "Graphite", "رمادي"),
        ThemeEntry("black", "Black", "أسود"),
        ThemeEntry("emerald", "Emerald", "زمردي"),
        ThemeEntry("midnight", "Midnight", "ليلي"),
        ThemeEntry("lavender", "Lavender", "خزامى"),
        ThemeEntry("sunset", "Sunset", "غروب"),
        ThemeEntry("coffee", "Coffee", "قهوة"),
        ThemeEntry("olive", "Olive", "زيتوني"),
        ThemeEntry("cherry", "Cherry", "كرزي"),
        ThemeEntry("arctic", "Arctic", "قطبي"),
        ThemeEntry("turquoise", "Turquoise", "فيروزي"),
        ThemeEntry("coral", "Coral", "مرجاني")
    )

    val accents: List<AccentEntry> = listOf(
        AccentEntry("gold", "Gold", "ذهبي"),
        AccentEntry("amber", "Amber", "كهرماني"),
        AccentEntry("red", "Red", "أحمر"),
        AccentEntry("pink", "Pink", "وردي"),
        AccentEntry("purple", "Purple", "بنفسجي"),
        AccentEntry("blue", "Blue", "أزرق"),
        AccentEntry("cyan", "Cyan", "سماوي"),
        AccentEntry("teal", "Teal", "فيروزي"),
        AccentEntry("green", "Green", "أخضر"),
        AccentEntry("grey", "Grey", "رمادي")
    )

    fun theme(key: String): ThemeEntry = themes.firstOrNull { it.key == key } ?: themes[0]
    fun hasAccent(key: String) = accents.any { it.key == key }

    private val light by lazy { parse(ThemeTable.LIGHT) }
    private val dark by lazy { parse(ThemeTable.DARK) }

    private val accentTokens = listOf("kAccent", "kAccentDark", "kTextOnAccent", "kBrand", "kOnBrand")
    private val accentColors: Map<String, Map<String, Int>> by lazy {
        ThemeTable.ACCENTS.trim().lines().associate { line ->
            val p = line.split(' ')
            (p[0] + "|" + p[1]) to accentTokens.zip(p.drop(2).map(::color)).toMap()
        }
    }

    /** The colours of [theme] (light or dark), with [accent] over them when one is chosen. */
    fun colors(theme: String, night: Boolean, accent: String = ""): ThemeColors {
        val base = (if (night) dark else light).let { it[theme] ?: it.getValue(DEFAULT) }
        val over = accentColors[accent + "|" + (if (night) "dark" else "light")] ?: return base
        return base.with(over)
    }

    /** Errors and "delete": Booky has no colour for them, so its own red accent is used. */
    fun error(night: Boolean): Int = accentColors.getValue(if (night) "red|dark" else "red|light").getValue("kAccentDark")
    fun onError(night: Boolean): Int = accentColors.getValue(if (night) "red|dark" else "red|light").getValue("kOnBrand")

    /** The warm light that Bedtime lays over the app. */
    val bedtime: Int get() = accentColors.getValue("amber|light").getValue("kAccent")

    private fun parse(table: String): Map<String, ThemeColors> {
        val rows = table.trim().lines().map { it.split(' ').filter(String::isNotEmpty) }
        return ThemeTable.KEYS.mapIndexed { i, key -> key to ThemeColors(rows.associate { it[0] to color(it[i + 1]) }) }.toMap()
    }

    private fun color(hex: String): Int = (if (hex.length == 6) "FF$hex" else hex).toLong(16).toInt()
}
