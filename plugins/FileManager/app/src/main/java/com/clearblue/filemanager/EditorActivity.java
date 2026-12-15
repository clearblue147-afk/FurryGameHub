package com.clearblue.filemanager;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

/**
 * 内置文本编辑器：任何纯文本文件（代码、配置、md、csv、srt、日志…）都能打开、改、存。
 * 保存走「先写 .tmp 再顶替 + 留 .bak」的方式，不会把原文件写坏。
 */
public class EditorActivity extends Activity {

    public static final String EXTRA_PATH = "path";
    public static final int MAX_BYTES = 2 * 1024 * 1024;

    private Palette p;
    private File file;
    private EditText editor;
    private TextView stat;
    private boolean wrap = true;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
String t = LocaleHelper.theme(this);
        boolean dark = "dark".equals(t) || (!"light".equals(t) && Palette.systemDark(this));
        setTheme(dark ? R.style.Theme_FM_Dark : R.style.Theme_FM_Light);
        p = Palette.of(this);
        String path = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_PATH);
        if (path == null) {
            finish();
            return;
        }
        file = new File(path);
        setContentView(build());
        load();
    }

    private View build() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);

        LinearLayout bar = Ui.row(this);
        Ui.pad(bar, this, 12, 12, 12, 8);
        TextView back = Ui.tv(this, getString(R.string.action_back), 14, p.textSub);
        Ui.pad(back, this, 8, 6, 8, 6);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        bar.addView(back);

        LinearLayout titleBox = Ui.col(this);
        titleBox.setPadding(Ui.dp(this, 6), 0, 0, 0);
        TextView name = Ui.tv(this, file.getName(), 15, p.text, true);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        titleBox.addView(name);
        stat = Ui.tv(this, "", 11, p.textSub);
        titleBox.addView(stat);
        bar.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView save = Ui.tv(this, getString(R.string.editor_save), 13, p.onPrimary, true);
        Ui.pad(save, this, 14, 8, 14, 8);
        save.setBackground(Ui.bg(this, p.primary, 12));
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
            }
        });
        bar.addView(save);
        root.addView(bar);

        LinearLayout tools = Ui.row(this);
        Ui.pad(tools, this, 12, 0, 12, 8);
        tools.addView(chip(getString(R.string.editor_wrap), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                wrap = !wrap;
                applyWrap();
                toast(wrap ? R.string.editor_wrap_on : R.string.editor_wrap_off);
            }
        }));
        tools.addView(Ui.hspacer(this, 8));
        tools.addView(chip(getString(R.string.editor_revert), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                load();
            }
        }));
        tools.addView(Ui.hspacer(this, 8));
        tools.addView(chip(getString(R.string.editor_rename), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                promptRename();
            }
        }));
        if (Files.isHtml(file)) {
            tools.addView(Ui.hspacer(this, 8));
            tools.addView(chip(getString(R.string.editor_preview), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    // 先把当前改动落盘，再去看效果，省得预览的是旧内容
                    if (save()) HtmlActivity.start(EditorActivity.this, file);
                }
            }));
        }
        root.addView(tools);

        editor = new TrEditText(this);
        editor.setTextColor(p.text);
        editor.setHintTextColor(p.textSub);
        editor.setHint(getString(R.string.editor_hint));
        editor.setTextSize(13.5f);
        editor.setTypeface(Typeface.MONOSPACE);
        editor.setBackgroundColor(p.surface);
        editor.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editor.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        editor.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                updateStat();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        ScrollView sc = new ScrollView(this);
        sc.setFillViewport(true);
        sc.addView(editor, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(sc, scLp);
        return root;
    }

    private View chip(CharSequence label, View.OnClickListener l) {
        TextView t = Ui.tv(this, label, 12.5f, p.text);
        Ui.pad(t, this, 12, 7, 12, 7);
        t.setBackground(Ui.bg(this, p.chipBg, 11));
        t.setOnClickListener(l);
        Ui.clickable(this, t, p, 11);
        return t;
    }

    private void applyWrap() {
        editor.setHorizontallyScrolling(!wrap);
        editor.setSingleLine(false);
        if (!wrap) {
            editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            editor.setHorizontalScrollBarEnabled(true);
        }
    }

    private void load() {
        String text = Files.readText(file, MAX_BYTES);
        if (text == null) {
            toast(R.string.status_failed);
            finish();
            return;
        }
        editor.setText(text);
        editor.setSelection(0);
        applyWrap();
        updateStat();
    }

    private void updateStat() {
        String s = editor.getText().toString();
        int lines = s.length() == 0 ? 1 : s.split("\n", -1).length;
        stat.setText(getString(R.string.editor_stat, s.length(), lines));
    }

    private boolean save() {
        boolean ok = Files.writeText(file, editor.getText().toString());
        if (ok) {
            toast(R.string.status_saved);
            updateStat();
        } else {
            toast(R.string.editor_failed);
        }
        return ok;
    }

    private void promptRename() {
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, getString(R.string.editor_rename)));
        final EditText input = new TrEditText(this);
        input.setText(file.getName());
        input.setSingleLine(true);
        input.setTextColor(p.text);
        input.setTextSize(14);
        Ui.pad(input, this, 12, 8, 12, 8);
        input.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        body.addView(input);
        final android.app.AlertDialog[] holder = new android.app.AlertDialog[1];
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_rename), null, p.primary),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        File renamed = Files.rename(file, input.getText().toString());
                        holder[0].dismiss();
                        if (renamed == null) {
                            toast(R.string.status_failed);
                            return;
                        }
                        file = renamed;
                        recreate();
                    }
                }));
        body.addView(Sheet.tap(Sheet.row(this, p, getString(R.string.action_cancel), null, p.textSub),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        holder[0].dismiss();
                    }
                }));
        holder[0] = Sheet.show(this, p, body);
    }

    private void toast(int res) {
        Tr.toast(this, res, Toast.LENGTH_SHORT).show();
    }
}
