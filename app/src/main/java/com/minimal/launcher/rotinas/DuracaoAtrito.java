package com.minimal.launcher.rotinas;

/** Friction waits: the full minute and the short 30 s variant. Pure math for tests. */
public final class DuracaoAtrito {

    public static final long ESPERA_60_MS = 60_000L;
    public static final long ESPERA_30_MS = 30_000L;
    public static final long PASSO_MS = 250L;

    private DuracaoAtrito() {
    }

    /** Whole seconds a wait lasts, for the countdown label. */
    public static int segundosDe(long esperaMs) {
        return (int) ((Math.max(0L, esperaMs) + 999L) / 1000L);
    }

    /** Whole seconds left at `agora`, given the deadline `fim`; rounds up, floors at 0. */
    public static int segundosRestantes(long fim, long agora) {
        return (int) ((Math.max(0L, fim - agora) + 999L) / 1000L);
    }
}
