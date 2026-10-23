package com.minimal.launcher;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/**
 * Aplica o tema em um único lugar: cor de fundo e cor de texto sólidas (nunca
 * o papel de parede), edge-to-edge, barras do sistema e insets. No modo noturno
 * os combos são invertidos: um visual "confortável" serve para o dia e a noite.
 */
public final class ThemeHelper {

    private ThemeHelper() {
    }

    /**
     * Piso da faixa reservada ao gesto do sistema, em dp. O inset reportado
     * mede só a barra, uns 24dp, menos que a área que o sistema trata como
     * gesto: sem o piso o arrasto nasce na zona sensível e disputa com ele.
     */
    private static final int SYSTEM_GESTURE_MARGIN_DP = 48;

    /** Aviso de que o teclado apareceu ou sumiu. */
    public interface KeyboardListener {
        void onKeyboardVisibilityChanged(boolean visible);
    }

    /** Deve ser chamado antes de super.onCreate. */
    public static void applyNightMode(@NonNull AppCompatActivity activity) {
        // Segue o sistema: as cores são resolvidas por isDark(), que inverte o combo. Fixo em dark/light cortaria a paleta.
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    /**
     * O tema efetivo é escuro? Vem do modo noturno do sistema, e não da cor do
     * combo: todos os combos são claros por definição, e é a inversão deles que
     * produz a noite.
     */
    public static boolean isDark(@NonNull Context context) {
        int mode = context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    /** Brightness luminosa (0.299R + 0.587G + 0.114B). Usada em testes. */
    public static int getBrightness(int rgb) {
        int r = Color.red(rgb);
        int g = Color.green(rgb);
        int b = Color.blue(rgb);
        return (int) (0.299 * r + 0.587 * g + 0.114 * b);
    }

    public static int getHomeBackgroundColor(@NonNull Context context) {
        return homeOf(context)[0];
    }

    public static int getHomeForegroundColor(@NonNull Context context) {
        return homeOf(context)[1];
    }

    public static int getSearchBackgroundColor(@NonNull Context context) {
        return searchOf(context)[0];
    }

    public static int getSearchForegroundColor(@NonNull Context context) {
        return searchOf(context)[1];
    }

    public static int getSearchBarBorderColor(@NonNull Context context) {
        return searchOf(context)[3];
    }

    /**
     * Placeholder da busca. Mantém o tom recuado, mas nunca abaixo de 4.5:1: com
     * fundo escuro a cor é puxada em direção ao texto real. De dia vale o
     * valor do arquivo.
     */
    public static int getSearchPlaceholderColor(@NonNull Context context) {
        int[] palette = searchOf(context);
        if (getBrightness(palette[0]) >= 128) {
            return palette[2];
        }
        return blend(palette[2], palette[1], 0.40f);
    }

    /**
     * Par fundo/texto da tela inicial, já na variante que vale agora. Combos
     * escuros por natureza — o OLED — não são invertidos, eles trocam de
     * variante: de dia a clara declarada, à noite a escura.
     */
    @NonNull
    private static int[] homeOf(@NonNull Context context) {
        int index = colorIndex(context);
        if (!isDark(context) && ColorCombo.isDarkNative(index)) {
            // Sem essa troca, um painel OLED ficaria preto sob a luz do dia.
            return ColorCombo.getCombosDay()[index];
        }
        if (isDark(context) && !ColorCombo.isDarkNative(index)) {
            return new int[]{
                    invert(ColorCombo.getCombos()[index][0]),
                    invert(ColorCombo.getCombos()[index][1]),
            };
        }
        return ColorCombo.getCombos()[index];
    }

    /** Mesmo raciocínio de homeOf, para a paleta da busca. */
    @NonNull
    private static int[] searchOf(@NonNull Context context) {
        int index = colorIndex(context);
        if (!isDark(context) && ColorCombo.isDarkNative(index)) {
            return ColorCombo.getSearchBarsDay()[index];
        }
        if (isDark(context) && !ColorCombo.isDarkNative(index)) {
            int[] base = ColorCombo.getSearchBars()[index];
            return new int[]{
                    invert(base[0]), invert(base[1]), invert(base[2]), invert(base[3]),
            };
        }
        return ColorCombo.getSearchBars()[index];
    }

    /**
     * A tela que o usuário está vendo é escura? Basta uma das duas: o modo
     * noturno do sistema, ou um combo escuro por natureza. Os ícones das barras
     * dependem disto — claro sobre preto some.
     */
    public static boolean isDarkSurface(@NonNull Context context) {
        return ColorCombo.isDarkNative(colorIndex(context)) || isDark(context);
    }

    /** Índice do combo ativo, sempre dentro dos limites conhecidos. */
    private static int colorIndex(@NonNull Context context) {
        int index = new Prefs(context).getColorCombo();
        return Math.max(0, Math.min(ColorCombo.COUNT - 1, index));
    }

    private static int invert(int rgb) {
        return 0xFF000000 | (~rgb & 0x00FFFFFF);
    }

    /** Mistura linear de from em direção a to. */
    private static int blend(int from, int to, float amount) {
        int a = from & 0x00FFFFFF;
        int b = to & 0x00FFFFFF;
        int r = Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * amount);
        int g = Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * amount);
        int bl = Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * amount);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    /** Pinta a tela toda: fundo e cor de texto dos TextViews da árvore. */
    public static void paint(@NonNull Context context, @NonNull View root, boolean isSearch) {
        if (isSearch) {
            root.setBackgroundColor(getSearchBackgroundColor(context));
            paintSearchTree(root, getSearchForegroundColor(context));
        } else {
            root.setBackgroundColor(getHomeBackgroundColor(context));
            paintTree(root, getHomeForegroundColor(context));
        }
    }

