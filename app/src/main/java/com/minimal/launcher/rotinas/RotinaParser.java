package com.minimal.launcher.rotinas;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The text format. Pure: no Android and no Context, so the rules are testable —
 * this is where a silent mistake would cost a whole day of the wrong mode.
 *
 * <pre>
 * # comment
 * bloco estudo
 *   dnd: alarmes
 *   libera: telefone, notas
 *   esconde: instagram
 *
 * rotina normal
 *   seg-sex 08:00-12:00 estudo
 *   sab-dom 23:00-07:00 sono
 * </pre>
 */
public final class RotinaParser {

    private static final Pattern BLOCO = Pattern.compile("^bloco(?:\\s+(.*))?$");
    private static final Pattern ROTINA = Pattern.compile("^rotina(?:\\s+(.*))?$");
    /** `[days ]HH:MM-HH:MM block`; the days are one token, never spaced. */
    private static final Pattern ENTRADA = Pattern.compile(
            "^(?:(\\S+)\\s+)?(\\d{1,2}:\\d{2})\\s*-\\s*(\\d{1,2}:\\d{2})\\s+(.+)$");

    /** The keys a setting line may use. */
    static final List<String> CHAVES = Arrays.asList("dnd", "libera", "esconde");

    private RotinaParser() {
    }

    @NonNull
    public static Agenda parse(@Nullable String texto) {
        Map<String, Perfil> blocos = new LinkedHashMap<>();
        List<EntradaLida> normal = new ArrayList<>();
        List<EntradaLida> pausa = new ArrayList<>();
        List<Erro> erros = new ArrayList<>();

        Montagem aberto = null;
        Secao secao = Secao.NENHUMA;
        boolean viuNormal = false;
        boolean viuPausa = false;
        boolean ignorarNormal = false;
        boolean ignorarPausa = false;

        String[] linhas = texto == null ? new String[0] : texto.split("\n", -1);
        for (int indice = 0; indice < linhas.length; indice++) {
            String linha = linhas[indice].trim();
            int numero = indice + 1;
            if (linha.isEmpty() || linha.startsWith("#")) {
                continue;
            }

            Matcher bloco = BLOCO.matcher(linha);
            if (bloco.matches()) {
                fecharBloco(aberto, blocos, erros);
                String nome = bloco.group(1) == null ? "" : bloco.group(1).trim();
                aberto = new Montagem(nome, numero);
                secao = Secao.BLOCO;
                if (nome.isEmpty()) {
                    erro(erros, numero, "block name is empty");
                    aberto.duplicado = true;
                } else if (blocos.containsKey(nome)) {
                    erro(erros, numero, "duplicate block '" + nome + "'");
                    aberto.duplicado = true;
                }
                continue;
            }

            Matcher rotina = ROTINA.matcher(linha);
            if (rotina.matches()) {
                fecharBloco(aberto, blocos, erros);
                aberto = null;
                String nome = rotina.group(1) == null
                        ? "" : NivelDnd.semAcento(rotina.group(1));
                if (nome.equals("normal")) {
                    secao = Secao.NORMAL;
                    if (viuNormal) {
                        erro(erros, numero, "duplicate routine 'normal'");
                        ignorarNormal = true;
                    } else {
                        viuNormal = true;
                    }
                } else if (nome.equals("pausa")) {
                    secao = Secao.PAUSA;
                    if (viuPausa) {
                        erro(erros, numero, "duplicate routine 'pausa'");
                        ignorarPausa = true;
                    } else {
                        viuPausa = true;
                    }
                } else {
                    erro(erros, numero, "routine must be 'normal' or 'pausa'");
                    secao = Secao.NENHUMA;
                }
                continue;
            }

            Matcher entrada = ENTRADA.matcher(linha);
            if (entrada.matches()) {
                if (secao == Secao.BLOCO) {
                    erro(erros, numero,
                            "schedule line outside a routine; add 'rotina normal' above");
                    continue;
                }
                if (secao == Secao.NENHUMA) {
                    erro(erros, numero,
                            "schedule line outside a routine; add 'rotina normal' above");
                    continue;
                }
                EntradaLida lida = lerEntrada(entrada, numero, erros);
                if (lida != null) {
                    if (secao == Secao.NORMAL && !ignorarNormal) {
                        normal.add(lida);
                    } else if (secao == Secao.PAUSA && !ignorarPausa) {
                        pausa.add(lida);
                    }
                }
                continue;
            }

            // A time that did not match is still a schedule line, not a setting:
            // the message should name the missing piece, not an unknown key.
            if (Character.isDigit(linha.charAt(0))) {
                erro(erros, numero, "expected [days ]HH:MM-HH:MM block");
                continue;
            }

            String chave = chaveDaLinha(linha);
            if (chave != null) {
                if (!CHAVES.contains(chave)) {
                    erro(erros, numero,
                            "unknown setting '" + chave + "' (use dnd, libera or esconde)");
                    continue;
                }
                if (secao != Secao.BLOCO || aberto == null) {
                    erro(erros, numero, "setting outside a block");
                    continue;
                }
                aplicar(linha, chave, aberto, numero, erros);
                continue;
            }

            erro(erros, numero, "expected [days ]HH:MM-HH:MM block");
        }
        fecharBloco(aberto, blocos, erros);

        List<Rotina> normais = validar(normal, blocos, erros);
        List<Rotina> pausas = validar(pausa, blocos, erros);
        erros.sort(Comparator.comparingInt(e -> e.linha));

        List<String> mensagens = new ArrayList<>(erros.size());
        for (Erro erro : erros) {
            mensagens.add(erro.mensagem);
        }
        return new Agenda(blocos, normais, pausas, mensagens);
    }

