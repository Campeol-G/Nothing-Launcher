package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The way back: changing a block from the tap screen means editing the text,
 * because the text is the single source of truth. Only that block's definition
 * is rewritten — comments, indentation and the routines stay exactly as the
 * person typed them. A block the text does not have yet is added at the end.
 */
public final class RotinaWriter {

    private static final String INDENTACAO = "  ";

    private RotinaWriter() {
    }

    /**
     * Rewrites the definition of one block. When the text does not have the
     * block yet, it is added at the end: the guided flow creates blocks by
     * writing into the text, and a name that is not in the text is the one the
     * person asked for.
     */
    @NonNull
    public static String definirBloco(@NonNull String texto, @NonNull String nome,
                                      @NonNull NivelDnd dnd, @NonNull List<String> libera,
                                      @NonNull List<String> esconde) {
        String alvo = nome.trim();
        if (alvo.isEmpty()) {
            // A block without a name would not parse.
            return texto;
        }

        String[] linhas = texto.split("\n", -1);
        int inicio = -1;
        for (int indice = 0; indice < linhas.length; indice++) {
            if (nomeDoBloco(linhas[indice]).equals(alvo)) {
                inicio = indice;
                break;
            }
        }
        if (inicio < 0) {
            return inserirBloco(linhas, alvo, dnd, libera, esconde);
        }

        int fim = inicio + 1;
        while (fim < linhas.length && !cabecalho(linhas[fim])) {
            fim++;
        }

        int primeiroConfig = -1;
        for (int indice = inicio + 1; indice < fim; indice++) {
            if (configuracao(linhas[indice])) {
                primeiroConfig = indice;
                break;
            }
        }

        List<String> novas = new ArrayList<>(linhas.length + 3);
        for (int indice = 0; indice <= inicio; indice++) {
            novas.add(linhas[indice]);
        }

        if (primeiroConfig < 0) {
            adicionarConfig(novas, dnd, libera, esconde);
            for (int indice = inicio + 1; indice < fim; indice++) {
                novas.add(linhas[indice]);
            }
        } else {
            for (int indice = inicio + 1; indice < fim; indice++) {
                if (configuracao(linhas[indice])) {
                    if (indice == primeiroConfig) {
                        adicionarConfig(novas, dnd, libera, esconde);
                    }
                    continue;
                }
                novas.add(linhas[indice]);
            }
        }
        for (int indice = fim; indice < linhas.length; indice++) {
            novas.add(linhas[indice]);
        }
        return String.join("\n", novas);
    }

    /**
     * Rewrites one routine section ("normal" or "pausa") with the given
     * entries. The blocks, the comments and the other section stay exactly as
     * they were: only the lines of that section are replaced. A section the
     * text does not have yet is created; an unknown section name changes
     * nothing.
     */
    @NonNull
    public static String definirRotina(@NonNull String texto, @NonNull String secao,
                                       @NonNull List<Rotina> entradas) {
        String alvo = NivelDnd.semAcento(secao);
        if (!"normal".equals(alvo) && !"pausa".equals(alvo)) {
            return texto;
        }
        if (mesmaRotina(texto, alvo, entradas)) {
            // The section already says this. The canonical form of what it
            // says is not a change, and a change costs a wait, a phrase and one
            // of the weekly hits.
            return texto;
        }
        String[] linhas = texto.split("\n", -1);
        int inicio = -1;
        for (int indice = 0; indice < linhas.length; indice++) {
            if (alvo.equals(nomeDaRotina(linhas[indice]))) {
                inicio = indice;
                break;
            }
        }
        List<String> novas = new ArrayList<>(entradas.size());
        for (Rotina entrada : entradas) {
            novas.add(linhaDe(entrada));
        }
        if (inicio < 0) {
            return criarSecao(linhas, alvo, novas);
        }

        int fim = inicio + 1;
        while (fim < linhas.length && !ehCabecalho(linhas[fim])) {
            fim++;
        }
        List<String> resultado = new ArrayList<>(linhas.length + novas.size());
        for (int indice = 0; indice <= inicio; indice++) {
            resultado.add(linhas[indice]);
        }
        int primeira = -1;
        for (int indice = inicio + 1; indice < fim; indice++) {
            String limpa = linhas[indice].trim();
            if (limpa.isEmpty() || limpa.startsWith("#")) {
                resultado.add(linhas[indice]);
                continue;
            }
            if (primeira < 0) {
                primeira = resultado.size();
            }
        }
        if (primeira < 0) {
            primeira = resultado.size();
        }
        resultado.addAll(primeira, novas);
        for (int indice = fim; indice < linhas.length; indice++) {
            resultado.add(linhas[indice]);
        }
        return String.join("\n", resultado);
    }

