package com.minimal.launcher;

import android.content.Context;
import android.graphics.Typeface;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.res.ResourcesCompat;

/** Font combinations, per fonts.md. A resource that fails to load falls back to
 *  the default font; the preference index picks the combination. */
public final class FontCombo {

    /** Index of the active combination: 0 = Noto Sans + Roboto Flex (default). */
    public static final int CURRENT_FONT_COMBO_INDEX = 0;

    private static final Typeface[] INTERFACE_FONTS = new Typeface[8];
    private static final Typeface[] CLOCK_FONTS = new Typeface[8];
    private static final Typeface[] TITLE_FONTS = new Typeface[8];
    private static final Typeface[] CLOCK_FONTS_CONDENSED = new Typeface[1];

    private FontCombo() {
    }

    /** Interface font: the app names in the lists. */
    @NonNull
    public static Typeface getInterfaceFont(@NonNull Context context) {
        return load(context, INTERFACE_FONTS,
                R.font.noto_sans_regular,   // 1. Noto Sans
                R.font.nunito_regular,      // 2. Nunito
                R.font.noto_sans_regular,   // 3. Noto Sans
                R.font.atkinson_regular,    // 4. Atkinson Hyperlegible
                R.font.roboto_regular,      // 5. Roboto
                R.font.ibm_plex_sans_regular, // 6. IBM Plex Sans
                R.font.source_sans_3_regular, // 7. Source Sans 3
                R.font.nunito_regular);     // 8. Nunito
    }

    /** Clock font: digits with a character of their own, distinct from the interface. */
    @NonNull
    public static Typeface getClockFont(@NonNull Context context) {
        return load(context, CLOCK_FONTS,
                R.font.roboto_flex_regular, // 1. Roboto Flex
                R.font.roboto_flex_regular, // 2. Roboto Flex
                R.font.noto_sans_regular,   // 3. Noto Sans
                R.font.roboto_flex_regular, // 4. Roboto Flex
                R.font.roboto_flex_regular, // 5. Roboto Flex
                R.font.roboto_flex_regular, // 6. Roboto Flex
                R.font.roboto_flex_regular, // 7. Roboto Flex
                R.font.nunito_regular);     // 8. Nunito
    }

    /** Title font: Settings and other highlights. */
    @NonNull
    public static Typeface getTitleFont(@NonNull Context context) {
        return load(context, TITLE_FONTS,
                R.font.noto_sans_medium,        // 1. Noto Sans Medium
                R.font.nunito_semibold,         // 2. Nunito SemiBold
                R.font.lora_medium,             // 3. Lora Medium
                R.font.atkinson_bold,           // 4. Atkinson Bold
                R.font.roboto_medium,           // 5. Roboto Medium
                R.font.ibm_plex_sans_semibold,  // 6. IBM Plex Sans SemiBold
                R.font.source_sans_3_semibold,  // 7. Source Sans 3 Semibold
                R.font.lora_medium);            // 8. Lora Medium
    }

    /** Condensed font for the single line: "18:02" takes ~2.55 glyph widths in
     *  Roboto Flex and the top band sits half unused. Applies to every combo. */
    @NonNull
    public static Typeface getClockFontCondensed(@NonNull Context context) {
        return load(context, CLOCK_FONTS_CONDENSED, R.font.roboto_condensed_regular);
    }

    /** Search font. Every combo uses the interface font. */
    @NonNull
    public static Typeface getSearchFont(@NonNull Context context) {
        return getInterfaceFont(context);
    }

    /** Loads the chosen combo's font, once per combo. The index comes from the
     *  preferences: changing that number in code changes the default and nothing
     *  else. */
    @NonNull
    private static Typeface load(@NonNull Context context,
                                 @NonNull Typeface[] cache,
                                 int... comboResIds) {
        int index = new Prefs(context).getFontCombo();
        index = Math.max(0, Math.min(comboResIds.length - 1, index));

        Typeface cached = cache[index];
        if (cached != null) {
            return cached;
        }
        Typeface font = ResourcesCompat.getFont(context, comboResIds[index]);
        if (font == null) {
            font = Typeface.create("sans-serif", Typeface.NORMAL);
        }
        cache[index] = font;
        return font;
    }
}
