package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The rule: given the agenda and the time, what is on. Pure, like the search
 * ranking and the side-drag policy — a mistake here would show up as "the mode
 * did not turn on" with nothing in the log to explain it.
 */
public final class RotinaEngine {

    private RotinaEngine() {
    }

    /**
     * @param chavePulada the combination skipped for this occurrence, or null.
     *                    Skipping only stops what is applied; the schedule stays
     *                    untouched.
     */
    @NonNull
    public static Estado ativo(@NonNull Agenda agenda, @NonNull LocalDateTime agora,
                               @Nullable String chavePulada) {
        return ativo(agenda, agora, chavePulada, Pausa.nenhuma());
    }

    /**
     * The effective routine for the date: while a pause covers it, the pause
     * routine runs instead of the normal one. The skip stays on top of either.
     */
    @NonNull
    public static Estado ativo(@NonNull Agenda agenda, @NonNull LocalDateTime agora,
                               @Nullable String chavePulada, @NonNull Pausa pausa) {
        return ativo(agenda, agora, chavePulada, pausa, Ajustes.vazio());
    }

    /**
     * The effective routine for the date with adjustments: off is the caller's
     * job (it wins over everything); here a pause beats an adjustment or swap,
     * which beat the normal routine, and the skip stays on top of all of them.
     */
    @NonNull
    public static Estado ativo(@NonNull Agenda agenda, @NonNull LocalDateTime agora,
                               @Nullable String chavePulada, @NonNull Pausa pausa,
                               @NonNull Ajustes ajustes) {
        Fontes fontes = fontesEfetivas(agenda, agora.toLocalDate(), pausa, ajustes);
        Estado semFronteira = ativo(fontes.entradas, fontes.perfis, agora, chavePulada);
        // The entry scan above only sees this date's weekdays, so a swap would
        // also match next week's same weekdays: recompute the boundary through
        // the one-shot path, which knows the swap is a single date, not a week.
        LocalDateTime quando = proximaFronteira(agenda, agora, null, pausa, ajustes);
        Estado.Fronteira proxima = quando == null
                ? null : new Estado.Fronteira(quando, agora.toLocalDate());
        return Estado.de(semFronteira.ativas, fontes.perfis, semFronteira.pulado,
                proxima);
    }

    @NonNull
    public static Estado ativo(@NonNull List<Rotina> entradas,
                               @NonNull Map<String, Perfil> perfis,
                               @NonNull LocalDateTime agora,
                               @Nullable String chavePulada) {
        List<Ativa> ativas = new ArrayList<>(entradas.size());
        for (Rotina entrada : entradas) {
            if (!perfis.containsKey(entrada.perfil)) {
                continue;
            }
            LocalDate inicio = entrada.inicioAtivoEm(agora);
            if (inicio != null) {
                ativas.add(new Ativa(entrada, inicio));
            }
        }

        Estado.Fronteira proxima = proximaFronteira(entradas, agora);
        String chave = chave(ativas);
        boolean pulado = !chave.isEmpty() && chave.equals(chavePulada);
        return Estado.de(ativas, perfis, pulado, proxima);
    }

    @NonNull
    private static String chave(@NonNull List<Ativa> ativas) {
        List<String> chaves = new ArrayList<>(ativas.size());
        for (Ativa ativa : ativas) {
            chaves.add(ativa.chave());
        }
        Collections.sort(chaves);
        return String.join(";", chaves);
    }

    /** The next instant the schedule changes, or null when there is no entry. */
    @Nullable
    public static Estado.Fronteira proximaFronteira(@NonNull Agenda agenda,
                                                    @NonNull LocalDateTime agora) {
        return proximaFronteira(agenda.normal(), agora);
    }

    @Nullable
    public static Estado.Fronteira proximaFronteira(@NonNull List<Rotina> entradas,
                                                    @NonNull LocalDateTime agora) {
        LocalDate hoje = agora.toLocalDate();
        LocalDateTime menor = null;
        // Yesterday catches a span that started before midnight; a week ahead is
        // enough because every entry repeats on its days.
        for (int deslocamento = -1; deslocamento <= 8; deslocamento++) {
            LocalDate data = hoje.plusDays(deslocamento);
            for (Rotina entrada : entradas) {
                if (!entrada.dias.contains(data.getDayOfWeek())) {
                    continue;
                }
                menor = menor(menor, entrada.inicioEm(data), agora);
                menor = menor(menor, entrada.fimEm(data), agora);
            }
        }
        return menor == null ? null : new Estado.Fronteira(menor, hoje);
    }