    /**
     * Points every entry of both routines from one block to another. The block
     * definitions stay exactly as they were: only the routine lines move. Used
     * when a block in use is deleted by replacement; deleting the old block
     * itself is the caller's job. Unknown or identical names change nothing.
     */
    @NonNull
    public static String trocarBloco(@NonNull String texto, @NonNull String antigo,
                                      @NonNull String novo) {
        String de = antigo.trim();
        String para = novo.trim();
        if (de.isEmpty() || para.isEmpty() || de.equals(para)) {
            return texto;
        }
        Agenda agenda = RotinaParser.parse(texto);
        if (!agenda.erros().isEmpty()) {
            return texto;
        }
        boolean usa = false;
        for (Rotina entrada : agenda.normal()) {
            if (de.equals(entrada.perfil)) {
                usa = true;
                break;
            }
        }
        if (!usa) {
            for (Rotina entrada : agenda.pausa()) {
                if (de.equals(entrada.perfil)) {
                    usa = true;
                    break;
                }
            }
        }
        if (!usa) {
            return texto;
        }
        List<Rotina> normal = new ArrayList<>(agenda.normal().size());
        for (Rotina entrada : agenda.normal()) {
            normal.add(de.equals(entrada.perfil)
                    ? new Rotina(entrada.dias, entrada.inicioMin, entrada.fimMin, para)
                    : entrada);
        }
        List<Rotina> pausa = new ArrayList<>(agenda.pausa().size());
        for (Rotina entrada : agenda.pausa()) {
            pausa.add(de.equals(entrada.perfil)
                    ? new Rotina(entrada.dias, entrada.inicioMin, entrada.fimMin, para)
                    : entrada);
        }
        return definirRotina(definirRotina(texto, "normal", normal), "pausa", pausa);
    }

    /**
     * Drops a block definition and the routine entries pointing at it. Entries
     * without their block would not parse, so they go together: the result
     * always parses when the input did. Unknown names change nothing.
     */
    @NonNull
    public static String removerBloco(@NonNull String texto, @NonNull String nome) {
        String alvo = nome.trim();
        if (alvo.isEmpty()) {
            return texto;
        }
        Agenda agenda = RotinaParser.parse(texto);
        if (!agenda.erros().isEmpty()) {
            return texto;
        }
        boolean temDefinicao = agenda.perfil(alvo) != null;
        boolean temEntradas = false;
        for (Rotina entrada : agenda.normal()) {
            if (alvo.equals(entrada.perfil)) {
                temEntradas = true;
                break;
            }
        }
        if (!temEntradas) {
            for (Rotina entrada : agenda.pausa()) {
                if (alvo.equals(entrada.perfil)) {
                    temEntradas = true;
                    break;
                }
            }
        }
        if (!temDefinicao && !temEntradas) {
            return texto;
        }
        String semEntradas = texto;
        if (temEntradas) {
            List<Rotina> normal = new ArrayList<>(agenda.normal().size());
            for (Rotina entrada : agenda.normal()) {
                if (!alvo.equals(entrada.perfil)) {
                    normal.add(entrada);
                }
            }
            List<Rotina> pausa = new ArrayList<>(agenda.pausa().size());
            for (Rotina entrada : agenda.pausa()) {
                if (!alvo.equals(entrada.perfil)) {
                    pausa.add(entrada);
                }
            }
            semEntradas = definirRotina(definirRotina(texto, "normal", normal), "pausa", pausa);
        }
        if (!temDefinicao) {
            return semEntradas;
        }
        String[] linhas = semEntradas.split("\n", -1);
        List<String> novas = new ArrayList<>(linhas.length);
        boolean pulando = false;
        for (String linha : linhas) {
            if (cabecalho(linha)) {
                pulando = alvo.equals(nomeDoBloco(linha));
                if (pulando) {
                    continue;
                }
            }
            if (pulando) {
                continue;
            }
            novas.add(linha);
        }
        return String.join("\n", novas);
    }

