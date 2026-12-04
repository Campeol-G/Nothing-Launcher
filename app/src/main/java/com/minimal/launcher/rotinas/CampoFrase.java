package com.minimal.launcher.rotinas;

import android.content.Context;
import android.text.InputType;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.AppCompatEditText;

/**
 * The field of the friction dialog. The point is to write the phrase, not to
 * paste it: suggestions, selection and the paste items are all turned off. The
 * field is still a normal editor — backspace and the keyboard work.
 */
public final class CampoFrase extends AppCompatEditText {

    public CampoFrase(@NonNull Context context) {
        super(context);
        setSingleLine(true);
        setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        setLongClickable(false);
        setTextIsSelectable(false);
        setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
    }

    @Override
    public boolean onTextContextMenuItem(int id) {
        if (id == android.R.id.paste || id == android.R.id.pasteAsPlainText) {
            return false;
        }
        return super.onTextContextMenuItem(id);
    }
}
