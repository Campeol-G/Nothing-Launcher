package com.minimal.launcher;

import android.graphics.Color;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * The color combinations, one entry each: the home pair, the search bar palette
 * and, for the combos that are dark by nature, the daytime variant. Everything a
 * combination owns lives in the same entry, so adding one is a single block here
 * -- and colors.md is a transcription of this file.
 */
public final class ColorCombo {

    /** Home screen pair: what the background and the text are painted with. */
    public static final class Home {
        public final int background;
        public final int text;

        private Home(int background, int text) {
            this.background = background;
            this.text = text;
        }

        @NonNull
        private Home inverted() {
            return new Home(invert(background), invert(text));
        }
    }

    /** Search bar palette, in the order the bar reads it. */
    public static final class Bar {
        public final int background;
        public final int text;
        public final int placeholder;
        public final int border;

        private Bar(int background, int text, int placeholder, int border) {
            this.background = background;
            this.text = text;
            this.placeholder = placeholder;
            this.border = border;
        }

        @NonNull
        private Bar inverted() {
            return new Bar(invert(background), invert(text), invert(placeholder), invert(border));
        }
    }

    /** One combination. The night colors are always set; {@link #day} only exists
     *  for the combos that are dark by nature. */
    public static final class Combo {
        @NonNull public final Home home;
        @NonNull public final Bar bar;
        /** Daytime face of a combo that is dark by nature; null for the light ones. */
        @Nullable public final Combo day;

        private Combo(@NonNull Home home, @NonNull Bar bar) {
            this(home, bar, null);
        }

        private Combo(@NonNull Home home, @NonNull Bar bar, @Nullable Combo day) {
            this.home = home;
            this.bar = bar;
            this.day = day;
        }

        /** Same combination with every channel inverted: the night face of a light one. */
        @NonNull
        Combo inverted() {
            return new Combo(home.inverted(), bar.inverted());
        }
    }

    // ------------------------------------------------------------ the table

    private static final Combo CREAM_BROWN = new Combo(
            home("#F4EFE3", "#2F2A22"),
            bar("#E8E1D3", "#3A342B", "#71695D", "#D8CFBE"));

    private static final Combo BEIGE_DARK_BROWN = new Combo(
            home("#E8DDC8", "#342C24"),
            bar("#DCD0BA", "#40362B", "#736859", "#CCBDA5"));

    private static final Combo LIGHT_GRAY_GRAPHITE = new Combo(
            home("#E6E5E0", "#292929"),
            bar("#D8D7D2", "#30302F", "#70706C", "#C9C8C3"));

    private static final Combo STEEL_COOL_GRAPHITE = new Combo(
            home("#CCD3D6", "#1F2A30"),
            bar("#C0C9CD", "#22303A", "#5E6C74", "#A2AFB4"));

    private static final Combo SAGE_DARK_GREEN = new Combo(
            home("#D9E2D0", "#283329"),
            bar("#CBD6C1", "#303A30", "#687265", "#BAC7AF"));

    private static final Combo SAND_BROWN = new Combo(
            home("#E7D8C3", "#332A20"),
            bar("#D9C8B0", "#3C3025", "#75685A", "#C8B69D"));

    private static final Combo PALE_YELLOW_BROWN = new Combo(
            home("#F1E7C8", "#302B20"),
            bar("#E6D9B5", "#393226", "#756B58", "#D4C59D"));

    private static final Combo BURNT_PINK_DARK_WINE = new Combo(
            home("#E8D5D2", "#39272A"),
            bar("#DCC4C1", "#433033", "#79686A", "#CDAEAA"));

    private static final Combo SKY_PETROLEUM_BLUE = new Combo(
            home("#C9DEEB", "#123243"),
            bar("#BBD6E6", "#183B4C", "#5B7A8A", "#9CBECB"));

    private static final Combo OFF_WHITE_SOFT_BLACK = new Combo(
            home("#F2F0E9", "#1E1E1C"),
            bar("#E5E2D9", "#282825", "#6D6C66", "#D2CFC5"));

    /**
     * The one combo that is dark by nature. Black under daylight is too dark, so
     * it declares a light face for the day and keeps the black one for the night.
     */
    private static final Combo OLED_BLACK = new Combo(
            home("#000000", "#F2F0E9"),
            bar("#000000", "#F2F0E9", "#8A8A85", "#2E2E2E"),
            new Combo(
                    home("#F2F0E9", "#1E1E1C"),
                    bar("#E5E2D9", "#282825", "#6D6C66", "#D2CFC5")));

    /** File order is the order the combos are numbered in the settings picker. */
    private static final Combo[] COMBOS = {
            CREAM_BROWN,
            BEIGE_DARK_BROWN,
            LIGHT_GRAY_GRAPHITE,
            STEEL_COOL_GRAPHITE,
            SAGE_DARK_GREEN,
            SAND_BROWN,
            PALE_YELLOW_BROWN,
            BURNT_PINK_DARK_WINE,
            SKY_PETROLEUM_BLUE,
            OFF_WHITE_SOFT_BLACK,
            OLED_BLACK,
    };

    public static final int COUNT = COMBOS.length;

    /** Index of the default combination, so the constant follows the table. */
    public static final int CURRENT_COLOR_COMBO_INDEX = indexOf(OLED_BLACK);

    private ColorCombo() {
    }

    /** The combination at the index, clamped to the known range. */
    @NonNull
    public static Combo get(int index) {
        return COMBOS[Math.max(0, Math.min(COMBOS.length - 1, index))];
    }

    /** Is this combo dark by nature, and that is why it declares a daytime face? */
    public static boolean isDarkNative(int index) {
        return get(index).day != null;
    }

    @NonNull
    private static Home home(String background, String text) {
        return new Home(Color.parseColor(background), Color.parseColor(text));
    }

    @NonNull
    private static Bar bar(String background, String text, String placeholder, String border) {
        return new Bar(Color.parseColor(background), Color.parseColor(text),
                Color.parseColor(placeholder), Color.parseColor(border));
    }

    private static int indexOf(@NonNull Combo combo) {
        for (int index = 0; index < COMBOS.length; index++) {
            if (COMBOS[index] == combo) {
                return index;
            }
        }
        // Unreachable while the table lists every constant: failing here beats
        // shipping a default that silently points at another color.
        throw new IllegalStateException("Default combo is missing from COMBOS");
    }

    private static int invert(int rgb) {
        return 0xFF000000 | (~rgb & 0x00FFFFFF);
    }
}