    /**
     * Whether the section of the text already holds exactly these entries. The
     * comparison is on the entries the parser reads, not on the lines: a text
     * that writes an hour or a list of days its own way says the same routine,
     * and rewriting it would be a change nobody asked for.
     */
    private static boolean mesmaRotina(@NonNull String texto, @NonNull String secao,
                                       @NonNull List<Rotina> entradas) {
        Agenda agenda = RotinaParser.parse(texto);
        if (!agenda.erros().isEmpty()) {
            // A text the parser does not like is not compared: it is rewritten
            // so the person sees what the app reads.
            return false;
        }
        List<Rotina> atuais = "pausa".equals(secao) ? agenda.pausa() : agenda.normal();
        return DiferencaRotinas.mesmaLista(atuais, entradas);
    }

    /** One schedule line, the way the format writes it. */
    @NonNull
    static String linhaDe(@NonNull Rotina entrada) {
        String dias = Dias.texto(entrada.dias);
        String horas = Minutos.texto(entrada.inicioMin) + "-" + Minutos.texto(entrada.fimMin);
        return "  " + (dias.isEmpty() ? "" : dias + " ") + horas + " " + entrada.perfil;
    }

    /**
     * The routine a header line opens, or an empty string when the line is not
     * a routine header. The name is read the way the parser reads it.
     */
    @NonNull
    private static String nomeDaRotina(@NonNull String linha) {
        String limpa = linha.trim();
        if (!comecaComPalavra(limpa, "rotina")) {
            return "";
        }
        return NivelDnd.semAcento(limpa.substring("rotina".length()));
    }

    /** Is this line the header of a block or of a routine? */
    private static boolean ehCabecalho(@NonNull String linha) {
        String limpa = linha.trim();
        return comecaComPalavra(limpa, "bloco") || comecaComPalavra(limpa, "rotina");
    }

    /** The word, alone or followed by a space — the way the format reads it. */
    private static boolean comecaComPalavra(@NonNull String linha, @NonNull String palavra) {
        if (linha.length() < palavra.length()
                || !linha.regionMatches(true, 0, palavra, 0, palavra.length())) {
            return false;
        }
        return linha.length() == palavra.length()
                || Character.isWhitespace(linha.charAt(palavra.length()));
    }

    /**
     * A section the text does not have yet: the normal routine goes before the
     * pause one, so the file keeps the order it reads best in. The text always
     * ends with the newline the format expects.
     */
    @NonNull
    private static String criarSecao(@NonNull String[] linhas, @NonNull String secao,
                                     @NonNull List<String> novas) {
        List<String> resultado = new ArrayList<>(linhas.length + novas.size() + 2);
        if ("normal".equals(secao)) {
            int pausa = -1;
            for (int indice = 0; indice < linhas.length; indice++) {
                if ("pausa".equals(nomeDaRotina(linhas[indice]))) {
                    pausa = indice;
                    break;
                }
            }
            if (pausa >= 0) {
                for (int indice = 0; indice < pausa; indice++) {
                    resultado.add(linhas[indice]);
                }
                resultado.add("rotina " + secao);
                resultado.addAll(novas);
                resultado.add("");
                for (int indice = pausa; indice < linhas.length; indice++) {
                    resultado.add(linhas[indice]);
                }
                return String.join("\n", resultado);
            }
        }
        for (String linha : linhas) {
            resultado.add(linha);
        }
        while (!resultado.isEmpty() && resultado.get(resultado.size() - 1).trim().isEmpty()) {
            resultado.remove(resultado.size() - 1);
        }
        if (!resultado.isEmpty()) {
            resultado.add("");
        }
        resultado.add("rotina " + secao);
        resultado.addAll(novas);
        resultado.add("");
        return String.join("\n", resultado);
    }

