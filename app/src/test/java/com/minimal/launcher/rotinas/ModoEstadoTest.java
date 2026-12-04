package com.minimal.launcher.rotinas;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** The id that separates "the phone forgot" from "somebody chose this". */
public class ModoEstadoTest {

    @Test public void idVemDaContagemDeBootDoSistema() {
        assertEquals(223L, ModoEstado.bootIdDeContagem(223));
    }

    @Test public void semContagemNaoInventaUmId() {
        assertEquals(0L, ModoEstado.bootIdDeContagem(0));
        assertEquals(0L, ModoEstado.bootIdDeContagem(-1));
    }
}
