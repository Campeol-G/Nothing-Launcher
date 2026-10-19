package com.minimal.launcher;

import android.content.Context;
import android.graphics.Typeface;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.res.ResourcesCompat;

/** Combinações de fontes, conforme fonts.md. Recurso que não carrega cai na fonte
 *  padrão; o índice das preferências escolhe a combinação. */
public final class FontCombo {

    /** Índice da combinação ativa: 0 = Noto Sans + Roboto Flex (padrão). */
    public static final int CURRENT_FONT_COMBO_INDEX = 0;

    private static final Typeface[] INTERFACE_FONTS = new Typeface[8];
    private static final Typeface[] CLOCK_FONTS = new Typeface[8];
    private static final Typeface[] TITLE_FONTS = new Typeface[8];
    private static final Typeface[] CLOCK_FONTS_CONDENSED = new Typeface[1];

    private FontCombo() {
    }

    /** Fonte de interface: os nomes dos apps nas listas. */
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

    /** Fonte do relógio: números com desenho próprio, diferente da interface. */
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

    /** Fonte de títulos: Configurações e outros destaques. */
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

    /** Condensada para a linha única: "18:02" ocupa ~2.55 larguras de glifo na Roboto
     *  Flex e a faixa de cima fica pela metade sem uso. Vale para todos os combos. */
    @NonNull
    public static Typeface getClockFontCondensed(@NonNull Context context) {
        return load(context, CLOCK_FONTS_CONDENSED, R.font.roboto_condensed_regular);
    }

    /** Fonte da busca. Todos os combos usam a fonte de interface. */
    @NonNull
    public static Typeface getSearchFont(@NonNull Context context) {
        return getInterfaceFont(context);
    }

    /** Carrega a fonte do combo escolhido, uma vez só por combo. O índice vem das
     *  preferências: mudar esse número no código muda o padrão sem tocar em mais nada. */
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
