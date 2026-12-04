package com.minimal.launcher;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** The configurable gesture directions, with no Android inside: testable. */
public final class GestureSettings {

    private GestureSettings() {
    }

    /** The side gesture that opens recents. */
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
            // The gesture has always opened to both sides; an old value must not
            // turn the recents screen off without the person choosing that.
            return BOTH;
        }

        public boolean allowsLeft() {
            return this != RIGHT;
        }

        public boolean allowsRight() {
            return this != LEFT;
        }
    }

    /** The vertical gesture that opens search from Home. */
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
            // Search has always opened by pulling up; "both" was the old XML
            // default, but Home ignored it and used up.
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
