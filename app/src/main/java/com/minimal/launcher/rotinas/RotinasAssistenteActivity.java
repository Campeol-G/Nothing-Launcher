package com.minimal.launcher.rotinas;

import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.minimal.launcher.ClockFormatter;
import com.minimal.launcher.EdgeGestureLayout;
import com.minimal.launcher.FontCombo;
import com.minimal.launcher.PrefsBackup;
import com.minimal.launcher.R;
import com.minimal.launcher.RecentsGesture;
import com.minimal.launcher.ThemeHelper;
import com.minimal.launcher.settings.SettingsUi;

import java.io.IOException;
import java.io.OutputStream;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The guided setup: blocks, the normal routine, the pause routine and the
 * review. Nothing here is typed — every choice is a picker — and every step is
 * saved through the same paths the rest of the app uses, so the quotas, the
 * draft and the locks behave exactly as they do everywhere else.
 *
 * <p>The text is what the app writes behind the choices: it is the storage
 * format and the import/export format, not something the person reads. The
 * review is the only place where the whole schedule is shown at once, and it
 * shows it as structure — blocks, days, hours — never as raw text.
 */
public final class RotinasAssistenteActivity extends AppCompatActivity {

    private static final String EXTRA_ETAPA = "minimal.launcher/ROTINAS_ASSISTENTE_ETAPA";
    private static final String EXTRA_PAUSA_INICIO = "minimal.launcher/ROTINAS_ASSISTENTE_PAUSA_INICIO";
    private static final String EXTRA_PAUSA_FIM = "minimal.launcher/ROTINAS_ASSISTENTE_PAUSA_FIM";

    /** The stages the assistant can open at. */
    public static final String ETAPA_BLOCKS = "BLOCKS";
    public static final String ETAPA_NORMAL = "NORMAL";
    public static final String ETAPA_PAUSE = "PAUSE";
    public static final String ETAPA_REVIEW = "REVIEW";

    /** The steps, in the order they are walked. */
    private enum Etapa {
        BLOCKS(0), NORMAL(1), PAUSE(2), REVIEW(3);

        final int ordem;

        Etapa(int ordem) {
            this.ordem = ordem;
        }
    }

    /**
     * One entry of a routine: the days it runs on, its hours and the block it
     * points at. The views are built from it and read back from it.
     */
    private static final class Entrada {
        @NonNull
        final Set<DayOfWeek> dias = EnumSet.noneOf(DayOfWeek.class);
        int inicioMin;
        int fimMin;
        @NonNull
        String bloco = "";
        @Nullable
        Spinner seletorBloco;
        @Nullable
        TextView rotuloDias;
        @Nullable
        TextView rotuloInicio;
        @Nullable
        TextView rotuloFim;

        Entrada(@NonNull Set<DayOfWeek> dias, int inicioMin, int fimMin, @NonNull String bloco) {
            this.dias.addAll(dias);
            this.inicioMin = inicioMin;
            this.fimMin = fimMin;
            this.bloco = bloco;
        }
    }

