package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;

import java.time.LocalDateTime;
import java.time.ZoneId;

/** When a pending schedule becomes active, and why it must not before midnight. */
public final class Rascunho {

    private Rascunho() {
    }

    /**
     * A draft is promoted only with routines on, a real draft, no previous
     * failure, and the due time reached. A failed promotion stays put: retrying
     * every minute would keep a broken text in front of the person without
     * telling them what is wrong.
     */
    public static boolean vencido(boolean ligadas, boolean temRascunho, long venceEm,
                                  long agora, boolean falhou) {
        return ligadas && temRascunho && !falhou && venceEm <= agora;
    }

    /** The next midnight in the given zone, as millis. */
    public static long meiaNoiteDepois(@NonNull LocalDateTime agora, @NonNull ZoneId zona) {
        return agora.toLocalDate().plusDays(1).atStartOfDay(zona).toInstant().toEpochMilli();
    }

    public static long meiaNoiteDepois(@NonNull LocalDateTime agora) {
        return meiaNoiteDepois(agora, ZoneId.systemDefault());
    }
}
