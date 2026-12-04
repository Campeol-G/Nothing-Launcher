package com.minimal.launcher;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class AnimationGateTest {

    @Test public void defaultIsOnAndGateRespectsPref() {
        assertTrue(AnimationGate.deveAnimar(true));
        assertFalse(AnimationGate.deveAnimar(false));
    }
}
