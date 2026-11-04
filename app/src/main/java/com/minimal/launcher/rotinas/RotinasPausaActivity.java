package com.minimal.launcher.rotinas;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.minimal.launcher.EdgeGestureLayout;
import com.minimal.launcher.FontCombo;
import com.minimal.launcher.R;
import com.minimal.launcher.RecentsGesture;
import com.minimal.launcher.ThemeHelper;
import com.minimal.launcher.settings.SettingsUi;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Pause planning on its own screen. Picking or moving the dates costs nothing:
 * the pause only runs later, so there is nothing hasty to slow down. Extending
 * an active pause keeps its severe 60-second wait, and the routine edits keep
 * theirs — those change what the phone is doing right now.
 */
public final class RotinasPausaActivity extends AppCompatActivity {

    @NonNull
    public static Intent intent(@NonNull Context context) {
        return new Intent(context, RotinasPausaActivity.class);
    }

    private SettingsUi ui;
    private RotinasStore store;
    private LinearLayout conteudo;
    private RecentsGesture recentsGesture;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        ThemeHelper.applyNightMode(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pausa);

        ui = new SettingsUi(this);
        store = new RotinasStore(this);

        EdgeGestureLayout root = findViewById(R.id.root);
        ViewGroup previewHost = findViewById(R.id.preview_host);
        TextView titulo = findViewById(R.id.pausa_titulo);
        conteudo = findViewById(R.id.pausa_conteudo);

        ThemeHelper.applyInsets(this, root, 26, 30, 18);
        ThemeHelper.applySystemBars(this);
        ThemeHelper.paint(this, root, false);

