package com.minimal.launcher.recents;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * A única regra que impede o launcher de matar a si mesmo.
 *
 * Sem este teste a falha é um crash que só aparece com Shizuku ligado: o X na
 * linha do próprio launcher mata o processo que desenha a tela.
 */
public class TaskKillGuardTest {

    private static final String SELF = "com.minimal.launcher";

    @Test public void naoMataOProprioLauncher() {
        assertFalse(ShizukuTaskKiller.canKill(SELF, SELF));
    }

    @Test public void mataOsOutrosApps() {
        assertTrue(ShizukuTaskKiller.canKill("com.zhiliaoapp.musically", SELF));
        assertTrue(ShizukuTaskKiller.canKill("com.android.chrome", SELF));
    }

    @Test public void pacoteVazioNaoEEncerrado() {
        assertFalse(ShizukuTaskKiller.canKill("", SELF));
    }
}