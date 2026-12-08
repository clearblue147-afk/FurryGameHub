package com.clearblue.videoaudioextractor;

import android.content.Context;
import android.text.Editable;
import android.util.AttributeSet;
import android.content.DialogInterface;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Switch;
import android.widget.TextView;

/** setText 即翻译的 TextView，插件里所有自绘文字都走这里。 */
class TrTextView extends TextView {
    public TrTextView(Context c) { super(c); }
    public TrTextView(Context c, AttributeSet a) { super(c, a); }
    @Override public void setText(CharSequence text, BufferType type) {
        super.setText(Tr.t(getContext(), text), type);
    }
}

class TrEditText extends EditText {
    public TrEditText(Context c) { super(c); }
    @Override public void setText(CharSequence text, BufferType type) {
        super.setText(Tr.t(getContext(), text), type);
    }
}

class TrCheckBox extends CheckBox {
    public TrCheckBox(Context c) { super(c); }
    @Override public void setText(CharSequence text, BufferType type) {
        super.setText(Tr.t(getContext(), text), type);
    }
}

class TrSwitch extends Switch {
    public TrSwitch(Context c) { super(c); }
    @Override public void setText(CharSequence text, BufferType type) {
        super.setText(Tr.t(getContext(), text), type);
    }
}

/** 对话框标题、正文、按钮和列表项统一翻译。 */
class TrAlertDialogBuilder extends android.app.AlertDialog.Builder {
    public TrAlertDialogBuilder(Context c) { super(c); }
    @Override public android.app.AlertDialog.Builder setTitle(CharSequence title) {
        return super.setTitle(Tr.t(getContext(), title));
    }
    @Override public android.app.AlertDialog.Builder setMessage(CharSequence message) {
        return super.setMessage(Tr.t(getContext(), message));
    }
    @Override public android.app.AlertDialog.Builder setPositiveButton(CharSequence text, DialogInterface.OnClickListener l) {
        return super.setPositiveButton(Tr.t(getContext(), text), l);
    }
    @Override public android.app.AlertDialog.Builder setNegativeButton(CharSequence text, DialogInterface.OnClickListener l) {
        return super.setNegativeButton(Tr.t(getContext(), text), l);
    }
    @Override public android.app.AlertDialog.Builder setNeutralButton(CharSequence text, DialogInterface.OnClickListener l) {
        return super.setNeutralButton(Tr.t(getContext(), text), l);
    }
    @Override public android.app.AlertDialog.Builder setItems(CharSequence[] items, DialogInterface.OnClickListener l) {
        CharSequence[] out = new CharSequence[items.length];
        for (int i = 0; i < items.length; i++) out[i] = Tr.t(getContext(), items[i]);
        return super.setItems(out, l);
    }
    @Override public android.app.AlertDialog.Builder setSingleChoiceItems(CharSequence[] items, int checked, DialogInterface.OnClickListener l) {
        CharSequence[] out = new CharSequence[items.length];
        for (int i = 0; i < items.length; i++) out[i] = Tr.t(getContext(), items[i]);
        return super.setSingleChoiceItems(out, checked, l);
    }
    @Override public android.app.AlertDialog.Builder setMultiChoiceItems(CharSequence[] items, boolean[] checked, DialogInterface.OnMultiChoiceClickListener l) {
        CharSequence[] out = new CharSequence[items.length];
        for (int i = 0; i < items.length; i++) out[i] = Tr.t(getContext(), items[i]);
        return super.setMultiChoiceItems(out, checked, l);
    }
}
