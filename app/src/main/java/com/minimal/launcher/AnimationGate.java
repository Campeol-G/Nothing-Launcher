package com.minimal.launcher;

import android.content.Context;

import androidx.annotation.NonNull;

/** Whether screen animations run. Pure gate so the toggle is testable on JVM. */
public final class AnimationGate {

    private AnimationGate() {
    }

    public static boolean deveAnimar(boolean prefLigada) {
        return prefLigada;
    }

    public static boolean deveAnimar(@NonNull Context context) {
        return new Prefs(context).isAnimacoesLigadas();
    }
}
