package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;

/**
 * What to do with the phone's Do Not Disturb right now. Pure on purpose: the
 * dangerous mistakes — restoring over a level somebody chose by hand, or losing
 * the original level after a block — are decided here, where they can be tested,
 * and the Android call only executes the answer.
 *
 * <p>The integers are the ones from {@code NotificationManager}: 0 unknown, 1
 * all, 2 priority, 3 none, 4 alarms.
 */
public final class DndPlano {

    public enum Acao {
        /** Nothing to do. */
        NADA,
        /** Call the system with {@link #filtro}, then persist the record. */
        APLICAR,
        /** The system is already at the level; only persist the record. */
        GRAVAR,
        /** Put {@link #filtro} back; clear the record only on success. */
        RESTAURAR,
        /** Drop the record without touching the system. */
        LIMPAR
    }

    @NonNull
    public final Acao acao;
    /** The filter to apply or restore; 0 when the action does not use one. */
    public final int filtro;
    /** True when the change deserves a warning on the home screen. */
    public final boolean avisar;
    /** The level this app applied, to persist with the record. */
    public final int aplicado;
    /** The level that was there before the block, to persist with the record. */
    public final int anterior;
    /** True when the record may be deleted, but only after a successful restore. */
    public final boolean limparSeSucesso;

    private DndPlano(@NonNull Acao acao, int filtro, boolean avisar, int aplicado,
                     int anterior, boolean limparSeSucesso) {
        this.acao = acao;
        this.filtro = filtro;
        this.avisar = avisar;
        this.aplicado = aplicado;
        this.anterior = anterior;
        this.limparSeSucesso = limparSeSucesso;
    }

    /**
     * @param desejado the block's filter, or 0 when no block asks for DND.
     * @param atual    the system's current filter, or 0 when it could not be read.
     * @param aplicado the filter this app applied, or 0 when there is no record.
     * @param anterior the filter that was there before, or 0 when unknown.
     * @param mesmoBoot false when the record came from a previous boot.
     */
    @NonNull
    public static DndPlano decidir(int desejado, int atual, int aplicado, int anterior,
                                   boolean acesso, boolean mesmoBoot) {
        // Without access the block still hides apps; only the DND part is skipped.
        // The record is never cleared here: the restore may still be possible later.
        if (!acesso) {
            return new DndPlano(Acao.NADA, 0, false, aplicado, anterior, false);
        }

        if (desejado == 0) {
            if (aplicado == 0) {
                return new DndPlano(Acao.NADA, 0, false, 0, anterior, false);
            }
            if (atual == 0 || atual == aplicado) {
                return restaurar(anterior, aplicado);
            }
            // The level is neither ours nor unreadable: somebody changed it, or
            // the phone rebooted and the filter is simply gone. Never restore over
            // that; drop the record and warn only within the same boot.
            return new DndPlano(Acao.LIMPAR, 0, mesmoBoot, 0, 0, false);
        }

        if (aplicado == 0) {
            int anteriorReal = atual;
            if (atual == desejado) {
                // The system is already there: recording it avoids applying again.
                return gravar(desejado, desejado, anteriorReal);
            }
            return new DndPlano(Acao.APLICAR, desejado, false, desejado, anteriorReal, false);
        }

        if (atual == desejado) {
            if (aplicado != desejado) {
                // The level changed without another block: update the applied
                // value, keep the original previous level.
                return gravar(desejado, desejado, anterior);
            }
            return new DndPlano(Acao.NADA, 0, false, aplicado, anterior, false);
        }

        // Somebody turned it off during the block: put the block's level back.
        // The warning is suppressed after a reboot, when the filter is gone by
        // default rather than by a person's choice.
        return new DndPlano(Acao.APLICAR, desejado, mesmoBoot, desejado, anterior, false);
    }

    @NonNull
    private static DndPlano restaurar(int anterior, int aplicado) {
        return new DndPlano(Acao.RESTAURAR, anterior == 0 ? 1 : anterior, false,
                aplicado, anterior, true);
    }

    @NonNull
    private static DndPlano gravar(int desejado, int aplicado, int anterior) {
        return new DndPlano(Acao.GRAVAR, desejado, false, aplicado, anterior, false);
    }
}