        titulo.setTypeface(FontCombo.getTitleFont(this));
        titulo.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.settings_title_size));

        // After every findViewById: the preview inflates a tree with repeated ids.
        recentsGesture = new RecentsGesture(this, root, previewHost);
        recentsGesture.bind();

        montarTela();
    }

    @Override
    protected void onResume() {
        super.onResume();
        recentsGesture.bind();
        recentsGesture.reset();
        // Dates may have changed through the assistant detour while stopped.
        montarTela();
    }

    /** Status, then what the pause allows: plan, move, cancel or extend. */
    private void montarTela() {
        conteudo.removeAllViews();
        Pausa atual = store.pausa();
        LocalDate hoje = LocalDate.now();
        if (!atual.existe() || (!atual.ativaEm(hoje) && !atual.futuraEm(hoje))) {
            conteudo.addView(ui.label(getString(R.string.rotinas_pausa_nenhuma),
                    R.dimen.settings_summary_size, true));
            conteudo.addView(ui.option(getString(R.string.rotinas_pausa_planejar), "",
                    this::planejarPausa));
            if (atual.existe()) {
                // An ended pause clears itself on the next pass.
                Modo.atualizar(this, this::montarTelaSeVisivel);
            }
            return;
        }
        if (atual.ativaEm(hoje)) {
            conteudo.addView(ui.label(getString(R.string.rotinas_pausa_ativa,
                            dataCurta(atual.fim), atual.extensoes, atual.edicoes),
                    R.dimen.settings_summary_size, true));
            conteudo.addView(ui.option(getString(R.string.rotinas_pausa_estender), "",
                    this::estenderPausa));
            return;
        }
        conteudo.addView(ui.label(getString(R.string.rotinas_pausa_futura,
                        dataCurta(atual.inicio), dataCurta(atual.fim)),
                R.dimen.settings_summary_size, true));
        conteudo.addView(ui.option(getString(R.string.rotinas_pausa_editar), "",
                this::planejarPausa));
        conteudo.addView(ui.option(getString(R.string.rotinas_pausa_cancelar), "",
                this::confirmarCancelarPausa));
    }

    /** Plan a new pause, or move a future one: two dates, then confirmation. */
    private void planejarPausa() {
        Pausa atual = store.pausa();
        LocalDate hoje = LocalDate.now();
        if (atual.existe() && !atual.futuraEm(hoje)) {
            return;
        }
        LocalDate inicioInicial = atual.existe() ? atual.inicio : hoje.plusDays(1);
        escolherData(getString(R.string.rotinas_pausa_inicio_titulo), inicioInicial,
                hoje.plusDays(1), null, inicio -> {
                    LocalDate fimInicial = atual.existe() && !atual.fim.isBefore(inicio.plusDays(1))
                            ? atual.fim : inicio.plusDays(1);
                    escolherData(getString(R.string.rotinas_pausa_fim_titulo), fimInicial,
                            inicio.plusDays(1), inicio.plusDays(PausaRegras.MAXIMO_DIAS - 1),
                            fim -> confirmarPausa(inicio, fim));
                });
    }

    /** The dates are the truth right away: planning a pause waits for nothing. */
    private void confirmarPausa(@NonNull LocalDate inicio, @NonNull LocalDate fim) {
        Agenda agenda = store.agendaAtiva();
        if (agenda.blocosUsados().isEmpty()) {
            mostrarPausaSemBlocos(inicio, fim);
            return;
        }
        LocalDate hoje = LocalDate.now();
        String erro = PausaRegras.validarCriacao(inicio, fim, hoje, store.anteriorFimPausa());
        if (erro == null && DiferencaRotinas.iguais(
                agenda.normal(), agenda.pausa(), agenda.perfisMap())) {
            erro = "Pause routine must differ from the normal one";
        }
        if (erro == null && store.ajustes().temEntre(inicio, fim)) {
            erro = getString(R.string.rotinas_pausa_cobre_ajuste);
        }
        if (erro != null) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.rotinas_salvar_erro)
                    .setMessage(erro)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.rotinas_pausa_confirm_titulo)
                .setMessage(getString(R.string.rotinas_pausa_confirm,
                        dataCurta(inicio), dataCurta(fim)))
                .setPositiveButton(R.string.rotinas_pausa_planejar, (d, which) -> {
                    Pausa atual = store.pausa();
                    store.salvarPausa(atual.existe()
                            ? atual.comDatas(inicio, fim) : Pausa.nova(inicio, fim));
                    Modo.invalidarCache();
                    Modo.atualizar(this, this::montarTelaSeVisivel);
                    montarTela();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void mostrarPausaSemBlocos(@NonNull LocalDate inicio, @NonNull LocalDate fim) {
        new AlertDialog.Builder(this)
                .setMessage(R.string.rotinas_pausa_sem_blocos)
                .setPositiveButton(R.string.rotinas_pausa_criar_blocos, (d, which) -> {
                    // The dates survive the detour: the assistant opens on the
                    // blocks and keeps them for the pause step.
                    startActivity(RotinasAssistenteActivity.intent(this,
                            RotinasAssistenteActivity.ETAPA_BLOCKS,
                            inicio.toString(), fim.toString()));
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void confirmarCancelarPausa() {
        new AlertDialog.Builder(this)
                .setMessage(R.string.rotinas_pausa_cancelar_confirm)
                .setPositiveButton(R.string.rotinas_pausa_cancelar, (d, which) -> {
                    store.cancelarPausa();
                    Modo.invalidarCache();
                    Modo.atualizar(this, this::montarTelaSeVisivel);
                    montarTela();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    /** An active pause extends 1–7 days after a 60-second wait, no phrase. */
    private void estenderPausa() {
        Pausa atual = store.pausa();
        if (!atual.ativaEm(LocalDate.now())) {
            return;
        }
        String[] itens = new String[PausaRegras.EXTENSAO_MAXIMA];
        itens[0] = getString(R.string.rotinas_pausa_dia);
        for (int i = 1; i < itens.length; i++) {
            itens[i] = getString(R.string.rotinas_pausa_dias, i + 1);
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.rotinas_pausa_estender_titulo)
                .setItems(itens, (d, qual) -> confirmarExtensao(qual + 1))
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void confirmarExtensao(int dias) {
        Pausa atual = store.pausa();
        String erro = PausaRegras.validarExtensao(atual, dias);
        LocalDate novoFim = atual.fim.plusDays(dias);
        if (erro == null && store.ajustes().temEntre(atual.fim.plusDays(1), novoFim)) {
            erro = getString(R.string.rotinas_pausa_cobre_ajuste);
        }
        if (erro != null) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.rotinas_salvar_erro)
                    .setMessage(erro)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }
        AtritoDialog.abrirEspera(this,
                getString(R.string.rotinas_pausa_estender),
                getString(R.string.rotinas_pausa_estender_msg, dataCurta(novoFim)),
                getString(R.string.rotinas_pausa_estender),
                () -> {
                    store.salvarPausa(store.pausa().estendida(novoFim));
                    Modo.invalidarCache();
                    Modo.atualizar(this, this::montarTelaSeVisivel);
                    montarTela();
                });
    }

    private void escolherData(@NonNull String titulo, @NonNull LocalDate inicial,
                              @NonNull LocalDate min, @Nullable LocalDate max,
                              @NonNull java.util.function.Consumer<LocalDate> aoEscolher) {
        android.app.DatePickerDialog dialogo = new android.app.DatePickerDialog(this,
                (v, ano, mes, dia) -> aoEscolher.accept(LocalDate.of(ano, mes + 1, dia)),
                inicial.getYear(), inicial.getMonthValue() - 1, inicial.getDayOfMonth());
        dialogo.setTitle(titulo);
        dialogo.getDatePicker().setMinDate(
                min.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
        if (max != null) {
            dialogo.getDatePicker().setMaxDate(
                    max.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
        }
        dialogo.show();
    }

    private void mostrarErro(@NonNull String mensagem) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.rotinas_salvar_erro)
                .setMessage(mensagem)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    @NonNull
    private String dataCurta(@NonNull LocalDate dia) {
        return RotinasUi.data(this, dia);
    }

    /** The pass runs off the main thread: refresh again when it lands. */
    private void montarTelaSeVisivel() {
        if (!isFinishing() && !isDestroyed()) {
            montarTela();
        }
    }
}
