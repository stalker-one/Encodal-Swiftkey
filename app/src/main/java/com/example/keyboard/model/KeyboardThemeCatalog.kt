package com.example.keyboard.model

import androidx.compose.ui.graphics.Color

enum class ThemeCategory(val label: String) {
    SIGNATURE("Signature"),
    NEON("Neon & Cyber"),
    GRADIENT("Aurora Gradients"),
    MINIMAL("Minimal Matte"),
    PASTEL("Pastel Pop"),
    NATURE("Nature & Earth"),
    CONTRAST("High Contrast"),
    RETRO("Retro & Arcade")
}

data class KeyboardThemeSpec(
    val id: String,
    val name: String,
    val category: ThemeCategory,
    val bgStart: Color,
    val bgEnd: Color,
    val keyBg: Color,
    val specialKeyBg: Color,
    val keyText: Color,
    val specialKeyText: Color,
    val accent: Color,
    val flowTrail: Color,
    val barBg: Color,
    val isDark: Boolean
)

object KeyboardThemeCatalog {

    private val curatedThemes: List<KeyboardThemeSpec> = listOf(
        KeyboardThemeSpec(
            id = "swiftkey_cobalt",
            name = "SwiftKey Cobalt",
            category = ThemeCategory.SIGNATURE,
            bgStart = Color(0xFF0B1528),
            bgEnd = Color(0xFF102344),
            keyBg = Color(0xFF1A2D4F),
            specialKeyBg = Color(0xFF13223C),
            keyText = Color(0xFFF3F7FF),
            specialKeyText = Color(0xFF7CC4FF),
            accent = Color(0xFF00B4FF),
            flowTrail = Color(0xFF00E5FF),
            barBg = Color(0xFF091223),
            isDark = true
        ),
        KeyboardThemeSpec(
            id = "swiftkey_ice",
            name = "SwiftKey Ice Light",
            category = ThemeCategory.SIGNATURE,
            bgStart = Color(0xFFE7EEF8),
            bgEnd = Color(0xFFDCE6F5),
            keyBg = Color(0xFFFFFFFF),
            specialKeyBg = Color(0xFFC8D7EE),
            keyText = Color(0xFF0E1726),
            specialKeyText = Color(0xFF155EEF),
            accent = Color(0xFF155EEF),
            flowTrail = Color(0xFF0099FF),
            barBg = Color(0xFFF3F7FD),
            isDark = false
        ),
        KeyboardThemeSpec(
            id = "swiftkey_carbon",
            name = "Carbon Stealth",
            category = ThemeCategory.MINIMAL,
            bgStart = Color(0xFF121316),
            bgEnd = Color(0xFF181A1F),
            keyBg = Color(0xFF262930),
            specialKeyBg = Color(0xFF1D1F25),
            keyText = Color(0xFFF1F3F5),
            specialKeyText = Color(0xFFA5B4FC),
            accent = Color(0xFF6366F1),
            flowTrail = Color(0xFF818CF8),
            barBg = Color(0xFF0E0F12),
            isDark = true
        ),
        KeyboardThemeSpec(
            id = "swiftkey_cyber_pulse",
            name = "Cyber Pulse",
            category = ThemeCategory.NEON,
            bgStart = Color(0xFF09051A),
            bgEnd = Color(0xFF160B36),
            keyBg = Color(0xFF21134A),
            specialKeyBg = Color(0xFF170C36),
            keyText = Color(0xFFF5F3FF),
            specialKeyText = Color(0xFF00F5D4),
            accent = Color(0xFF00F5D4),
            flowTrail = Color(0xFFFF2A85),
            barBg = Color(0xFF070314),
            isDark = true
        ),
        KeyboardThemeSpec(
            id = "swiftkey_high_contrast",
            name = "High Contrast Yellow",
            category = ThemeCategory.CONTRAST,
            bgStart = Color(0xFF000000),
            bgEnd = Color(0xFF0A0A0A),
            keyBg = Color(0xFF1C1C1C),
            specialKeyBg = Color(0xFF2B2B00),
            keyText = Color(0xFFFFEA00),
            specialKeyText = Color(0xFFFFFFFF),
            accent = Color(0xFFFFEA00),
            flowTrail = Color(0xFFFFEA00),
            barBg = Color(0xFF000000),
            isDark = true
        ),
        KeyboardThemeSpec(
            id = "amoled_pure_black",
            name = "AMOLED Pure Black",
            category = ThemeCategory.CONTRAST,
            bgStart = Color(0xFF000000),
            bgEnd = Color(0xFF000000),
            keyBg = Color(0xFF14161A),
            specialKeyBg = Color(0xFF0D1117),
            keyText = Color(0xFFF8FAFC),
            specialKeyText = Color(0xFF60A5FA),
            accent = Color(0xFF38BDF8),
            flowTrail = Color(0xFF00E5FF),
            barBg = Color(0xFF000000),
            isDark = true
        ),
        KeyboardThemeSpec(
            id = "expressive_blush_lilac",
            name = "Blush Lilac",
            category = ThemeCategory.PASTEL,
            bgStart = Color(0xFFF9ECF7),
            bgEnd = Color(0xFFF1E3FA),
            keyBg = Color(0xFFFFFFFF),
            specialKeyBg = Color(0xFFE7D0F5),
            keyText = Color(0xFF2B133D),
            specialKeyText = Color(0xFF7E22CE),
            accent = Color(0xFF7E22CE),
            flowTrail = Color(0xFFA855F7),
            barBg = Color(0xFFFCF4FB),
            isDark = false
        ),
        KeyboardThemeSpec(
            id = "expressive_sunset_peach",
            name = "Sunset Peach",
            category = ThemeCategory.GRADIENT,
            bgStart = Color(0xFFFFF1E6),
            bgEnd = Color(0xFFFFDEC2),
            keyBg = Color(0xFFFFFFFF),
            specialKeyBg = Color(0xFFFAD1AF),
            keyText = Color(0xFF3A1A0B),
            specialKeyText = Color(0xFFC2410C),
            accent = Color(0xFFEA580C),
            flowTrail = Color(0xFFF97316),
            barBg = Color(0xFFFFF7F0),
            isDark = false
        ),
        KeyboardThemeSpec(
            id = "expressive_fresh_mint",
            name = "Fresh Mint",
            category = ThemeCategory.NATURE,
            bgStart = Color(0xFFE8F7F0),
            bgEnd = Color(0xFFD2EFE2),
            keyBg = Color(0xFFFFFFFF),
            specialKeyBg = Color(0xFFB7E4CF),
            keyText = Color(0xFF0C2B1E),
            specialKeyText = Color(0xFF047857),
            accent = Color(0xFF059669),
            flowTrail = Color(0xFF10B981),
            barBg = Color(0xFFF2FBF7),
            isDark = false
        )
    )

