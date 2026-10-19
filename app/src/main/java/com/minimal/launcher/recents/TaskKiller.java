package com.minimal.launcher.recents;

import androidx.annotation.NonNull;

import java.util.List;

/**
 * Encerrar apps. Só isso — o X da tela de recentes é o que tira o app da
 * lista. Encerrar é o bônus e pode não vir: app de sistema não morre com
 * `force-stop`, e sem Shizuku nada é encerrado. Nada disso é falha, e é por
 * isso que a interface não devolve sucesso.
 */
public interface TaskKiller {

    /** Dá para encerrar agora? Só decide; não pendura isso na tela. */
    boolean isAvailable();

    /** Melhor esforço: some, não lança, e não devolve sucesso. */
    void kill(@NonNull String packageName);

    /** Melhor esforço, como kill. */
    void killAll(@NonNull List<String> packageNames);
}