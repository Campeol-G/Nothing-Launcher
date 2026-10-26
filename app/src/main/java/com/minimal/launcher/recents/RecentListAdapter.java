package com.minimal.launcher.recents;

import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.minimal.launcher.FontCombo;
import com.minimal.launcher.LauncherUtils;
import com.minimal.launcher.Prefs;
import com.minimal.launcher.R;
import com.minimal.launcher.ThemeHelper;
import com.minimal.launcher.apps.AppEntry;

import java.util.ArrayList;
import java.util.List;

/**
 * The recents screen row: the app name and the X that takes it out of there.
 *
 * A separate adapter from AppListAdapter because there the row is a single name,
 * and this one has two. It mirrors the dominant hand: always putting the X on the
 * right would look simpler, but it would sit glued to the name in one case and
 * loose in the middle of the screen in the other.
 */
public final class RecentListAdapter extends RecyclerView.Adapter<RecentListAdapter.ViewHolder> {

    /** What the screen needs to know about what the user did on a row. */
    public interface Callback {

        /** Tap on the name: open the app. */
        void onAppClick(@NonNull AppEntry entry);

        /** Tap on the X: take the app off the list. */
        void onDismiss(@NonNull AppEntry entry, int position);
    }

    private final List<AppEntry> items = new ArrayList<>();
    @Nullable
    private final Callback callback;
    private final float baseTextSizePx;
    private final float fontScale;
    private final int textColor;
    private final int paddingPx;
    private final float dismissTextSizePx;

    private int textGravity;
    /** The X sits at the end, and the name touches the opposite end. */
    private boolean dismissOnEnd;

    public RecentListAdapter(@NonNull Context context,
                             @NonNull List<AppEntry> source,
                             @Nullable Callback callback) {
        this.callback = callback;
        items.addAll(source);

        Prefs prefs = new Prefs(context);
        // Deliberately opposite: separated, the whole area between name and X
        // opens the app and the X becomes a fixed target; together, the finger
        // would have to hit two targets.
        boolean centered = Prefs.ALIGN_CENTER.equals(prefs.getDominantHand());
        // With the list centered, the X sits at the right end: that is where the
        // hand finds it.
        this.dismissOnEnd = centered || Prefs.ALIGN_RIGHT.equals(prefs.getDominantHand());
        this.textGravity = centered ? Gravity.CENTER : (dismissOnEnd ? Gravity.START : Gravity.END);
        this.fontScale = LauncherUtils.getFontScale(context);
        this.paddingPx = context.getResources().getDimensionPixelSize(R.dimen.recent_row_padding);
        this.dismissTextSizePx = context.getResources().getDimension(R.dimen.recent_dismiss_size);
        this.baseTextSizePx = context.getResources().getDimension(R.dimen.recent_app_name_size);
        // The color comes from here, not from ThemeHelper.paint(): the rows are
        // born when the RecyclerView populates, after any tree painting.
        this.textColor = ThemeHelper.getHomeForegroundColor(context);
    }

    public void setItems(@NonNull List<AppEntry> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    /**
     * Removes the row at the given position, after the X was pressed or the finger
     * dragged it out. `notifyItemRemoved` and not `notifyDataSetChanged`: warning
     * "the whole list changed" cancels the exit animation.
     */
    public void removeAt(int position) {
        if (position < 0 || position >= items.size()) {
            return;
        }
        items.remove(position);
        notifyItemRemoved(position);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_recent_app, parent, false);
        return new ViewHolder((LinearLayout) view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        final AppEntry entry = items.get(position);
        TextView name = holder.name;
        TextView dismiss = holder.dismiss;

        name.setText(entry.label);
        name.setTextSize(TypedValue.COMPLEX_UNIT_PX, baseTextSizePx * fontScale);
        name.setPadding(0, paddingPx, 0, paddingPx);
        name.setGravity(textGravity);
        name.setTextColor(textColor);
        name.setTypeface(FontCombo.getInterfaceFont(name.getContext()));

        {
            dismiss.setVisibility(View.VISIBLE);
            // The X is secondary information: it recedes without disappearing,
            // the same 0.7 as in settings.
            dismiss.setTextSize(TypedValue.COMPLEX_UNIT_PX, dismissTextSizePx * fontScale);
            dismiss.setTextColor(textColor);
            dismiss.setTypeface(FontCombo.getInterfaceFont(dismiss.getContext()));
            dismiss.setAlpha(0.7f);
            // Without this the screen reader announces the glyph by name.
            dismiss.setContentDescription(
                    dismiss.getContext().getString(R.string.recent_dismiss_description));
            applyDismissSide(holder);
            dismiss.setOnClickListener(v -> {
                if (callback != null) {
                    int current = holder.getBindingAdapterPosition();
                    if (current != RecyclerView.NO_POSITION) {
                        callback.onDismiss(entry, current);
                    }
                }
            });
        }

        // The click is on the ROW, not the name: requiring the thumb to hit the
        // text, and not the empty space beside it, would be precision it does not
        // have.
        holder.row.setOnClickListener(v -> {
            if (callback != null) {
                callback.onAppClick(entry);
            }
        });
    }

    /**
     * Places the X at the end opposite the dominant hand. The child order in a
     * LinearLayout is fixed in XML, so flipping the X's side means reordering the
     * two children; reordering by adapter position would mix up the name/X pair.
     */
    private void applyDismissSide(@NonNull ViewHolder holder) {
        LinearLayout row = holder.row;
        int wantedIndex = dismissOnEnd ? 1 : 0;
        if (row.getChildAt(wantedIndex) == holder.dismiss) {
            return;
        }
        row.removeView(holder.dismiss);
        row.addView(holder.dismiss, wantedIndex);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final LinearLayout row;
        final TextView name;
        final TextView dismiss;

        ViewHolder(LinearLayout row) {
            super(row);
            this.row = row;
            this.name = row.findViewById(R.id.recent_app_name);
            this.dismiss = row.findViewById(R.id.recent_app_dismiss);
            name.setElegantTextHeight(true);
        }
    }
}