    private val paletteSpecs: List<Triple<String, ThemeCategory, LongArray>> = listOf(
        // Signature & Neon (20)
        Triple("Copilot Aurora", ThemeCategory.SIGNATURE, longArrayOf(0xFF07192E, 0xFF12345B, 0xFF1A4373, 0xFF00D4FF)),
        Triple("Azure Sky", ThemeCategory.SIGNATURE, longArrayOf(0xFFE0F2FE, 0xFFBAE6FD, 0xFFFFFFFF, 0xFF0284C7)),
        Triple("Midnight Indigo", ThemeCategory.SIGNATURE, longArrayOf(0xFF0D1026, 0xFF181E46, 0xFF242D66, 0xFF38BDF8)),
        Triple("Emerald Core", ThemeCategory.SIGNATURE, longArrayOf(0xFF06201A, 0xFF0C352C, 0xFF134E41, 0xFF10B981)),
        Triple("Royal Sapphire", ThemeCategory.SIGNATURE, longArrayOf(0xFF0A1433, 0xFF132559, 0xFF1E377F, 0xFF60A5FA)),
        Triple("Neon Tokyo", ThemeCategory.NEON, longArrayOf(0xFF120420, 0xFF290845, 0xFF380B5E, 0xFFFF2E93)),
        Triple("Laser Lime", ThemeCategory.NEON, longArrayOf(0xFF08140B, 0xFF112917, 0xFF193C21, 0xFF84CC16)),
        Triple("Electric Violet", ThemeCategory.NEON, longArrayOf(0xFF13072E, 0xFF240E54, 0xFF321670, 0xFFC084FC)),
        Triple("Synthwave Sunset", ThemeCategory.NEON, longArrayOf(0xFF1B0726, 0xFF3C0E3E, 0xFF521349, 0xFFFF6B35)),
        Triple("Tron Cyan", ThemeCategory.NEON, longArrayOf(0xFF041219, 0xFF08222F, 0xFF0F364A, 0xFF22D3EE)),
        Triple("Hyper Magenta", ThemeCategory.NEON, longArrayOf(0xFF1E0518, 0xFF38092E, 0xFF4F0E42, 0xFFF43F5E)),
        Triple("Volt Matrix", ThemeCategory.NEON, longArrayOf(0xFF050F0A, 0xFF0B2116, 0xFF133624, 0xFF00FF87)),
        Triple("Plasma Blue", ThemeCategory.NEON, longArrayOf(0xFF050D24, 0xFF0C1E4F, 0xFF142E73, 0xFF3B82F6)),
        Triple("Infrared Pulse", ThemeCategory.NEON, longArrayOf(0xFF1A0509, 0xFF360B14, 0xFF4D101E, 0xFFFF3355)),
        Triple("Ultraviolet Glow", ThemeCategory.NEON, longArrayOf(0xFF0E0524, 0xFF1F0C4D, 0xFF2E146B, 0xFFA855F7)),
        Triple("Acid Mint", ThemeCategory.NEON, longArrayOf(0xFF071A19, 0xFF0E302F, 0xFF164745, 0xFF2DD4BF)),
        Triple("Cyber Gold", ThemeCategory.NEON, longArrayOf(0xFF171204, 0xFF2E2308, 0xFF45340C, 0xFFFACC15)),
        Triple("Prism Edge", ThemeCategory.NEON, longArrayOf(0xFF0B0E1D, 0xFF171E3D, 0xFF222D59, 0xFF38BDF8)),
        Triple("Reactor Teal", ThemeCategory.NEON, longArrayOf(0xFF04171A, 0xFF092E33, 0xFF10454C, 0xFF14B8A6)),
        Triple("Shock Coral", ThemeCategory.NEON, longArrayOf(0xFF1F090A, 0xFF3D1316, 0xFF571C20, 0xFFFB7185)),

        // Aurora Gradients (20)
        Triple("Northern Lights", ThemeCategory.GRADIENT, longArrayOf(0xFF0A2438, 0xFF134E4A, 0xFF1B4D54, 0xFF34D399)),
        Triple("Twilight Berry", ThemeCategory.GRADIENT, longArrayOf(0xFF2B1055, 0xFF5A189A, 0xFF3F1D6B, 0xFFFF758F)),
        Triple("Mango Sunrise", ThemeCategory.GRADIENT, longArrayOf(0xFFFFF3E0, 0xFFFFE0B2, 0xFFFFFFFF, 0xFFEA580C)),
        Triple("Oceanic Tide", ThemeCategory.GRADIENT, longArrayOf(0xFF072B47, 0xFF0E5A7A, 0xFF154E6E, 0xFF38BDF8)),
        Triple("Rose Quartz", ThemeCategory.GRADIENT, longArrayOf(0xFFFCE7F3, 0xFFFBCFE8, 0xFFFFFFFF, 0xFFDB2777)),
        Triple("Crimson Dusk", ThemeCategory.GRADIENT, longArrayOf(0xFF2E0B16, 0xFF5B1229, 0xFF451226, 0xFFFB7185)),
        Triple("Lavender Mist", ThemeCategory.GRADIENT, longArrayOf(0xFFEDE9FE, 0xFFDDD6FE, 0xFFFFFFFF, 0xFF7C3AED)),
        Triple("Solar Flare", ThemeCategory.GRADIENT, longArrayOf(0xFF331105, 0xFF6B240A, 0xFF4D1A08, 0xFFF97316)),
        Triple("Glacier Flow", ThemeCategory.GRADIENT, longArrayOf(0xFFE0F7FA, 0xFFB2EBF2, 0xFFFFFFFF, 0xFF0891B2)),
        Triple("Deep Space", ThemeCategory.GRADIENT, longArrayOf(0xFF070917, 0xFF18123B, 0xFF1F1C4A, 0xFF818CF8)),
        Triple("Peach Nectar", ThemeCategory.GRADIENT, longArrayOf(0xFFFFEDD5, 0xFFFED7AA, 0xFFFFFFFF, 0xFFE11D48)),
        Triple("Emerald Horizon", ThemeCategory.GRADIENT, longArrayOf(0xFF062C22, 0xFF0E5C45, 0xFF124A3B, 0xFF2DD4BF)),
        Triple("Amethyst Haze", ThemeCategory.GRADIENT, longArrayOf(0xFF1F1235, 0xFF41236E, 0xFF331D59, 0xFFE879F9)),
        Triple("Coral Reef", ThemeCategory.GRADIENT, longArrayOf(0xFF0D3B4C, 0xFF176073, 0xFF1A5266, 0xFFFF7F50)),
        Triple("Golden Hour", ThemeCategory.GRADIENT, longArrayOf(0xFFFEF3C7, 0xFFFDE68A, 0xFFFFFFFF, 0xFFD97706)),
        Triple("Arctic Dusk", ThemeCategory.GRADIENT, longArrayOf(0xFF111C33, 0xFF243B66, 0xFF1D3054, 0xFF60A5FA)),
        Triple("Plum Velvet", ThemeCategory.GRADIENT, longArrayOf(0xFF240B29, 0xFF4A1554, 0xFF381242, 0xFFF472B6)),
        Triple("Lagoon Breeze", ThemeCategory.GRADIENT, longArrayOf(0xFFD1FAE5, 0xFFA7F3D0, 0xFFFFFFFF, 0xFF059669)),
        Triple("Cobalt Mirage", ThemeCategory.GRADIENT, longArrayOf(0xFF0B1F4A, 0xFF184599, 0xFF16387D, 0xFF38BDF8)),
        Triple("Flamingo Sky", ThemeCategory.GRADIENT, longArrayOf(0xFFFFE4E6, 0xFFFECDD3, 0xFFFFFFFF, 0xFFE11D48)),

        // Minimal Matte (16)
        Triple("Obsidian Ink", ThemeCategory.MINIMAL, longArrayOf(0xFF0B0B0D, 0xFF121216, 0xFF1E1E24, 0xFF94A3B8)),
        Triple("Paper White", ThemeCategory.MINIMAL, longArrayOf(0xFFF8FAFC, 0xFFF1F5F9, 0xFFFFFFFF, 0xFF334155)),
        Triple("Slate Studio", ThemeCategory.MINIMAL, longArrayOf(0xFF1E293B, 0xFF273549, 0xFF334155, 0xFF38BDF8)),
        Triple("Warm Alabaster", ThemeCategory.MINIMAL, longArrayOf(0xFFF5F3EF, 0xFFEAE6DF, 0xFFFFFFFF, 0xFF78716C)),
        Triple("Graphite Pro", ThemeCategory.MINIMAL, longArrayOf(0xFF18181B, 0xFF27272A, 0xFF323238, 0xFF60A5FA)),
        Triple("Nordic Fog", ThemeCategory.MINIMAL, longArrayOf(0xFFE2E8F0, 0xFFCBD5E1, 0xFFF8FAFC, 0xFF475569)),
        Triple("Charcoal Matte", ThemeCategory.MINIMAL, longArrayOf(0xFF14171A, 0xFF1D2226, 0xFF293036, 0xFF2DD4BF)),
        Triple("Chalkboard", ThemeCategory.MINIMAL, longArrayOf(0xFF171E1C, 0xFF202926, 0xFF2B3632, 0xFFFBBF24)),
        Triple("Silver Mist", ThemeCategory.MINIMAL, longArrayOf(0xFFECEFF4, 0xFFE5E9F0, 0xFFFFFFFF, 0xFF5E81AC)),
        Triple("Nord Dark", ThemeCategory.MINIMAL, longArrayOf(0xFF2E3440, 0xFF3B4252, 0xFF434C5E, 0xFF88C0D0)),
        Triple("Espresso Dark", ThemeCategory.MINIMAL, longArrayOf(0xFF1A1412, 0xFF261D1A, 0xFF362A26, 0xFFD97706)),
        Triple("Porcelain", ThemeCategory.MINIMAL, longArrayOf(0xFFFAFAFA, 0xFFF4F4F5, 0xFFFFFFFF, 0xFF18181B)),
        Triple("Titanium Grey", ThemeCategory.MINIMAL, longArrayOf(0xFF22252A, 0xFF2B2F36, 0xFF383D45, 0xFF38BDF8)),
        Triple("Sandstone", ThemeCategory.MINIMAL, longArrayOf(0xFFF2ECE1, 0xFFE6DEC8, 0xFFFAF7F2, 0xFF9A3412)),
        Triple("Monochrome Noir", ThemeCategory.MINIMAL, longArrayOf(0xFF050505, 0xFF0F0F0F, 0xFF1C1C1C, 0xFFFFFFFF)),
        Triple("Ash Cloud", ThemeCategory.MINIMAL, longArrayOf(0xFFE5E7EB, 0xFFD1D5DB, 0xFFF9FAFB, 0xFF4F46E5)),

        // Pastel Pop (16)
        Triple("Cotton Candy", ThemeCategory.PASTEL, longArrayOf(0xFFFDF2F8, 0xFFEDE9FE, 0xFFFFFFFF, 0xFFEC4899)),
        Triple("Matcha Latte", ThemeCategory.PASTEL, longArrayOf(0xFFECFDF5, 0xFFD1FAE5, 0xFFFFFFFF, 0xFF10B981)),
        Triple("Bubblegum", ThemeCategory.PASTEL, longArrayOf(0xFFFCE7F3, 0xFFFBCFE8, 0xFFFFF5FA, 0xFFF43F5E)),
        Triple("Sky Sorbet", ThemeCategory.PASTEL, longArrayOf(0xFFE0F2FE, 0xFFBAE6FD, 0xFFF8FCFF, 0xFF0EA5E9)),
        Triple("Lemon Cream", ThemeCategory.PASTEL, longArrayOf(0xFFFEFCE8, 0xFFFEF08A, 0xFFFFFFFF, 0xFFCA8A04)),
        Triple("Lilac Dream", ThemeCategory.PASTEL, longArrayOf(0xFFF3E8FF, 0xFFE9D5FF, 0xFFFFFFFF, 0xFF9333EA)),
        Triple("Apricot Milk", ThemeCategory.PASTEL, longArrayOf(0xFFFFF7ED, 0xFFFED7AA, 0xFFFFFFFF, 0xFFEA580C)),
        Triple("Mint Chip", ThemeCategory.PASTEL, longArrayOf(0xFFCCFBF1, 0xFF99F6E4, 0xFFF0FDFA, 0xFF0D9488)),
        Triple("Periwinkle", ThemeCategory.PASTEL, longArrayOf(0xFFEEF2FF, 0xFFC7D2FE, 0xFFFFFFFF, 0xFF4F46E5)),
        Triple("Strawberry Cream", ThemeCategory.PASTEL, longArrayOf(0xFFFFF1F2, 0xFFFFE4E6, 0xFFFFFFFF, 0xFFE11D48)),
        Triple("Pistachio", ThemeCategory.PASTEL, longArrayOf(0xFFF7FEE7, 0xFFECFCCB, 0xFFFFFFFF, 0xFF65A30D)),
        Triple("Blueberry Milk", ThemeCategory.PASTEL, longArrayOf(0xFFEFF6FF, 0xFFDBEAFE, 0xFFFFFFFF, 0xFF2563EB)),
        Triple("Macaron Rose", ThemeCategory.PASTEL, longArrayOf(0xFFFDF2F8, 0xFFFCE7F3, 0xFFFFFFFF, 0xFFDB2777)),
        Triple("Vanilla Bean", ThemeCategory.PASTEL, longArrayOf(0xFFFFFBEB, 0xFFFEF3C7, 0xFFFFFFFF, 0xFFB45309)),
        Triple("Soft Coral", ThemeCategory.PASTEL, longArrayOf(0xFFFFF5F5, 0xFFFED7D7, 0xFFFFFFFF, 0xFFE53E3E)),
        Triple("Aqua Gelato", ThemeCategory.PASTEL, longArrayOf(0xFFECFEFF, 0xFFCFFAFE, 0xFFFFFFFF, 0xFF06B6D4)),

        // Nature & Earth (16)
        Triple("Redwood Forest", ThemeCategory.NATURE, longArrayOf(0xFF102418, 0xFF1A3A26, 0xFF244F35, 0xFF4ADE80)),
        Triple("Sahara Dune", ThemeCategory.NATURE, longArrayOf(0xFF2E1E12, 0xFF4A311E, 0xFF61422A, 0xFFFBBF24)),
        Triple("Deep Ocean", ThemeCategory.NATURE, longArrayOf(0xFF071D2B, 0xFF0D334D, 0xFF144B6E, 0xFF38BDF8)),
        Triple("Terracotta Clay", ThemeCategory.NATURE, longArrayOf(0xFF2D1610, 0xFF4D261C, 0xFF663427, 0xFFFB923C)),
        Triple("Alpine Moss", ThemeCategory.NATURE, longArrayOf(0xFF182419, 0xFF273B28, 0xFF344E36, 0xFFA3E635)),
        Triple("Volcanic Basalt", ThemeCategory.NATURE, longArrayOf(0xFF16161A, 0xFF25252B, 0xFF32323A, 0xFFF97316)),
        Triple("Canyon Sunset", ThemeCategory.NATURE, longArrayOf(0xFF301216, 0xFF572128, 0xFF6E2A33, 0xFFFBBF24)),
        Triple("Bamboo Grove", ThemeCategory.NATURE, longArrayOf(0xFFECFDF5, 0xFFD1FAE5, 0xFFFFFFFF, 0xFF15803D)),
        Triple("River Pebble", ThemeCategory.NATURE, longArrayOf(0xFFE7E5E4, 0xFFD6D3D1, 0xFFFAFAF9, 0xFF57534E)),
        Triple("Rainforest Mist", ThemeCategory.NATURE, longArrayOf(0xFF0B2524, 0xFF13403E, 0xFF1B5754, 0xFF2DD4BF)),
        Triple("Cedar Wood", ThemeCategory.NATURE, longArrayOf(0xFF24160E, 0xFF3D2518, 0xFF523221, 0xFFF59E0B)),
        Triple("Arctic Tundra", ThemeCategory.NATURE, longArrayOf(0xFFF0F9FF, 0xFFE0F2FE, 0xFFFFFFFF, 0xFF0369A1)),
        Triple("Cherry Blossom", ThemeCategory.NATURE, longArrayOf(0xFFFFF1F2, 0xFFFECDD3, 0xFFFFFFFF, 0xFFBE123C)),
        Triple("Olive Grove", ThemeCategory.NATURE, longArrayOf(0xFF1F2414, 0xFF333B21, 0xFF444E2C, 0xFFBEF264)),
        Triple("Midnight Pine", ThemeCategory.NATURE, longArrayOf(0xFF081C15, 0xFF1B4332, 0xFF2D6A4F, 0xFF52B788)),
        Triple("Coral Lagoon", ThemeCategory.NATURE, longArrayOf(0xFF0B2E36, 0xFF144E5C, 0xFF1D697A, 0xFFFB7185)),

        // High Contrast & Retro (16)
        Triple("High Contrast Cyan", ThemeCategory.CONTRAST, longArrayOf(0xFF000000, 0xFF000000, 0xFF141414, 0xFF00E5FF)),
        Triple("High Contrast White", ThemeCategory.CONTRAST, longArrayOf(0xFFFFFFFF, 0xFFFFFFFF, 0xFFE5E7EB, 0xFF000000)),
        Triple("High Contrast Green", ThemeCategory.CONTRAST, longArrayOf(0xFF000000, 0xFF050505, 0xFF141414, 0xFF00FF66)),
        Triple("Amber Terminal", ThemeCategory.CONTRAST, longArrayOf(0xFF0A0700, 0xFF120C00, 0xFF1E1400, 0xFFFFB000)),
        Triple("GameBoy Classic", ThemeCategory.RETRO, longArrayOf(0xFF0F380F, 0xFF306230, 0xFF3A733A, 0xFF9BBC0F)),
        Triple("Arcade 1984", ThemeCategory.RETRO, longArrayOf(0xFF140C1C, 0xFF261636, 0xFF36204D, 0xFFFFCC00)),
        Triple("Commodore 64", ThemeCategory.RETRO, longArrayOf(0xFF222266, 0xFF35358F, 0xFF4747B5, 0xFF88CCFF)),
        Triple("Vaporwave 95", ThemeCategory.RETRO, longArrayOf(0xFF1A103D, 0xFF331D6E, 0xFF472896, 0xFF00F0FF)),
        Triple("CRT Phosphor", ThemeCategory.RETRO, longArrayOf(0xFF031407, 0xFF07260F, 0xFF0C3B18, 0xFF39FF14)),
        Triple("Famicom Red", ThemeCategory.RETRO, longArrayOf(0xFF290B0E, 0xFF4F141A, 0xFF6B1C24, 0xFFFBBF24)),
        Triple("Cassette Beige", ThemeCategory.RETRO, longArrayOf(0xFFEAE3D2, 0xFFD9CFBA, 0xFFF5F0E6, 0xFFD97706)),
        Triple("Outrun Grid", ThemeCategory.RETRO, longArrayOf(0xFF120428, 0xFF24084D, 0xFF360D6E, 0xFFFF2975)),
        Triple("Pixel Sunset", ThemeCategory.RETRO, longArrayOf(0xFF29132E, 0xFF52204B, 0xFF6E2B61, 0xFFFF9E00)),
        Triple("Typewriter 1960", ThemeCategory.RETRO, longArrayOf(0xFF1C1917, 0xFF292524, 0xFF3D3734, 0xFFE7E5E4)),
        Triple("Neon Bowling", ThemeCategory.RETRO, longArrayOf(0xFF090D24, 0xFF141D4D, 0xFF1E2B70, 0xFF22D3EE)),
        Triple("Golden Arcade", ThemeCategory.RETRO, longArrayOf(0xFF1A1205, 0xFF33230A, 0xFF4A330E, 0xFFFDE047))
    )

