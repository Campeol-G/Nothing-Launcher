package com.minimal.launcher.recents;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * O que a tela faz com a lista de apps abertos depois que o sistema a devolveu.
 *
 * A ordem agora é a do sistema, não o histórico de uso, e dispensar é
 * decisão da pessoa: o app fica fora até ela mandar de volta.
 */
public class RecentRankerTest {

    private static Map<String, Long> dismissed(String... packages) {
        Map<String, Long> map = new java.util.LinkedHashMap<>();
        for (String p : packages) {
            map.put(p, 1000L);
        }
        return map;
    }

    @Test public void mantemAOrdemDoSistema() {
        List<String> result = RecentRanker.apply(
                Arrays.asList("com.discord", "com.android.chrome", "com.whatsapp"),
                Collections.emptyMap(), Collections.emptyMap());
        assertEquals(Arrays.asList("com.discord", "com.android.chrome", "com.whatsapp"), result);
    }

    @Test public void escondeODispensado() {
        List<String> result = RecentRanker.apply(
                Arrays.asList("com.discord", "com.android.chrome", "com.whatsapp"),
                dismissed("com.android.chrome"), Collections.emptyMap());
        assertEquals(Arrays.asList("com.discord", "com.whatsapp"), result);
    }

    @Test public void esconderUmNaoMexeNosOutros() {
        List<String> result = RecentRanker.apply(
                Arrays.asList("com.a", "com.b", "com.c"),
                dismissed("com.b"), Collections.emptyMap());
        assertEquals(Arrays.asList("com.a", "com.c"), result);
    }

    @Test public void dispensadoVoltaQuandoSomeDaDispensa() {
        // Contrafluxo do "limpar tudo": nada é mais descartado, então tudo volta.
        List<String> result = RecentRanker.apply(
                Arrays.asList("com.a", "com.b"),
                Collections.emptyMap(), Collections.emptyMap());
        assertEquals(Arrays.asList("com.a", "com.b"), result);
    }

    @Test public void pacoteRepetidoApareceUmaVezNaPosicaoMaisRecente() {
        // A lista crua pode vir com o mesmo pacote duas vezes (duas tasks); a
        // primeira ocorrência é a task mais recente, que é a que a pessoa quer.
        List<String> result = RecentRanker.apply(
                Arrays.asList("com.a", "com.b", "com.a", "com.c"),
                Collections.emptyMap(), Collections.emptyMap());
        assertEquals(Arrays.asList("com.a", "com.b", "com.c"), result);
    }

    @Test public void listaVaziaDevolveListaVazia() {
        assertTrue(RecentRanker.apply(Collections.emptyList(), Collections.emptyMap(), Collections.emptyMap()).isEmpty());
    }

    @Test public void appReabertoDepoisDaDispensaVolta() {
        // A dispensa guarda o INSTANTE, não só o pacote: sem ele não há como
        // saber se a task é de antes ou de depois do descarte.
        Map<String, Long> dismissedAt = new java.util.HashMap<>();
        dismissedAt.put("com.a", 1000L);
        // Task de antes da dispensa (active 500): continua fora.
        Map<String, Long> ativaAntes = Collections.singletonMap("com.a", 500L);
        // A pessoa reabriu depois (active 1500): volta sozinho.
        Map<String, Long> ativaDepois = Collections.singletonMap("com.a", 1500L);

        List<String> antes = RecentRanker.apply(
                Arrays.asList("com.a"), dismissedAt, ativaAntes);
        List<String> depois = RecentRanker.apply(
                Arrays.asList("com.a"), dismissedAt, ativaDepois);
        assertEquals(Collections.emptyList(), antes);
        assertEquals(Collections.singletonList("com.a"), depois);
    }
}
