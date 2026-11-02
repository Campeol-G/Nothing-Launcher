package com.minimal.launcher.rotinas;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.minimal.launcher.ClockFormatter;
import com.minimal.launcher.EdgeGestureLayout;
import com.minimal.launcher.FontCombo;
import com.minimal.launcher.R;
import com.minimal.launcher.RecentsGesture;
import com.minimal.launcher.ThemeHelper;
import com.minimal.launcher.settings.SettingsUi;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * The routines screen: health and controls at the top, the day as a preview,
 * the schedule text and its blocks, and the pending draft at the bottom.
 *
 * <p>The text is saved only by an explicit tap. A routine change is a deliberate
 * act, and a screen that saves on the way out turns a cancelled back gesture into
 * a change that takes effect at midnight.
 */
public final class RotinasActivity extends AppCompatActivity {

    private static final int PEDIDO_NOTIFICACOES = 17;
    private static final String SHIZUKU_PACKAGE = "moe.shizuku.privileged.api";
    private static final String SHIZUKU_RELEASES = "https://github.com/RikkaApps/Shizuku/releases";

    private SettingsUi ui;
    private RotinasStore store;
    private String salvo = "";
    private LocalDate diaVisivel;

    private EditText texto;
    private TextView aviso;
    private TextView diaTitulo;
    private TextView diaResumo;
    private TextView erros;
    private TextView salvar;
    private TextView cota;
    private LinearLayout status;
    private LinearLayout statusDetalhes;
    private LinearLayout dia;
    private LinearLayout blocos;
    private LinearLayout rascunho;
    private LinearLayout pausa;
    private FrameLayout switchHost;
    private RecentsGesture recentsGesture;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        ThemeHelper.applyNightMode(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rotinas);

        ui = new SettingsUi(this);
        store = new RotinasStore(this);
        diaVisivel = LocalDate.now();

        EdgeGestureLayout root = findViewById(R.id.root);
        ViewGroup previewHost = findViewById(R.id.preview_host);
        texto = findViewById(R.id.rotinas_texto);
        aviso = findViewById(R.id.rotinas_aviso);
        diaTitulo = findViewById(R.id.rotinas_dia_titulo);
        diaResumo = findViewById(R.id.rotinas_dia_resumo);
        erros = findViewById(R.id.rotinas_erros);
        salvar = findViewById(R.id.rotinas_salvar);
        cota = findViewById(R.id.rotinas_cota);
        status = findViewById(R.id.rotinas_status);
        statusDetalhes = findViewById(R.id.rotinas_status_detalhes);
        dia = findViewById(R.id.rotinas_dia);
        blocos = findViewById(R.id.rotinas_blocos);
        rascunho = findViewById(R.id.rotinas_rascunho);
        pausa = findViewById(R.id.rotinas_pausa);
        switchHost = findViewById(R.id.rotinas_switch);

        // The keyboard is reserved here, not with adjustResize: the window stays
        // edge to edge on every screen of this app, and the text being written
        // must not end up under the keys.
        ThemeHelper.applyInsets(this, root, 26, 30, 18, null, true);
        ThemeHelper.applySystemBars(this);
        ThemeHelper.paint(this, root, false);
        aplicarTipografia();

        // After every findViewById: the preview inflates a tree with repeated ids.
        recentsGesture = new RecentsGesture(this, root, previewHost);
        recentsGesture.bind();

        salvo = store.textoParaEditar();
        texto.setText(salvo);
        texto.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                atualizarEditor();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        aviso.setOnClickListener(v -> Modo.atualizar(this, this::montarTelaSeVisivel));
        salvar.setOnClickListener(v -> salvar(null));

