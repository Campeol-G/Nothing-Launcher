package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

/** A block's identity and its "does nothing" case. */
public class PerfilTest {

    @Test public void vazioSoQuandoNaoMexeEmNada() {
        assertTrue(new Perfil("livre", NivelDnd.NAO_MEXER,
                Collections.emptyList(), Collections.emptyList()).vazio());
        assertFalse(new Perfil("silencio", NivelDnd.ALARMES,
                Collections.emptyList(), Collections.emptyList()).vazio());
        assertFalse(new Perfil("apps", NivelDnd.NAO_MEXER,
                Collections.singletonList("telefone"), Collections.emptyList()).vazio());
    }

    @Test public void assinaturaIgnoraOrdemEMaiusculas() {
        Perfil a = new Perfil("a", NivelDnd.ALARMES,
                Arrays.asList("Instagram", "Telefone"), Collections.emptyList());
        Perfil b = new Perfil("b", NivelDnd.ALARMES,
                Arrays.asList(" telefone ", "INSTAGRAM"), Collections.emptyList());
        Perfil c = new Perfil("c", NivelDnd.ALARMES,
                Arrays.asList("Instagram", "Telefone"), Collections.singletonList("tiktok"));

        assertEquals(a.assinatura(), b.assinatura());
        assertNotEquals(a.assinatura(), c.assinatura());
    }
}
