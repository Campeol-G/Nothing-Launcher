package com.minimal.launcher.rotinas;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minimal.launcher.Prefs;

import java.util.List;

/**
 * The schedule text and the small state around it, all in the preferences.
 * PrefsBackup already copies every key, so the schedule rides along with the
 * export without one line of new backup code.
 */
public final class RotinasStore {

    /**
     * The first text, all comments: it shows the format without turning anything
     * on. A launcher that ships a mode already active would surprise the person on
     * the first morning.
     */
    private static final String EXEMPLO =
            "# Weekly routines. A block is a set of behavior; a routine points at it.\n"
                    + "#\n"
                    + "# bloco estudo\n"
                    + "#   dnd: alarmes\n"
                    + "#   libera: telefone, notas\n"
                    + "#   esconde: instagram, tiktok\n"
                    + "#\n"
                    + "# rotina normal\n"
                    + "#   seg-sex 08:00-12:00 estudo\n"
                    + "#\n"
                    + "# Days: seg, ter, qua, qui, sex, sab, dom; ranges like seg-sex.\n"
                    + "# End 24:00 means midnight; an end before the start crosses the\n"
                    + "# next day.\n";

    private final Prefs prefs;

    public RotinasStore(@NonNull Context context) {
        this.prefs = new Prefs(context);
    }

    // ------------------------------------------------------------ active text

    /** The text in force, the old key while the migration has not run, or the example. */
    @NonNull
    public String ativa() {
        String ativa = prefs.getRotinasAtiva();
        if (!ativa.isEmpty()) {
            return ativa;
        }
        String antiga = prefs.getRotinas();
        return antiga.isEmpty() ? EXEMPLO : antiga;
    }

    /** Is there a real schedule? The commented example does not count. */
    public boolean temRotinas() {
        return !prefs.getRotinasAtiva().trim().isEmpty()
                || !prefs.getRotinas().trim().isEmpty();
    }

    @NonNull
    public Agenda agendaAtiva() {
        return RotinaParser.parse(ativa());
    }

    /** Saves the text as the truth right now and clears any pending draft. */
    public void salvarNoAtivo(@NonNull String texto) {
        prefs.setRotinasAtiva(texto.trim());
        prefs.clearRotinasRascunho();
    }

    // --------------------------------------------------------------- draft

    /** What the editor shows: the draft if there is one, otherwise the active text. */
    @NonNull
    public String textoParaEditar() {
        return temRascunho() ? prefs.getRotinasRascunho() : ativa();
    }

    /** A draft exists by having text, even before the parser likes it. */
    public boolean temRascunho() {
        return !prefs.getRotinasRascunho().trim().isEmpty();
    }

    /** The draft takes over at midnight; the failure mark is cleared by a new save. */
    public void salvarRascunho(@NonNull String texto, long venceEm) {
        prefs.setRotinasRascunho(texto);
        prefs.setRotinasRascunhoEm(venceEm);
        prefs.setRotinasRascunhoFalhou(false);
    }

    public void limparRascunho() {
        prefs.clearRotinasRascunho();
    }

    public long rascunhoEm() {
        return prefs.getRotinasRascunhoEm();
    }

    public boolean rascunhoFalhou() {
        return prefs.isRotinasRascunhoFalhou();
    }

    public void setRascunhoFalhou(boolean valor) {
        prefs.setRotinasRascunhoFalhou(valor);
    }

    @NonNull
    public Agenda agendaParaEditar() {
        return RotinaParser.parse(textoParaEditar());
    }

    @NonNull
    public Agenda agendaRascunho() {
        return RotinaParser.parse(prefs.getRotinasRascunho());
    }

    // --------------------------------------------------------- other state

    public boolean ligadas() {
        return prefs.isRotinasLigadas();
    }

    public void setLigadas(boolean valor) {
        prefs.setRotinasLigadas(valor);
    }

    @NonNull
    public String skip() {
        return prefs.getRotinasSkip();
    }

    public void setSkip(@NonNull String chave) {
        prefs.setRotinasSkip(chave);
    }