    private final ActivityResultLauncher<String> exportLauncher =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("text/plain"),
                    this::writeBackup);

    private SettingsUi ui;
    private RotinasStore store;
    private TextView passo;
    private LinearLayout conteudo;
    private TextView voltar;
    private TextView avancar;
    private RecentsGesture recentsGesture;

    private Etapa etapa = Etapa.BLOCKS;
    /** The entries of each routine, as the person left them. */
    private final List<Entrada> entradasNormal = new ArrayList<>();
    private final List<Entrada> entradasPausa = new ArrayList<>();
    /** Whether the entries of a routine were already read from the text. */
    private boolean normalCarregado;
    private boolean pausaCarregada;
    /** The pause dates: picked here, or handed over by the routines screen. */
    @Nullable
    private LocalDate pausaInicio;
    @Nullable
    private LocalDate pausaFim;

    /**
     * Opens the assistant, optionally at a stage and with pause dates that
     * were already chosen. The dates survive the detour: the person planned a
     * pause, was sent to the blocks, and comes back with the same days.
     */
    @NonNull
    public static Intent intent(@NonNull Context context, @Nullable String etapaInicial,
                                @Nullable String pausaInicioIso, @Nullable String pausaFimIso) {
        return new Intent(context, RotinasAssistenteActivity.class)
                .putExtra(EXTRA_ETAPA, etapaInicial)
                .putExtra(EXTRA_PAUSA_INICIO, pausaInicioIso)
                .putExtra(EXTRA_PAUSA_FIM, pausaFimIso);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        ThemeHelper.applyNightMode(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_assistente_rotinas);

        ui = new SettingsUi(this);
        store = new RotinasStore(this);

        EdgeGestureLayout root = findViewById(R.id.root);
        ViewGroup previewHost = findViewById(R.id.preview_host);
        TextView titulo = findViewById(R.id.assistente_titulo);
        passo = findViewById(R.id.assistente_passo);
        conteudo = findViewById(R.id.assistente_conteudo);
        voltar = findViewById(R.id.assistente_voltar);
        avancar = findViewById(R.id.assistente_avancar);

        ThemeHelper.applyInsets(this, root, 26, 30, 18);
        ThemeHelper.applySystemBars(this);
        ThemeHelper.paint(this, root, false);

        titulo.setTypeface(FontCombo.getTitleFont(this));
        titulo.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.settings_title_size));
        passo.setTypeface(FontCombo.getInterfaceFont(this));
        passo.setTextColor(ThemeHelper.getHomeForegroundColor(this));
        passo.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.settings_summary_size));
        for (TextView botao : new TextView[]{voltar, avancar}) {
            botao.setTypeface(FontCombo.getInterfaceFont(this));
            botao.setTextColor(ThemeHelper.getHomeForegroundColor(this));
            botao.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                    getResources().getDimension(R.dimen.settings_row_size));
        }

        // After every findViewById: the preview inflates a tree with repeated ids.
        recentsGesture = new RecentsGesture(this, root, previewHost);
        recentsGesture.bind();

        avancar.setOnClickListener(v -> avancar());
        voltar.setOnClickListener(v -> recuar());

        etapa = etapaDoIntent();
        lerDatasDaPausa();
        montarTela();
    }

    @Override
    protected void onResume() {
        super.onResume();
        recentsGesture.bind();
        recentsGesture.reset();
        // The block editor may have added or changed a block while this
        // screen was stopped.
        montarTela();
    }

    /** The stage the intent asked for, or the first one. */
    @NonNull
    private Etapa etapaDoIntent() {
        String pedida = getIntent().getStringExtra(EXTRA_ETAPA);
        if (pedida == null) {
            return Etapa.BLOCKS;
        }
        switch (pedida.trim().toUpperCase(Locale.ROOT)) {
            case ETAPA_NORMAL:
                return Etapa.NORMAL;
            case ETAPA_PAUSE:
                return Etapa.PAUSE;
            case ETAPA_REVIEW:
                return Etapa.REVIEW;
            default:
                return Etapa.BLOCKS;
        }
    }

    /**
     * The pause dates, from the intent when they were handed over and from the
     * store when a pause is already planned. A pause that already ended is not
     * a pause: its days are the days it had, and the step starts empty.
     */
    private void lerDatasDaPausa() {
        Pausa atual = store.pausa();
        LocalDate inicio = data(getIntent().getStringExtra(EXTRA_PAUSA_INICIO));
        LocalDate fim = data(getIntent().getStringExtra(EXTRA_PAUSA_FIM));
        if (inicio != null && fim != null) {
            pausaInicio = inicio;
            pausaFim = fim;
            return;
        }
        LocalDate hoje = LocalDate.now();
        if (atual.existe() && (atual.ativaEm(hoje) || atual.futuraEm(hoje))) {
            pausaInicio = atual.inicio;
            pausaFim = atual.fim;
        }
    }

    @Nullable
    private static LocalDate data(@Nullable String iso) {
        if (iso == null || iso.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(iso.trim());
        } catch (RuntimeException invalida) {
            return null;
        }
    }

    // ------------------------------------------------------------------ tela

    /** Draws the current stage: its title, its content and the two buttons. */
    private void montarTela() {
        conteudo.removeAllViews();
        switch (etapa) {
            case BLOCKS:
                montarBlocos();
                break;
            case NORMAL:
                montarRotina(entradasNormal, false);
                break;
            case PAUSE:
                montarRotina(entradasPausa, true);
                break;
            case REVIEW:
            default:
                montarRevisao();
                break;
        }

        passo.setText(getString(R.string.rotinas_assistente_passo,
                etapa.ordem + 1, Etapa.values().length, nomeDaEtapa()));
        voltar.setVisibility(etapa == Etapa.BLOCKS ? View.INVISIBLE : View.VISIBLE);
        avancar.setText(etapa == Etapa.REVIEW
                ? R.string.rotinas_assistente_pronto : R.string.rotinas_assistente_avancar);
    }

    @NonNull
    private String nomeDaEtapa() {
        switch (etapa) {
            case BLOCKS:
                return getString(R.string.rotinas_assistente_etapa_blocos);
            case NORMAL:
                return getString(R.string.rotinas_assistente_etapa_normal);
            case PAUSE:
                return getString(R.string.rotinas_assistente_etapa_pausa);
            case REVIEW:
            default:
                return getString(R.string.rotinas_assistente_etapa_revisao);
        }
    }

    // ---------------------------------------------------------------- blocos

    /**
     * The blocks of the schedule. Editing one opens the block editor, which
     * saves it on its own — the same path as everywhere else.
     */
    private void montarBlocos() {
        Agenda agenda = store.agendaParaEditar();
        conteudo.addView(ui.label(getString(R.string.rotinas_assistente_blocos_dica),
                R.dimen.settings_summary_size, true));

        if (agenda.perfis().isEmpty()) {
            conteudo.addView(ui.label(getString(R.string.rotinas_sem_blocos),
                    R.dimen.settings_summary_size, true));
        }
        for (Perfil perfil : agenda.perfis()) {
            String resumo = getString(R.string.rotinas_perfil_resumo,
                    rotuloDnd(perfil.dnd), perfil.libera.size(), perfil.esconde.size());
            conteudo.addView(ui.option(perfil.nome, resumo,
                    () -> startActivity(RotinasAppsActivity.intent(this, perfil.nome))));
        }
        conteudo.addView(ui.option(getString(R.string.rotinas_bloco_novo), "",
                () -> startActivity(RotinasAppsActivity.intent(this, null))));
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

    // --------------------------------------------------------------- rotinas

    /**
     * One routine: its entries, each with the days it runs on, its hours and
     * its block. The pause routine may stay empty — a pause with no routine of
     * its own is a pause with nothing running.
     */
    private void montarRotina(@NonNull List<Entrada> entradas, boolean pausa) {
        Agenda agenda = store.agendaParaEditar();
        List<String> blocos = nomesDosBlocos(agenda);

        if (pausa) {
            if (!pausaCarregada) {
                carregarEntradas(entradas, agenda.pausa());
                pausaCarregada = true;
            }
        } else if (!normalCarregado) {
            carregarEntradas(entradas, agenda.normal());
            normalCarregado = true;
        }

        if (blocos.isEmpty()) {
            conteudo.addView(ui.label(getString(R.string.rotinas_sem_blocos),
                    R.dimen.settings_summary_size, true));
            conteudo.addView(ui.option(getString(R.string.rotinas_bloco_novo), "",
                    () -> startActivity(RotinasAppsActivity.intent(this, null))));
        } else {
            conteudo.addView(ui.label(pausa ? getString(R.string.rotinas_assistente_pausa_dica)
                    : getString(R.string.rotinas_assistente_normal_dica),
                    R.dimen.settings_summary_size, true));

            for (Entrada entrada : entradas) {
                conteudo.addView(linhaDaEntrada(entrada, blocos));
            }
            conteudo.addView(ui.option(getString(R.string.rotinas_ajuste_add), "",
                    () -> {
                        entradas.add(entradaNova(blocos));
                        montarTela();
                    }));
        }

        if (pausa) {
            // The days of the pause are theirs alone: they are picked even when
            // the pause has no routine of its own yet.
            conteudo.addView(ui.label(getString(R.string.rotinas_assistente_datas_titulo),
                    R.dimen.settings_row_size, false));
            conteudo.addView(ui.option(getString(R.string.rotinas_assistente_pausa_inicio),
                    textoDaData(pausaInicio), this::escolherInicioPausa));
            conteudo.addView(ui.option(getString(R.string.rotinas_assistente_pausa_fim),
                    textoDaData(pausaFim), this::escolherFimPausa));
        }
    }

    @NonNull
    private List<String> nomesDosBlocos(@NonNull Agenda agenda) {
        List<String> nomes = new ArrayList<>(agenda.perfis().size());
        for (Perfil perfil : agenda.perfis()) {
            nomes.add(perfil.nome);
        }
        return nomes;
    }

    /** Fills the list with the entries the text already has. */
    private void carregarEntradas(@NonNull List<Entrada> destino, @NonNull List<Rotina> origem) {
        destino.clear();
        for (Rotina entrada : origem) {
            destino.add(new Entrada(entrada.dias, entrada.inicioMin, entrada.fimMin,
                    entrada.perfil));
        }
    }

    /** A new entry: every day, the first block, the usual hours. */
    @NonNull
    private Entrada entradaNova(@NonNull List<String> blocos) {
        Set<DayOfWeek> dias = EnumSet.allOf(DayOfWeek.class);
        return new Entrada(dias, 8 * 60, 12 * 60, blocos.isEmpty() ? "" : blocos.get(0));
    }

    /**
     * One row: the days, the hours and the block. The days open a list with
     * the seven of them; the hours open a clock; the block is a list of the
     * blocks the text has.
     */
    @NonNull
    private View linhaDaEntrada(@NonNull Entrada entrada, @NonNull List<String> blocos) {
        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.VERTICAL);
        linha.setPadding(0, dp(4), 0, dp(4));

        TextView dias = ui.label(rotuloDias(entrada), R.dimen.settings_row_size, false);
        dias.setPadding(0, dp(4), 0, dp(4));
        dias.setBackground(ripple());
        dias.setClickable(true);
        dias.setFocusable(true);
        dias.setOnClickListener(v -> escolherDias(entrada));
        entrada.rotuloDias = dias;
        linha.addView(dias);

        LinearLayout horas = new LinearLayout(this);
        horas.setOrientation(LinearLayout.HORIZONTAL);
        horas.setGravity(Gravity.CENTER_VERTICAL);
        TextView inicio = ui.label(rotuloHora(R.string.rotinas_ajuste_inicio, entrada.inicioMin),
                R.dimen.settings_row_size, false);
        TextView fim = ui.label(rotuloHora(R.string.rotinas_ajuste_fim, entrada.fimMin),
                R.dimen.settings_row_size, false);
        for (TextView hora : new TextView[]{inicio, fim}) {
            hora.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            hora.setPadding(0, dp(4), 0, dp(4));
            hora.setBackground(ripple());
            hora.setClickable(true);
            hora.setFocusable(true);
            horas.addView(hora);
        }
        entrada.rotuloInicio = inicio;
        entrada.rotuloFim = fim;
        inicio.setOnClickListener(v -> escolherHora(entrada, true));
        fim.setOnClickListener(v -> escolherHora(entrada, false));
        linha.addView(horas);

        LinearLayout baixo = new LinearLayout(this);
        baixo.setOrientation(LinearLayout.HORIZONTAL);
        baixo.setGravity(Gravity.CENTER_VERTICAL);
        Spinner seletor = new Spinner(this);
        seletor.setAdapter(adaptadorBlocos(blocos));
        int posicao = blocos.indexOf(entrada.bloco);
        seletor.setSelection(posicao < 0 ? 0 : posicao);
        // The chosen block is the model's truth: the row is rebuilt whenever the
        // screen comes back, and the choice must survive that.
        seletor.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                Object escolhido = parent.getSelectedItem();
                if (escolhido != null) {
                    entrada.bloco = escolhido.toString();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        entrada.seletorBloco = seletor;
        baixo.addView(seletor, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView remover = ui.label(getString(R.string.rotinas_ajuste_remover_linha),
                R.dimen.settings_summary_size, true);
        remover.setPadding(dp(8), dp(4), 0, dp(4));
        remover.setBackground(ripple());
        remover.setClickable(true);
        remover.setFocusable(true);
        remover.setOnClickListener(v -> removerDaEtapa(entrada));
        baixo.addView(remover);
        linha.addView(baixo);

        return linha;
    }

    /** Drops an entry from the routine it belongs to. */
    private void removerDaEtapa(@NonNull Entrada entrada) {
        entradasNormal.remove(entrada);
        entradasPausa.remove(entrada);
        montarTela();
    }

    /** The blocks as the spinner shows them, in the app's colours. */
    @NonNull
    private ArrayAdapter<String> adaptadorBlocos(@NonNull List<String> blocos) {
        return new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, blocos) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                return pintarBloco(super.getView(position, convertView, parent));
            }

            @Override
            public View getDropDownView(int position, View convertView, ViewGroup parent) {
                return pintarBloco(super.getDropDownView(position, convertView, parent));
            }
        };
    }

    @NonNull
    private View pintarBloco(@NonNull View view) {
        if (view instanceof TextView) {
            ((TextView) view).setTextColor(ThemeHelper.getHomeForegroundColor(this));
        }
        return view;
    }

    /** The days of an entry, the way the schedule writes them. */
    @NonNull
    private String rotuloDias(@NonNull Entrada entrada) {
        String dias = Dias.texto(entrada.dias);
        String resumo = dias.isEmpty() ? getString(R.string.rotinas_assistente_dias_todos) : dias;
        return getString(R.string.rotinas_assistente_dias) + " · " + resumo;
    }

    @NonNull
    private String rotuloHora(int rotulo, int minutos) {
        return getString(rotulo) + " " + Minutos.texto(minutos);
    }

    /** The seven days, with the ones the entry runs on marked. */
    private void escolherDias(@NonNull Entrada entrada) {
        DayOfWeek[] ordem = DayOfWeek.values();
        String[] opcoes = new String[ordem.length];
        boolean[] marcados = new boolean[ordem.length];
        for (int i = 0; i < ordem.length; i++) {
            opcoes[i] = Dias.texto(EnumSet.of(ordem[i]));
            marcados[i] = entrada.dias.contains(ordem[i]);
        }
        final boolean[] escolhidos = marcados.clone();
        new AlertDialog.Builder(this)
                .setTitle(R.string.rotinas_assistente_dias)
                .setMultiChoiceItems(opcoes, marcados,
                        (dialogo, qual, marcado) -> escolhidos[qual] = marcado)
                .setPositiveButton(R.string.action_save, (dialogo, qual) -> {
                    entrada.dias.clear();
                    for (int i = 0; i < ordem.length; i++) {
                        if (escolhidos[i]) {
                            entrada.dias.add(ordem[i]);
                        }
                    }
                    if (entrada.rotuloDias != null) {
                        entrada.rotuloDias.setText(rotuloDias(entrada));
                    }
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    /** The clock of one end of the line. */
    private void escolherHora(@NonNull Entrada entrada, boolean inicio) {
        int atual = inicio ? entrada.inicioMin : entrada.fimMin;
        // The clock has no midnight: a block that ends at midnight opens at
        // 23:59, and that minute means the end of the day again.
        boolean fimDoDia = atual >= Minutos.DIA - 1;
        int hora = fimDoDia ? 23 : atual / 60;
        int minuto = fimDoDia ? 59 : atual % 60;
        android.app.TimePickerDialog dialogo = new android.app.TimePickerDialog(this,
                (v, escolhida, minutoEscolhido) -> {
                    int minutos = escolhida * 60 + minutoEscolhido;
                    if (!inicio && (minutos == Minutos.DIA - 1 || minutos == 0)) {
                        // An end at midnight is the end of the day, the way the
                        // schedule writes it.
                        minutos = Minutos.DIA;
                    }
                    if (inicio) {
                        entrada.inicioMin = minutos;
                        if (entrada.rotuloInicio != null) {
                            entrada.rotuloInicio.setText(
                                    rotuloHora(R.string.rotinas_ajuste_inicio, minutos));
                        }
                    } else {
                        entrada.fimMin = minutos;
                        if (entrada.rotuloFim != null) {
                            entrada.rotuloFim.setText(
                                    rotuloHora(R.string.rotinas_ajuste_fim, minutos));
                        }
                    }
                }, hora, minuto, DateFormat.is24HourFormat(this));
        dialogo.show();
    }

    // ---------------------------------------------------------------- datas

    /** The first day of the pause: tomorrow or later. */
    private void escolherInicioPausa() {
        LocalDate hoje = LocalDate.now();
        LocalDate inicial = pausaInicio != null && pausaInicio.isAfter(hoje)
                ? pausaInicio : hoje.plusDays(1);
        android.app.DatePickerDialog dialogo = new android.app.DatePickerDialog(this,
                (v, ano, mes, dia) -> {
                    pausaInicio = LocalDate.of(ano, mes + 1, dia);
                    if (pausaFim != null && !pausaFim.isAfter(pausaInicio)) {
                        pausaFim = null;
                    }
                    montarTela();
                }, inicial.getYear(), inicial.getMonthValue() - 1, inicial.getDayOfMonth());
        dialogo.getDatePicker().setMinDate(
                hoje.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
        dialogo.show();
    }

    /** The last day of the pause: at least one day after the first. */
    private void escolherFimPausa() {
        if (pausaInicio == null) {
            mostrarErro(getString(R.string.rotinas_assistente_pausa_sem_inicio));
            return;
        }
        LocalDate inicial = pausaFim != null && pausaFim.isAfter(pausaInicio)
                ? pausaFim : pausaInicio.plusDays(1);
        android.app.DatePickerDialog dialogo = new android.app.DatePickerDialog(this,
                (v, ano, mes, dia) -> {
                    pausaFim = LocalDate.of(ano, mes + 1, dia);
                    montarTela();
                }, inicial.getYear(), inicial.getMonthValue() - 1, inicial.getDayOfMonth());
        dialogo.getDatePicker().setMinDate(pausaInicio.plusDays(1)
                .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
        dialogo.getDatePicker().setMaxDate(pausaInicio.plusDays(PausaRegras.MAXIMO_DIAS - 1)
                .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
        dialogo.show();
    }

    @NonNull
    private String textoDaData(@Nullable LocalDate data) {
        return data == null ? getString(R.string.rotinas_assistente_sem_data)
                : dataCurta(data);
    }

    @NonNull
    private String dataCurta(@NonNull LocalDate dia) {
        return ClockFormatter.dateNumeric(this,
                dia.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
    }

    // -------------------------------------------------------------- revisao

    /**
     * The whole schedule as structure: the blocks, what runs on each weekday,
     * the pause, the day changes and the quota. Nothing here is editable, and
     * no raw text is shown.
     */
    private void montarRevisao() {
        // The review shows the schedule as it stands: the pending change when
        // there is one, the schedule in force otherwise.
        Agenda agenda = RotinaParser.parse(store.textoParaEditar());

        conteudo.addView(ui.label(getString(R.string.rotinas_blocos_titulo),
                R.dimen.settings_row_size, false));
        if (agenda.perfis().isEmpty()) {
            conteudo.addView(ui.label(getString(R.string.rotinas_assistente_revisao_vazio),
                    R.dimen.settings_summary_size, true));
        }
        for (Perfil perfil : agenda.perfis()) {
            conteudo.addView(ui.label(perfil.nome, R.dimen.settings_summary_size, false));
            conteudo.addView(ui.label(getString(R.string.rotinas_perfil_resumo,
                            rotuloDnd(perfil.dnd), perfil.libera.size(), perfil.esconde.size()),
                    R.dimen.settings_summary_size, true));
        }

        conteudo.addView(ui.label(getString(R.string.rotinas_assistente_etapa_normal),
                R.dimen.settings_row_size, false));
        conteudo.addView(resumoDaRotina(agenda.normal()));

        conteudo.addView(ui.label(getString(R.string.rotinas_assistente_etapa_pausa),
                R.dimen.settings_row_size, false));
        conteudo.addView(resumoDaRotina(agenda.pausa()));
        Pausa pausa = store.pausa();
        conteudo.addView(ui.label(pausa.existe()
                        ? getString(R.string.rotinas_pausa_futura,
                        dataCurta(pausa.inicio), dataCurta(pausa.fim))
                        : getString(R.string.rotinas_pausa_nenhuma),
                R.dimen.settings_summary_size, true));

        conteudo.addView(ui.label(getString(R.string.rotinas_ajustes_titulo),
                R.dimen.settings_row_size, false));
        Ajustes ajustes = store.ajustes();
        int mudancas = ajustes.todosAjustes().size() + ajustes.todasTrocas().size();
        conteudo.addView(ui.label(mudancas == 0
                        ? getString(R.string.rotinas_assistente_revisao_sem_mudancas)
                        : getString(R.string.rotinas_assistente_revisao_mudancas, mudancas),
                R.dimen.settings_summary_size, true));

        conteudo.addView(ui.label(getString(R.string.rotinas_assistente_cota_titulo),
                R.dimen.settings_row_size, false));
        conteudo.addView(ui.label(textoDaCota(), R.dimen.settings_summary_size, true));

        if (store.temRascunho()) {
            conteudo.addView(ui.label(getString(R.string.rotinas_assistente_pendente,
                            dataDoRascunho()), R.dimen.settings_summary_size, true));
        }

        conteudo.addView(ui.option(getString(R.string.rotinas_assistente_exportar),
                getString(R.string.rotinas_assistente_exportar_resumo), this::exportar));
    }

    /** The day the pending change takes effect at midnight. */
    @NonNull
    private String dataDoRascunho() {
        long millis = store.rascunhoEm();
        LocalDate dia = millis > 0L
                ? Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
                : LocalDate.now().plusDays(1);
        return ClockFormatter.dateNumeric(this,
                dia.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
    }

    /** What a routine runs on each weekday, one line per day that has something. */
    @NonNull
    private View resumoDaRotina(@NonNull List<Rotina> entradas) {
        LinearLayout caixa = new LinearLayout(this);
        caixa.setOrientation(LinearLayout.VERTICAL);
        if (entradas.isEmpty()) {
            caixa.addView(ui.label(getString(R.string.rotinas_assistente_revisao_vazio),
                    R.dimen.settings_summary_size, true));
            return caixa;
        }
        for (DayOfWeek dia : DayOfWeek.values()) {
            List<String> linhas = new ArrayList<>();
            for (Rotina entrada : entradas) {
                if (entrada.dias.contains(dia)) {
                    linhas.add(Minutos.texto(entrada.inicioMin) + "-"
                            + Minutos.texto(entrada.fimMin) + " " + entrada.perfil);
                }
            }
            if (linhas.isEmpty()) {
                continue;
            }
            TextView view = ui.label(Dias.texto(EnumSet.of(dia)) + " · "
                    + TextUtils.join(", ", linhas), R.dimen.settings_summary_size, true);
            view.setPadding(0, dp(2), 0, dp(2));
            caixa.addView(view);
        }
        return caixa;
    }

    /** The two quotas, the way the routines screen shows them. */
    @NonNull
    private String textoDaCota() {
        LocalDate hoje = LocalDate.now();
        List<CotaBlocos.Registro> blocos = store.cotaBlocos();
        LocalDate semana = CotaBlocos.proximoResetSemana(hoje);
        LocalDate mes = CotaBlocos.proximoResetMes(hoje);
        LocalDate reset = semana.isBefore(mes) ? semana : mes;
        String linhaBlocos = getString(R.string.rotinas_cota,
                CotaBlocos.usadosNaSemana(blocos, hoje), CotaBlocos.SEMANA,
                CotaBlocos.usadosNoMes(blocos, hoje), CotaBlocos.MES, dataCurta(reset));
        List<CotaRotinas.Registro> rotinas = store.cotaRotinas();
        LocalDate semanaR = CotaRotinas.proximoResetSemana(hoje);
        LocalDate mesR = CotaRotinas.proximoResetMes(hoje);
        LocalDate resetR = semanaR.isBefore(mesR) ? semanaR : mesR;
        return linhaBlocos + "\n" + getString(R.string.rotinas_cota_rotinas,
                CotaRotinas.usadosNaSemana(rotinas, hoje), CotaRotinas.SEMANA,
                CotaRotinas.usadosNoMes(rotinas, hoje), CotaRotinas.MES, dataCurta(resetR));
    }

    // -------------------------------------------------------------- export

    /**
     * Writes the whole settings to a file the person chooses. The file picker
     * is the permission: nothing is written before a destination is picked.
     */
    private void exportar() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.rotinas_assistente_exportar_titulo)
                .setMessage(R.string.rotinas_assistente_exportar_msg)
                .setPositiveButton(R.string.rotinas_assistente_exportar,
                        (dialogo, qual) -> exportLauncher.launch("nothing-launcher.txt"))
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void writeBackup(@Nullable Uri file) {
        if (file == null) {
            // The person chose nothing: no file is written and the review stays.
            Toast.makeText(this, R.string.rotinas_assistente_exportar_cancelado,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        try (OutputStream out = getContentResolver().openOutputStream(file)) {
            if (out == null) {
                throw new IOException("no stream");
            }
            PrefsBackup.exportTo(this, out);
            Toast.makeText(this, R.string.settings_export_done, Toast.LENGTH_SHORT).show();
        } catch (IOException e) {
            Toast.makeText(this, R.string.settings_export_failed, Toast.LENGTH_SHORT).show();
        }
    }

    // ----------------------------------------------------------- navegacao

    /** The next step: the stage after this one, or the save that goes with it. */
    private void avancar() {
        switch (etapa) {
            case BLOCKS:
                etapa = Etapa.NORMAL;
                break;
            case NORMAL:
                salvarRotina(false);
                return;
            case PAUSE:
                salvarRotina(true);
                return;
            case REVIEW:
            default:
                finish();
                return;
        }
        montarTela();
    }

    /** The previous step. */
    private void recuar() {
        switch (etapa) {
            case NORMAL:
                etapa = Etapa.BLOCKS;
                break;
            case PAUSE:
                etapa = Etapa.NORMAL;
                break;
            case REVIEW:
                etapa = Etapa.PAUSE;
                break;
            case BLOCKS:
            default:
                finish();
                return;
        }
        montarTela();
    }

    // ---------------------------------------------------------------- save

    /**
     * Saves the routine of this step into the text and through the paths the
     * rest of the app uses: the same validation, the same friction, the same
     * quota and the same draft.
     */
    private void salvarRotina(boolean pausa) {
        List<Entrada> entradas = pausa ? entradasPausa : entradasNormal;
        if (!pausa && entradas.isEmpty()) {
            mostrarErro(getString(R.string.rotinas_assistente_erro_vazia));
            return;
        }
        List<Rotina> novas = new ArrayList<>(entradas.size());
        for (Entrada entrada : entradas) {
            if (entrada.dias.isEmpty()) {
                mostrarErro(getString(R.string.rotinas_assistente_erro_dias));
                return;
            }
            String bloco = blocoEscolhido(entrada);
            if (bloco.isEmpty()) {
                mostrarErro(getString(R.string.rotinas_assistente_erro_bloco));
                return;
            }
            if (entrada.inicioMin == entrada.fimMin) {
                mostrarErro(getString(R.string.rotinas_assistente_erro_horas));
                return;
            }
            novas.add(new Rotina(entrada.dias, entrada.inicioMin, entrada.fimMin, bloco));
        }

        String base = textoBase();
        String texto = textoDaRotina(base, pausa, novas);
        boolean mudouTexto = !texto.equals(base);
        boolean mudouDatas = pausa && datasMudaram();

        if (!mudouTexto && !mudouDatas) {
            avancarParaProximaEtapa(pausa);
            return;
        }

        Agenda agenda = RotinaParser.parse(texto);
        if (!agenda.erros().isEmpty()) {
            mostrarErro(TextUtils.join("\n", agenda.erros()));
            return;
        }
        if (mudouTexto) {
            String erro = Modo.validarRotina(this, texto);
            if (erro != null) {
                mostrarErro(erro);
                return;
            }
        }
        if (pausa) {
            String erro = erroDaPausa(agenda, mudouDatas);
            if (erro != null) {
                mostrarErro(erro);
                return;
            }
        }

        if (mudouTexto && store.ligadas()) {
            // A change to the running schedule waits and asks for the phrase,
            // the same way it does anywhere else in the app.
            AtritoDialog.abrir(this, getString(R.string.rotinas_mudar_titulo),
                    getString(R.string.rotinas_mudar_msg), getString(R.string.rotinas_mudar_frase),
                    getString(R.string.rotinas_mudar_botao),
                    () -> gravar(texto, pausa, mudouTexto));
            return;
        }
        gravar(texto, pausa, mudouTexto);
    }

    /**
     * The text with the routine of this step in it. An empty pause routine in a
     * text that has no pause section changes nothing: a pause with no routine
     * of its own is the pause with nothing running, and it must not spend a
     * routine change — a wait, a phrase and one of the two weekly hits — on an
     * empty section.
     */
    @NonNull
    private String textoDaRotina(@NonNull String base, boolean pausa,
                                 @NonNull List<Rotina> novas) {
        if (pausa && novas.isEmpty() && RotinaParser.parse(base).pausa().isEmpty()) {
            return base;
        }
        return RotinaWriter.definirRotina(base, pausa ? "pausa" : "normal", novas);
    }

    /** True when the chosen pause dates are not the ones already planned. */
    private boolean datasMudaram() {
        if (pausaInicio == null || pausaFim == null) {
            return false;
        }
        Pausa atual = store.pausa();
        return !atual.existe() || !atual.inicio.equals(pausaInicio)
                || !atual.fim.equals(pausaFim);
    }

    /** The next stage after the one being saved. */
    private void avancarParaProximaEtapa(boolean pausa) {
        etapa = pausa ? Etapa.REVIEW : Etapa.PAUSE;
        montarTela();
    }

    /**
     * The text the assistant writes on: the pending change when there is one,
     * the schedule in force otherwise. It is the same text the block editor
     * writes on, so a block made in one screen is still there in the other.
     */
    @NonNull
    private String textoBase() {
        return store.textoParaEditar();
    }

    /** The block the row chose, as the text writes it. */
    @NonNull
    private String blocoEscolhido(@NonNull Entrada entrada) {
        Spinner seletor = entrada.seletorBloco;
        if (seletor == null) {
            return entrada.bloco;
        }
        Object escolhido = seletor.getSelectedItem();
        return escolhido == null ? "" : escolhido.toString();
    }

    /** The write itself, after the validation and after any friction. */
    private void gravar(@NonNull String texto, boolean pausa, boolean mudouTexto) {
        if (mudouTexto) {
            Modo.ResultadoSalvar resultado = Modo.salvarRotina(this, texto);
            if (!resultado.ok) {
                mostrarErro(resultado.erro);
                return;
            }
            Toast.makeText(this, resultado.valeAmanha
                            ? R.string.rotinas_salvo_amanha : R.string.rotinas_salvo_agora,
                    Toast.LENGTH_SHORT).show();
        }
        if (pausa && salvarDatasDaPausa() && !mudouTexto) {
            // The days of a pause are the truth right away; only the routine
            // waits for the midnight. With a routine change the other toast
            // says what is pending.
            Toast.makeText(this, getString(R.string.rotinas_assistente_pausa_salva,
                    dataCurta(pausaInicio), dataCurta(pausaFim)),
                    Toast.LENGTH_SHORT).show();
        }
        avancarParaProximaEtapa(pausa);
    }

    /**
     * The pause plan, after the routine it belongs to was accepted. The dates
     * are only written when they differ from the plan already stored.
     *
     * @return true when the days were written.
     */
    private boolean salvarDatasDaPausa() {
        if (pausaInicio == null || pausaFim == null) {
            return false;
        }
        Pausa atual = store.pausa();
        if (atual.existe() && atual.inicio.equals(pausaInicio) && atual.fim.equals(pausaFim)) {
            return false;
        }
        store.salvarPausa(atual.existe()
                ? atual.comDatas(pausaInicio, pausaFim)
                : Pausa.nova(pausaInicio, pausaFim));
        Modo.invalidarCache();
        Modo.atualizar(this, this::montarTela);
        return true;
    }

    /**
     * Why the pause cannot be planned: the rules of the pause itself, the
     * routine it would run (it must differ from the normal one) and the day
     * changes it would swallow. Null when the pause may be planned.
     *
     * <p>The routine of an active pause may still be edited — the app counts
     * those edits — but its days may not be moved: a running pause is
     * extended, never replanned.
     */
    @Nullable
    private String erroDaPausa(@NonNull Agenda agenda, boolean mudouDatas) {
        Pausa atual = store.pausa();
        if (mudouDatas) {
            if (atual.existe() && !atual.futuraEm(LocalDate.now())) {
                return getString(R.string.rotinas_assistente_pausa_ativa);
            }
            if (pausaInicio == null || pausaFim == null) {
                return getString(R.string.rotinas_assistente_pausa_sem_datas);
            }
            String erro = PausaRegras.validarCriacao(pausaInicio, pausaFim,
                    LocalDate.now(), store.anteriorFimPausa());
            if (erro != null) {
                return erro;
            }
            if (store.ajustes().temEntre(pausaInicio, pausaFim)) {
                return getString(R.string.rotinas_pausa_cobre_ajuste);
            }
        }
        if (DiferencaRotinas.iguais(agenda.normal(), agenda.pausa(), agenda.perfisMap())) {
            return getString(R.string.rotinas_assistente_pausa_igual);
        }
        return null;
    }

    // ------------------------------------------------------------- helpers

    private void mostrarErro(@NonNull String mensagem) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.rotinas_salvar_erro)
                .setMessage(mensagem)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    /** The platform's touch mark, resolved by the theme. */
    @Nullable
    private Drawable ripple() {
        TypedValue value = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true);
        return value.resourceId != 0
                ? ContextCompat.getDrawable(this, value.resourceId) : null;
    }

    private int dp(int valor) {
        return Math.round(valor * getResources().getDisplayMetrics().density);
    }
}
