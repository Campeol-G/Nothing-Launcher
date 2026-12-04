package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Day adjustments and day swaps, kept out of the text like the pause: the
 * text stays the weekly truth, these lines are dated intent. An adjustment
 * is a frozen snapshot of one date's effective entries (with the
 * yesterday-tail included), so later rewrites of the normal routine cannot
 * change it. A swap only stores two dates; the swapped days resolve live.
 */
public final class Ajustes {

    /** Latest target date, relative to today. */
    public static final int MAX_DIAS_FUTURO = 30;

    /** One frozen entry: weekday set, hours, block name and frozen rules. */
    public static final class Entrada {
        @NonNull
        public final Set<DayOfWeek> dias;
        public final int inicioMin;
        public final int fimMin;
        @NonNull
        public final String perfil;
        @NonNull
        public final String assinatura;

        public Entrada(@NonNull Set<DayOfWeek> dias, int inicioMin, int fimMin,
                       @NonNull String perfil, @NonNull String assinatura) {
            this.dias = dias;
            this.inicioMin = inicioMin;
            this.fimMin = fimMin;
            this.perfil = perfil;
            this.assinatura = assinatura;
        }
    }

    /** A frozen day: the date plus its effective entries. */
    public static final class Ajuste {
        @NonNull
        public final LocalDate data;
        @NonNull
        public final List<Entrada> entradas;

        public Ajuste(@NonNull LocalDate data, @NonNull List<Entrada> entradas) {
            this.data = data;
            this.entradas = Collections.unmodifiableList(new ArrayList<>(entradas));
        }
    }

    /** Two dates swapping their whole effective days, tails included. */
    public static final class Troca {
        @NonNull
        public final LocalDate a;
        @NonNull
        public final LocalDate b;

        public Troca(@NonNull LocalDate a, @NonNull LocalDate b) {
            this.a = a;
            this.b = b;
        }
    }

    private final Map<LocalDate, Ajuste> ajustes;
    private final List<Troca> trocas;

    private Ajustes(@NonNull Map<LocalDate, Ajuste> ajustes,
                    @NonNull List<Troca> trocas) {
        this.ajustes = ajustes;
        this.trocas = trocas;
    }

    @NonNull
    public static Ajustes vazio() {
        return new Ajustes(new LinkedHashMap<>(), new ArrayList<>());
    }

    @NonNull
    public Ajustes comAjuste(@NonNull LocalDate data,
                             @NonNull List<Entrada> entradas) {
        Map<LocalDate, Ajuste> novos = new LinkedHashMap<>(ajustes);
        novos.put(data, new Ajuste(data, entradas));
        return new Ajustes(novos, new ArrayList<>(trocas));
    }

    @NonNull
    public Ajustes comTroca(@NonNull LocalDate a, @NonNull LocalDate b) {
        List<Troca> novas = new ArrayList<>(trocas);
        novas.add(new Troca(a, b));
        return new Ajustes(new LinkedHashMap<>(ajustes), novas);
    }

    /** True when the date has an adjustment or belongs to a swap. */
    public boolean temPara(@NonNull LocalDate data) {
        return ajustes.containsKey(data) || trocaPara(data) != null;
    }

    @Nullable
    public Ajuste ajustePara(@NonNull LocalDate data) {
        return ajustes.get(data);
    }

    /** The other side of the swap, or null when the date is not swapped. */
    @Nullable
    public LocalDate trocaPara(@NonNull LocalDate data) {
        Troca troca = trocaCom(data);
        if (troca == null) {
            return null;
        }
        return troca.a.equals(data) ? troca.b : troca.a;
    }

    /** The swap touching the date, or null when it touches none. */
    @Nullable
    public Troca trocaCom(@NonNull LocalDate data) {
        for (Troca troca : trocas) {
            if (troca.a.equals(data) || troca.b.equals(data)) {
                return troca;
            }
        }
        return null;
    }

    @NonNull
    public List<Ajuste> todosAjustes() {
        return new ArrayList<>(ajustes.values());
    }

    @NonNull
    public List<Troca> todasTrocas() {
        return new ArrayList<>(trocas);
    }

