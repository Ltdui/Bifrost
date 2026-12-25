package com.aistra.hail.ui.apps

fun main() {
    var count = 0
    fun verify(v: Boolean) { check(v); count++ }
    val seen = mutableSetOf<SectionGlyph>()
    for (feature in UnifiedFeature.entries) for (frozen in listOf(false,true))
        for (locked in listOf(false,true)) for (mask in 0..3)
            for (confirmed in listOf(false,true)) for (pending in listOf(false,true)) {
                val glyph = sectionGlyph(feature,frozen,locked,mask,confirmed,pending)
                val expected = when(feature) {
                    UnifiedFeature.Freeze -> if(frozen) SectionGlyph.Frozen else SectionGlyph.Active
                    UnifiedFeature.Lock -> if(locked) SectionGlyph.Locked else SectionGlyph.Unlocked
                    UnifiedFeature.Network -> if(mask!=0 || confirmed || pending) SectionGlyph.Blocked else SectionGlyph.Allowed
                }
                verify(glyph == expected)
                seen.add(glyph)
            }
    verify(seen == SectionGlyph.entries.toSet())
    println("$count isolated state glyph cases passed; six glyphs exercised")
}
