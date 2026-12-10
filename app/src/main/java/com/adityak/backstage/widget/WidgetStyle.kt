package com.adityak.backstage.widget

import android.content.Context
import android.content.res.Configuration
import com.adityak.backstage.data.Span

enum class WTheme(val label: String) {
    System("Auto"),
    Light("Light"),
    Dark("Dark"),
    Black("Black"),
    Glass("Glass"),
}

/** Each accent has a bright form for dark backgrounds and a deeper one for light ones. */
enum class WAccent(val label: String, val onDark: Int, val onLight: Int) {
    Mint("Mint", 0xFF3DDC97.toInt(), 0xFF0E8A5C.toInt()),
    Sky("Sky", 0xFF62B6FF.toInt(), 0xFF1767C0.toInt()),
    Violet("Violet", 0xFFB49CFF.toInt(), 0xFF6747D6.toInt()),
    Amber("Amber", 0xFFFFC35C.toInt(), 0xFFAD6500.toInt()),
    Rose("Rose", 0xFFFF7D96.toInt(), 0xFFC0314E.toInt()),
    Mono("Mono", 0xFFE9ECF1.toInt(), 0xFF262A31.toInt()),
}

data class WStyle(
    val theme: WTheme = WTheme.System,
    val accent: WAccent = WAccent.Mint,
    /** Background opacity, 0 to 100. */
    val opacity: Int = 100,
)

data class Palette(
    val bg: Int,
    val bgAlpha: Int,
    val surface: Int,
    val text: Int,
    val dim: Int,
    val accent: Int,
    val onAccent: Int,
    val track: Int,
    val dark: Boolean,
)

fun WStyle.palette(ctx: Context): Palette {
    val night = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    val t = if (theme == WTheme.System) (if (night) WTheme.Dark else WTheme.Light) else theme
    val alpha = opacity.coerceIn(0, 100) * 255 / 100
    val acc = if (t == WTheme.Light) accent.onLight else accent.onDark
    // Light theme uses deep accents, so white reads on them; dark themes use bright ones.
    val onAcc = if (t == WTheme.Light) 0xFFFFFFFF.toInt() else 0xFF0E1116.toInt()
    return when (t) {
        WTheme.Light -> Palette(0xFFF6F7F9.toInt(), alpha, 0xFFE8EBF0.toInt(), 0xFF14171C.toInt(), 0xFF5D6573.toInt(), acc, onAcc, 0xFFD9DDE4.toInt(), false)
        WTheme.Black -> Palette(0xFF000000.toInt(), alpha, 0xFF15181D.toInt(), 0xFFF2F4F7.toInt(), 0xFF8B93A1.toInt(), acc, onAcc, 0xFF23272E.toInt(), true)
        WTheme.Glass -> Palette(0xFF0B0E13.toInt(), alpha * 45 / 100, 0x33FFFFFF, 0xFFFFFFFF.toInt(), 0xCCFFFFFF.toInt(), acc, onAcc, 0x40FFFFFF, true)
        else -> Palette(0xFF161A21.toInt(), alpha, 0xFF222731.toInt(), 0xFFECEFF4.toInt(), 0xFF8C95A5.toInt(), acc, onAcc, 0xFF2C323D.toInt(), true)
    }
}

/** Style per widget id, with a default for new widgets. */
object WidgetPrefs {
    private const val FILE = "widgets"

    private fun p(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun get(ctx: Context, id: Int): WStyle = read(ctx, "w$id") ?: default(ctx)

    fun default(ctx: Context): WStyle = read(ctx, "default") ?: WStyle()

    fun set(ctx: Context, id: Int, s: WStyle) = write(ctx, "w$id", s)

    fun setDefault(ctx: Context, s: WStyle) = write(ctx, "default", s)

    fun span(ctx: Context, id: Int): Span =
        p(ctx).getString("span$id", null)?.let { n -> Span.entries.firstOrNull { it.name == n } } ?: Span.D7

    fun setSpan(ctx: Context, id: Int, s: Span) = p(ctx).edit().putString("span$id", s.name).apply()

    fun remove(ctx: Context, id: Int) =
        p(ctx).edit().remove("w$id.theme").remove("w$id.accent").remove("w$id.opacity").remove("span$id").apply()

    private fun read(ctx: Context, key: String): WStyle? {
        val sp = p(ctx)
        val theme = sp.getString("$key.theme", null) ?: return null
        return WStyle(
            theme = WTheme.entries.firstOrNull { it.name == theme } ?: WTheme.System,
            accent = WAccent.entries.firstOrNull { it.name == sp.getString("$key.accent", null) } ?: WAccent.Mint,
            opacity = sp.getInt("$key.opacity", 100),
        )
    }

    private fun write(ctx: Context, key: String, s: WStyle) =
        p(ctx).edit()
            .putString("$key.theme", s.theme.name)
            .putString("$key.accent", s.accent.name)
            .putInt("$key.opacity", s.opacity)
            .apply()
}
