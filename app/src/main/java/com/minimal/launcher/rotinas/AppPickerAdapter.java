package com.minimal.launcher.rotinas;

import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.minimal.launcher.FontCombo;
import com.minimal.launcher.LauncherUtils;
import com.minimal.launcher.R;
import com.minimal.launcher.ThemeHelper;
import com.minimal.launcher.apps.AppEntry;

import java.util.ArrayList;
import java.util.List;

/**
 * One app per row with three states: free, allowed by the profile, hidden by it.
 * The state is a word, not a color or an icon — every other screen in this app
 * says what it means in text, and this one has one more thing to say.
 */
public final class AppPickerAdapter extends RecyclerView.Adapter<AppPickerAdapter.ViewHolder> {

    public static final int LIVRE = 0;
    public static final int LIBERA = 1;
    public static final int ESCONDE = 2;
    /** A safe app: shown so the list is honest, never cycled or written. */
    public static final int PROTEGIDO = 3;

    public interface Callback {
        /** The row was tapped: the caller decides what the next state is. */
        void onCycle(int position, @NonNull AppEntry entry, int estadoAtual);
    }

    /** An app and where it stands in the profile being edited. */
    public static final class Linha {
        @NonNull
        public final AppEntry entry;
        public int estado;

        Linha(@NonNull AppEntry entry, int estado) {
            this.entry = entry;
            this.estado = estado;
        }
    }

    private final List<Linha> linhas = new ArrayList<>();
    @Nullable
    private final Callback callback;
    private final float baseTextSizePx;
    private final float fontScale;
    private final int textColor;

    public AppPickerAdapter(@NonNull Context context, @NonNull List<Linha> origem,
                           @Nullable Callback callback) {
        this.callback = callback;
        this.linhas.addAll(origem);
        this.fontScale = LauncherUtils.getFontScale(context);
        this.baseTextSizePx = context.getResources().getDimension(R.dimen.app_name_size);
        this.textColor = ThemeHelper.getHomeForegroundColor(context);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_app_name, parent, false);
        return new ViewHolder((TextView) view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Linha linha = linhas.get(position);
        TextView text = holder.text;
        int estado = linha.estado;
        if (estado == LIBERA) {
            text.setText(linha.entry.label + " · "
                    + text.getContext().getString(R.string.rotinas_apps_libera));
        } else if (estado == ESCONDE) {
            text.setText(linha.entry.label + " · "
                    + text.getContext().getString(R.string.rotinas_apps_esconde));
        } else if (estado == PROTEGIDO) {
            text.setText(linha.entry.label + " · "
                    + text.getContext().getString(R.string.rotinas_bloco_protegido));
        } else {
            text.setText(linha.entry.label);
        }
        text.setTextSize(TypedValue.COMPLEX_UNIT_PX, baseTextSizePx * fontScale);
        text.setTextColor(textColor);
        // The marked rows are the ones being chosen; the free ones step back.
        text.setAlpha(estado == LIVRE ? 0.55f : estado == PROTEGIDO ? 0.7f : 1f);
        text.setGravity(Gravity.START);
        text.setTypeface(FontCombo.getInterfaceFont(text.getContext()));

        text.setOnClickListener(v -> {
            // The position comes from the holder, not from the binding argument: the
            // list does not reorder today, but the row that was tapped is a fact.
            int atual = holder.getBindingAdapterPosition();
            if (linha.estado != PROTEGIDO && callback != null
                    && atual != RecyclerView.NO_POSITION) {
                callback.onCycle(atual, linha.entry, linha.estado);
            }
        });
        text.setOnLongClickListener(null);
    }

    /** The next state of a row, in the order the hint line promises. */
    public static int proximo(int estado) {
        if (estado == PROTEGIDO) {
            return PROTEGIDO;
        }
        return estado == LIVRE ? LIBERA : estado == LIBERA ? ESCONDE : LIVRE;
    }

    public void setEstado(int position, int estado) {
        if (estado == PROTEGIDO || position < 0 || position >= linhas.size()
                || linhas.get(position).estado == PROTEGIDO) {
            return;
        }
        linhas.get(position).estado = estado;
        notifyItemChanged(position);
    }

    public void setItems(@NonNull List<Linha> novas) {
        linhas.clear();
        linhas.addAll(novas);
        notifyDataSetChanged();
    }

    @Override
    public int getItemCount() {
        return linhas.size();
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final TextView text;

        ViewHolder(@NonNull TextView text) {
            super(text);
            this.text = text;
            text.setSingleLine(true);
            text.setElegantTextHeight(true);
        }
    }
}