    /**
     * The next instant worth waking the phone for: a schedule boundary or the
     * midnight that promotes a draft, whichever comes first. A draft in the past
     * is ignored — reconciliation promotes it before scheduling, and an alarm in
     * the past would fire in a loop.
     */
    @Nullable
    public static LocalDateTime proximaFronteira(@NonNull Agenda agenda,
                                                 @NonNull LocalDateTime agora,
                                                 @Nullable Long rascunhoEm) {
        return proximaFronteira(agenda, agora, rascunhoEm, Pausa.nenhuma());
    }

    /**
     * The next instant worth waking the phone for: a schedule boundary, the
     * draft midnight, or a pause starting or ending — whichever comes first.
     */
    @Nullable
    public static LocalDateTime proximaFronteira(@NonNull Agenda agenda,
                                                 @NonNull LocalDateTime agora,
                                                 @Nullable Long rascunhoEm,
                                                 @NonNull Pausa pausa) {
        return proximaFronteira(agenda, agora, rascunhoEm, pausa, Ajustes.vazio());
    }

    /**
     * The next instant worth waking the phone for: a schedule boundary, the
     * draft midnight, a pause starting or ending, or an adjustment or swap
     * starting or expiring — whichever comes first.
     */
    @Nullable
    public static LocalDateTime proximaFronteira(@NonNull Agenda agenda,
                                                 @NonNull LocalDateTime agora,
                                                 @Nullable Long rascunhoEm,
                                                 @NonNull Pausa pausa,
                                                 @NonNull Ajustes ajustes) {
        // The base routine sets the weekly boundaries; an adjustment or swap
        // only replaces dated occurrences, so their instants join as dated
        // candidates. A candidate inside the replaced window may only cost an
        // extra wake-up that reconciles to no change — never a wrong block.
        LocalDate hoje = agora.toLocalDate();
        List<Rotina> base = pausa.ativaEm(hoje) ? agenda.pausa() : agenda.normal();
        Estado.Fronteira fronteira = proximaFronteira(base, agora);
        LocalDateTime menor = fronteira == null ? null : fronteira.quando;
        if (rascunhoEm != null) {
            LocalDateTime promocao = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(rascunhoEm), ZoneId.systemDefault());
            menor = menor(menor, promocao, agora);
        }
        if (pausa.existe()) {
            menor = menor(menor, pausa.inicio.atStartOfDay(), agora);
            menor = menor(menor, pausa.fim.plusDays(1).atStartOfDay(), agora);
        }
        if (!pausa.ativaEm(hoje)) {
            menor = ocorrenciasTroca(agenda, ajustes, agora, menor);
            menor = ocorrenciasAjuste(ajustes, agora, menor);
        }
        for (Ajustes.Ajuste ajuste : ajustes.todosAjustes()) {
            menor = menor(menor, ajuste.data.atStartOfDay(), agora);
            menor = menor(menor, ajuste.data.plusDays(1).atStartOfDay(), agora);
        }
        for (Ajustes.Troca troca : ajustes.todasTrocas()) {
            menor = menor(menor, troca.a.atStartOfDay(), agora);
            menor = menor(menor, troca.a.plusDays(1).atStartOfDay(), agora);
            menor = menor(menor, troca.b.atStartOfDay(), agora);
            menor = menor(menor, troca.b.plusDays(1).atStartOfDay(), agora);
        }
        return menor;
    }

    /** The dated instants a swap actually applies, mapped onto real dates. */
    @Nullable
    private static LocalDateTime ocorrenciasTroca(@NonNull Agenda agenda,
                                                  @NonNull Ajustes ajustes,
                                                  @NonNull LocalDateTime agora,
                                                  @Nullable LocalDateTime menor) {
        for (Ajustes.Troca troca : ajustes.todasTrocas()) {
            for (LocalDate inicio : new LocalDate[] {
                    troca.a.minusDays(1), troca.a, troca.b.minusDays(1), troca.b}) {
                if (inicio.isBefore(agora.toLocalDate().minusDays(1))) {
                    continue;
                }
                for (Rotina entrada : agenda.normal()) {
                    if (!entrada.dias.contains(mostrado(inicio, ajustes))) {
                        continue;
                    }
                    menor = menor(menor, entrada.inicioEm(inicio), agora);
                    menor = menor(menor, entrada.fimEm(inicio), agora);
                }
            }
        }
        return menor;
    }

    /** The dated instants a frozen adjustment applies. */
    @Nullable
    private static LocalDateTime ocorrenciasAjuste(@NonNull Ajustes ajustes,
                                                    @NonNull LocalDateTime agora,
                                                    @Nullable LocalDateTime menor) {
        for (Ajustes.Ajuste ajuste : ajustes.todosAjustes()) {
            for (LocalDate inicio : new LocalDate[] {
                    ajuste.data.minusDays(1), ajuste.data}) {
                if (inicio.isBefore(agora.toLocalDate().minusDays(1))) {
                    continue;
                }
                for (Ajustes.Entrada entrada : ajuste.entradas) {
                    if (!entrada.dias.contains(inicio.getDayOfWeek())) {
                        continue;
                    }
                    LocalDateTime comeco = inicio.atStartOfDay()
                            .plusMinutes(entrada.inicioMin);
                    LocalDateTime fim = inicio.atStartOfDay()
                            .plusMinutes(entrada.fimMin);
                    if (entrada.fimMin < entrada.inicioMin) {
                        fim = fim.plusDays(1);
                    }
                    menor = menor(menor, comeco, agora);
                    menor = menor(menor, fim, agora);
                }
            }
        }
        return menor;
    }

    /** The weekday a date shows: its swap partner's, or its own. */
    @NonNull
    private static java.time.DayOfWeek mostrado(@NonNull LocalDate data,
                                                @NonNull Ajustes ajustes) {
        LocalDate parceiro = ajustes.trocaPara(data);
        return parceiro == null ? data.getDayOfWeek() : parceiro.getDayOfWeek();
    }

    @Nullable
    private static LocalDateTime menor(@Nullable LocalDateTime atual,
                                       @NonNull LocalDateTime candidato,
                                       @NonNull LocalDateTime agora) {
        if (!candidato.isAfter(agora)) {
            return atual;
        }
        return atual == null || candidato.isBefore(atual) ? candidato : atual;
    }

    /** The entries as they appear on one calendar day, split at midnight. */
    @NonNull
    public static List<OcorrenciaDoDia> visaoDoDia(@NonNull Agenda agenda,
                                                   @NonNull LocalDate data) {
        return visaoDoDia(agenda, data, Pausa.nenhuma(), Ajustes.vazio());
    }

    /** The effective entries on one calendar day: pause beats adjustment or
     * swap, which beat the normal routine. */
    @NonNull
    public static List<OcorrenciaDoDia> visaoDoDia(@NonNull Agenda agenda,
                                                   @NonNull LocalDate data,
                                                   @NonNull Pausa pausa,
                                                   @NonNull Ajustes ajustes) {
        return visaoDoDia(fontesEfetivas(agenda, data, pausa, ajustes).entradas, data);
    }

    @NonNull
    public static List<OcorrenciaDoDia> visaoDoDia(@NonNull List<Rotina> entradas,
                                                   @NonNull LocalDate data) {
        LocalDateTime inicioDia = data.atStartOfDay();
        LocalDateTime fimDia = data.plusDays(1).atStartOfDay();
        List<OcorrenciaDoDia> ocorrencias = new ArrayList<>();
        for (Rotina entrada : entradas) {
            for (LocalDate inicioData : new LocalDate[] {data.minusDays(1), data}) {
                if (!entrada.dias.contains(inicioData.getDayOfWeek())) {
                    continue;
                }
                LocalDateTime inicioReal = entrada.inicioEm(inicioData);
                LocalDateTime fimReal = entrada.fimEm(inicioData);
                if (!fimReal.isAfter(inicioDia) || !inicioReal.isBefore(fimDia)) {
                    continue;
                }
                LocalDateTime inicio = inicioReal.isBefore(inicioDia) ? inicioDia : inicioReal;
                LocalDateTime fim = fimReal.isAfter(fimDia) ? fimDia : fimReal;
                int inicioMin = minutos(inicioDia, inicio);
                int fimMin = minutos(inicioDia, fim);
                if (inicioMin >= fimMin) {
                    continue;
                }
                ocorrencias.add(new OcorrenciaDoDia(entrada, inicioData, inicioMin, fimMin,
                        inicioReal.isBefore(inicioDia), fimReal.isAfter(fimDia)));
            }
        }
        ocorrencias.sort(Comparator.comparingInt((OcorrenciaDoDia o) -> o.inicioMin)
                .thenComparing(o -> o.rotina.perfil)
                .thenComparing(o -> o.dataInicio));
        return ocorrencias;
    }

    private static int minutos(@NonNull LocalDateTime inicio, @NonNull LocalDateTime fim) {
        return (int) Duration.between(inicio, fim).toMinutes();
    }

    /** The entries and the profiles that explain one date. */
    private static final class Fontes {
        @NonNull
        final List<Rotina> entradas;
        @NonNull
        final Map<String, Perfil> perfis;

        Fontes(@NonNull List<Rotina> entradas, @NonNull Map<String, Perfil> perfis) {
            this.entradas = entradas;
            this.perfis = perfis;
        }
    }

    @NonNull
    private static Fontes fontesEfetivas(@NonNull Agenda agenda, @NonNull LocalDate data,
                                         @NonNull Pausa pausa,
                                         @NonNull Ajustes ajustes) {
        if (pausa.ativaEm(data)) {
            return new Fontes(agenda.pausa(), agenda.perfisMap());
        }
        Ajustes.Ajuste ajuste = ajustes.ajustePara(data);
        if (ajuste != null) {
            return fontesAjuste(agenda, data, ajuste);
        }
        // A swap also reaches the next dawn: the tail it moved still spills
        // past midnight, so the day after a swapped date swaps too.
        if (ajustes.trocaPara(data) != null
                || ajustes.trocaPara(data.minusDays(1)) != null) {
            return fontesTroca(agenda, data, ajustes);
        }
        return new Fontes(agenda.normal(), agenda.perfisMap());
    }

    @NonNull
    private static Fontes fontesAjuste(@NonNull Agenda agenda, @NonNull LocalDate data,
                                       @NonNull Ajustes.Ajuste ajuste) {
        // The snapshot is authoritative for its date: frozen rules win over the
        // live blocks with the same name. It already carries its own tail, so
        // swaps play no part in it.
        Map<String, Perfil> perfis = new LinkedHashMap<>(agenda.perfisMap());
        List<Rotina> entradas = new ArrayList<>(ajuste.entradas.size());
        for (Ajustes.Entrada entrada : ajuste.entradas) {
            Perfil congelado = perfilCongelado(entrada);
            if (congelado == null) {
                continue;
            }
            perfis.put(congelado.nome, congelado);
            Rotina reancorada = reancorar(entrada.dias, entrada.inicioMin,
                    entrada.fimMin, entrada.perfil, data, null);
            if (reancorada != null) {
                entradas.add(reancorada);
            }
        }
        return new Fontes(entradas, perfis);
    }

    @NonNull
    private static Fontes fontesTroca(@NonNull Agenda agenda, @NonNull LocalDate data,
                                      @NonNull Ajustes ajustes) {
        List<Rotina> entradas = new ArrayList<>(agenda.normal().size());
        for (Rotina entrada : agenda.normal()) {
            Rotina reancorada = reancorar(entrada.dias, entrada.inicioMin,
                    entrada.fimMin, entrada.perfil, data, ajustes);
            if (reancorada != null) {
                entradas.add(reancorada);
            }
        }
        return new Fontes(entradas, agenda.perfisMap());
    }

    /**
     * Pins an entry to the viewed date: only the weekday it shows today or the
     * tail it spilled from yesterday can cover this instant, so anything else
     * in its weekday set is noise for this date. Under a swap (or next to one,
     * where its tail lands) the shown weekday comes from the other date. Null
     * when the entry cannot touch this date, or when stored hours no valid
     * entry can use.
     */
    @Nullable
    private static Rotina reancorar(@NonNull Set<java.time.DayOfWeek> dias,
                                    int inicioMin, int fimMin,
                                    @NonNull String perfil,
                                    @NonNull LocalDate data,
                                    @Nullable Ajustes swaps) {
        Set<java.time.DayOfWeek> ancora = EnumSet.noneOf(java.time.DayOfWeek.class);
        for (LocalDate dia : new LocalDate[] {data.minusDays(1), data}) {
            java.time.DayOfWeek mostrado = dia.getDayOfWeek();
            if (swaps != null) {
                mostrado = mostrado(dia, swaps);
            }
            if (dias.contains(mostrado)) {
                ancora.add(dia.getDayOfWeek());
            }
        }
        if (ancora.isEmpty()) {
            return null;
        }
        try {
            return new Rotina(ancora, inicioMin, fimMin, perfil);
        } catch (IllegalArgumentException erro) {
            return null;
        }
    }

    /** Rebuilds the frozen rules, or null when only a hand-edited pref could
     * have produced them. */
    @Nullable
    private static Perfil perfilCongelado(@NonNull Ajustes.Entrada entrada) {
        String[] partes = entrada.assinatura.split("\\|", -1);
        if (partes.length != 3) {
            return null;
        }
        NivelDnd dnd;
        try {
            dnd = NivelDnd.valueOf(partes[0]);
        } catch (IllegalArgumentException erro) {
            return null;
        }
        return new Perfil(entrada.perfil, dnd, nomes(partes[1]), nomes(partes[2]));
    }

    @NonNull
    private static List<String> nomes(@NonNull String csv) {
        List<String> nomes = new ArrayList<>();
        for (String nome : csv.split(",")) {
            String limpo = nome.trim();
            if (!limpo.isEmpty()) {
                nomes.add(limpo);
            }
        }
        return nomes;
    }
}
