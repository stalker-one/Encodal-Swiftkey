package com.example.keyboard.model

import androidx.compose.runtime.Immutable

enum class FancyFontCategory(val label: String) {
    ALL("All"),
    CLASSIC("Classic"),
    DECORATED("Decorated"),
    SYMBOLS("Symbols"),
    LINES("Lines & Glitch")
}

@Immutable
data class FancyFontStyle(
    val id: String,
    val name: String,
    val category: FancyFontCategory,
    val transform: (String) -> String
) {
    fun preview(sample: String = "Encodal 123"): String = transform(sample)
}

object FancyFontCatalog {

    private const val UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val LOWER = "abcdefghijklmnopqrstuvwxyz"
    private const val DIGITS = "0123456789"

    private fun codePointMap(
        upper: List<String>? = null,
        lower: List<String>? = null,
        digits: List<String>? = null
    ): Map<Char, String> = buildMap {
        if (upper != null && upper.size == 26) {
            UPPER.forEachIndexed { i, c -> put(c, upper[i]) }
        }
        if (lower != null && lower.size == 26) {
            LOWER.forEachIndexed { i, c -> put(c, lower[i]) }
        }
        if (digits != null && digits.size == 10) {
            DIGITS.forEachIndexed { i, c -> put(c, digits[i]) }
        }
    }

    private fun rangeCodePoints(start: Int, count: Int, overrides: Map<Int, Int> = emptyMap()): List<String> {
        return List(count) { i ->
            val cp = overrides[i] ?: (start + i)
            String(Character.toChars(cp))
        }
    }

    private fun mapped(map: Map<Char, String>, prefix: String = "", suffix: String = ""): (String) -> String {
        return { input ->
            if (input.isEmpty()) "" else {
                val sb = StringBuilder(prefix.length + input.length * 3 + suffix.length)
                sb.append(prefix)
                for (ch in input) {
                    sb.append(map[ch] ?: ch)
                }
                sb.append(suffix)
                sb.toString()
            }
        }
    }

    private fun combined(
        baseMap: Map<Char, String>? = null,
        combining: String
    ): (String) -> String {
        return { input ->
            val sb = StringBuilder(input.length * 4)
            for (ch in input) {
                val mappedChar = baseMap?.get(ch) ?: ch.toString()
                sb.append(mappedChar)
                if (ch.code < 128 && !ch.isWhitespace()) {
                    sb.append(combining)
                }
            }
            sb.toString()
        }
    }

    private fun spaced(
        baseMap: Map<Char, String>? = null,
        sep: String,
        prefix: String = "",
        suffix: String = ""
    ): (String) -> String {
        return { input ->
            if (input.isEmpty()) "" else {
                val chars = input.map { baseMap?.get(it) ?: it.toString() }
                prefix + chars.joinToString(sep) + suffix
            }
        }
    }

    private fun wrappedWords(
        baseMap: Map<Char, String>? = null,
        left: String,
        right: String
    ): (String) -> String {
        return { input ->
            val core = if (baseMap != null) mapped(baseMap)(input) else input
            if (core.isBlank()) core else "$left$core$right"
        }
    }