        montarTela();
    }

    @Override
    protected void onResume() {
        super.onResume();
        recentsGesture.bind();
        recentsGesture.reset();
        sincronizarTexto();
        // Access and enforcement can change in the system settings while this
        // screen is stopped: the status board is rebuilt from the source.
        montarTela();
    }

    @Override
    public void onBackPressed() {
        if (!alterado()) {
            super.onBackPressed();
            return;
        }
        final AlertDialog dialogo = new AlertDialog.Builder(this)
                .setTitle(R.string.rotinas_voltar_titulo)
                .setMessage(R.string.rotinas_voltar_msg)
                .setPositiveButton(R.string.action_save, null)
                .setNegativeButton(R.string.action_discard, (d, which) -> finish())
                .setNeutralButton(R.string.action_cancel, null)
                .create();
        dialogo.setOnShowListener(d -> dialogo.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> salvar(() -> {
                    dialogo.dismiss();
                    finish();
                })));
        dialogo.show();
    }

    /** Font and color for the fixed tree; the rows born later bring their own. */
    private void aplicarTipografia() {
        TextView title = findViewById(R.id.rotinas_title);
        title.setTypeface(FontCombo.getTitleFont(this));

        int foreground = ThemeHelper.getHomeForegroundColor(this);
        int[] ids = {
                R.id.rotinas_aviso, R.id.rotinas_dia_titulo, R.id.rotinas_dia_resumo,
                R.id.rotinas_editor_titulo,
                R.id.rotinas_erros, R.id.rotinas_blocos_titulo, R.id.rotinas_cota,
                R.id.rotinas_texto, R.id.rotinas_salvar};
        for (int id : ids) {
            TextView view = findViewById(id);
            view.setTypeface(FontCombo.getInterfaceFont(this));
            view.setTextColor(foreground);
        }

        for (int id : new int[]{R.id.rotinas_aviso, R.id.rotinas_dia_resumo,
                R.id.rotinas_erros, R.id.rotinas_cota}) {
            findViewById(id).setAlpha(0.7f);
        }
        salvar.setAlpha(0.4f);
    }

    /**
     * A draft can be promoted, or a block saved, while this screen is stopped.
     * Only an untouched field is reloaded: what the person typed by hand wins.
     */
    private void sincronizarTexto() {
        String doStore = store.textoParaEditar();
        if (!alterado() && !doStore.equals(salvo)) {
            salvo = doStore;
            texto.setText(doStore);
        }
    }

    private boolean alterado() {
        return !texto.getText().toString().equals(salvo);
    }

    /** Everything that depends on the stored state, not on the field being typed. */
    private void montarTela() {
        Modo.Permissao permissao = Modo.agora(this);
        montarStatus(permissao.status);
        montarSwitch();
        montarDia(permissao);
        montarBlocos();
        montarCota();
        montarRascunho();
        montarPausa();
        atualizarEditor();
    }

    /** The field and its footer: parser errors and the save state. */
    private void atualizarEditor() {
        String atual = texto.getText().toString();
        Agenda agenda = RotinaParser.parse(atual);
        if (agenda.erros().isEmpty()) {
            erros.setVisibility(View.GONE);
        } else {
            erros.setVisibility(View.VISIBLE);
            erros.setText(TextUtils.join("\n", agenda.erros()));
        }

        boolean pode = !atual.equals(salvo) && agenda.erros().isEmpty();
        salvar.setEnabled(pode);
        salvar.setAlpha(pode ? 1f : 0.4f);
        salvar.setClickable(pode);
        salvar.setFocusable(pode);
    }

    // --------------------------------------------------------------- status

    private void montarStatus(@NonNull Modo.Status estado) {
        status.removeAllViews();
        statusDetalhes.removeAllViews();
        boolean completo = estado.dndAcesso && estado.alarmeExato
                && !estado.enforcementParcial;
        status.addView(ui.option(getString(completo
                        ? R.string.rotinas_requisitos_full
                        : R.string.rotinas_requisitos_atencao), "",
                () -> statusDetalhes.setVisibility(
                        statusDetalhes.getVisibility() == View.VISIBLE
                                ? View.GONE : View.VISIBLE)));
        statusDetalhes.addView(ui.option(getString(R.string.rotinas_status_dnd),
                getString(estado.dndAcesso
                        ? R.string.rotinas_status_concedido
                        : R.string.rotinas_status_nao_concedido),
                () -> ModoDnd.pedirAcesso(this)));
        statusDetalhes.addView(ui.option(getString(R.string.rotinas_status_alarme),
                getString(estado.alarmeExato
                        ? R.string.rotinas_status_permitido
                        : R.string.rotinas_status_nao_permitido),
                this::abrirAlarmeExato));
        statusDetalhes.addView(ui.option(getString(R.string.rotinas_status_shizuku),
                getString(estado.shizuku
                        ? R.string.rotinas_status_rodando
                        : R.string.rotinas_status_parado),
                this::abrirShizuku));
        statusDetalhes.addView(ui.option(getString(R.string.rotinas_status_acessibilidade),
                getString(estado.acessibilidade
                        ? R.string.rotinas_state_on
                        : R.string.rotinas_state_off),
                this::abrirAcessibilidade));
        statusDetalhes.addView(linhaInfo(getString(R.string.rotinas_status_enforcement),
                getString(estado.enforcementParcial
                        ? R.string.rotinas_status_partial
                        : R.string.rotinas_status_full)));
        if (estado.suspensosPendentes > 0) {
            status.addView(ui.option(getString(R.string.rotinas_status_pendentes),
                    getString(R.string.rotinas_status_pendentes_n, estado.suspensosPendentes),
                    () -> Modo.atualizar(this, this::montarTelaSeVisivel)));
        }

        String primeiroAviso = primeiroAviso(estado);
        if (primeiroAviso == null) {
            aviso.setVisibility(View.GONE);
        } else {
            aviso.setVisibility(View.VISIBLE);
            aviso.setText(primeiroAviso);
        }
    }

    /** The one warning worth the top line, in the order that blocks most first. */
    @Nullable
    private String primeiroAviso(@NonNull Modo.Status estado) {
        boolean rascunhoInvalido = estado.rascunhoInvalido
                || (store.temRascunho() && !store.agendaRascunho().erros().isEmpty());
        if (rascunhoInvalido) {
            return getString(R.string.rotinas_aviso_rascunho);
        }
        if (estado.enforcementParcial) {
            return getString(R.string.rotinas_aviso_parcial);
        }
        if (estado.suspensosPendentes > 0) {
            return getString(R.string.rotinas_aviso_suspensos, estado.suspensosPendentes);
        }
        if (!estado.dndAcesso) {
            return getString(R.string.rotinas_aviso_dnd);
        }
        if (!estado.alarmeExato) {
            return getString(R.string.rotinas_aviso_alarme);
        }
        return null;
    }

    @NonNull
    private View linhaInfo(@NonNull String titulo, @NonNull String valor) {
        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.VERTICAL);
        linha.addView(ui.label(titulo, R.dimen.settings_row_size, false));
        linha.addView(ui.label(valor, R.dimen.settings_summary_size, true));
        return linha;
    }

    private void abrirAlarmeExato() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return;
        }
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    .setData(Uri.parse("package:" + getPackageName())));
        } catch (RuntimeException semTela) {
            // The status line already says what is missing.
        }
    }

    private void abrirShizuku() {
        Intent abrir = getPackageManager().getLaunchIntentForPackage(SHIZUKU_PACKAGE);
        if (abrir == null) {
            // A tap that opens nothing leaves the person guessing. The steps and
            // the release page are what turns the unavailable app into a next
            // action.
            mostrarAjudaShizuku();
            return;
        }
        try {
            startActivity(abrir);
        } catch (RuntimeException semTela) {
            // Shizuku is installed but has no launcher entry on this ROM.
        }
    }

    private void mostrarAjudaShizuku() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.rotinas_status_shizuku)
                .setMessage(getString(R.string.rotinas_shizuku_ajuda, SHIZUKU_RELEASES))
                .setPositiveButton(R.string.rotinas_shizuku_abrir,
                        (d, which) -> abrirPaginaShizuku())
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void abrirPaginaShizuku() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(SHIZUKU_RELEASES)));
        } catch (RuntimeException semNavegador) {
            // ROM without a browser: the dialog already shows the link.
        }
    }

    private void abrirAcessibilidade() {
        try {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (RuntimeException semTela) {
            // The status line already says what is missing.
        }
    }

    // --------------------------------------------------------------- switch

    private void montarSwitch() {
        switchHost.removeAllViews();
        int total = store.agendaAtiva().perfis().size();
        String resumo = getString(R.string.rotinas_switch_resumo, total,
                getString(store.ligadas()
                        ? R.string.rotinas_state_on
                        : R.string.rotinas_state_off));
        switchHost.addView(ui.toggle(getString(R.string.rotinas_switch_titulo), resumo,
                store.ligadas(), this::alternarRotinas));
    }

    private void alternarRotinas(boolean ligado) {
        // The row is redrawn from the stored value before anything else: a
        // cancelled dialog must not leave the switch showing a state that was
        // never saved.
        montarSwitch();
        if (ligado == store.ligadas()) {
            return;
        }
        if (ligado) {
            if (Modo.definirLigadas(this, true, this::recarregarSeVisivel)) {
                pedirNotificacoes();
                recarregar();
            } else {
                mostrarErrosAtivos();
                montarSwitch();
            }
            return;
        }
        AtritoDialog.abrir(this,
                getString(R.string.rotinas_desligar_titulo),
                getString(R.string.rotinas_desligar_msg),
                getString(R.string.rotinas_desligar_frase),
                getString(R.string.rotinas_desligar_botao),
                () -> {
                    Modo.definirLigadas(this, false, this::recarregarSeVisivel);
                    recarregar();
                });
    }

    private void pedirNotificacoes() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    PEDIDO_NOTIFICACOES);
        }
    }

    private void mostrarErrosAtivos() {
        Agenda agenda = RotinaParser.parse(store.ativa());
        String mensagem = agenda.erros().isEmpty()
                ? getString(R.string.rotinas_salvar_erro)
                : TextUtils.join("\n", agenda.erros());
        new AlertDialog.Builder(this)
                .setTitle(R.string.rotinas_salvar_erro)
                .setMessage(mensagem)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    // ------------------------------------------------------------ day view

    private void montarDia(@NonNull Modo.Permissao permissao) {
        dia.removeAllViews();
        LocalDate hoje = LocalDate.now();
        if (diaVisivel == null) {
            diaVisivel = hoje;
        }
        boolean eHoje = diaVisivel.equals(hoje);
        Agenda agenda = store.agendaAtiva();
        Ajustes ajustes = store.ajustes();
        Pausa pausa = store.pausa();
        List<OcorrenciaDoDia> ocorrencias =
                RotinaEngine.visaoDoDia(agenda, diaVisivel, pausa, ajustes);

        diaTitulo.setText(eHoje
                ? getString(R.string.rotinas_dia_titulo)
                : dataCurta(diaVisivel));
        if (eHoje) {
            String resumo;
            if (!store.ligadas()) {
                resumo = getString(R.string.rotinas_dia_desligadas);
            } else if (ocorrencias.isEmpty()) {
                resumo = getString(R.string.rotinas_dia_vazio);
            } else {
                resumo = textoProxima(permissao);
                if (resumo == null) {
                    resumo = getString(R.string.rotinas_dia_vazio);
                }
            }
            diaResumo.setText(resumo);
            diaResumo.setVisibility(View.VISIBLE);
            if (permissao.estado.pulado) {
                dia.addView(avisoDoDia(getString(R.string.rotinas_dia_pulado)));
            }
            if (store.temRascunho()) {
                dia.addView(avisoDoDia(getString(R.string.rotinas_dia_rascunho)));
            }
        } else {
            diaResumo.setVisibility(View.GONE);
        }

        for (OcorrenciaDoDia ocorrencia : ocorrencias) {
            String linha = ocorrencia.texto();
            if (ocorrencia.veioDeOntem) {
                linha = getString(R.string.rotinas_dia_de_ontem, linha);
            }
            if (ocorrencia.continuaAmanha) {
                linha = getString(R.string.rotinas_dia_ate_amanha, linha);
            }
            TextView view = ui.label(linha, R.dimen.settings_row_size, false);
            view.setPadding(0, dp(4), 0, dp(4));
            dia.addView(view);
        }

        if (store.ligadas()) {
            montarNavegacaoDia(hoje);
            if (permissao.estado.ativo()) {
                dia.addView(ui.option(getString(R.string.rotinas_pular_hoje),
                        getString(R.string.saida_msg),
                        () -> pedirFraseSaida(permissao)));
            }
            if (!diaVisivel.isBefore(hoje)
                    && !diaVisivel.isAfter(hoje.plusDays(Ajustes.MAX_DIAS_FUTURO))) {
                montarAcoesDia(ajustes);
            }
            montarAjustes(ajustes);
        }
    }

    /** Yesterday, a picker, tomorrow: the day view moves without leaving it. */
    private void montarNavegacaoDia(@NonNull LocalDate hoje) {
        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.HORIZONTAL);
        TextView anterior = ui.label(getString(R.string.rotinas_dia_anterior),
                R.dimen.settings_summary_size, false);
        TextView escolher = ui.label(getString(R.string.rotinas_dia_escolher),
                R.dimen.settings_summary_size, false);
        TextView proximo = ui.label(getString(R.string.rotinas_dia_proximo),
                R.dimen.settings_summary_size, false);
        for (TextView botao : new TextView[] {anterior, escolher, proximo}) {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            botao.setLayoutParams(params);
            botao.setPadding(0, dp(8), 0, dp(8));
            linha.addView(botao);
        }
        anterior.setOnClickListener(v -> {
            diaVisivel = diaVisivel.minusDays(1);
            montarTela();
        });
        escolher.setOnClickListener(v -> escolherData(
                getString(R.string.rotinas_dia_escolher), diaVisivel, hoje.minusDays(30),
                hoje.plusDays(Ajustes.MAX_DIAS_FUTURO), data -> {
                    diaVisivel = data;
                    montarTela();
                }));
        proximo.setOnClickListener(v -> {
            diaVisivel = diaVisivel.plusDays(1);
            montarTela();
        });
        dia.addView(linha);
    }

    private void pedirFraseSaida(@NonNull Modo.Permissao permissao) {
        AtritoDialog.abrir(this,
                getString(R.string.saida_titulo, permissao.estado.perfilPrincipal),
                getString(R.string.saida_msg),
                getString(R.string.rotinas_frase_saida),
                getString(R.string.saida_confirmar),
                () -> {
                    Modo.pular(this);
                    recarregar();
                    Modo.atualizar(this, this::montarTelaSeVisivel);
                });
    }

    /** What the viewed date allows: a snapshot edit, a swap, or only a look. */
    private void montarAcoesDia(@NonNull Ajustes ajustes) {
        if (ajustes.temPara(diaVisivel)) {
            return;
        }
        dia.addView(ui.option(getString(R.string.rotinas_dia_ajustar),
                getString(R.string.rotinas_dia_ajustar_resumo),
                () -> ajustarDia(diaVisivel)));
        dia.addView(ui.option(getString(R.string.rotinas_dia_trocar),
                getString(R.string.rotinas_dia_trocar_resumo),
                () -> trocarDia(diaVisivel)));
    }

    /** Every dated change, each removable with a plain confirmation. */
    private void montarAjustes(@NonNull Ajustes ajustes) {
        if (ajustes.todosAjustes().isEmpty() && ajustes.todasTrocas().isEmpty()) {
            return;
        }
        dia.addView(ui.label(getString(R.string.rotinas_ajustes_titulo),
                R.dimen.settings_row_size, false));
        for (Ajustes.Ajuste ajuste : ajustes.todosAjustes()) {
            String quando = dataCurta(ajuste.data);
            LocalDate data = ajuste.data;
            dia.addView(ui.option(quando, "",
                    () -> confirmarRemocao(data,
                            getString(R.string.rotinas_ajuste_remover, quando))));
        }
        for (Ajustes.Troca troca : ajustes.todasTrocas()) {
            String quando = dataCurta(troca.a) + " ↔ " + dataCurta(troca.b);
            LocalDate data = troca.a;
            dia.addView(ui.option(quando, "",
                    () -> confirmarRemocao(data,
                            getString(R.string.rotinas_ajuste_remover, quando))));
        }
    }

    private void confirmarRemocao(@NonNull LocalDate data, @NonNull String mensagem) {
        new AlertDialog.Builder(this)
                .setMessage(mensagem)
                .setPositiveButton(R.string.rotinas_ajuste_remover_botao, (d, which) -> {
                    Modo.removerAjuste(this, data);
                    recarregar();
                    Modo.atualizar(this, this::montarTelaSeVisivel);
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    /**
     * The day as editable text: today's entries pre-filled, yesterday's tail
     * frozen above the field. The date itself is not editable; an empty result
     * is refused (clearing a day is the skip's job).
     */
    private void ajustarDia(@NonNull LocalDate data) {
        Agenda agenda = store.agendaAtiva();
        Ajustes ajustes = store.ajustes();
        List<OcorrenciaDoDia> ocorrencias =
                RotinaEngine.visaoDoDia(agenda, data, store.pausa(), ajustes);
        StringBuilder pre = new StringBuilder();
        List<Ajustes.Entrada> cauda = new ArrayList<>();
        List<String> caudaTexto = new ArrayList<>();
        for (OcorrenciaDoDia ocorrencia : ocorrencias) {
            if (ocorrencia.dataInicio.equals(data)) {
                if (pre.length() > 0) {
                    pre.append('\n');
                }
                pre.append(Minutos.texto(ocorrencia.rotina.inicioMin)).append('-')
                        .append(Minutos.texto(ocorrencia.rotina.fimMin)).append(' ')
                        .append(ocorrencia.rotina.perfil);
                continue;
            }
            Perfil perfil = agenda.perfil(ocorrencia.rotina.perfil);
            if (perfil == null) {
                continue;
            }
            // The tail keeps the weekday it showed as, plus its own: removing a
            // neighboring swap later still leaves a weekday that matches.
            LocalDate parceiro = ajustes.trocaPara(ocorrencia.dataInicio);
            DayOfWeek mostrado = parceiro == null
                    ? ocorrencia.dataInicio.getDayOfWeek()
                    : parceiro.getDayOfWeek();
            cauda.add(new Ajustes.Entrada(
                    EnumSet.of(mostrado, ocorrencia.dataInicio.getDayOfWeek()),
                    ocorrencia.rotina.inicioMin, ocorrencia.rotina.fimMin,
                    perfil.nome, perfil.assinatura()));
            caudaTexto.add(ocorrencia.texto());
        }

        String mensagem = caudaTexto.isEmpty()
                ? getString(R.string.rotinas_ajuste_sem_cauda)
                : getString(R.string.rotinas_ajuste_cauda,
                        TextUtils.join("\n", caudaTexto));
        LinearLayout corpo = new LinearLayout(this);
        corpo.setOrientation(LinearLayout.VERTICAL);
        int margem = getResources().getDimensionPixelSize(
                R.dimen.settings_section_padding);
        corpo.setPadding(margem, 0, margem, 0);
        TextView dica = new TextView(this);
        dica.setText(mensagem);
        corpo.addView(dica);
        EditText campo = new EditText(this);
        campo.setText(pre.toString());
        corpo.addView(campo);

        AlertDialog dialogo = new AlertDialog.Builder(this)
                .setTitle(getString(R.string.rotinas_ajuste_titulo, dataCurta(data)))
                .setView(corpo)
                .setPositiveButton(R.string.rotinas_ajuste_salvar, null)
                .setNegativeButton(R.string.action_cancel, null)
                .create();
        dialogo.setOnShowListener(d -> dialogo.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    List<String> linhas = Arrays.asList(
                            campo.getText().toString().split("\n"));
                    Ajustes.DiaEditado editado = Ajustes.parseDia(
                            linhas, data, agenda.perfisMap());
                    if (editado.erro != null) {
                        mostrarErro(editado.erro);
                        return;
                    }
                    List<Ajustes.Entrada> foto = new ArrayList<>(cauda);
                    foto.addAll(editado.entradas);
                    String erro = Modo.validarAjuste(this, data, foto);
                    if (erro != null) {
                        mostrarErro(erro);
                        return;
                    }
                    dialogo.dismiss();
                    pedirFraseRotina(() -> {
                        Modo.ResultadoSalvar resultado =
                                Modo.salvarAjuste(this, data, foto);
                        if (!resultado.ok) {
                            mostrarErro(resultado.erro);
                            return;
                        }
                        Toast.makeText(this, R.string.rotinas_salvo_agora,
                                Toast.LENGTH_SHORT).show();
                        recarregar();
                        Modo.atualizar(this, this::montarTelaSeVisivel);
                    });
                }));
        dialogo.show();
    }

    /** Swaps the viewed day with a picked one, after the same wait and phrase. */
    private void trocarDia(@NonNull LocalDate data) {
        LocalDate hoje = LocalDate.now();
        escolherData(getString(R.string.rotinas_troca_titulo, dataCurta(data)),
                data.plusDays(1), hoje, hoje.plusDays(Ajustes.MAX_DIAS_FUTURO),
                outra -> {
                    String erro = Modo.validarTroca(this, data, outra);
                    if (erro != null) {
                        mostrarErro(erro);
                        return;
                    }
                    pedirFraseRotina(() -> {
                        Modo.ResultadoSalvar resultado =
                                Modo.salvarTroca(this, data, outra);
                        if (!resultado.ok) {
                            mostrarErro(resultado.erro);
                            return;
                        }
                        Toast.makeText(this, R.string.rotinas_salvo_agora,
                                Toast.LENGTH_SHORT).show();
                        recarregar();
                        Modo.atualizar(this, this::montarTelaSeVisivel);
                    });
                });
    }

    /** The 60 seconds and the phrase behind every routine change. */
    private void pedirFraseRotina(@NonNull Runnable aoConfirmar) {
        AtritoDialog.abrir(this,
                getString(R.string.rotinas_mudar_titulo),
                getString(R.string.rotinas_mudar_msg),
                getString(R.string.rotinas_mudar_frase),
                getString(R.string.rotinas_mudar_botao),
                aoConfirmar);
    }

    private void mostrarErro(@NonNull String mensagem) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.rotinas_salvar_erro)
                .setMessage(mensagem)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    /** The next boundary as the day header: today, tomorrow, or a dated day. */
    @Nullable
    private String textoProxima(@NonNull Modo.Permissao permissao) {
        Estado.Fronteira proxima = permissao.estado.proxima;
        if (proxima == null) {
            return null;
        }
        LocalDate hoje = LocalDate.now();
        LocalDate dia = proxima.quando.toLocalDate();
        String hora = Minutos.texto(proxima.hora);
        if (dia.equals(hoje)) {
            return getString(R.string.rotinas_dia_proxima, hora);
        }
        if (dia.equals(hoje.plusDays(1))) {
            return getString(R.string.rotinas_dia_proxima_amanha, hora);
        }
        return getString(R.string.rotinas_dia_proxima, dataCurta(dia) + " " + hora);
    }

    @NonNull
    private TextView avisoDoDia(@NonNull String mensagem) {
        TextView view = ui.label(mensagem, R.dimen.settings_summary_size, true);
        view.setPadding(0, dp(4), 0, dp(4));
        return view;
    }

    // --------------------------------------------------------------- blocks

    private void montarBlocos() {
        blocos.removeAllViews();
        Agenda agenda = store.agendaParaEditar();
        Runnable novoBloco = () -> startActivity(RotinasAppsActivity.intent(this, null));
        if (agenda.perfis().isEmpty()) {
            blocos.addView(ui.label(getString(R.string.rotinas_sem_blocos),
                    R.dimen.settings_summary_size, true));
            // The assistant that writes the routine comes later: until then the
            // entry only says so, instead of leading to a screen that is not there.
            blocos.addView(ui.option(getString(R.string.rotinas_rotina_criar), "",
                    () -> Toast.makeText(this, R.string.rotinas_assistente_pendente,
                            Toast.LENGTH_SHORT).show()));
            blocos.addView(ui.option(getString(R.string.rotinas_bloco_novo), "", novoBloco));
            return;
        }
        Set<String> usados = agenda.blocosUsados();
        for (Perfil perfil : agenda.perfis()) {
            String resumo = getString(R.string.rotinas_perfil_resumo,
                    rotuloDnd(perfil.dnd), perfil.libera.size(), perfil.esconde.size());
            if (!usados.contains(perfil.nome)) {
                resumo = getString(R.string.rotinas_bloco_nao_usado, resumo);
            }
            blocos.addView(ui.option(perfil.nome, resumo,
                    () -> startActivity(RotinasAppsActivity.intent(this, perfil.nome))));
        }
        blocos.addView(ui.option(getString(R.string.rotinas_bloco_novo), "", novoBloco));
    }

    @NonNull
    private String rotuloDnd(@NonNull NivelDnd nivel) {
        switch (nivel) {
            case NADA:
                return getString(R.string.rotinas_dnd_nada);
            case ALARMES:
                return getString(R.string.rotinas_dnd_alarmes);
            case PRIORIDADE:
                return getString(R.string.rotinas_dnd_prioridade);
            default:
                return getString(R.string.rotinas_dnd_nao_mexer);
        }
    }

    // ---------------------------------------------------------------- quota

    private void montarCota() {
        List<CotaBlocos.Registro> registros = store.cotaBlocos();
        LocalDate hoje = LocalDate.now();
        LocalDate semana = CotaBlocos.proximoResetSemana(hoje);
        LocalDate mes = CotaBlocos.proximoResetMes(hoje);
        LocalDate reset = semana.isBefore(mes) ? semana : mes;
        String blocos = getString(R.string.rotinas_cota,
                CotaBlocos.usadosNaSemana(registros, hoje), CotaBlocos.SEMANA,
                CotaBlocos.usadosNoMes(registros, hoje), CotaBlocos.MES,
                dataCurta(reset));
        List<CotaRotinas.Registro> rotinas = store.cotaRotinas();
        LocalDate semanaR = CotaRotinas.proximoResetSemana(hoje);
        LocalDate mesR = CotaRotinas.proximoResetMes(hoje);
        LocalDate resetR = semanaR.isBefore(mesR) ? semanaR : mesR;
        cota.setText(blocos + "\n" + getString(R.string.rotinas_cota_rotinas,
                CotaRotinas.usadosNaSemana(rotinas, hoje), CotaRotinas.SEMANA,
                CotaRotinas.usadosNoMes(rotinas, hoje), CotaRotinas.MES,
                dataCurta(resetR)));
    }

    // ---------------------------------------------------------------- draft

    private void montarRascunho() {
        rascunho.removeAllViews();
        if (!store.temRascunho()) {
            rascunho.setVisibility(View.GONE);
            return;
        }
        rascunho.setVisibility(View.VISIBLE);
        rascunho.addView(ui.label(getString(R.string.rotinas_rascunho_titulo),
                R.dimen.settings_row_size, false));
        if (store.rascunhoFalhou()) {
            rascunho.addView(ui.label(getString(R.string.rotinas_rascunho_falhou),
                    R.dimen.settings_summary_size, true));
        } else {
            rascunho.addView(ui.label(getString(R.string.rotinas_rascunho_em,
                            dataDoRascunho()), R.dimen.settings_summary_size, true));
        }
        rascunho.addView(ui.option(getString(R.string.rotinas_rascunho_descartar), "",
                this::confirmarDescarte));
    }

    private void confirmarDescarte() {
        new AlertDialog.Builder(this)
                .setMessage(R.string.rotinas_rascunho_descartar_confirm)
                .setPositiveButton(R.string.action_discard, (d, which) -> {
                    store.limparRascunho();
                    Modo.invalidarCache();
                    Modo.atualizar(this, this::recarregarSeVisivel);
                    recarregar();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    // ---------------------------------------------------------------- pause

    /** The planned pause: status, plan, extend or cancel. Dates change only
     * while the pause is still in the future; an active pause only extends. */
    private void montarPausa() {
        pausa.removeAllViews();
        Pausa atual = store.pausa();
        LocalDate hoje = LocalDate.now();
        pausa.addView(ui.label(getString(R.string.rotinas_pausa_titulo),
                R.dimen.settings_row_size, false));
        if (!atual.existe() || (!atual.ativaEm(hoje) && !atual.futuraEm(hoje))) {
            pausa.addView(ui.label(getString(R.string.rotinas_pausa_nenhuma),
                    R.dimen.settings_summary_size, true));
            pausa.addView(ui.option(getString(R.string.rotinas_pausa_planejar), "",
                    this::planejarPausa));
            if (atual.existe()) {
                // An ended pause clears itself on the next pass.
                Modo.atualizar(this, this::montarTelaSeVisivel);
            }
            return;
        }
        if (atual.ativaEm(hoje)) {
            pausa.addView(ui.label(getString(R.string.rotinas_pausa_ativa,
                            dataCurta(atual.fim), atual.extensoes, atual.edicoes),
                    R.dimen.settings_summary_size, true));
            pausa.addView(ui.option(getString(R.string.rotinas_pausa_estender), "",
                    this::estenderPausa));
            return;
        }
        pausa.addView(ui.label(getString(R.string.rotinas_pausa_futura,
                        dataCurta(atual.inicio), dataCurta(atual.fim)),
                R.dimen.settings_summary_size, true));
        pausa.addView(ui.option(getString(R.string.rotinas_pausa_editar), "",
                this::planejarPausa));
        pausa.addView(ui.option(getString(R.string.rotinas_pausa_cancelar), "",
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
                    Modo.atualizar(this, this::recarregarSeVisivel);
                    recarregar();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void mostrarPausaSemBlocos(@NonNull LocalDate inicio, @NonNull LocalDate fim) {
        new AlertDialog.Builder(this)
                .setMessage(R.string.rotinas_pausa_sem_blocos)
                .setPositiveButton(R.string.rotinas_pausa_criar_blocos, (d, which) -> {
                    String pausaInicioIso = inicio.toString();
                    String pausaFimIso = fim.toString();
                    Toast.makeText(this, R.string.rotinas_assistente_pendente,
                            Toast.LENGTH_SHORT).show();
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
                    Modo.atualizar(this, this::recarregarSeVisivel);
                    recarregar();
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
                    Modo.atualizar(this, this::recarregarSeVisivel);
                    recarregar();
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

    @NonNull
    private String dataDoRascunho() {
        long millis = store.rascunhoEm();
        LocalDate dia = millis > 0L
                ? Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
                : LocalDate.now().plusDays(1);
        return dataCurta(dia);
    }

    @NonNull
    private String dataCurta(@NonNull LocalDate dia) {
        return ClockFormatter.dateNumeric(this,
                dia.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
    }

    private int dp(int valor) {
        return Math.round(valor * getResources().getDisplayMetrics().density);
    }

    // ---------------------------------------------------------------- save

    /** Reloads the editable text and every section that depends on the store. */
    private void recarregar() {
        salvo = store.textoParaEditar();
        texto.setText(salvo);
        montarTela();
    }

    /** The pass runs off the main thread: refresh again when it lands. */
    private void recarregarSeVisivel() {
        if (!isFinishing() && !isDestroyed()) {
            recarregar();
        }
    }

    /** Same refresh without touching the field the person may be typing in. */
    private void montarTelaSeVisivel() {
        if (!isFinishing() && !isDestroyed()) {
            montarTela();
        }
    }

    /**
     * Saves the field. With routines on, the wait-and-phrase dialog stands
     * between the tap and the write; {@code aoSalvar} runs only when the text
     * is stored. Nothing is written on validation errors or on cancel.
     */
    private void salvar(@Nullable Runnable aoSalvar) {
        String atual = texto.getText().toString();
        if (atual.equals(salvo)) {
            if (aoSalvar != null) {
                aoSalvar.run();
            }
            return;
        }
        String erro = Modo.validarRotina(this, atual);
        if (erro != null) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.rotinas_salvar_erro)
                    .setMessage(erro)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }
        if (!store.ligadas()) {
            gravar(atual, aoSalvar);
            return;
        }
        pedirFraseRotina(() -> gravar(atual, aoSalvar));
    }

    /** The write itself, after validation and after any friction. */
    private void gravar(@NonNull String atual, @Nullable Runnable aoSalvar) {
        Modo.ResultadoSalvar resultado = Modo.salvarRotina(this, atual);
        if (!resultado.ok) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.rotinas_salvar_erro)
                    .setMessage(resultado.erro)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }
        salvo = atual;
        Toast.makeText(this, resultado.valeAmanha
                ? R.string.rotinas_salvo_amanha
                : R.string.rotinas_salvo_agora, Toast.LENGTH_SHORT).show();
        recarregar();
        Modo.atualizar(this, this::montarTelaSeVisivel);
        if (aoSalvar != null) {
            aoSalvar.run();
        }
    }
}