    @NonNull
    public List<CotaBlocos.Registro> cotaBlocos() {
        return CotaBlocos.parse(prefs.getRotinasCotaBlocos());
    }

    public void setCotaBlocos(@NonNull List<CotaBlocos.Registro> registros) {
        prefs.setRotinasCotaBlocos(CotaBlocos.serializar(registros));
    }

    @NonNull
    public List<CotaRotinas.Registro> cotaRotinas() {
        return CotaRotinas.parse(prefs.getRotinasCotaRotinas());
    }

    public void setCotaRotinas(@NonNull List<CotaRotinas.Registro> registros) {
        prefs.setRotinasCotaRotinas(CotaRotinas.serializar(registros));
    }

    @NonNull
    public List<CotaUnica.Registro> cotaUnica() {
        return CotaUnica.parse(prefs.getRotinasCotaUnica());
    }

    public void setCotaUnica(@NonNull List<CotaUnica.Registro> registros) {
        prefs.setRotinasCotaUnica(CotaUnica.serializar(registros));
    }

    @NonNull
    public CotaUnica.Extras cotaExtras() {
        return CotaUnica.Extras.parse(prefs.getRotinasCotaExtras());
    }

    public void setCotaExtras(@NonNull CotaUnica.Extras extras) {
        prefs.setRotinasCotaExtras(extras.serializar());
    }

    @NonNull
    public String ajustesBrutos() {
        return prefs.getRotinasAjustes();
    }

    public void setAjustesBrutos(@NonNull String texto) {
        prefs.setRotinasAjustes(texto);
    }

    @NonNull
    public Ajustes ajustes() {
        return Ajustes.parse(prefs.getRotinasAjustes());
    }

    public void setAjustes(@NonNull Ajustes ajustes) {
        prefs.setRotinasAjustes(ajustes.serializar());
    }

    public boolean avisoDnd() {
        return prefs.isRotinasAvisoDnd();
    }

    public void setAvisoDnd(boolean valor) {
        prefs.setRotinasAvisoDnd(valor);
    }

    // ---------------------------------------------------------------- pause

    /** The planned pause, or none when the keys are empty or malformed. */
    @NonNull
    public Pausa pausa() {
        return Pausa.ler(prefs.getRotinasPausaInicio(), prefs.getRotinasPausaFim(),
                prefs.getRotinasPausaExtensoes(), prefs.getRotinasPausaEdicoes());
    }

    public void salvarPausa(@NonNull Pausa pausa) {
        if (!pausa.existe()) {
            cancelarPausa();
            return;
        }
        prefs.setRotinasPausaInicio(pausa.inicio.toString());
        prefs.setRotinasPausaFim(pausa.fim.toString());
        prefs.setRotinasPausaExtensoes(pausa.extensoes);
        prefs.setRotinasPausaEdicoes(pausa.edicoes);
    }

    /**
     * Drops the pause but keeps its end for the cooldown: the next pause may
     * only start three days after this one ended.
     */
    public void limparPausa() {
        Pausa atual = pausa();
        if (atual.existe()) {
            prefs.setRotinasPausaAnteriorFim(atual.fim.toString());
        }
        cancelarPausa();
    }

    /**
     * Drops a pause that never ran: cancelling a future pause removes the
     * record, and a removed record counts for no cooldown.
     */
    public void cancelarPausa() {
        prefs.setRotinasPausaInicio("");
        prefs.setRotinasPausaFim("");
        prefs.setRotinasPausaExtensoes(0);
        prefs.setRotinasPausaEdicoes(0);
    }

    @Nullable
    public java.time.LocalDate anteriorFimPausa() {
        String iso = prefs.getRotinasPausaAnteriorFim();
        if (iso == null || iso.trim().isEmpty()) {
            return null;
        }
        try {
            return java.time.LocalDate.parse(iso.trim());
        } catch (java.time.format.DateTimeParseException invalida) {
            return null;
        }
    }

    public void setAnteriorFimPausa(@Nullable java.time.LocalDate fim) {
        prefs.setRotinasPausaAnteriorFim(fim == null ? "" : fim.toString());
    }
}
