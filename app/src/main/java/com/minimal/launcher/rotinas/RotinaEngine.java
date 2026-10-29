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
        List<Rotina> entradas = pausa.ativaEm(agora.toLocalDate())
                ? agenda.pausa() : agenda.normal();
        return ativo(entradas, agenda.perfisMap(), agora, chavePulada);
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
        // While a pause runs, its routine sets the boundaries: waking for the
        // normal routine's hours would apply the wrong block after sleep.
        List<Rotina> entradas = pausa.ativaEm(agora.toLocalDate())
                ? agenda.pausa() : agenda.normal();
        Estado.Fronteira fronteira = proximaFronteira(entradas, agora);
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
        return menor;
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
        return visaoDoDia(agenda.normal(), data);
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
}
