package com.minimal.launcher;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** As direções configuráveis dos gestos, sem Android dentro: dá para testar. */
public final class GestureSettings {

    private GestureSettings() {
    }

    /** O gesto lateral que abre os recentes. */
    public enum Horizontal {
        LEFT("left"),
        RIGHT("right"),
        BOTH("both");

        private final String key;

        Horizontal(String key) {
            this.key = key;
        }

        @NonNull
        public String key() {
            return key;
        }

        @NonNull
        public static Horizontal fromKey(@Nullable String raw) {
            for (Horizontal value : values()) {
                if (value.key.equals(raw)) {
                    return value;
                }
            }
            // O gesto sempre abriu para os dois lados; valor antigo não pode
            // desligar a tela de recentes sem a pessoa ter escolhido isso.
            return BOTH;
        }

        public boolean allowsLeft() {
            return this != RIGHT;
        }

        public boolean allowsRight() {
            return this != LEFT;
        }
    }

    /** O gesto vertical que abre a busca a partir da Home. */
    public enum Vertical {
        UP("up"),
        DOWN("down"),
        BOTH("both");

        private final String key;

        Vertical(String key) {
            this.key = key;
        }

        @NonNull
        public String key() {
            return key;
        }

        @NonNull
        public static Vertical fromKey(@Nullable String raw) {
            for (Vertical value : values()) {
                if (value.key.equals(raw)) {
                    return value;
                }
            }
            // A busca sempre abriu puxando para cima; "ambas" era o padrão
            // antigo no XML, mas a Home ignorava e usava cima.
            return UP;
        }

        public boolean allowsUp() {
            return this != DOWN;
        }

        public boolean allowsDown() {
            return this != UP;
        }
    }
}