    @Nullable
    private static EntradaLida lerEntrada(@NonNull Matcher entrada, int numero,
                                          @NonNull List<Erro> erros) {
        Set<DayOfWeek> dias = Dias.TODOS;
        String diasTexto = entrada.group(1);
        if (diasTexto != null) {
            Set<DayOfWeek> lidos = Dias.deTexto(diasTexto);
            if (lidos == null) {
                erro(erros, numero, "invalid days '" + diasTexto + "'");
                return null;
            }
            dias = lidos;
        }
        int inicio = Minutos.deTexto(entrada.group(2), false);
        int fim = Minutos.deTexto(entrada.group(3), true);
        if (inicio < 0 || fim < 0) {
            erro(erros, numero, "time outside 00:00-24:00");
            return null;
        }
        if (inicio == fim) {
            erro(erros, numero, "block with zero duration");
            return null;
        }
        String nome = entrada.group(4).trim();
        if (nome.isEmpty()) {
            erro(erros, numero, "expected [days ]HH:MM-HH:MM block");
            return null;
        }
        return new EntradaLida(numero, new Rotina(dias, inicio, fim, nome));
    }

    private static void fecharBloco(@Nullable Montagem aberto,
                                    @NonNull Map<String, Perfil> blocos,
                                    @NonNull List<Erro> erros) {
        if (aberto == null || aberto.duplicado) {
            return;
        }
        if (aberto.vazio()) {
            erro(erros, aberto.linha,
                    "block '" + aberto.nome + "' does nothing; add dnd, libera or esconde");
            return;
        }
        blocos.put(aberto.nome, aberto.perfil());
    }

    @NonNull
    private static List<Rotina> validar(@NonNull List<EntradaLida> entradas,
                                        @NonNull Map<String, Perfil> blocos,
                                        @NonNull List<Erro> erros) {
        List<Rotina> validas = new ArrayList<>(entradas.size());
        for (EntradaLida entrada : entradas) {
            if (!blocos.containsKey(entrada.rotina.perfil)) {
                erro(erros, entrada.linha, "unknown block '" + entrada.rotina.perfil + "'");
                continue;
            }
            validas.add(entrada.rotina);
        }
        return validas;
    }

    private static void aplicar(@NonNull String linha, @NonNull String chave,
                                @NonNull Montagem montagem, int numero,
                                @NonNull List<Erro> erros) {
        String valor = linha.substring(linha.indexOf(':') + 1).trim();
        if ("dnd".equals(chave)) {
            NivelDnd nivel = NivelDnd.deTexto(valor);
            if (nivel == null) {
                erro(erros, numero, "use nada, alarmes, prioridade or nao mexer");
                return;
            }
            montagem.dnd = nivel;
            return;
        }
        adicionar("libera".equals(chave) ? montagem.libera : montagem.esconde, valor);
    }

    private static void adicionar(@NonNull List<String> destino, @NonNull String valor) {
        for (String nome : valor.split(",")) {
            String limpo = nome.trim();
            if (!limpo.isEmpty() && !destino.contains(limpo)) {
                destino.add(limpo);
            }
        }
    }

    /**
     * The key of a setting line: the word before the colon. Returns it even when
     * it is not a key the parser knows, so the error can name the word instead of
     * saying "expected a time block".
     */
    @Nullable
    static String chaveDaLinha(@NonNull String linha) {
        String limpa = linha.trim();
        int doisPontos = limpa.indexOf(':');
        if (doisPontos <= 0) {
            return null;
        }
        String candidata = NivelDnd.semAcento(limpa.substring(0, doisPontos));
        return candidata.isEmpty() || candidata.contains(" ") ? null : candidata;
    }

    private static void erro(@NonNull List<Erro> erros, int linha, @NonNull String mensagem) {
        erros.add(new Erro(linha, "line " + linha + ": " + mensagem));
    }

    private enum Secao {
        NENHUMA, NORMAL, PAUSA, BLOCO
    }

    private static final class Erro {
        final int linha;
        final String mensagem;

        Erro(int linha, @NonNull String mensagem) {
            this.linha = linha;
            this.mensagem = mensagem;
        }
    }

    private static final class EntradaLida {
        final int linha;
        final Rotina rotina;

        EntradaLida(int linha, @NonNull Rotina rotina) {
            this.linha = linha;
            this.rotina = rotina;
        }
    }

    /** A block being read: the parser fills it as the lines come. */
    private static final class Montagem {
        final String nome;
        final int linha;
        NivelDnd dnd = NivelDnd.NAO_MEXER;
        final List<String> libera = new ArrayList<>();
        final List<String> esconde = new ArrayList<>();
        boolean duplicado;

        Montagem(@NonNull String nome, int linha) {
            this.nome = nome;
            this.linha = linha;
        }

        boolean vazio() {
            return dnd == NivelDnd.NAO_MEXER && libera.isEmpty() && esconde.isEmpty();
        }

        @NonNull
        Perfil perfil() {
            return new Perfil(nome, dnd, libera, esconde);
        }
    }
}