    // Standard Unicode Mathematical Alphabet maps
    private val serifBoldMap = codePointMap(
        upper = rangeCodePoints(0x1D400, 26),
        lower = rangeCodePoints(0x1D41A, 26),
        digits = rangeCodePoints(0x1D7CE, 10)
    )
    private val serifItalicMap = codePointMap(
        upper = rangeCodePoints(0x1D434, 26),
        lower = rangeCodePoints(0x1D44E, 26, mapOf(7 to 0x210E))
    )
    private val serifBoldItalicMap = codePointMap(
        upper = rangeCodePoints(0x1D468, 26),
        lower = rangeCodePoints(0x1D482, 26)
    )
    private val sansMap = codePointMap(
        upper = rangeCodePoints(0x1D5A0, 26),
        lower = rangeCodePoints(0x1D5BA, 26),
        digits = rangeCodePoints(0x1D7E2, 10)
    )
    private val sansBoldMap = codePointMap(
        upper = rangeCodePoints(0x1D5D4, 26),
        lower = rangeCodePoints(0x1D5EE, 26),
        digits = rangeCodePoints(0x1D7EC, 10)
    )
    private val sansItalicMap = codePointMap(
        upper = rangeCodePoints(0x1D608, 26),
        lower = rangeCodePoints(0x1D622, 26)
    )
    private val sansBoldItalicMap = codePointMap(
        upper = rangeCodePoints(0x1D63C, 26),
        lower = rangeCodePoints(0x1D656, 26)
    )
    private val scriptMap = codePointMap(
        upper = rangeCodePoints(
            0x1D49C, 26,
            mapOf(1 to 0x212C, 4 to 0x2130, 5 to 0x2131, 7 to 0x210B, 8 to 0x2110, 11 to 0x2112, 12 to 0x2133, 17 to 0x211B)
        ),
        lower = rangeCodePoints(
            0x1D4B6, 26,
            mapOf(4 to 0x212F, 6 to 0x210A, 14 to 0x2134)
        )
    )
    private val boldScriptMap = codePointMap(
        upper = rangeCodePoints(0x1D4D0, 26),
        lower = rangeCodePoints(0x1D4EA, 26)
    )
    private val frakturMap = codePointMap(
        upper = rangeCodePoints(
            0x1D504, 26,
            mapOf(2 to 0x212D, 7 to 0x210C, 8 to 0x2111, 17 to 0x211C, 25 to 0x2128)
        ),
        lower = rangeCodePoints(0x1D51E, 26)
    )
    private val boldFrakturMap = codePointMap(
        upper = rangeCodePoints(0x1D56C, 26),
        lower = rangeCodePoints(0x1D586, 26)
    )
    private val doubleStruckMap = codePointMap(
        upper = rangeCodePoints(
            0x1D538, 26,
            mapOf(2 to 0x2102, 7 to 0x210D, 13 to 0x2115, 15 to 0x2119, 16 to 0x211A, 17 to 0x211D, 25 to 0x2124)
        ),
        lower = rangeCodePoints(0x1D552, 26),
        digits = rangeCodePoints(0x1D7D8, 10)
    )
    private val monospaceMap = codePointMap(
        upper = rangeCodePoints(0x1D670, 26),
        lower = rangeCodePoints(0x1D68A, 26),
        digits = rangeCodePoints(0x1D7F6, 10)
    )
    private val circledMap = codePointMap(
        upper = rangeCodePoints(0x24B6, 26),
        lower = rangeCodePoints(0x24D0, 26),
        digits = listOf("⓪", "①", "②", "③", "④", "⑤", "⑥", "⑦", "⑧", "⑨")
    )
    private val darkCircledMap = codePointMap(
        upper = rangeCodePoints(0x1F150, 26),
        lower = rangeCodePoints(0x1F150, 26),
        digits = listOf("⓿", "❶", "❷", "❸", "❹", "❺", "❻", "❼", "❽", "❾")
    )
    private val squaredMap = codePointMap(
        upper = rangeCodePoints(0x1F130, 26),
        lower = rangeCodePoints(0x1F130, 26)
    )
    private val darkSquaredMap = codePointMap(
        upper = rangeCodePoints(0x1F170, 26),
        lower = rangeCodePoints(0x1F170, 26)
    )
    private val parenMap = codePointMap(
        upper = rangeCodePoints(0x249C, 26),
        lower = rangeCodePoints(0x249C, 26)
    )
    private val fullwidthMap = codePointMap(
        upper = rangeCodePoints(0xFF21, 26),
        lower = rangeCodePoints(0xFF41, 26),
        digits = rangeCodePoints(0xFF10, 10)
    )
    private val smallCapsMap = codePointMap(
        lower = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀsᴛᴜᴠᴡxʏᴢ".map { it.toString() }
    )
    private val superscriptMap = codePointMap(
        upper = "ᴬᴮᶜᴰᴱᶠᴳᴴᴵᴶᴷᴸᴹᴺᴼᴾQᴿˢᵀᵁⱽᵂˣʸᶻ".map { it.toString() },
        lower = "ᵃᵇᶜᵈᵉᶠᵍʰⁱʲᵏˡᵐⁿᵒᵖqʳˢᵗᵘᵛʷˣʸᶻ".map { it.toString() },
        digits = "⁰¹²³⁴⁵⁶⁷⁸⁹".map { it.toString() }
    )
    private val subscriptMap = codePointMap(
        lower = "ₐbcdₑfgₕᵢⱼₖₗₘₙₒₚqᵣₛₜᵤᵥwₓᵧz".map { it.toString() },
        digits = "₀₁₂₃₄₅₆₇₈₉".map { it.toString() }
    )
    private val flippedMap = codePointMap(
        upper = "∀qƆpƎℲפHIſʞ˥WNOԀQɹS┴∩ΛMX⅄Z".map { it.toString() },
        lower = "ɐqɔpǝɟƃɥᴉɾʞlɯuodbɹsʇnʌʍxʎz".map { it.toString() },
        digits = "0ƖᄅƐㄣϛ9ㄥ86".map { it.toString() }
    )
    private val regionalMap = codePointMap(
        upper = rangeCodePoints(0x1F1E6, 26),
        lower = rangeCodePoints(0x1F1E6, 26)
    )
    private val aestheticGreekMap = codePointMap(
        upper = "ΛßĆĐ€₣ǤĦƗĴҜŁΜŇØƤΩŘŞŦỮVŴЖ¥Ž".map { it.toString() },
        lower = "αв¢∂єƒgнιנкℓмησρqяѕтυνωχуz".map { it.toString() }
    )
    private val asianStyleMap = codePointMap(
        upper = "卂乃匚刀モ下ム卄工丁长乚从几口尸㔿尺丂丁凵リ山メ丫乙".map { it.toString() },
        lower = "卂乃匚刀モ下ム卄工丁长乚从几口尸㔿尺丂丁凵リ山メ丫乙".map { it.toString() }
    )
    private val comicBubbleMap = codePointMap(
        upper = "ꍏꌃꉓꀸꍟꎇꁅꃅꀤꀭꀘ꒒ꎭꈤꂦꉣꆰꋪclickable꓄ꀎꃴꅏꊼꌩꁴ".let {
            "ꍏꌃꉓꀸꍟꎇꁅꃅꀤꀭꀘ꒒ꎭꈤꂦꉣꆰꋪꌚ꓄ꀎꃴꅏꊼꌩꁴ".map { c -> c.toString() }
        },
        lower = "ꍏꌃꉓꀸꍟꎇꁅꃅꀤꀭꀘ꒒ꎭꈤꂦꉣꆰꋪꌚ꓄ꀎꃴꅏꊼꌩꁴ".map { it.toString() }
    )
    private val serifSmallMap = codePointMap(
        upper = "ÄßĊĐËḞĠḦÏJḲḶṀÑÖṖQṚṠṪÜVẄẌŸŻ".map { it.toString() },
        lower = "äḃċđëḟġḧïjḳḷṁñöṗqṛṡṫüvẅẍÿż".map { it.toString() }
    )
    private val runeMap = codePointMap(
        upper = "ᛆᛒᚲᛞᛖᚠᚷᚺᛁᛃᚲᛚᛗᚾᛟᛈᛩᚱᛋᛏᚢᚹᚹᛪᚤᛉ".map { it.toString() },
        lower = "ᛆᛒᚲᛞᛖᚠᚷᚺᛁᛃᚲᛚᛗᚾᛟᛈᛩᚱᛋᛏᚢᚹᚹᛪᚤᛉ".map { it.toString() }
    )
    private val dotCurrencyMap = codePointMap(
        upper = "ȺƁƇƊɆƑƓĦƗɈƘȽƜƝƟƤɊɌŞŦɄVŴҲɎƵ".map { it.toString() },
        lower = "ⱥƀȼđɇƒǥħɨɉƙłɯɲɵƥɋɍşŧʉvwxɏƶ".map { it.toString() }
    )
    private val wavyMap = codePointMap(
        upper = "ДБϾĐΞҒGĦłĴҚŁMЙØPǬЯSŦЦVШЖ¥Ž".map { it.toString() },
        lower = "άвςȡєғģђιјкłмησρqяѕтυνωχуƶ".map { it.toString() }
    )
    private val tallSlimMap = codePointMap(
        upper = "𝔸𝔹ℂ𝔻𝔼𝔽𝔾ℍ𝕀𝕁𝕂𝕃𝕄ℕ𝕆ℙℚℝ𝕊𝕋𝕌𝕍𝕎𝕏𝕐ℤ".map { it.toString() }
    )