    /**
     * Adds a block the text does not have yet, at the end. The text the person
     * typed is not reflowed: the block starts on its own line and the text ends
     * with the newline the format expects.
     */
    @NonNull
    private static String inserirBloco(@NonNull String[] linhas, @NonNull String nome,
                                       @NonNull NivelDnd dnd, @NonNull List<String> libera,
                                       @NonNull List<String> esconde) {
        int ultimo = linhas.length;
        // A text that ends with a newline splits with an empty last line.
        if (ultimo > 0 && linhas[ultimo - 1].isEmpty()) {
            ultimo--;
        }

        List<String> novas = new ArrayList<>(ultimo + 3);
        for (int indice = 0; indice < ultimo; indice++) {
            novas.add(linhas[indice]);
        }
        novas.add("bloco " + nome);
        adicionarConfig(novas, dnd, libera, esconde);
        novas.add("");
        return String.join("\n", novas);
    }

    private static void adicionarConfig(@NonNull List<String> destino, @NonNull NivelDnd dnd,
                                        @NonNull List<String> libera,
                                        @NonNull List<String> esconde) {
        if (dnd != NivelDnd.NAO_MEXER) {
            destino.add(INDENTACAO + "dnd: " + texto(dnd));
        }
        adicionarLista(destino, "libera", libera);
        adicionarLista(destino, "esconde", esconde);
    }

    private static void adicionarLista(@NonNull List<String> destino, @NonNull String chave,
                                       @NonNull List<String> nomes) {
        List<String> limpos = limpar(nomes);
        if (!limpos.isEmpty()) {
            destino.add(INDENTACAO + chave + ": " + String.join(", ", limpos));
        }
    }

    @NonNull
    private static List<String> limpar(@NonNull List<String> nomes) {
        Set<String> unicos = new LinkedHashSet<>();
        for (String nome : nomes) {
            String limpo = nome.trim();
            if (!limpo.isEmpty()) {
                unicos.add(limpo);
            }
        }
        return new ArrayList<>(unicos);
    }

    @NonNull
    private static String texto(@NonNull NivelDnd dnd) {
        switch (dnd) {
            case NADA:
                return "nada";
            case ALARMES:
                return "alarmes";
            case PRIORIDADE:
                return "prioridade";
            default:
                return "nao mexer";
        }
    }

    /** The name after `bloco`, or an empty string when the line is not a block. */
    @NonNull
    private static String nomeDoBloco(@NonNull String linha) {
        String limpa = linha.trim();
        if (!limpa.startsWith("bloco") || limpa.length() == "bloco".length()
                || !Character.isWhitespace(limpa.charAt("bloco".length()))) {
            return "";
        }
        return limpa.substring("bloco".length() + 1).trim();
    }

    private static boolean cabecalho(@NonNull String linha) {
        String limpa = linha.trim();
        return secao(limpa, "bloco") || secao(limpa, "rotina");
    }

    private static boolean secao(@NonNull String linha, @NonNull String palavra) {
        return linha.equals(palavra)
                || (linha.startsWith(palavra) && linha.length() > palavra.length()
                && Character.isWhitespace(linha.charAt(palavra.length())));
    }

    private static boolean configuracao(@NonNull String linha) {
        String chave = RotinaParser.chaveDaLinha(linha);
        return chave != null && RotinaParser.CHAVES.contains(chave);
    }
}