    /**
     * Pinta a tela e a janela em volta dela. A janela também, porque o
     * windowBackground herdado do AppCompat é um cinza escuro que não é cor de
     * nenhum combo, e no deslize é a janela que aparece antes do conteúdo.
     */
    public static void paint(@NonNull AppCompatActivity activity,
                             @NonNull View root,
                             boolean isSearch) {
        paint((Context) activity, root, isSearch);
        activity.getWindow().setBackgroundDrawable(new ColorDrawable(
                isSearch
                        ? getSearchBackgroundColor(activity)
                        : getHomeBackgroundColor(activity)));
    }

    private static void paintTree(@NonNull View view, int foreground) {
        if (view instanceof TextView) {
            TextView text = (TextView) view;
            if (text.getHint() != null) {
                text.setHintTextColor(foreground);
            }
            text.setTextColor(foreground);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int index = 0; index < group.getChildCount(); index++) {
                paintTree(group.getChildAt(index), foreground);
            }
        }
    }

    /** Igual, mas a barra de busca mantém as cores que a activity definiu. */
    private static void paintSearchTree(@NonNull View view, int foreground) {
        if (view instanceof EditText) {
            // Barra de pesquisa: as cores são definidas explicitamente na activity.
            return;
        }
        if (view instanceof TextView) {
            TextView text = (TextView) view;
            text.setTextColor(foreground);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int index = 0; index < group.getChildCount(); index++) {
                paintSearchTree(group.getChildAt(index), foreground);
            }
        }
    }

    /**
     * Retângulo arredondado com preenchimento e borda.
     * O inset faz a borda ficar visível na espessura correta.
     */
    public static Drawable createRoundedRectDrawable(@NonNull Context context,
                                                     int bgColor, int borderColor) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(context, 12));

        GradientDrawable border = new GradientDrawable();
        border.setColor(borderColor);
        border.setCornerRadius(dp(context, 12));
        border.setStroke(dp(context, 2), borderColor);

        Drawable[] layers = {border, bg};
        LayerDrawable result = new LayerDrawable(layers);
        int inset = dp(context, 2);
        result.setLayerInset(0, inset, inset, inset, inset);
        return result;
    }

    /**
     * Edge-to-edge de verdade: a activity desenha sob as barras, que ficam
     * transparentes. O respiro vem dos insets, com folga extra em dp. O cutout
     * entra junto das barras para o relógio nunca ficar sob a câmera.
     */
    public static void applyInsets(@NonNull AppCompatActivity activity,
                                   @NonNull View root,
                                   int sideDp,
                                   int topDp,
                                   int bottomDp) {
        applyInsets(activity, root, sideDp, topDp, bottomDp, null);
    }

    /**
     * Mesma coisa, avisa quem precisar saber quando o teclado aparece ou some.
     * A busca depende disso: o teclado é requisito da tela, e o aviso vem dos
     * insets, não de temporizador — o único jeito de ver "está subindo".
     */
    public static void applyInsets(@NonNull AppCompatActivity activity,
                                   @NonNull View root,
                                   int sideDp,
                                   int topDp,
                                   int bottomDp,
                                   @Nullable KeyboardListener keyboardListener) {
        applyInsets(activity, root, sideDp, topDp, bottomDp, keyboardListener, false);
    }

    /**
     * Mesma coisa, e ainda reservando o espaço do teclado. Só a busca reserva:
     * lá o teclado é requisito da tela e cobre a tela nos dois sentidos. A área
     * reservada é a maior entre barra e teclado, não a soma: o teclado já cobre
     * a barra de navegação.
     */
    public static void applyInsets(@NonNull AppCompatActivity activity,
                                   @NonNull View root,
                                   int sideDp,
                                   int topDp,
                                   int bottomDp,
                                   @Nullable KeyboardListener keyboardListener,
                                   boolean reservarParaTeclado) {
        Window window = activity.getWindow();
        WindowCompat.setDecorFitsSystemWindows(window, false);
        final int side = dp(root, sideDp);
        final int top = dp(root, topDp);
        final int bottom = dp(root, bottomDp);

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            int teclado = reservarParaTeclado
                    ? windowInsets.getInsets(WindowInsetsCompat.Type.ime()).bottom
                    : 0;
            // O recorte da tela fica de um lado só na paisagem, e o conteúdo
            // centralizado na caixa com padding não sairia no meio da tela. O
            // maior dos dois lados nos dois lados resolve, e em pé não muda nada.
            int lateral = Math.max(bars.left, bars.right) + side;
            view.setPadding(
                    lateral,
                    bars.top + top,
                    lateral,
                    LauncherUtils.bottomInsetPx(bars.bottom, teclado, bottom));

            // A faixa de gesto do sistema não é a barra: por gesto a barra é uma alça fininha e a área sensível é bem maior.
            if (view instanceof EdgeGestureLayout) {
                Insets gestures = windowInsets.getInsets(
                        WindowInsetsCompat.Type.systemGestures());
                Insets nav = windowInsets.getInsets(
                        WindowInsetsCompat.Type.navigationBars());
                int reported = Math.max(gestures.bottom, nav.bottom);
                ((EdgeGestureLayout) view).setBottomGestureExclusion(
                        Math.max(reported, dp(view, SYSTEM_GESTURE_MARGIN_DP)));
            }

            if (keyboardListener != null) {
                keyboardListener.onKeyboardVisibilityChanged(
                        windowInsets.isVisible(WindowInsetsCompat.Type.ime()));
            }
            return windowInsets;
        });
        root.requestApplyInsets();
    }

    /**
     * Modo imersivo: as barras ficam escondidas e só aparecem ao puxar de cima
     * ou de baixo (BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE). Assim as
     * notificações continuam aparecendo sem acesso especial do launcher.
     */
    public static void applySystemBars(@NonNull AppCompatActivity activity) {
        Window window = activity.getWindow();
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(window, window.getDecorView());
        boolean dark = isDarkSurface(activity);

        controller.setSystemBarsBehavior(
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        controller.hide(WindowInsetsCompat.Type.systemBars());

        controller.setAppearanceLightStatusBars(!dark);
        controller.setAppearanceLightNavigationBars(!dark);
    }

    public static int dp(@NonNull View view, int value) {
        return Math.round(value * view.getResources().getDisplayMetrics().density);
    }

    public static int dp(@NonNull Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
