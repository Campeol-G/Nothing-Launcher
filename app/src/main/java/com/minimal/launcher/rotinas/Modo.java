package com.minimal.launcher.rotinas;

import android.app.AlarmManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minimal.launcher.ClockFormatter;
import com.minimal.launcher.Log;
import com.minimal.launcher.Prefs;
import com.minimal.launcher.R;
import com.minimal.launcher.apps.AppEntry;
import com.minimal.launcher.apps.AppRepository;
import com.minimal.launcher.apps.AppSearch;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Where the schedule meets the phone: it turns the names written in the text
 * into installed packages, applies what the current block asks for, and knows
 * how to put everything back.
 *
 * <p>Two things it never does: silence a phone whose Do Not Disturb access was
 * not granted, and leave a state applied that it cannot undo. Everything here
 * is best effort — the same promise the X on the recents screen makes.
 *
 * <p>All enforcement goes through {@link #reconciliar}: one pass promotes a due
 * draft, gives back what is no longer hidden, applies Do Not Disturb and
 * suspends what became hidden. Serializing the pass is what keeps two minute
 * ticks from fighting over the same suspended-app file.
 */
public final class Modo {

    /** The health of the feature, recomputed on every read: a stale warning is worse. */
    public static final class Status {
        public final boolean ligadas;
        public final boolean dndAcesso;
        public final boolean shizuku;
        public final boolean acessibilidade;
        public final boolean enforcementParcial;
        public final int suspensosPendentes;
        public final boolean rascunhoInvalido;
        public final boolean avisoDnd;
        public final boolean alarmeExato;
        /** `until 31/10` when active, `starts 02/11` when future, empty when none. */
        @NonNull
        public final String pausaLinha;
        /** `adjusted` or `swapped` when today's routine comes from a day
         * change, empty otherwise; the pause keeps precedence over both. */
        @NonNull
        public final String ajusteMarca;

        private Status(boolean ligadas, boolean dndAcesso, boolean shizuku,
                       boolean acessibilidade, int suspensosPendentes,
                       boolean rascunhoInvalido, boolean avisoDnd, boolean alarmeExato,
                       @NonNull String pausaLinha, @NonNull String ajusteMarca) {
            this.ligadas = ligadas;
            this.dndAcesso = dndAcesso;
            this.shizuku = shizuku;
            this.acessibilidade = acessibilidade;
            this.enforcementParcial = ligadas && !shizuku && !acessibilidade;
            this.suspensosPendentes = suspensosPendentes;
            this.rascunhoInvalido = rascunhoInvalido;
            this.avisoDnd = avisoDnd;
            this.alarmeExato = alarmeExato;
            this.pausaLinha = pausaLinha;
            this.ajusteMarca = ajusteMarca;
        }
    }

    /** The whole state, already resolved for this instant. */
    public static final class Permissao {
        @NonNull
        public final Estado estado;
        /** Packages the active blocks free, and the ones they hide. */
        @NonNull
        public final Set<String> liberados;
        @NonNull
        public final Set<String> escondidos;
        /** The packages that can never be hidden: exit from any block. */
        @NonNull
        public final Set<String> sempreLiberados;
        /** Written names that resolved to no app, or only to a safe package. */
        @NonNull
        public final Set<String> ignorados;
        @NonNull
        public final Status status;

        private Permissao(@NonNull Estado estado, @NonNull Set<String> liberados,
                          @NonNull Set<String> escondidos, @NonNull Set<String> sempreLiberados,
                          @NonNull Set<String> ignorados, @NonNull Status status) {
            this.estado = estado;
            this.liberados = liberados;
            this.escondidos = escondidos;
            this.sempreLiberados = sempreLiberados;
            this.ignorados = ignorados;
            this.status = status;
        }

        /** Is this app reachable while the current block is on? */
        public boolean permitido(@Nullable String pacote) {
            if (pacote == null || pacote.isEmpty()) {
                return true;
            }
            if (estado.pulado) {
                return true;
            }
            if (sempreLiberados.contains(pacote)) {
                return true;
            }
            if (escondidos.contains(pacote)) {
                return false;
            }
            return !estado.temAllowList || liberados.contains(pacote);
        }

        /** Nothing is hidden and nothing is freed: the filter can be skipped. */
        public boolean semRestricao() {
            return estado.pulado || (escondidos.isEmpty() && !estado.temAllowList);
        }
    }

    /** What a save did: whether it took, why not, and when it starts to count. */
    public static final class ResultadoSalvar {
        public final boolean ok;
        @NonNull
        public final String erro;
        public final boolean valeAmanha;
        @Nullable
        public final LocalDate vigencia;

        private ResultadoSalvar(boolean ok, @NonNull String erro, boolean valeAmanha,
                                @Nullable LocalDate vigencia) {
            this.ok = ok;
            this.erro = erro;
            this.valeAmanha = valeAmanha;
            this.vigencia = vigencia;
        }

        @NonNull
        static ResultadoSalvar erro(@NonNull String mensagem) {
            return new ResultadoSalvar(false, mensagem, false, null);
        }

        @NonNull
        static ResultadoSalvar salvoAgora() {
            return new ResultadoSalvar(true, "", false, null);
        }

        @NonNull
        static ResultadoSalvar salvoAmanha(@NonNull LocalDate dia) {
            return new ResultadoSalvar(true, "", true, dia);
        }
    }

    /** The resolved part of the state; status stays out because it changes faster. */
    private static final class Cacheado {
        @NonNull
        final Estado estado;
        @NonNull
        final Set<String> liberados;
        @NonNull
        final Set<String> escondidos;
        @NonNull
        final Set<String> sempreLiberados;
        @NonNull
        final Set<String> ignorados;

        Cacheado(@NonNull Estado estado, @NonNull Set<String> liberados,
                 @NonNull Set<String> escondidos, @NonNull Set<String> sempreLiberados,
                 @NonNull Set<String> ignorados) {
            this.estado = estado;
            this.liberados = Collections.unmodifiableSet(new LinkedHashSet<>(liberados));
            this.escondidos = Collections.unmodifiableSet(new LinkedHashSet<>(escondidos));
            this.sempreLiberados = Collections.unmodifiableSet(new LinkedHashSet<>(sempreLiberados));
            this.ignorados = Collections.unmodifiableSet(new LinkedHashSet<>(ignorados));
        }
    }

    private static final Object TRAVA = new Object();
    @Nullable
    private static String cacheChave;
    @Nullable
    private static Cacheado cache;
    private static int geracao;

    private static final Object RECONCILIA = new Object();
    private static final AtomicBoolean PENDENTE = new AtomicBoolean(false);
    /** Callbacks waiting for the pass to finish; drained by the last pass only. */
    private static final List<Runnable> DEPOIS = new ArrayList<>();
    private static final ExecutorService RECONCILIADOR =
            Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "rotinas");
                thread.setDaemon(true);
                return thread;
            });

    private Modo() {
    }

    /** The state of this instant. Cheap: recomputed only when the minute or the text changes. */
    @NonNull
    public static Permissao agora(@NonNull Context context) {
        Context app = context.getApplicationContext();
        RotinasStore store = new RotinasStore(app);
        Prefs prefs = new Prefs(app);
        boolean ligadas = prefs.isRotinasLigadas();
        LocalDateTime agora = LocalDateTime.now();
        LocalDate hoje = agora.toLocalDate();
        // The skip is the occurrence key itself: it already carries the start
        // date, so it expires with the occurrence and covers an overnight tail.
        String pulada = prefs.getRotinasSkip();
        String texto = ligadas ? store.ativa() : "";
        Pausa pausa = store.pausa();

        String chave = texto + "|" + hoje + "|" + agora.getHour() + ':' + agora.getMinute()
                + "|" + (pulada == null ? "" : pulada) + "|" + ligadas
                + "|" + pausa.inicio + "|" + pausa.fim + "|" + pausa.extensoes
                + "|" + pausa.edicoes;

        Cacheado local;
        int geracaoVista;
        synchronized (TRAVA) {
            local = cache != null && chave.equals(cacheChave) ? cache : null;
            geracaoVista = geracao;
        }
        if (local == null) {
            local = calcular(app, store, ligadas, agora, pulada, pausa);
            synchronized (TRAVA) {
                // A write may have invalidated the cache while this was being
                // computed: publishing it then would hide the new text until the
                // next minute.
                if (geracao == geracaoVista) {
                    cache = local;
                    cacheChave = chave;
                }
            }
        }

        Set<String> desejados = efetivos(local.estado, local.escondidos);
        Status status = status(app, prefs, store, desejados, pausa, hoje);
        return new Permissao(local.estado, local.liberados, local.escondidos,
                local.sempreLiberados, local.ignorados, status);
    }

    /** Names as the schedule sees them; a skipped occurrence asks for nothing. */
    @NonNull
    private static Set<String> efetivos(@NonNull Estado estado, @NonNull Set<String> escondidos) {
        return estado.pulado ? Collections.emptySet() : escondidos;
    }

    @NonNull
    private static Cacheado calcular(@NonNull Context context, @NonNull RotinasStore store,
                                     boolean ligadas, @NonNull LocalDateTime agora,
                                     @Nullable String pulada, @NonNull Pausa pausa) {
        if (!ligadas) {
            // Setup mode: the text is not even parsed, and editing it costs nothing.
            return new Cacheado(Estado.vazio(), Collections.emptySet(), Collections.emptySet(),
                    Collections.emptySet(), Collections.emptySet());
        }

        Agenda agenda = RotinaParser.parse(store.ativa());
        Estado estado = RotinaEngine.ativo(agenda, agora, pulada, pausa);
        Set<String> seguros = AppsSeguros.pacotes(context);
        Set<String> liberados = new LinkedHashSet<>();
        Set<String> escondidos = new LinkedHashSet<>();
        Set<String> ignorados = new LinkedHashSet<>();

        if (!estado.nomesLiberados.isEmpty() || !estado.nomesEscondidos.isEmpty()) {
            List<AppEntry> apps = AppRepository.get(context).getAllAppsForRoutines();
            resolver(estado.nomesLiberados, apps, seguros, liberados, ignorados, false);
            resolver(estado.nomesEscondidos, apps, seguros, escondidos, ignorados, true);
        }
        return new Cacheado(estado, liberados, escondidos, seguros, ignorados);
    }

    /**
     * Turns written names into packages. For a hidden name, a safe package is
     * discarded and the name is reported rather than silently ignored: hiding
     * the dialer was the one thing the block promised never to do.
     */
    private static void resolver(@NonNull Set<String> nomes, @NonNull List<AppEntry> apps,
                                 @NonNull Set<String> seguros, @NonNull Set<String> destino,
                                 @NonNull Set<String> ignorados, boolean escondendo) {
        for (String nome : nomes) {
            boolean achouFora = false;
            for (AppEntry entry : apps) {
                if (!casa(entry, nome)) {
                    continue;
                }
                if (escondendo && ListaSeguranca.seguro(entry.packageName, seguros)) {
                    continue;
                }
                achouFora = true;
                destino.add(entry.packageName);
            }
            if (!achouFora) {
                ignorados.add(nome);
            }
        }
    }

    @NonNull
    private static Status status(@NonNull Context context, @NonNull Prefs prefs,
                                 @NonNull RotinasStore store, @NonNull Set<String> escondidos,
                                 @NonNull Pausa pausa, @NonNull LocalDate hoje) {
        boolean ligadas = prefs.isRotinasLigadas();
        boolean shizuku = ShizukuModo.disponivel();
        List<SuspensosRegistro> registros = Suspensos.ler(context);
        int pendentes = 0;
        for (SuspensosRegistro registro : registros) {
            // With Shizuku, a record that is still hidden is doing its job; without
            // it, every record is an app this launcher cannot free.
            if (!shizuku || !escondidos.contains(registro.pacote)) {
                pendentes++;
            }
        }
        return new Status(ligadas, ModoDnd.concedido(context), shizuku,
                ServicoBloqueio.ativo(context), pendentes,
                store.rascunhoFalhou(), prefs.isRotinasAvisoDnd(), alarmeExato(context),
                linhaPausa(pausa, hoje),
                marcaAjuste(ligadas, pausa, store.ajustes(), hoje));
    }

    /** Where today's routine comes from: a day change, or nothing special. */
    @NonNull
    static String marcaAjuste(boolean ligadas, @NonNull Pausa pausa,
                              @NonNull Ajustes ajustes, @NonNull LocalDate hoje) {
        if (!ligadas || pausa.ativaEm(hoje)) {
            return "";
        }
        if (ajustes.ajustePara(hoje) != null) {
            return "adjusted";
        }
        if (ajustes.trocaPara(hoje) != null
                || ajustes.trocaPara(hoje.minusDays(1)) != null) {
            return "swapped";
        }
        return "";
    }

    /** What the home and the routines screen show about the pause, if any. */
    @NonNull
    private static String linhaPausa(@NonNull Pausa pausa, @NonNull LocalDate hoje) {
        if (!pausa.existe()) {
            return "";
        }
        if (pausa.ativaEm(hoje)) {
            return "until " + diaMes(pausa.fim);
        }
        if (pausa.futuraEm(hoje)) {
            return "starts " + diaMes(pausa.inicio);
        }
        return "";
    }

    @NonNull
    private static String diaMes(@NonNull LocalDate data) {
        return String.format(Locale.ROOT, "%02d/%02d", data.getDayOfMonth(), data.getMonthValue());
    }

    /** Whether the system will honor an exact boundary, or only an approximate one. */
    private static boolean alarmeExato(@NonNull Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return true;
        }
        AlarmManager alarmes = context.getSystemService(AlarmManager.class);
        return alarmes != null && alarmes.canScheduleExactAlarms();
    }

    /** Drops the resolved cache; the next read sees package and text changes. */
    public static void invalidarCache() {
        synchronized (TRAVA) {
            cache = null;
            cacheChave = null;
            geracao++;
        }
    }

    /**
     * Asks for a reconciliation on the background thread. Repeated requests are
     * coalesced: a burst of minute ticks and activity resumes becomes one pass.
     */
    public static void atualizar(@NonNull Context context) {
        atualizar(context, null);
    }

    /**
     * Same pass, then the callback on the main thread. The callback waits for
     * the last pass: a screen that reads the status right after asking (the
     * routines screen after turning off) would otherwise show the apps as
     * still suspended until the next resume.
     */
    public static void atualizar(@NonNull Context context, @Nullable Runnable depois) {
        Context app = context.getApplicationContext();
        if (depois != null) {
            synchronized (DEPOIS) {
                DEPOIS.add(depois);
            }
        }
        if (!PENDENTE.compareAndSet(false, true)) {
            return;
        }
        RECONCILIADOR.execute(() -> {
            // Cleared before the pass, not after: a request that arrives while this
            // one is running must schedule another, or the last change is lost.
            PENDENTE.set(false);
            try {
                reconciliar(app);
            } catch (RuntimeException falhou) {
                Log.modo("reconciliação falhou: " + falhou);
            }
            // A pass queued while this one ran reads fresher state: let it drain
            // the callbacks instead of showing this pass's older answer.
            if (PENDENTE.get()) {
                return;
            }
            List<Runnable> prontos;
            synchronized (DEPOIS) {
                if (DEPOIS.isEmpty()) {
                    return;
                }
                prontos = new ArrayList<>(DEPOIS);
                DEPOIS.clear();
            }
            new Handler(Looper.getMainLooper()).post(() -> {
                for (Runnable tarefa : prontos) {
                    try {
                        tarefa.run();
                    } catch (RuntimeException falhou) {
                        Log.modo("atualização da tela falhou: " + falhou);
                    }
                }
            });
        });
    }

    /**
     * One enforcement pass, synchronous for receivers and for the background
     * thread. The order matters: a due draft becomes active before anything is
     * resolved, giving back comes before taking, and a failed give-back stops
     * new suspensions.
     */
    public static void reconciliar(@NonNull Context context) {
        Context app = context.getApplicationContext();
        synchronized (RECONCILIA) {
            RotinasStore store = new RotinasStore(app);
            Prefs prefs = new Prefs(app);
            promoverRascunho(app, store, prefs);

            Pausa pausa = store.pausa();
            if (pausa.existe() && pausa.fim.isBefore(LocalDate.now())) {
                // An ended pause is dead weight; clearing also banks the
                // cooldown date for the next one.
                store.limparPausa();
            }

            Ajustes ajustes = store.ajustes();
            Ajustes vivos = ajustes.semExpirados(LocalDate.now());
            if (vivos.todosAjustes().size() != ajustes.todosAjustes().size()
                    || vivos.todasTrocas().size() != ajustes.todasTrocas().size()) {
                store.setAjustes(vivos);
            }

            Permissao permissao = agora(app);
            boolean devolveuTudo = devolverSuspensoes(app, permissao);
            aplicarDnd(app, prefs, permissao);
            if (devolveuTudo && ShizukuModo.disponivel()) {
                suspenderNovos(app, permissao);
            }
            AlarmeRotinas.agendar(app);
        }
    }

    // ------------------------------------------------------------ draft

    private static void promoverRascunho(@NonNull Context context, @NonNull RotinasStore store,
                                         @NonNull Prefs prefs) {
        if (!Rascunho.vencido(prefs.isRotinasLigadas(), store.temRascunho(),
                store.rascunhoEm(), System.currentTimeMillis(), store.rascunhoFalhou())) {
            return;
        }
        long venceEm = store.rascunhoEm();
        String texto = prefs.getRotinasRascunho();
        Agenda agenda = RotinaParser.parse(texto);
        if (!agenda.erros().isEmpty()) {
            // Keep both: the active one still runs, and the person can fix the draft.
            // A failed draft is never retried by itself, or the same error would
            // appear every minute without saying what is wrong.
            if (!store.rascunhoFalhou()) {
                store.setRascunhoFalhou(true);
                Notificacoes.falhou(context);
            }
            Log.modo("rascunho inválido não promovido: " + String.join(" | ", agenda.erros()));
            return;
        }
        if (store.pausa().existe() && DiferencaRotinas.iguais(
                agenda.normal(), agenda.pausa(), agenda.perfisMap())) {
            // Promoting this would erase the difference the pause stands on.
            if (!store.rascunhoFalhou()) {
                store.setRascunhoFalhou(true);
                Notificacoes.falhou(context);
            }
            Log.modo("rascunho iguala as rotinas com pausa: não promovido");
            return;
        }
        store.salvarNoAtivo(texto);
        prefs.setRotinasSkip("");
        invalidarCache();
        Notificacoes.aplicado(context, ClockFormatter.dateNumeric(context,
                venceEm > 0L ? venceEm : System.currentTimeMillis()));
        Log.modo("rascunho promovido");
    }

    // -------------------------------------------------------- suspensions

    /**
     * Releases every recorded app the current block does not hide. A record whose
     * app is gone, or that a reboot already unsuspended, is just dropped: calling
     * the system for it would only fail.
     */
    private static boolean devolverSuspensoes(@NonNull Context context,
                                              @NonNull Permissao permissao) {
        List<SuspensosRegistro> registros = Suspensos.ler(context);
        if (registros.isEmpty()) {
            return true;
        }
        Set<String> desejados = efetivos(permissao.estado, permissao.escondidos);
        PackageManager pacotes = context.getPackageManager();
        List<String> soltar = new ArrayList<>();
        for (SuspensosRegistro registro : registros) {
            if (desejados.contains(registro.pacote)) {
                continue;
            }
            ApplicationInfo info = null;
            try {
                info = pacotes.getApplicationInfo(registro.pacote, 0);
            } catch (PackageManager.NameNotFoundException desinstalado) {
                // The app is gone: the record is the only thing left.
            }
            if (info == null || (info.flags & ApplicationInfo.FLAG_SUSPENDED) == 0) {
                // A reboot can clear `pm suspend` while the record survives.
                Suspensos.remover(context, registro.pacote);
                continue;
            }
            soltar.add(registro.pacote);
        }

        if (soltar.isEmpty()) {
            return true;
        }
        if (!ShizukuModo.disponivel()) {
            // Keep the records: they are the only way back once Shizuku returns.
            return false;
        }
        ShizukuModo shizuku = new ShizukuModo(context.getPackageName());
        boolean todos = true;
        for (String pacote : soltar) {
            if (shizuku.unsuspender(Collections.singletonList(pacote))) {
                Suspensos.remover(context, pacote);
            } else {
                todos = false;
            }
        }
        return todos;
    }

    /** Suspends the newly hidden apps, recording each one before touching it. */
    private static void suspenderNovos(@NonNull Context context, @NonNull Permissao permissao) {
        Set<String> desejados = efetivos(permissao.estado, permissao.escondidos);
        if (desejados.isEmpty()) {
            return;
        }
        Set<String> pendentes = new HashSet<>();
        for (SuspensosRegistro registro : Suspensos.ler(context)) {
            pendentes.add(registro.pacote);
        }
        PackageManager pacotes = context.getPackageManager();
        ShizukuModo shizuku = new ShizukuModo(context.getPackageName());
        for (String pacote : desejados) {
            if (pacote.equals(context.getPackageName())) {
                continue;
            }
            boolean realmente = estaSuspenso(pacotes, pacote);
            if (pendentes.contains(pacote)) {
                if (realmente) {
                    continue;
                }
                // The record survived a reboot that cleared the suspension.
                Suspensos.remover(context, pacote);
            } else if (realmente) {
                // Somebody else suspended it: it is not ours to release later.
                continue;
            }

            // Write before the system call: if the process dies in between, the
            // record is what allows the app to be freed.
            Suspensos.adicionar(context, pacote, System.currentTimeMillis());
            if (!shizuku.suspender(Collections.singletonList(pacote))) {
                Suspensos.remover(context, pacote);
                Log.modo("suspensão falhou e foi desfeita no registro: " + pacote);
            }
        }
    }

    private static boolean estaSuspenso(@NonNull PackageManager pacotes, @NonNull String pacote) {
        try {
            ApplicationInfo info = pacotes.getApplicationInfo(pacote, 0);
            return info != null && (info.flags & ApplicationInfo.FLAG_SUSPENDED) != 0;
        } catch (PackageManager.NameNotFoundException desinstalado) {
            return false;
        }
    }

    // --------------------------------------------------------------- DND

    private static void aplicarDnd(@NonNull Context context, @NonNull Prefs prefs,
                                   @NonNull Permissao permissao) {
        int desejado = permissao.estado.pulado
                ? 0 : ModoDnd.filtroDe(permissao.estado.dnd);
        ModoEstado estado = ModoEstado.ler(context);
        boolean mesmoBoot = estado.bootId == 0 || estado.bootId == ModoEstado.bootIdAtual(context);
        DndPlano plano = DndPlano.decidir(desejado, ModoDnd.atual(context), estado.aplicado,
                estado.anterior, permissao.status.dndAcesso, mesmoBoot);

        switch (plano.acao) {
            case APLICAR:
                // The record goes to disk before the system call, never after: a
                // record written late is one that can be lost with the process, and
                // the phone would stay quiet with nobody left to undo it.
                ModoEstado.gravar(context, plano.aplicado, plano.anterior);
                if (ModoDnd.aplicarFiltro(context, plano.filtro)) {
                    Log.modo("aplicado " + plano.filtro + " (antes era " + plano.anterior + ")");
                } else {
                    // Keep the record: the block still tries again, and the exit path
                    // must know there is something to restore once access returns.
                    prefs.setRotinasAvisoDnd(true);
                }
                if (plano.avisar) {
                    prefs.setRotinasAvisoDnd(true);
                }
                break;
            case GRAVAR:
                // The system already shows the block's level: only remember it, so
                // the end of the block restores whatever was there before.
                ModoEstado.gravar(context, plano.aplicado, plano.anterior);
                break;
            case RESTAURAR:
                if (ModoDnd.aplicarFiltro(context, plano.filtro)) {
                    ModoEstado.limpar(context);
                    prefs.setRotinasAvisoDnd(false);
                }
                // On failure the record stays: the access may come back, and until
                // then the phone must still know what it owes.
                break;
            case LIMPAR:
                ModoEstado.limpar(context);
                if (plano.avisar) {
                    prefs.setRotinasAvisoDnd(true);
                }
                break;
            case NADA:
            default:
                break;
        }
    }

    // ------------------------------------------------------------ writes

    /**
     * Saves a block edit. The block itself is behavior only; with routines on,
     * the text goes to the draft and takes over at midnight. Only a block used by
     * a routine consumes the edit quota.
     */
    @NonNull
    public static ResultadoSalvar salvarBloco(@NonNull Context context, @NonNull String texto,
                                              @NonNull String bloco) {
        Agenda agenda = RotinaParser.parse(texto);
        if (!agenda.erros().isEmpty()) {
            return ResultadoSalvar.erro(String.join("\n", agenda.erros()));
        }
        if (bloco.trim().isEmpty() || agenda.perfil(bloco) == null) {
            return ResultadoSalvar.erro("block '" + bloco + "' does not exist");
        }

        RotinasStore store = new RotinasStore(context);
        Prefs prefs = new Prefs(context);
        LocalDateTime agora = LocalDateTime.now();
        LocalDate hoje = agora.toLocalDate();
        List<CotaBlocos.Registro> registros = store.cotaBlocos();
        ChecagemRotina checagem = checarBloco(agenda, prefs.isRotinasLigadas(),
                store.pausa(), bloco, registros, hoje);
        if (checagem.erro != null) {
            return ResultadoSalvar.erro(checagem.erro);
        }
        if (!prefs.isRotinasLigadas()) {
            store.salvarNoAtivo(texto);
            invalidarCache();
            atualizar(context);
            return ResultadoSalvar.salvoAgora();
        }

        boolean usado = agenda.blocosUsados().contains(bloco);
        store.salvarRascunho(texto, Rascunho.meiaNoiteDepois(agora));
        if (usado) {
            store.setCotaBlocos(CotaBlocos.registrar(registros, bloco, hoje,
                    System.currentTimeMillis()));
        }
        invalidarCache();
        atualizar(context);
        return ResultadoSalvar.salvoAmanha(hoje.plusDays(1));
    }

    /**
     * Saves the whole routine text. A routine change is heavier than a block
     * edit by design: with routines on it waits for 60 seconds and the phrase
     * behind it, spends one of the two weekly hits, and takes over at
     * midnight.
     */
    @NonNull
    public static ResultadoSalvar salvarRotina(@NonNull Context context, @NonNull String texto) {
        Agenda agenda = RotinaParser.parse(texto);
        if (!agenda.erros().isEmpty()) {
            return ResultadoSalvar.erro(String.join("\n", agenda.erros()));
        }

        RotinasStore store = new RotinasStore(context);
        Prefs prefs = new Prefs(context);
        Pausa pausa = store.pausa();
        LocalDate hoje = LocalDate.now();
        ChecagemRotina checagem = checarRotina(agenda,
                RotinaParser.parse(store.ativa()), prefs.isRotinasLigadas(),
                pausa, store.cotaRotinas(), hoje);
        if (checagem.erro != null) {
            return ResultadoSalvar.erro(checagem.erro);
        }
        if (!prefs.isRotinasLigadas()) {
            store.salvarNoAtivo(texto);
            invalidarCache();
            atualizar(context);
            return ResultadoSalvar.salvoAgora();
        }

        if (checagem.orcamento) {
            store.salvarPausa(pausa.comEdicao());
        }
        store.setCotaRotinas(CotaRotinas.registrar(store.cotaRotinas(), hoje,
                System.currentTimeMillis()));
        LocalDateTime agora = LocalDateTime.now();
        store.salvarRascunho(texto, Rascunho.meiaNoiteDepois(agora));
        invalidarCache();
        atualizar(context);
        return ResultadoSalvar.salvoAmanha(agora.toLocalDate().plusDays(1));
    }

    /** What a routine-text save may do, decided before anything is written. */
    public static final class ChecagemRotina {
        /** Null when the save may go ahead, else the English reason. */
        @Nullable
        public final String erro;
        /** True when the save also spends one of the two active-pause edits. */
        public final boolean orcamento;

        private ChecagemRotina(@Nullable String erro, boolean orcamento) {
            this.erro = erro;
            this.orcamento = orcamento;
        }
    }

    /**
     * Validates the whole routine text without writing anything: the screen
     * runs this before opening the wait-and-phrase dialog, and the save runs it
     * again on confirmation. Null means it may go ahead.
     */
    @Nullable
    public static String validarRotina(@NonNull Context context, @NonNull String texto) {
        Agenda agenda = RotinaParser.parse(texto);
        if (!agenda.erros().isEmpty()) {
            return String.join("\n", agenda.erros());
        }
        RotinasStore store = new RotinasStore(context);
        Prefs prefs = new Prefs(context);
        ChecagemRotina checagem = checarRotina(agenda,
                RotinaParser.parse(store.ativa()), prefs.isRotinasLigadas(),
                store.pausa(), store.cotaRotinas(), LocalDate.now());
        return checagem.erro;
    }

    // ---------------------------------------------------------- adjustments

    /**
     * Validates a day adjustment without writing anything: bounds plus the
     * shared routine quota, so a refusal never costs the wait. The screen runs
     * this before the wait-and-phrase dialog, and the save runs it again on
     * confirmation.
     */
    @Nullable
    public static String validarAjuste(@NonNull Context context,
                                       @NonNull LocalDate data,
                                       @NonNull List<Ajustes.Entrada> entradas) {
        RotinasStore store = new RotinasStore(context);
        return checarAjuste(data, entradas, new Prefs(context).isRotinasLigadas(),
                store.pausa(), store.ajustes(), store.cotaRotinas(),
                LocalDate.now()).erro;
    }

    /** Same validation for a day swap. */
    @Nullable
    public static String validarTroca(@NonNull Context context,
                                      @NonNull LocalDate a, @NonNull LocalDate b) {
        RotinasStore store = new RotinasStore(context);
        LocalDate hoje = LocalDate.now();
        Pausa pausa = store.pausa();
        Ajustes ajustes = store.ajustes();
        Agenda agenda = store.agendaAtiva();
        // The live view knows whether a day has anything to move; the pure
        // path below only sees the bounds.
        boolean temA = !RotinaEngine.visaoDoDia(agenda, a, pausa, ajustes).isEmpty();
        boolean temB = !RotinaEngine.visaoDoDia(agenda, b, pausa, ajustes).isEmpty();
        return checarTroca(a, b, new Prefs(context).isRotinasLigadas(), pausa, ajustes,
                store.cotaRotinas(), hoje, temA, temB).erro;
    }

    /** The day-change decision: bounds plus the shared routine quota. */
    @NonNull
    static ChecagemRotina checarAjuste(@NonNull LocalDate data,
                                       @NonNull List<Ajustes.Entrada> entradas,
                                       boolean ligadas, @NonNull Pausa pausa,
                                       @NonNull Ajustes atuais,
                                       @NonNull List<CotaRotinas.Registro> cota,
                                       @NonNull LocalDate hoje) {
        if (!ligadas) {
            return new ChecagemRotina("Turn routines on to adjust a day.", false);
        }
        String limites = Ajustes.validarAjuste(data, entradas, hoje, pausa, atuais);
        if (limites != null) {
            return new ChecagemRotina(limites, false);
        }
        if (!CotaRotinas.podeEditar(cota, hoje)) {
            return new ChecagemRotina(mensagemCotaRotinas(cota, hoje), false);
        }
        return new ChecagemRotina(null, false);
    }

    /** Same decision for a day swap. */
    @NonNull
    static ChecagemRotina checarTroca(@NonNull LocalDate a, @NonNull LocalDate b,
                                      boolean ligadas, @NonNull Pausa pausa,
                                      @NonNull Ajustes atuais,
                                      @NonNull List<CotaRotinas.Registro> cota,
                                      @NonNull LocalDate hoje) {
        // Without the live day view there is no way to know whether a day is
        // empty, so this path only weighs the bounds and the quota.
        return checarTroca(a, b, ligadas, pausa, atuais, cota, hoje, true, true);
    }

    /** Same decision, with the live day views already counted. */
    @NonNull
    static ChecagemRotina checarTroca(@NonNull LocalDate a, @NonNull LocalDate b,
                                      boolean ligadas, @NonNull Pausa pausa,
                                      @NonNull Ajustes atuais,
                                      @NonNull List<CotaRotinas.Registro> cota,
                                      @NonNull LocalDate hoje,
                                      boolean temEntradasA, boolean temEntradasB) {
        if (!ligadas) {
            return new ChecagemRotina("Turn routines on to swap days.", false);
        }
        String limites = Ajustes.validarTrocaComVisao(a, b, hoje, pausa, atuais,
                temEntradasA, temEntradasB);
        if (limites != null) {
            return new ChecagemRotina(limites, false);
        }
        if (!CotaRotinas.podeEditar(cota, hoje)) {
            return new ChecagemRotina(mensagemCotaRotinas(cota, hoje), false);
        }
        return new ChecagemRotina(null, false);
    }

    /**
     * Saves a day adjustment: same wait, phrase and quota as a routine change,
     * but it applies at once and never touches the draft.
     */
    @NonNull
    public static ResultadoSalvar salvarAjuste(@NonNull Context context,
                                               @NonNull LocalDate data,
                                               @NonNull List<Ajustes.Entrada> entradas) {
        String erro = validarAjuste(context, data, entradas);
        if (erro != null) {
            return ResultadoSalvar.erro(erro);
        }
        RotinasStore store = new RotinasStore(context);
        LocalDate hoje = LocalDate.now();
        store.setCotaRotinas(CotaRotinas.registrar(store.cotaRotinas(), hoje,
                System.currentTimeMillis()));
        store.setAjustes(store.ajustes().comAjuste(data, entradas));
        invalidarCache();
        atualizar(context);
        return ResultadoSalvar.salvoAgora();
    }

    /** Same immediate save for a day swap. */
    @NonNull
    public static ResultadoSalvar salvarTroca(@NonNull Context context,
                                              @NonNull LocalDate a,
                                              @NonNull LocalDate b) {
        String erro = validarTroca(context, a, b);
        if (erro != null) {
            return ResultadoSalvar.erro(erro);
        }
        RotinasStore store = new RotinasStore(context);
        LocalDate hoje = LocalDate.now();
        store.setCotaRotinas(CotaRotinas.registrar(store.cotaRotinas(), hoje,
                System.currentTimeMillis()));
        store.setAjustes(store.ajustes().comTroca(a, b));
        invalidarCache();
        atualizar(context);
        return ResultadoSalvar.salvoAgora();
    }

    /**
     * Removes the adjustment or swap touching the date. Taking a day back is
     * cheap on purpose: creating it already cost the wait, the phrase and the
     * quota, and it would expire on its own anyway.
     */
    public static void removerAjuste(@NonNull Context context,
                                     @NonNull LocalDate data) {
        RotinasStore store = new RotinasStore(context);
        Ajustes sem = store.ajustes().semData(data);
        Ajustes antes = store.ajustes();
        if (sem.todosAjustes().size() == antes.todosAjustes().size()
                && sem.todasTrocas().size() == antes.todasTrocas().size()) {
            return;
        }
        store.setAjustes(sem);
        invalidarCache();
        atualizar(context);
    }

    /** The block-change decision: parse already passed, nothing is written. */
    @NonNull
    static ChecagemRotina checarBloco(@NonNull Agenda nova, boolean ligadas,
                                      @NonNull Pausa pausa, @NonNull String bloco,
                                      @NonNull List<CotaBlocos.Registro> registros,
                                      @NonNull LocalDate hoje) {
        // Off is assembly mode: the pause routine may still say what the
        // normal one says, the same way a whole routine save accepts it.
        if (!ligadas) {
            return new ChecagemRotina(null, false);
        }
        if (pausa.existe() && DiferencaRotinas.iguais(
                nova.normal(), nova.pausa(), nova.perfisMap())) {
            return new ChecagemRotina(
                    "Pause routine must differ from the normal one", false);
        }
        if (pausa.ativaEm(hoje) && usaBloco(nova.pausa(), bloco)) {
            return new ChecagemRotina("Block is used by the active pause", false);
        }
        if (nova.blocosUsados().contains(bloco)
                && !CotaBlocos.podeEditar(registros, bloco, hoje)) {
            return new ChecagemRotina(mensagemCota(registros, hoje), false);
        }
        return new ChecagemRotina(null, false);
    }

    /** The routine-change decision: parse already passed, nothing is written. */
    @NonNull
    static ChecagemRotina checarRotina(@NonNull Agenda nova, @NonNull Agenda ativa,
                                       boolean ligadas, @NonNull Pausa pausa,
                                       @NonNull List<CotaRotinas.Registro> cota,
                                       @NonNull LocalDate hoje) {
        if (!ligadas) {
            return new ChecagemRotina(null, false);
        }
        if (pausa.existe() && DiferencaRotinas.iguais(
                nova.normal(), nova.pausa(), nova.perfisMap())) {
            return new ChecagemRotina(
                    "Pause routine must differ from the normal one", false);
        }
        boolean orcamento = pausa.ativaEm(hoje) && pausaMudou(ativa, nova);
        // The quota speaks first: its message says the day the count opens
        // again, while the pause budget has no date to offer.
        if (!CotaRotinas.podeEditar(cota, hoje)) {
            return new ChecagemRotina(mensagemCotaRotinas(cota, hoje), false);
        }
        if (orcamento && !PausaRegras.podeEditarAtiva(pausa)) {
            return new ChecagemRotina(
                    "Pause routine can be edited twice at most", false);
        }
        return new ChecagemRotina(null, orcamento);
    }

    /** Any entry of the list points at this block. */
    private static boolean usaBloco(@NonNull List<Rotina> entradas, @NonNull String bloco) {
        for (Rotina entrada : entradas) {
            if (entrada.perfil.equals(bloco)) {
                return true;
            }
        }
        return false;
    }

    private static boolean pausaMudou(@NonNull RotinasStore store, @NonNull Agenda nova) {
        return pausaMudou(RotinaParser.parse(store.ativa()), nova);
    }

    /**
     * Did the save touch the pause side: its entries, or the rules of a block
     * it uses. Touching anything else (the normal routine, an unused block) is
     * not a pause edit.
     */
    static boolean pausaMudou(@NonNull Agenda antiga, @NonNull Agenda nova) {
        if (!mesmasEntradas(antiga.pausa(), nova.pausa())) {
            return true;
        }
        Set<String> blocos = new LinkedHashSet<>();
        for (Rotina entrada : antiga.pausa()) {
            blocos.add(entrada.perfil);
        }
        for (Rotina entrada : nova.pausa()) {
            blocos.add(entrada.perfil);
        }
        for (String bloco : blocos) {
            if (!assinatura(antiga.perfil(bloco)).equals(assinatura(nova.perfil(bloco)))) {
                return true;
            }
        }
        return false;
    }

    private static boolean mesmasEntradas(@NonNull List<Rotina> antes,
                                          @NonNull List<Rotina> depois) {
        if (antes.size() != depois.size()) {
            return false;
        }
        for (int i = 0; i < antes.size(); i++) {
            Rotina a = antes.get(i);
            Rotina b = depois.get(i);
            if (!a.dias.equals(b.dias) || a.inicioMin != b.inicioMin
                    || a.fimMin != b.fimMin || !a.perfil.equals(b.perfil)) {
                return false;
            }
        }
        return true;
    }

    @NonNull
    private static String assinatura(@Nullable Perfil perfil) {
        return perfil == null ? "" : perfil.assinatura();
    }

    @NonNull
    private static String mensagemCota(@NonNull List<CotaBlocos.Registro> registros,
                                       @NonNull LocalDate hoje) {
        StringBuilder mensagem = new StringBuilder("Block edit limit reached");
        if (CotaBlocos.usadosNaSemana(registros, hoje) >= CotaBlocos.SEMANA) {
            mensagem.append("; the week resets on ")
                    .append(CotaBlocos.proximoResetSemana(hoje));
        }
        if (CotaBlocos.usadosNoMes(registros, hoje) >= CotaBlocos.MES) {
            mensagem.append("; the month resets on ")
                    .append(CotaBlocos.proximoResetMes(hoje));
        }
        return mensagem.toString();
    }

    @NonNull
    private static String mensagemCotaRotinas(@NonNull List<CotaRotinas.Registro> registros,
                                              @NonNull LocalDate hoje) {
        StringBuilder mensagem = new StringBuilder("Routine edit limit reached");
        if (CotaRotinas.usadosNaSemana(registros, hoje) >= CotaRotinas.SEMANA) {
            mensagem.append("; the week resets on ")
                    .append(CotaRotinas.proximoResetSemana(hoje));
        }
        if (CotaRotinas.usadosNoMes(registros, hoje) >= CotaRotinas.MES) {
            mensagem.append("; the month resets on ")
                    .append(CotaRotinas.proximoResetMes(hoje));
        }
        return mensagem.toString();
    }

    /**
     * Turns routines on or off. Off is setup mode: a valid pending draft takes
     * over at once, the skip disappears, and everything applied comes back.
     */
    public static boolean definirLigadas(@NonNull Context context, boolean ligadas) {
        return definirLigadas(context, ligadas, null);
    }

    /**
     * Same switch, then the callback on the main thread once the release or
     * reapply finished. Without it the caller reads the status before the
     * background pass ends and shows a stale pending count.
     */
    public static boolean definirLigadas(@NonNull Context context, boolean ligadas,
                                         @Nullable Runnable depois) {
        RotinasStore store = new RotinasStore(context);
        Prefs prefs = new Prefs(context);

        if (!ligadas) {
            if (store.temRascunho()) {
                String rascunho = prefs.getRotinasRascunho();
                if (RotinaParser.parse(rascunho).erros().isEmpty()) {
                    store.salvarNoAtivo(rascunho);
                } else {
                    store.setRascunhoFalhou(true);
                }
            }
            store.setLigadas(false);
            store.setSkip("");
            store.setAvisoDnd(false);
            invalidarCache();
            atualizar(context, depois);
            return true;
        }

        if (!RotinaParser.parse(store.ativa()).erros().isEmpty()) {
            return false;
        }
        store.setLigadas(true);
        promoverRascunho(context, store, prefs);
        Ajustes ajustes = store.ajustes();
        Ajustes validos = ajustes.semInvalidos(LocalDate.now(), store.pausa());
        if (validos.todosAjustes().size() != ajustes.todosAjustes().size()
                || validos.todasTrocas().size() != ajustes.todasTrocas().size()) {
            store.setAjustes(validos);
            Toast.makeText(context, R.string.rotinas_ajustes_descartados,
                    Toast.LENGTH_LONG).show();
        }
        invalidarCache();
        atualizar(context, depois);
        return true;
    }

    /**
     * Skips only the combination that is on. When another block starts, the new
     * combination applies normally: this is a door out of now, not a holiday.
     */
    public static boolean pular(@NonNull Context context) {
        Permissao permissao = agora(context);
        if (!permissao.estado.ativo()) {
            return false;
        }
        new RotinasStore(context).setSkip(permissao.estado.chave);
        invalidarCache();
        atualizar(context);
        return true;
    }

    public static void limparAviso(@NonNull Context context) {
        new Prefs(context).setRotinasAvisoDnd(false);
    }

    /**
     * Does this written name mean this app? The exact label wins, but the package
     * and a piece of either one also count: `instagram`, `Instagram` and
     * `com.instagram.android` all find the same app, which is what someone typing
     * by hand expects.
     */
    public static boolean casa(@NonNull AppEntry entry, @NonNull String termo) {
        String normalizado = AppSearch.normalize(termo);
        if (normalizado.isEmpty()) {
            return false;
        }
        String pacote = entry.packageName.toLowerCase(Locale.ROOT);
        return entry.normalizedLabel.equals(normalizado)
                || pacote.equals(normalizado)
                || pacote.contains(normalizado)
                || entry.normalizedLabel.contains(normalizado);
    }
}