    /** Null when the adjustment can be created, else the English reason. */
    /** True when an adjustment or swap owns any date in the range. A swap owns
     * its two dates and both dawns after them, because its tail travels; an
     * adjustment owns only its date, because nothing in it spills past
     * midnight. */
    public boolean temEntre(@NonNull LocalDate inicio, @NonNull LocalDate fim) {
        for (Ajuste ajuste : ajustes.values()) {
            if (!ajuste.data.isBefore(inicio) && !ajuste.data.isAfter(fim)) {
                return true;
            }
        }
        for (Troca troca : trocas) {
            for (LocalDate data : new LocalDate[] {
                    troca.a, troca.a.plusDays(1), troca.b, troca.b.plusDays(1)}) {
                if (!data.isBefore(inicio) && !data.isAfter(fim)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Drops what cannot apply anymore, keeping the tail that tonight still
     * owns: yesterday's adjustment and the swap ending yesterday stay. */
    @NonNull
    public Ajustes semExpirados(@NonNull LocalDate hoje) {
        Map<LocalDate, Ajuste> vivos = new LinkedHashMap<>();
        for (Ajuste ajuste : ajustes.values()) {
            if (!hoje.isAfter(ajuste.data.plusDays(1))) {
                vivos.put(ajuste.data, ajuste);
            }
        }
        List<Troca> vivas = new ArrayList<>();
        for (Troca troca : trocas) {
            LocalDate ultima = troca.a.isAfter(troca.b) ? troca.a : troca.b;
            if (!hoje.isAfter(ultima.plusDays(1))) {
                vivas.add(troca);
            }
        }
        return new Ajustes(vivos, vivas);
    }

    /** Drops the expired and what a pause now covers; the day view shows what
     * is left, so nothing vanishes silently. */
    @NonNull
    public Ajustes semInvalidos(@NonNull LocalDate hoje, @NonNull Pausa pausa) {
        Ajustes vivos = semExpirados(hoje);
        if (!pausa.existe()) {
            return vivos;
        }
        Map<LocalDate, Ajuste> mantidos = new LinkedHashMap<>();
        for (Ajuste ajuste : vivos.ajustes.values()) {
            if (!cobrePausa(pausa, ajuste.data)) {
                mantidos.put(ajuste.data, ajuste);
            }
        }
        List<Troca> mantidas = new ArrayList<>();
        for (Troca troca : vivos.trocas) {
            if (!cobrePausa(pausa, troca.a) && !cobrePausa(pausa, troca.a.plusDays(1))
                    && !cobrePausa(pausa, troca.b) && !cobrePausa(pausa, troca.b.plusDays(1))) {
                mantidas.add(troca);
            }
        }
        return new Ajustes(mantidos, mantidas);
    }

    /** Drops swaps touching an adjustment date: the engine would run the
     * adjustment anyway, so a listed swap there is a dead row. */
    @NonNull
    public Ajustes semConflitos() {
        List<Troca> vivas = new ArrayList<>();
        for (Troca troca : trocas) {
            if (!ajustes.containsKey(troca.a) && !ajustes.containsKey(troca.b)) {
                vivas.add(troca);
            }
        }
        return new Ajustes(new LinkedHashMap<>(ajustes), vivas);
    }

    /** Drops the adjustment on the date and the swap touching it, if any. */
    @NonNull
    public Ajustes semData(@NonNull LocalDate data) {
        Map<LocalDate, Ajuste> mantidos = new LinkedHashMap<>(ajustes);
        mantidos.remove(data);
        List<Troca> mantidas = new ArrayList<>();
        for (Troca troca : trocas) {
            if (!troca.a.equals(data) && !troca.b.equals(data)) {
                mantidas.add(troca);
            }
        }
        return new Ajustes(mantidos, mantidas);
    }

    private static boolean cobrePausa(@NonNull Pausa pausa, @NonNull LocalDate data) {
        return !data.isBefore(pausa.inicio) && !data.isAfter(pausa.fim);
    }

    /** Null when the adjustment can be created, else the English reason. */
    /** The day editor's lines, or the English reason they cannot be saved. */
    public static final class DiaEditado {
        @NonNull
        public final List<Entrada> entradas;
        @Nullable
        public final String erro;

        private DiaEditado(@NonNull List<Entrada> entradas, @Nullable String erro) {
            this.entradas = entradas;
            this.erro = erro;
        }
    }

    /**
     * Reads the day editor: one `HH:MM-HH:MM block` per line for the date. The
     * rules freeze from the live blocks, like a photo. Blank lines are layout.
     * Nothing may spill past midnight: the adjustment expires with its date.
     */
    @NonNull
    public static DiaEditado parseDia(@NonNull List<String> linhas,
                                      @NonNull LocalDate data,
                                      @NonNull Map<String, Perfil> perfis) {
        List<Entrada> entradas = new ArrayList<>();
        for (String linha : linhas) {
            String limpa = linha.trim();
            if (limpa.isEmpty()) {
                continue;
            }
            int espaco = limpa.indexOf(' ');
            if (espaco < 0) {
                return new DiaEditado(entradas, "Line needs hours and a block: " + limpa);
            }
            String horas = limpa.substring(0, espaco);
            String perfil = limpa.substring(espaco + 1).trim();
            int traco = horas.indexOf('-');
            if (traco < 0) {
                return new DiaEditado(entradas, "Line needs hours and a block: " + limpa);
            }
            int inicio = Minutos.deTexto(horas.substring(0, traco), false);
            int fim = Minutos.deTexto(horas.substring(traco + 1), true);
            if (inicio < 0 || fim < 0 || inicio == fim) {
                return new DiaEditado(entradas, "Bad hours: " + horas);
            }
            if (fim < inicio) {
                return new DiaEditado(entradas,
                        "Entries cannot run past midnight: " + horas);
            }
            Perfil bloco = perfis.get(perfil);
            if (bloco == null) {
                return new DiaEditado(entradas, "Unknown block: " + perfil);
            }
            entradas.add(new Entrada(EnumSet.of(data.getDayOfWeek()),
                    inicio, fim, bloco.nome, bloco.assinatura()));
        }
        return new DiaEditado(entradas, null);
    }

    /** Null when the adjustment can be created, else the English reason. */
    @Nullable
    public static String validarAjuste(@NonNull LocalDate data,
                                       @NonNull List<Entrada> entradas,
                                       @NonNull LocalDate hoje,
                                       @NonNull Pausa pausa,
                                       @NonNull Ajustes atuais) {
        if (entradas.isEmpty()) {
            return "Adjustment needs at least one entry; to clear a day, skip it instead.";
        }
        String dataErro = validarData(data, hoje);
        if (dataErro != null) {
            return dataErro;
        }
        if (atuais.temPara(data)) {
            return "There is already an adjustment or swap on " + data + ".";
        }
        if (cobre(data, pausa)) {
            return "That date is inside the planned pause.";
        }
        return null;
    }

    /** Null when the swap can be created, else the English reason. */
    @Nullable
    public static String validarTroca(@NonNull LocalDate a, @NonNull LocalDate b,
                                      @NonNull LocalDate hoje,
                                      @NonNull Pausa pausa,
                                      @NonNull Ajustes atuais) {
        if (a.equals(b)) {
            return "Swap dates must be different.";
        }
        String erroA = validarData(a, hoje);
        if (erroA != null) {
            return erroA;
        }
        String erroB = validarData(b, hoje);
        if (erroB != null) {
            return erroB;
        }
        if (atuais.temPara(a) || atuais.temPara(b)) {
            return "One of those dates already has an adjustment or swap.";
        }
        // A swap owns the dawn after each date too: the tail it moves still
        // spills past midnight, so the pause must not reach it either.
        for (LocalDate data : new LocalDate[] {
                a, a.plusDays(1), b, b.plusDays(1)}) {
            if (cobre(data, pausa)) {
                return "Those dates must stay outside the planned pause.";
            }
        }
        return null;
    }

    /**
     * Same decision, with the live day views already counted: swapping two
     * empty days changes nothing, so there is no point in paying for it.
     */
    @Nullable
    public static String validarTrocaComVisao(@NonNull LocalDate a, @NonNull LocalDate b,
                                              @NonNull LocalDate hoje,
                                              @NonNull Pausa pausa,
                                              @NonNull Ajustes atuais,
                                              boolean temEntradasA, boolean temEntradasB) {
        String erro = validarTroca(a, b, hoje, pausa, atuais);
        if (erro != null) {
            return erro;
        }
        if (!temEntradasA && !temEntradasB) {
            return "Both days are empty — nothing to swap.";
        }
        return null;
    }

    @Nullable
    private static String validarData(@NonNull LocalDate data,
                                      @NonNull LocalDate hoje) {
        if (data.isBefore(hoje)) {
            return "That date already passed.";
        }
        if (data.isAfter(hoje.plusDays(MAX_DIAS_FUTURO))) {
            return "Adjustments reach 30 days ahead at most.";
        }
        return null;
    }

    private static boolean cobre(@NonNull LocalDate data, @NonNull Pausa pausa) {
        return pausa.existe()
                && !data.isBefore(pausa.inicio) && !data.isAfter(pausa.fim);
    }

    @NonNull
    public String serializar() {
        StringBuilder texto = new StringBuilder();
        for (Ajuste ajuste : ajustes.values()) {
            texto.append("A|").append(ajuste.data).append('|');
            boolean primeiro = true;
            for (Entrada entrada : ajuste.entradas) {
                if (!primeiro) {
                    texto.append(';');
                }
                primeiro = false;
                texto.append(escapar(Dias.texto(entrada.dias))).append('|')
                        .append(Minutos.texto(entrada.inicioMin))
                        .append('-')
                        .append(Minutos.texto(entrada.fimMin)).append('|')
                        .append(escapar(entrada.perfil)).append('|')
                        .append(escapar(entrada.assinatura));
            }
            texto.append('\n');
        }
        for (Troca troca : trocas) {
            texto.append("T|").append(troca.a).append('|').append(troca.b).append('\n');
        }
        return texto.toString();
    }

    @NonNull
    public static Ajustes parse(@Nullable String texto) {
        Map<LocalDate, Ajuste> ajustes = new LinkedHashMap<>();
        List<Troca> trocas = new ArrayList<>();
        if (texto == null || texto.trim().isEmpty()) {
            return new Ajustes(ajustes, trocas);
        }
        for (String linha : texto.split("\n")) {
            if (linha.startsWith("A|")) {
                Ajuste ajuste = lerAjuste(linha);
                if (ajuste != null && !ajustes.containsKey(ajuste.data)) {
                    ajustes.put(ajuste.data, ajuste);
                }
            } else if (linha.startsWith("T|")) {
                Troca troca = lerTroca(linha);
                if (troca != null && !cobre(trocas, troca.a) && !cobre(trocas, troca.b)) {
                    trocas.add(troca);
                }
            }
        }
        return new Ajustes(ajustes, trocas);
    }

    @Nullable
    private static Ajuste lerAjuste(@NonNull String linha) {
        int dataFim = linha.indexOf('|', 2);
        if (dataFim < 0) {
            return null;
        }
        LocalDate data;
        try {
            data = LocalDate.parse(linha.substring(2, dataFim));
        } catch (DateTimeParseException erro) {
            return null;
        }
        List<Entrada> entradas = new ArrayList<>();
        for (String parte : dividir(linha.substring(dataFim + 1))) {
            Entrada entrada = lerEntrada(parte);
            if (entrada == null) {
                return null;
            }
            entradas.add(entrada);
        }
        if (entradas.isEmpty()) {
            return null;
        }
        return new Ajuste(data, entradas);
    }

    @Nullable
    private static Entrada lerEntrada(@NonNull String texto) {
        // Every field travels escaped, so a plain split is exact:
        // `dias|horas|perfil|assinatura`, four parts, no more.
        List<String> partes = dividirPipe(texto);
        if (partes.size() != 4) {
            return null;
        }
        Set<DayOfWeek> dias = Dias.deTexto(partes.get(0));
        String horas = partes.get(1);
        int traco = horas.indexOf('-');
        if (dias == null || traco < 0) {
            return null;
        }
        int inicio = Minutos.deTexto(horas.substring(0, traco), false);
        int fim = Minutos.deTexto(horas.substring(traco + 1), true);
        if (inicio < 0 || fim < 0 || inicio == fim) {
            return null;
        }
        if (partes.get(2).trim().isEmpty()) {
            return null;
        }
        return new Entrada(dias, inicio, fim, partes.get(2), partes.get(3));
    }

    @Nullable
    private static Troca lerTroca(@NonNull String linha) {
        String[] partes = linha.split("\\|", -1);
        if (partes.length != 3) {
            return null;
        }
        try {
            LocalDate a = LocalDate.parse(partes[1].trim());
            LocalDate b = LocalDate.parse(partes[2].trim());
            if (a.equals(b)) {
                return null;
            }
            return new Troca(a, b);
        } catch (DateTimeParseException erro) {
            return null;
        }
    }

    private static boolean cobre(@NonNull List<Troca> trocas, @NonNull LocalDate data) {
        for (Troca troca : trocas) {
            if (troca.a.equals(data) || troca.b.equals(data)) {
                return true;
            }
        }
        return false;
    }

    /** `;` separates entries, `|` separates fields, `\` escapes — names survive. */
    @NonNull
    private static String escapar(@NonNull String texto) {
        return texto.replace("\\", "\\\\").replace(";", "\\;").replace("|", "\\|");
    }

    @NonNull
    private static List<String> dividir(@NonNull String texto) {
        // Entries split here; escapes stay verbatim for the field split below,
        // which is the single stage that consumes them.
        return dividirEm(texto, ';', true);
    }

    @NonNull
    private static List<String> dividirPipe(@NonNull String texto) {
        return dividirEm(texto, '|', false);
    }

    @NonNull
    private static List<String> dividirEm(@NonNull String texto, char separador,
                                          boolean preservarFugas) {
        List<String> partes = new ArrayList<>();
        StringBuilder atual = new StringBuilder();
        boolean fuga = false;
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (fuga) {
                if (preservarFugas) {
                    atual.append('\\');
                } else if (c != ';' && c != '|' && c != '\\') {
                    atual.append('\\');
                }
                atual.append(c);
                fuga = false;
            } else if (c == '\\') {
                fuga = true;
            } else if (c == separador) {
                partes.add(atual.toString());
                atual.setLength(0);
            } else {
                atual.append(c);
            }
        }
        if (fuga) {
            atual.append('\\');
        }
        partes.add(atual.toString());
        return partes;
    }
}
