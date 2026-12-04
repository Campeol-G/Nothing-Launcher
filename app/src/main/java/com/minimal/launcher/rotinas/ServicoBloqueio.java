package com.minimal.launcher.rotinas;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ResolveInfo;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;

import androidx.annotation.NonNull;

import com.minimal.launcher.Log;

import java.util.List;

/**
 * The plan B when Shizuku is not running: a hidden app that opens is sent home.
 * It cannot suspend anything, so it acts on the window after the app is already
 * in front — enough to keep the block's promise without another permission.
 *
 * <p>The service does not keep a Context from an Activity and does not request
 * window content: it only needs the package name of the window that appeared.
 */
public final class ServicoBloqueio extends AccessibilityService {

    /** Two events for the same package in less than this are one launch. */
    private static final long ESPERA_MS = 750L;

    private String ultimoPacote;
    private long ultimoEm;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent evento) {
        if (evento == null
                || evento.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return;
        }
        CharSequence nome = evento.getPackageName();
        if (nome == null) {
            return;
        }
        String pacote = nome.toString();
        if (pacote.isEmpty() || pacote.equals(getPackageName())) {
            return;
        }
        long agora = SystemClock.elapsedRealtime();
        if (pacote.equals(ultimoPacote) && agora - ultimoEm < ESPERA_MS) {
            return;
        }
        ultimoPacote = pacote;
        ultimoEm = agora;

        // Cheap enough for the event rate: the resolved state is cached until the
        // minute or the text changes.
        Modo.Permissao permissao = Modo.agora(this);
        if (!permissao.estado.ativo() || permissao.permitido(pacote)) {
            return;
        }
        performGlobalAction(GLOBAL_ACTION_HOME);
        Log.modo("accessibility returned " + pacote);
    }

    @Override
    public void onInterrupt() {
        // Nothing to interrupt: the service reacts to windows, it holds no stream.
    }

    /**
     * Is this service enabled? The manager is the fast path, but some ROMs return
     * an empty list while the secure setting still names the service; the text is
     * the fallback, not the first answer.
     */
    public static boolean ativo(@NonNull Context context) {
        ComponentName alvo = new ComponentName(context, ServicoBloqueio.class);
        AccessibilityManager gerente = context.getSystemService(AccessibilityManager.class);
        if (gerente != null) {
            try {
                List<AccessibilityServiceInfo> servicos = gerente
                        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK);
                if (servicos != null) {
                    for (AccessibilityServiceInfo servico : servicos) {
                        ResolveInfo info = servico.getResolveInfo();
                        if (info != null && info.serviceInfo != null
                                && alvo.getPackageName().equals(info.serviceInfo.packageName)
                                && alvo.getClassName().equals(info.serviceInfo.name)) {
                            return true;
                        }
                    }
                }
            } catch (RuntimeException semServico) {
                // Fall through to the secure setting.
            }
        }

        String habilitados = Settings.Secure.getString(context.getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (habilitados == null || habilitados.isEmpty()) {
            return false;
        }
        for (String parte : habilitados.split(":")) {
            ComponentName componente = ComponentName.unflattenFromString(parte);
            if (alvo.equals(componente)) {
                return true;
            }
        }
        return false;
    }
}
