package com.minimal.launcher.rotinas;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.minimal.launcher.EdgeGestureLayout;
import com.minimal.launcher.FontCombo;
import com.minimal.launcher.R;
import com.minimal.launcher.RecentsGesture;
import com.minimal.launcher.ThemeHelper;
import com.minimal.launcher.apps.AppEntry;
import com.minimal.launcher.apps.AppRepository;
import com.minimal.launcher.settings.SettingsUi;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * The editor of one block: Do Not Disturb and the app lists, with an explicit
 * save. The screen edits the draft when there is one, so a pending midnight
 * change is not silently replaced by the active text.
 *
 * <p>It never invents a truth of its own: the lists are read from the schedule
 * text and written back into that same text. Names that match no installed app
 * are carried over untouched, and safe apps are shown as always allowed.
 *
 * <p>Without a name in the intent the screen creates a block instead of editing
 * one: the person gives it a name, and the block is written into the text.
 */
public final class RotinasAppsActivity extends AppCompatActivity
        implements AppPickerAdapter.Callback {

    private static final String EXTRA_PERFIL = "minimal.launcher/ROTINAS_PERFIL";

    /** The dialog order is the enum order: less silence to more silence. */
    private static final NivelDnd[] NIVEIS = NivelDnd.values();

    @NonNull
    public static Intent intent(@NonNull Context context, @Nullable String perfil) {
        return new Intent(context, RotinasAppsActivity.class).putExtra(EXTRA_PERFIL, perfil);
    }

    private RotinasStore store;
    private SettingsUi ui;
    private String perfil = "";
    private String textoOriginal = "";
    private Agenda agendaOriginal;
    private NivelDnd dnd = NivelDnd.NAO_MEXER;
    private boolean criando;
    private EditText campoNome;

    private final List<AppPickerAdapter.Linha> linhas = new ArrayList<>();
    private final List<String> preservaLibera = new ArrayList<>();
    private final List<String> preservaEsconde = new ArrayList<>();
    private AppPickerAdapter adapter;
    private RecentsGesture recentsGesture;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        ThemeHelper.applyNightMode(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rotinas_apps);

        store = new RotinasStore(this);
        ui = new SettingsUi(this);
        perfil = getIntent().getStringExtra(EXTRA_PERFIL);
        // No name in the extra means the screen is creating a block: there is
        // nothing to edit yet, only a name to give and a behavior to choose.
        criando = perfil == null || perfil.trim().isEmpty();
        if (criando) {
            perfil = "";
        }
        textoOriginal = store.textoParaEditar();
        agendaOriginal = RotinaParser.parse(textoOriginal);
        Perfil bloco = criando
                ? new Perfil("", NivelDnd.NAO_MEXER, Collections.emptyList(),
                        Collections.emptyList())
                : agendaOriginal.perfil(perfil);
        if (bloco == null) {
            // A block that is not in the text has nothing to edit here.
            finish();
            return;
        }
        dnd = bloco.dnd;

        EdgeGestureLayout root = findViewById(R.id.root);
        ViewGroup previewHost = findViewById(R.id.preview_host);
        RecyclerView lista = findViewById(R.id.rotinas_apps_list);

        ThemeHelper.applyInsets(this, root, 26, 30, 18);
        ThemeHelper.applySystemBars(this);
        ThemeHelper.paint(this, root, false);

        campoNome = findViewById(R.id.rotinas_apps_nome);
        campoNome.setTypeface(FontCombo.getInterfaceFont(this));
        // G5: rename lives in the block editor, under the block-edit rules.
        campoNome.setVisibility(View.VISIBLE);
        if (!criando) {
            campoNome.setText(perfil);
        }

        TextView title = findViewById(R.id.rotinas_apps_title);
        title.setTypeface(FontCombo.getTitleFont(this));
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.settings_title_size));
        title.setText(criando ? getString(R.string.rotinas_bloco_novo)
                : getString(R.string.rotinas_bloco_title, perfil));

        TextView hint = findViewById(R.id.rotinas_apps_hint);
        hint.setTypeface(FontCombo.getInterfaceFont(this));
        hint.setTextColor(ThemeHelper.getHomeForegroundColor(this));
        hint.setAlpha(0.7f);
        hint.setText(getString(store.ligadas()
                ? R.string.rotinas_bloco_hint
                : R.string.rotinas_bloco_hint_agora));

        TextView salvar = findViewById(R.id.rotinas_apps_salvar);
        salvar.setTypeface(FontCombo.getInterfaceFont(this));
        salvar.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.settings_row_size));
        salvar.setOnClickListener(v -> confirmarSalvar());

        recentsGesture = new RecentsGesture(this, root, previewHost);
        recentsGesture.bind();

        lista.setLayoutManager(new LinearLayoutManager(this));
        lista.setAdapter(adapter = new AppPickerAdapter(this, new ArrayList<>(), this));

        carregar(bloco);
        montarConfig();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (recentsGesture != null) {
            recentsGesture.bind();
            recentsGesture.reset();
        }
    }

    /** Reads the block out of the text and marks every app with its state. */
    private void carregar(@NonNull Perfil bloco) {
        Set<String> seguros = AppsSeguros.pacotes(this);
        List<AppEntry> apps = AppRepository.get(this).getAllAppsForRoutines();
        List<AppPickerAdapter.Linha> novas = new ArrayList<>(apps.size());
        for (AppEntry entry : apps) {
            int estado;
            if (ListaSeguranca.seguro(entry.packageName, seguros)) {
                // Safe wins over both lists: the block may never hide or free it.
                estado = AppPickerAdapter.PROTEGIDO;
            } else if (casa(bloco.libera, entry)) {
                estado = AppPickerAdapter.LIBERA;
            } else if (casa(bloco.esconde, entry)) {
                estado = AppPickerAdapter.ESCONDE;
            } else {
                estado = AppPickerAdapter.LIVRE;
            }
            novas.add(new AppPickerAdapter.Linha(entry, estado));
        }
        linhas.clear();
        linhas.addAll(novas);
        adapter.setItems(linhas);

        // Names the text has and the installed apps do not: kept, not shown.
        preservaLibera.clear();
        preservaEsconde.clear();
        guardarNaoEncontrados(bloco.libera, apps, preservaLibera);
        guardarNaoEncontrados(bloco.esconde, apps, preservaEsconde);
    }

    /** The DND row and the quota line between the hint and the list. */
    private void montarConfig() {
        LinearLayout config = findViewById(R.id.rotinas_apps_config);
        config.removeAllViews();
        config.addView(ui.option(getString(R.string.rotinas_bloco_dnd), rotuloDnd(dnd),
                this::escolherDnd));

        TextView cota = ui.label(textoCota(), R.dimen.settings_summary_size, true);
        cota.setPadding(0, 0, 0,
                getResources().getDimensionPixelSize(R.dimen.rotinas_hint_padding));
        config.addView(cota);
    }

    private void escolherDnd() {
        String[] labels = new String[NIVEIS.length];
        for (int indice = 0; indice < NIVEIS.length; indice++) {
            labels[indice] = rotuloDnd(NIVEIS[indice]);
        }
        ui.chooseSingle(getString(R.string.rotinas_bloco_dnd), labels, dnd.ordinal(),
                indice -> {
                    dnd = NIVEIS[indice];
                    montarConfig();
                });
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

    /** The name of the block: the one being typed, new or renamed. */
    @NonNull
    private String nomeDoBloco() {
        return campoNome.getText().toString().trim();
    }

    /** What the quota allows today, or when it opens again. */
    @NonNull
    private String textoCota() {
        String nome = nomeDoBloco();
        if (!agendaOriginal.blocosUsados().contains(nome)) {
            return getString(R.string.rotinas_bloco_livre);
        }
        LocalDate hoje = LocalDate.now();
        List<CotaBlocos.Registro> registros = store.cotaBlocos();
        if (CotaBlocos.podeEditar(registros, nome, hoje)) {
            return getString(R.string.rotinas_bloco_usado,
                    CotaBlocos.usadosNaSemana(registros, hoje), CotaBlocos.SEMANA,
                    CotaBlocos.usadosNoMes(registros, hoje), CotaBlocos.MES);
        }
        return getString(R.string.rotinas_bloco_limite, proximoReset(registros, hoje));
    }

    /**
     * The first day both quotas allow another edit: the week may reset before the
     * month, or the other way around.
     */
    @NonNull
    private static LocalDate proximoReset(@NonNull List<CotaBlocos.Registro> registros,
                                          @NonNull LocalDate hoje) {
        boolean semanaCheia = CotaBlocos.usadosNaSemana(registros, hoje) >= CotaBlocos.SEMANA;
        boolean mesCheio = CotaBlocos.usadosNoMes(registros, hoje) >= CotaBlocos.MES;
        LocalDate proximo = null;
        if (semanaCheia) {
            proximo = CotaBlocos.proximoResetSemana(hoje);
        }
        if (mesCheio) {
            LocalDate resetMes = CotaBlocos.proximoResetMes(hoje);
            if (proximo == null || resetMes.isAfter(proximo)) {
                proximo = resetMes;
            }
        }
        return proximo == null ? hoje : proximo;
    }

    private static boolean casa(@NonNull List<String> nomes, @NonNull AppEntry entry) {
        for (String nome : nomes) {
            if (Modo.casa(entry, nome)) {
                return true;
            }
        }
        return false;
    }

    private static void guardarNaoEncontrados(@NonNull List<String> nomes,
                                              @NonNull List<AppEntry> apps,
                                              @NonNull List<String> destino) {
        for (String nome : nomes) {
            boolean encontrado = false;
            for (AppEntry entry : apps) {
                if (Modo.casa(entry, nome)) {
                    encontrado = true;
                    break;
                }
            }
            if (!encontrado) {
                destino.add(nome);
            }
        }
    }

    @Override
    public void onCycle(int position, @NonNull AppEntry entry, int estadoAtual) {
        adapter.setEstado(position, AppPickerAdapter.proximo(estadoAtual));
    }

    /**
     * The explicit save: confirmation first, then the final authority of
     * {@link Modo#salvarBloco}. A save with no changes just leaves.
     */
    private void confirmarSalvar() {
        String nome = nomeDoBloco();
        boolean renomeado = !criando && !nome.equals(perfil);
        if (criando || renomeado) {
            // The writer trusts this screen, so the name is checked here: a name
            // with a line break would write a line of its own, and a name the
            // text already has would rewrite that block instead of adding one.
            java.util.Set<String> existentes =
                    new java.util.HashSet<>(agendaOriginal.perfisMap().keySet());
            if (renomeado) {
                existentes.remove(perfil);
            }
            NomeBloco.Erro problema = NomeBloco.problema(
                    criando ? campoNome.getText().toString() : nome, existentes);
            if (problema != null) {
                mostrarErro(mensagemProblema(problema));
                return;
            }
            if (criando && !fazAlgo()) {
                // A block that does nothing would not parse: the text would be
                // broken by the very block the person just asked for.
                mostrarErro(getString(R.string.rotinas_bloco_vazio));
                return;
            }
        }
        String novo = textoComAsEscolhas();
        if (novo.equals(textoOriginal)) {
            finish();
            return;
        }

        LocalDate hoje = LocalDate.now();
        boolean usado = agendaOriginal.blocosUsados().contains(criando ? nome : perfil);
        if (usado && !CotaBlocos.podeEditar(store.cotaBlocos(), nome, hoje)) {
            mostrarLimite();
            return;
        }

        int mensagem = store.ligadas()
                ? R.string.rotinas_bloco_confirm_amanha
                : R.string.rotinas_bloco_confirm_agora;
        new AlertDialog.Builder(this)
                .setTitle(R.string.rotinas_bloco_confirm_titulo)
                .setMessage(mensagem)
                .setPositiveButton(R.string.action_save, (dialogo, which) -> salvar(novo, nome))
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    /** What the name is wrong about, in the words of the screen. */
    @NonNull
    private String mensagemProblema(@NonNull NomeBloco.Erro problema) {
        switch (problema) {
            case QUEBRA:
                return getString(R.string.rotinas_bloco_nome_quebra);
            case EXISTE:
                return getString(R.string.rotinas_bloco_nome_uso, nomeDoBloco());
            case VAZIO:
            default:
                return getString(R.string.rotinas_bloco_nome_vazio);
        }
    }

    /** True when the block does something: silence, or an app on one of the lists. */
    private boolean fazAlgo() {
        if (dnd != NivelDnd.NAO_MEXER) {
            return true;
        }
        for (AppPickerAdapter.Linha linha : linhas) {
            if (linha.estado == AppPickerAdapter.LIBERA
                    || linha.estado == AppPickerAdapter.ESCONDE) {
                return true;
            }
        }
        return false;
    }

    private void mostrarErro(@NonNull String mensagem) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.rotinas_salvar_erro)
                .setMessage(mensagem)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void mostrarLimite() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.rotinas_bloco_confirm_titulo)
                .setMessage(getString(R.string.rotinas_bloco_limite,
                        proximoReset(store.cotaBlocos(), LocalDate.now())))
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void salvar(@NonNull String novo, @NonNull String nome) {
        Modo.ResultadoSalvar resultado = Modo.salvarBloco(this, novo, nome);
        if (!resultado.ok) {
            // The screen checked the quota first, but the store is the final word:
            // it may have changed between the dialog and the confirmation.
            new AlertDialog.Builder(this)
                    .setTitle(R.string.rotinas_bloco_confirm_titulo)
                    .setMessage(resultado.erro)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }
        textoOriginal = novo;
        finish();
    }

    /** The text as the current choices would write it, without saving anything. */
    @NonNull
    private String textoComAsEscolhas() {
        List<String> libera = new ArrayList<>(preservaLibera);
        List<String> esconde = new ArrayList<>(preservaEsconde);
        for (AppPickerAdapter.Linha linha : linhas) {
            if (linha.estado == AppPickerAdapter.LIBERA) {
                libera.add(linha.entry.label);
            } else if (linha.estado == AppPickerAdapter.ESCONDE) {
                esconde.add(linha.entry.label);
            }
        }
        String nome = nomeDoBloco();
        // A rename moves the entries to the new name and drops the old
        // definition, under the same block-edit rules (warned when in use).
        if (!criando && !nome.equals(perfil)) {
            String base = RotinaWriter.trocarBloco(textoOriginal, perfil, nome);
            return RotinaWriter.definirBloco(
                    RotinaWriter.removerBloco(base, perfil), nome, dnd, libera, esconde);
        }
        return RotinaWriter.definirBloco(textoOriginal, nome, dnd, libera, esconde);
    }

    @Override
    public void onBackPressed() {
        if (textoComAsEscolhas().equals(textoOriginal)) {
            super.onBackPressed();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.rotinas_bloco_descartar)
                .setPositiveButton(R.string.action_discard, (dialogo, which) -> finish())
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }
}