    val styles: List<FancyFontStyle> = buildList {
        // 1. Default
        add(FancyFontStyle("normal", "Normal", FancyFontCategory.CLASSIC) { it })

        // 2-20. Classic Unicode Fonts (19 styles)
        add(FancyFontStyle("serif_bold", "Serif Bold", FancyFontCategory.CLASSIC, mapped(serifBoldMap)))
        add(FancyFontStyle("serif_italic", "Serif Italic", FancyFontCategory.CLASSIC, mapped(serifItalicMap)))
        add(FancyFontStyle("serif_bi", "Serif Bold Italic", FancyFontCategory.CLASSIC, mapped(serifBoldItalicMap)))
        add(FancyFontStyle("sans", "Sans Clean", FancyFontCategory.CLASSIC, mapped(sansMap)))
        add(FancyFontStyle("sans_bold", "Sans Bold", FancyFontCategory.CLASSIC, mapped(sansBoldMap)))
        add(FancyFontStyle("sans_italic", "Sans Italic", FancyFontCategory.CLASSIC, mapped(sansItalicMap)))
        add(FancyFontStyle("sans_bi", "Sans Bold Italic", FancyFontCategory.CLASSIC, mapped(sansBoldItalicMap)))
        add(FancyFontStyle("script", "Cursive Script", FancyFontCategory.CLASSIC, mapped(scriptMap)))
        add(FancyFontStyle("bold_script", "Bold Script", FancyFontCategory.CLASSIC, mapped(boldScriptMap)))
        add(FancyFontStyle("fraktur", "Gothic Fraktur", FancyFontCategory.CLASSIC, mapped(frakturMap)))
        add(FancyFontStyle("bold_fraktur", "Bold Gothic", FancyFontCategory.CLASSIC, mapped(boldFrakturMap)))
        add(FancyFontStyle("double_struck", "Double Struck", FancyFontCategory.CLASSIC, mapped(doubleStruckMap)))
        add(FancyFontStyle("monospace", "Typewriter Mono", FancyFontCategory.CLASSIC, mapped(monospaceMap)))
        add(FancyFontStyle("fullwidth", "Vaporwave Wide", FancyFontCategory.CLASSIC, mapped(fullwidthMap)))
        add(FancyFontStyle("small_caps", "Small Caps", FancyFontCategory.CLASSIC, mapped(smallCapsMap)))
        add(FancyFontStyle("superscript", "Tiny Super", FancyFontCategory.CLASSIC, mapped(superscriptMap)))
        add(FancyFontStyle("subscript", "Tiny Sub", FancyFontCategory.CLASSIC, mapped(subscriptMap)))
        add(FancyFontStyle("flipped", "Upside Down", FancyFontCategory.CLASSIC) { s -> mapped(flippedMap)(s).reversed() })
        add(FancyFontStyle("reversed", "Mirror Back", FancyFontCategory.CLASSIC) { s -> s.reversed() })

        // 21-40. Enclosed & Stylized Alphabets (20 styles)
        add(FancyFontStyle("circled", "Bubble Circle", FancyFontCategory.DECORATED, mapped(circledMap)))
        add(FancyFontStyle("dark_circled", "Dark Bubble", FancyFontCategory.DECORATED, mapped(darkCircledMap)))
        add(FancyFontStyle("squared", "Boxed Square", FancyFontCategory.DECORATED, mapped(squaredMap)))
        add(FancyFontStyle("dark_squared", "Dark Square", FancyFontCategory.DECORATED, mapped(darkSquaredMap)))
        add(FancyFontStyle("paren", "Parenthesized", FancyFontCategory.DECORATED, mapped(parenMap)))
        add(FancyFontStyle("regional", "Block Tiles", FancyFontCategory.DECORATED, spaced(regionalMap, "\u2009")))
        add(FancyFontStyle("aesthetic_greek", "Neon Greek", FancyFontCategory.DECORATED, mapped(aestheticGreekMap)))
        add(FancyFontStyle("asian_brush", "Brush Stroke", FancyFontCategory.DECORATED, mapped(asianStyleMap)))
        add(FancyFontStyle("comic_tribe", "Tribal Comic", FancyFontCategory.DECORATED, mapped(comicBubbleMap)))
        add(FancyFontStyle("umlaut_pop", "Dotted Pop", FancyFontCategory.DECORATED, mapped(serifSmallMap)))
        add(FancyFontStyle("nordic_rune", "Nordic Rune", FancyFontCategory.DECORATED, mapped(runeMap)))
        add(FancyFontStyle("stroked_alpha", "Stroked Alpha", FancyFontCategory.DECORATED, mapped(dotCurrencyMap)))
        add(FancyFontStyle("wavy_mix", "Wavy Mix", FancyFontCategory.DECORATED, mapped(wavyMap)))
        add(FancyFontStyle("bold_wide", "Bold Wide", FancyFontCategory.DECORATED, spaced(sansBoldMap, " ")))
        add(FancyFontStyle("script_wide", "Script Wide", FancyFontCategory.DECORATED, spaced(boldScriptMap, " ")))
        add(FancyFontStyle("gothic_wide", "Gothic Wide", FancyFontCategory.DECORATED, spaced(boldFrakturMap, " ")))
        add(FancyFontStyle("double_wide", "Double Wide", FancyFontCategory.DECORATED, spaced(doubleStruckMap, " ")))
        add(FancyFontStyle("mono_wide", "Mono Wide", FancyFontCategory.DECORATED, spaced(monospaceMap, " ")))
        add(FancyFontStyle("small_wide", "Small Wide", FancyFontCategory.DECORATED, spaced(smallCapsMap, " ")))
        add(FancyFontStyle("italic_wide", "Italic Wide", FancyFontCategory.DECORATED, spaced(serifBoldItalicMap, " ")))

        // 41-70. Decorative Symbol & Frame Styles (30 styles)
        add(FancyFontStyle("sym_brackets", "Classic Brackets", FancyFontCategory.SYMBOLS, wrappedWords(sansBoldMap, "【", "】")))
        add(FancyFontStyle("sym_angle", "Double Angle", FancyFontCategory.SYMBOLS, wrappedWords(serifBoldItalicMap, "« ", " »")))
        add(FancyFontStyle("sym_corner", "Corner Quote", FancyFontCategory.SYMBOLS, wrappedWords(boldScriptMap, "「", "」")))
        add(FancyFontStyle("sym_white_corner", "Hollow Corner", FancyFontCategory.SYMBOLS, wrappedWords(smallCapsMap, "『", "』")))
        add(FancyFontStyle("sym_lenticular", "Hollow Lens", FancyFontCategory.SYMBOLS, wrappedWords(monospaceMap, "〖", "〗")))
        add(FancyFontStyle("sym_sparkle", "Sparkle Frame", FancyFontCategory.SYMBOLS, wrappedWords(boldScriptMap, "✨ ", " ✨")))
        add(FancyFontStyle("sym_hearts", "Heart Frame", FancyFontCategory.SYMBOLS, wrappedWords(boldScriptMap, "💖 ", " 💖")))
        add(FancyFontStyle("sym_crown", "Royal Crown", FancyFontCategory.SYMBOLS, wrappedWords(serifBoldMap, "👑 ", " 👑")))
        add(FancyFontStyle("sym_fire", "Fire Glow", FancyFontCategory.SYMBOLS, wrappedWords(sansBoldMap, "🔥 ", " 🔥")))
        add(FancyFontStyle("sym_stars", "Star Frame", FancyFontCategory.SYMBOLS, wrappedWords(sansBoldItalicMap, "★ ", " ★")))
        add(FancyFontStyle("sym_diamond", "Diamond Edge", FancyFontCategory.SYMBOLS, wrappedWords(doubleStruckMap, "◆ ", " ◆")))
        add(FancyFontStyle("sym_wings", "Angel Wings", FancyFontCategory.SYMBOLS, wrappedWords(scriptMap, "꧁", "꧂")))
        add(FancyFontStyle("sym_wave", "Wave Border", FancyFontCategory.SYMBOLS, wrappedWords(smallCapsMap, "〰 ", " 〰")))
        add(FancyFontStyle("sym_ribbon", "Ribbon Wrap", FancyFontCategory.SYMBOLS, wrappedWords(scriptMap, "🎀 ", " 🎀")))
        add(FancyFontStyle("sym_butterfly", "Butterfly", FancyFontCategory.SYMBOLS, wrappedWords(boldScriptMap, "🦋 ", " 🦋")))
        add(FancyFontStyle("sym_music", "Music Notes", FancyFontCategory.SYMBOLS, wrappedWords(sansItalicMap, "♫ ", " ♫")))
        add(FancyFontStyle("sym_moon", "Crescent Moon", FancyFontCategory.SYMBOLS, wrappedWords(serifItalicMap, "☾ ", " ☽")))
        add(FancyFontStyle("sym_flower", "Sakura Bloom", FancyFontCategory.SYMBOLS, wrappedWords(scriptMap, "✿ ", " ✿")))
        add(FancyFontStyle("sym_bolt", "Lightning", FancyFontCategory.SYMBOLS, wrappedWords(sansBoldItalicMap, "⚡ ", " ⚡")))
        add(FancyFontStyle("sym_cloud", "Cloudy Soft", FancyFontCategory.SYMBOLS, wrappedWords(fullwidthMap, "☁ ", " ☁")))
        add(FancyFontStyle("sym_dot_sep", "Dot Spaced", FancyFontCategory.SYMBOLS, spaced(smallCapsMap, "•")))
        add(FancyFontStyle("sym_dash_sep", "Dash Spaced", FancyFontCategory.SYMBOLS, spaced(sansBoldMap, "-")))
        add(FancyFontStyle("sym_star_sep", "Star Spaced", FancyFontCategory.SYMBOLS, spaced(serifBoldMap, "⋆")))
        add(FancyFontStyle("sym_heart_sep", "Heart Spaced", FancyFontCategory.SYMBOLS, spaced(boldScriptMap, "♡")))
        add(FancyFontStyle("sym_tilde_sep", "Tilde Spaced", FancyFontCategory.SYMBOLS, spaced(monospaceMap, "~")))
        add(FancyFontStyle("sym_pipe_sep", "Pipe Spaced", FancyFontCategory.SYMBOLS, spaced(sansMap, "|")))
        add(FancyFontStyle("sym_spark_sep", "Spark Spaced", FancyFontCategory.SYMBOLS, spaced(serifItalicMap, "✦")))
        add(FancyFontStyle("sym_diamond_sep", "Gem Spaced", FancyFontCategory.SYMBOLS, spaced(doubleStruckMap, "◇")))
        add(FancyFontStyle("sym_cross_sep", "Plus Spaced", FancyFontCategory.SYMBOLS, spaced(sansBoldMap, "⊹")))
        add(FancyFontStyle("sym_slash_sep", "Slash Spaced", FancyFontCategory.SYMBOLS, spaced(sansBoldItalicMap, "/")))

        // 71-108. Combining Lines, Accents & Glitch (38 styles)
        val lines = listOf(
            Triple("line_strike", "Strikethrough", "\u0336"),
            Triple("line_strike_slash", "Slash Through", "\u0338"),
            Triple("line_underline", "Underline", "\u0332"),
            Triple("line_double_under", "Double Underline", "\u0333"),
            Triple("line_overline", "Overline", "\u0305"),
            Triple("line_double_over", "Double Overline", "\u033F"),
            Triple("line_tilde_mid", "Tilde Strike", "\u0334"),
            Triple("line_tilde_top", "Tilde Top", "\u0303"),
            Triple("line_wave_low", "Wavy Below", "\u0330"),
            Triple("line_dot_below", "Dotted Below", "\u0323"),
            Triple("line_dot_above", "Dotted Above", "\u0307"),
            Triple("line_ring_above", "Ring Above", "\u030A"),
            Triple("line_ring_below", "Ring Below", "\u0325"),
            Triple("line_diaeresis", "Twin Dots Top", "\u0308"),
            Triple("line_caron", "Caron Crown", "\u030C"),
            Triple("line_breve", "Breve Curve", "\u0306"),
            Triple("line_circumflex", "Roof Top", "\u0302"),
            Triple("line_cross_below", "Cross Below", "\u0353"),
            Triple("line_seagull", "Seagull Below", "\u033C"),
            Triple("line_square_low", "Box Below", "\u033B"),
            Triple("line_arrow_top", "Arrow Above", "\u0350"),
            Triple("line_double_arrow", "Double Arrow", "\u0362"),
            Triple("line_zigzag", "Zigzag Above", "\u035B"),
            Triple("line_bridge", "Bridge Below", "\u032A"),
            Triple("line_plus_low", "Plus Below", "\u031F"),
            Triple("line_minus_low", "Minus Below", "\u0320"),
            Triple("line_double_bar", "Top & Bottom", "\u0305\u0332"),
            Triple("line_double_box", "Strike & Under", "\u0336\u0332"),
            Triple("line_spark_dot", "Star Dust", "\u0307\u0323"),
            Triple("line_glitch_1", "Glitch Light", "\u0301\u0327"),
            Triple("line_glitch_2", "Glitch Wave", "\u0303\u0330"),
            Triple("line_glitch_3", "Glitch Zalgo", "\u030D\u0308\u0323\u0336"),
            Triple("line_glitch_4", "Glitch Heavy", "\u0300\u0304\u030F\u0324\u0330"),
            Triple("line_bold_under", "Bold Underline", "\u0332"),
            Triple("line_bold_strike", "Bold Strike", "\u0336"),
            Triple("line_script_under", "Script Underline", "\u0332"),
            Triple("line_gothic_strike", "Gothic Strike", "\u0336"),
            Triple("line_mono_over", "Mono Overline", "\u0305")
        )
        lines.forEach { (id, name, combining) ->
            val base = when {
                id.startsWith("line_bold_") -> sansBoldMap
                id.startsWith("line_script_") -> boldScriptMap
                id.startsWith("line_gothic_") -> frakturMap
                id.startsWith("line_mono_") -> monospaceMap
                else -> null
            }
            add(FancyFontStyle(id, name, FancyFontCategory.LINES, combined(base, combining)))
        }
    }

    private val byId: Map<String, FancyFontStyle> = styles.associateBy { it.id }

    fun getById(id: String?): FancyFontStyle {
        return byId[id] ?: styles.first()
    }

    fun transform(styleId: String?, text: String): String {
        if (styleId.isNullOrBlank() || styleId == "normal" || text.isEmpty()) return text
        return getById(styleId).transform(text)
    }

    fun byCategory(category: FancyFontCategory): List<FancyFontStyle> {
        return if (category == FancyFontCategory.ALL) styles
        else styles.filter { it.category == category }
    }
}