    val allThemes: List<KeyboardThemeSpec> by lazy {
        val generated = paletteSpecs.mapIndexed { idx, (name, category, colors) ->
            val bgStart = Color(colors[0])
            val bgEnd = Color(colors[1])
            val keyBg = Color(colors[2])
            val accent = Color(colors[3])
            val isLight = isLightColor(bgStart)
            KeyboardThemeSpec(
                id = "theme_${idx + 1}_${name.lowercase().replace(" ", "_")}",
                name = name,
                category = category,
                bgStart = bgStart,
                bgEnd = bgEnd,
                keyBg = keyBg,
                specialKeyBg = if (isLight) darken(bgEnd, 0.08f) else darken(keyBg, 0.25f),
                keyText = if (isLight) Color(0xFF111827) else Color(0xFFF8FAFC),
                specialKeyText = if (category == ThemeCategory.CONTRAST) accent else if (isLight) accent else lighten(accent, 0.25f),
                accent = accent,
                flowTrail = accent,
                barBg = if (isLight) lighten(bgStart, 0.04f) else darken(bgStart, 0.2f),
                isDark = !isLight
            )
        }
        curatedThemes + generated
    }

    fun getById(id: String): KeyboardThemeSpec {
        return allThemes.firstOrNull { it.id == id } ?: curatedThemes.first()
    }

    fun applyAmoledOverride(theme: KeyboardThemeSpec, enabled: Boolean): KeyboardThemeSpec {
        if (!enabled || !theme.isDark) return theme
        return theme.copy(
            bgStart = Color(0xFF000000),
            bgEnd = Color(0xFF000000),
            barBg = Color(0xFF000000)
        )
    }

    private fun isLightColor(c: Color): Boolean {
        val luminance = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
        return luminance > 0.55f
    }

    private fun darken(c: Color, factor: Float): Color = Color(
        red = (c.red * (1f - factor)).coerceIn(0f, 1f),
        green = (c.green * (1f - factor)).coerceIn(0f, 1f),
        blue = (c.blue * (1f - factor)).coerceIn(0f, 1f),
        alpha = c.alpha
    )

    private fun lighten(c: Color, factor: Float): Color = Color(
        red = (c.red + (1f - c.red) * factor).coerceIn(0f, 1f),
        green = (c.green + (1f - c.green) * factor).coerceIn(0f, 1f),
        blue = (c.blue + (1f - c.blue) * factor).coerceIn(0f, 1f),
        alpha = c.alpha
    )
}
