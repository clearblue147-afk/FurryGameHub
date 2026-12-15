package com.clearblue.minitools;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Canvas;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** 单个工具页：说明、输入、结果都在这一页里，不开弹窗。 */
public class ToolActivity extends Activity {

    private Palette p;
    private Tool tool;
    private Tools.Cat cat;
    private final EditText[] fields = new EditText[4];
    private TextView result;
    private TextView status;
    private TextView star;
    private String[] lastIn = new String[0];
    private View swatch;
    private LinearLayout resultCard;
    private TextView shareBtn;
    private String lastOut = "";
    private final String[] fileRefs = new String[4];
    private final TextView[] fileLabels = new TextView[4];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        SpringStyle.install(this);
p = Palette.of(this);
        String id = getIntent().getStringExtra("id");
        tool = Tools.find(id);
        if (tool == null) {
            finish();
            return;
        }
        for (Tools.Cat c : Tools.CATS) if (c.id.equals(tool.cat)) cat = c;
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().getDecorView().setSystemUiVisibility(
                p.dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        setContentView(build());
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        if (tool.inputs.length == 0) compute();
    }

    private View build() {
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setBackgroundColor(p.bg);
        LinearLayout col = Ui.col(this);
        int pad = Ui.dp(this, 18);
        col.setPadding(pad, Ui.dp(this, 16), pad, Ui.dp(this, 30));
        sv.addView(col);

        // 顶栏
        LinearLayout top = Ui.row(this);
        TextView back = Ui.tv(this, "‹", 26, p.primary, true);
        back.setGravity(Gravity.CENTER);
        back.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 10), Ui.dp(this, 2));
        back.setOnClickListener(v -> {
            finish();
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        });
        top.addView(back);

        final Palette pal = p;
        View orb = new View(this) {
            @Override
            protected void onDraw(Canvas cv) {
                Orb.draw(cv, getWidth() / 2f, getHeight() / 2f,
                        Math.min(getWidth(), getHeight()) / 2f, tool, pal);
            }
        };
        top.addView(orb, new LinearLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 30)));
        top.addView(Ui.hspacer(this, 9));

        if (cat != null) {
            TextView tag = Ui.tv(this, cat.name(this), 10.5f, cat.tint, true);
            tag.setGravity(Gravity.CENTER);
            tag.setBackground(Ui.bg(this, (cat.tint & 0x00FFFFFF) | 0x1A000000, 8));
            tag.setPadding(Ui.dp(this, 9), Ui.dp(this, 4), Ui.dp(this, 9), Ui.dp(this, 4));
            top.addView(tag);
        }
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        star = Ui.tv(this, Store.fav(this, tool.id) ? "★" : "☆", 19, p.primary, false);
        star.setGravity(Gravity.CENTER);
        star.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 4), 0);
        star.setOnClickListener(v -> {
            Store.toggleFav(this, tool.id);
            star.setText(Store.fav(this, tool.id) ? "★" : "☆");
        });
        top.addView(star);
        col.addView(top);

        col.addView(Ui.spacer(this, 12));
        col.addView(Ui.tv(this, tool.name(this), 23, p.text, true));
        TextView desc = Ui.tv(this, tool.desc(this), 12, p.textSub, false);
        desc.setLineSpacing(Ui.dp(this, 3), 1f);
        desc.setPadding(0, Ui.dp(this, 6), 0, 0);
        col.addView(desc);
        col.addView(Ui.spacer(this, 16));

        // 输入卡片
        if (tool.inputs.length > 0) {
            LinearLayout card = Ui.col(this);
            card.setBackground(Ui.strokeBg(this, p.surface, 16, p.divider, 1));
            card.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 14));
            for (int i = 0; i < tool.inputs.length && i < 4; i++) {
                Tool.In spec = tool.inputs[i];
                TextView label = Ui.tv(this, tool.label(this, spec), 11.5f, p.textSub, true);
                if (i > 0) label.setPadding(0, Ui.dp(this, 14), 0, 0);
                card.addView(label);
                if (spec.file) {
                    LinearLayout rowf = Ui.row(this);
                    rowf.setGravity(Gravity.CENTER_VERTICAL);
                    TextView pick = Ui.tv(this, L.t(this, "选择文件", "選擇檔案", "Choose file"), 12, p.primary, true);
                    pick.setPadding(Ui.dp(this, 12), Ui.dp(this, 7), Ui.dp(this, 12), Ui.dp(this, 7));
                    pick.setBackground(Ui.bg(this, p.surfaceAlt, 10));
                    rowf.addView(pick);
                    final TextView fn = Ui.tv(this, L.t(this, "未选文件 · 也可以直接输入", "未選檔案 · 也可以直接輸入",
                            "No file · type instead"), 11.5f, p.textSub, false);
                    fn.setSingleLine(true);
                    fn.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
                    LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(0,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    fl.leftMargin = Ui.dp(this, 10);
                    rowf.addView(fn, fl);
                    final int idx = i;
                    pick.setOnClickListener(v -> {
                        Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        it.addCategory(Intent.CATEGORY_OPENABLE);
                        it.setType(spec.mime);
                        it.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        try {
                            startActivityForResult(it, 700 + idx);
                        } catch (Exception e) {
                            Toast.makeText(this, "没有可用的文件选择器", Toast.LENGTH_SHORT).show();
                        }
                    });
                    fn.setOnClickListener(v -> {
                        if (fileRefs[idx] == null) return;
                        fileRefs[idx] = null;
                        fn.setTextColor(p.textSub);
                        fn.setText(L.t(this, "未选文件 · 也可以直接输入", "未選檔案 · 也可以直接輸入",
                                "No file · type instead"));
                        compute();
                    });
                    LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    flp.topMargin = Ui.dp(this, 5);
                    card.addView(rowf, flp);
                    fileLabels[i] = fn;
                }
                EditText et = new EditText(this);
                et.setTextSize(13.5f);
                et.setTextColor(p.text);
                et.setHintTextColor(p.textSub);
                et.setHint(spec.file
                        ? L.t(this, "也可以把内容直接输入 / 粘贴在这里，会优先用上面的文件",
                        "也可以把內容直接輸入 / 貼在這裡，會優先使用上面的檔案",
                        "Or type / paste the content here; a chosen file takes priority")
                        : tool.hint(this, spec));
                et.setBackground(Ui.bg(this, p.surfaceAlt, 11));
                et.setPadding(Ui.dp(this, 11), Ui.dp(this, 9), Ui.dp(this, 11), Ui.dp(this, 9));
                if (spec.multi) {
                    et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
                    et.setMinLines(4);
                    et.setGravity(Gravity.TOP | Gravity.START);
                } else {
                    et.setSingleLine(true);
                }
                if (spec.file) {
                    et.setMinLines(3);
                    et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
                    et.setGravity(Gravity.TOP | Gravity.START);
                }
                final int fidx = i;
                et.addTextChangedListener(new TextWatcher() {
                    public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                    public void onTextChanged(CharSequence s, int a, int b, int c) {}
                    public void afterTextChanged(Editable e) {
                        // 一旦开始手写输入，就放弃已选文件，避免“看着文字却用文件”的困惑
                        if (fileRefs[fidx] != null && e.toString().trim().length() > 0) {
                            fileRefs[fidx] = null;
                            if (fileLabels[fidx] != null) {
                                fileLabels[fidx].setTextColor(p.textSub);
                                fileLabels[fidx].setText(L.t(ToolActivity.this,
                                        "已切换为手动输入", "已切換為手動輸入", "Using typed input"));
                            }
                        }
                        compute();
                    }
                });
                fields[i] = et;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = Ui.dp(this, 5);
                card.addView(et, lp);
            }
            col.addView(card);
            col.addView(Ui.spacer(this, 14));
        }

        // 结果卡片
        resultCard = Ui.col(this);
        resultCard.setBackground(Ui.strokeBg(this, p.surface, 16, p.divider, 1));
        resultCard.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 14));
        LinearLayout rhead = Ui.row(this);
        rhead.addView(Ui.tv(this, L.t(this, "结果", "結果", "Result"), 12, p.primary, true));
        rhead.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView reset = Ui.tv(this, L.t(this, "清空输入", "清空輸入", "Clear input"), 11.5f, p.textSub, true);
        reset.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4));
        reset.setOnClickListener(v -> {
            for (int i = 0; i < fields.length; i++) {
                if (fields[i] != null) fields[i].setText("");
                fileRefs[i] = null;
                if (fileLabels[i] != null) {
                    fileLabels[i].setTextColor(p.textSub);
                    fileLabels[i].setText(L.t(ToolActivity.this, "未选文件 · 也可以直接输入",
                            "未選檔案 · 也可以直接輸入", "No file · type instead"));
                }
            }
            compute();
            Toast.makeText(ToolActivity.this, L.t(ToolActivity.this, "输入已清空",
                    "輸入已清空", "Input cleared"), Toast.LENGTH_SHORT).show();
        });
        rhead.addView(reset);
        TextView copy = Ui.tv(this, L.t(this, "复制", "複製", "Copy"), 11.5f, p.primary, true);
        copy.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        copy.setOnClickListener(v -> {
            String txt = result == null ? "" : result.getText().toString();
            if (txt.isEmpty()) return;
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("tool", txt));
            Toast.makeText(this, L.t(this, "已复制", "已複製", "Copied"), Toast.LENGTH_SHORT).show();
        });
        rhead.addView(copy);
        resultCard.addView(rhead);

        status = Ui.tv(this, "", 11, p.textSub, false);
        status.setPadding(0, Ui.dp(this, 6), 0, 0);
        resultCard.addView(status);

        swatch = new View(this);
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 54));
        swLp.topMargin = Ui.dp(this, 10);
        swatch.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        swatch.setVisibility(View.GONE);
        resultCard.addView(swatch, swLp);

        shareBtn = Ui.button(this, p, L.t(this, "保存 / 分享文件", "儲存 / 分享檔案", "Save / share file"),
                p.primary, p.onPrimary, 13);
        shareBtn.setVisibility(View.GONE);
        shareBtn.setOnClickListener(v -> {
            try {
                String path;
                if (Files.isOut(lastOut)) {
                    path = Files.outPath(lastOut);
                } else {
                    String txt = result == null ? "" : result.getText().toString();
                    if (txt.trim().isEmpty()) {
                        Toast.makeText(this, L.t(this, "还没有结果", "還沒有結果", "Nothing yet"),
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String name = Files.safe(tool.name(this)) + ".txt";
                    path = Files.save(this, name, txt.getBytes(java.nio.charset.Charset.forName("UTF-8")));
                }
                Files.share(this, path, L.t(this, "保存 / 分享结果", "儲存 / 分享結果", "Save or share the result"));
            } catch (Exception e) {
                Toast.makeText(this, "无法生成文件：" + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
        LinearLayout.LayoutParams shLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        shLp.topMargin = Ui.dp(this, 10);
        resultCard.addView(shareBtn, shLp);

        result = Ui.tv(this, "", 14, p.text, false);
        result.setTextSize(14);
        result.setLineSpacing(Ui.dp(this, 4), 1f);
        result.setTextIsSelectable(true);
        result.setTypeface(Typeface.MONOSPACE);
        result.setPadding(0, Ui.dp(this, 8), 0, 0);
        resultCard.addView(result);
        col.addView(resultCard);

        // 无输入的工具给个重算按钮
        if (tool.inputs.length == 0) {
            col.addView(Ui.spacer(this, 14));
            TextView again = Ui.button(this, p, L.t(this, "换一个", "換一個", "Generate again"), p.primary, p.onPrimary, 14);
            again.setOnClickListener(v -> compute());
            col.addView(again);
        }
        return sv;
    }

    private void compute() {
        String[] in = new String[tool.inputs.length];
        for (int i = 0; i < tool.inputs.length && i < 4; i++) {
            if (tool.inputs[i].file && fileRefs[i] != null) in[i] = fileRefs[i];
            else in[i] = fields[i] == null ? "" : fields[i].getText().toString();
        }
        lastIn = in;
        if (tool.inputs.length > 0) {
            boolean blank = true;
            for (String s : in) if (s != null && !s.trim().isEmpty()) blank = false;
            if (blank) {
                result.setText("");
                status.setTextColor(p.textSub);
                status.setText(L.t(this, "填上输入，结果会自动出现。", "填上輸入，結果會自動出現。", "Fill in the input; the result appears automatically."));
                resultCard.setBackground(Ui.strokeBg(this, p.surface, 16, p.divider, 1));
                swatch.setVisibility(View.GONE);
                return;
            }
        }
        if (tool.bg) {
            status.setTextColor(p.textSub);
            status.setText(L.t(this, "正在获取最新汇率…", "正在取得最新匯率…", "Fetching the latest rates…"));
            final String[] args = in;
            new Thread(() -> {
                try {
                    Rates.refresh(getApplicationContext());
                } catch (Throwable ignored) {
                }
                final String out = Kit.safe(tool.fn, ToolActivity.this, args);
                runOnUiThread(() -> show(out));
            }).start();
            return;
        }
        show(Kit.safe(tool.fn, this, in));
    }

    private void show(String out) {
        String[] in = lastIn;
        if (out == null || out.trim().isEmpty()) {
            out = L.t(this, "这次没有可显示的结果，换个输入再试试。", "這次沒有可顯示的結果，換個輸入再試試。", "Nothing to show for that input; try another.");
        }
        String shown = out;
        lastOut = out == null ? "" : out;
        if (Files.isOut(out)) {
            final String path = Files.outPath(out);
            result.setText(Files.outBody(out));
            shareBtn.setVisibility(View.VISIBLE);
            shareBtn.setText(L.t(this, "保存 / 分享文件", "儲存 / 分享檔案", "Save / share file"));
            result.animate().cancel();
            result.setAlpha(0f);
            result.animate().alpha(1f).setDuration(180).start();
            status.setTextColor(p.textSub);
            status.setText(L.t(this, "已生成文件，点上面按钮选择保存位置",
                    "已產生檔案，點上面按鈕選擇儲存位置",
                    "File ready — tap the button to save or share"));
            resultCard.setBackground(Ui.strokeBg(this, p.surface, 16, p.divider, 1));
            return;
        }
        shareBtn.setVisibility(View.GONE);
        shareBtn.setOnClickListener(v -> {
            try {
                String path;
                if (Files.isOut(lastOut)) {
                    path = Files.outPath(lastOut);
                } else {
                    String txt = result == null ? "" : result.getText().toString();
                    if (txt.trim().isEmpty()) {
                        Toast.makeText(this, L.t(this, "还没有结果", "還沒有結果", "Nothing yet"),
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String name = Files.safe(tool.name(this)) + ".txt";
                    path = Files.save(this, name, txt.getBytes(java.nio.charset.Charset.forName("UTF-8")));
                }
                Files.share(this, path, L.t(this, "保存 / 分享结果", "儲存 / 分享結果", "Save or share the result"));
            } catch (Exception e) {
                Toast.makeText(this, "无法生成文件：" + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
        result.setText(shown);
        boolean ok = isOk(shown);
        status.setText(ok ? L.t(this, tool.bg ? "汇率来自最新接口 · 失败时用内置参考值" : "本机计算 · 结果可直接复制",
                        tool.bg ? "匯率來自最新介面 · 失敗時用內建參考值" : "本機計算 · 結果可直接複製",
                        tool.bg ? "Rates from the live API, or built-in reference" : "Computed on device · copy the result")
                : L.t(this, "输入好像有点问题", "輸入好像有點問題", "Something looks off with the input"));
        status.setTextColor(ok ? p.textSub : p.danger);
        result.setTextColor(ok ? p.text : p.danger);
        resultCard.setBackground(Ui.strokeBg(this, p.surface, 16, ok ? p.divider : p.danger, 1));
        result.animate().cancel();
        result.setAlpha(0f);
        result.animate().alpha(1f).setDuration(160).start();

        // 颜色类工具给一块实色预览
        if (cat != null && "color".equals(cat.id)) {
            String hex = firstHex(shown);
            if (hex == null) hex = firstHex(in.length > 0 ? in[0] : "");
            if (hex != null) {
                swatch.setBackground(Ui.bg(this, Kit.color(hex), 12));
                swatch.setVisibility(View.VISIBLE);
            } else {
                swatch.setVisibility(View.GONE);
            }
        }
    }

    @Override
    protected void onActivityResult(int request, int resultCode, Intent data) {
        super.onActivityResult(request, resultCode, data);
        if (request < 700 || request > 703 || resultCode != RESULT_OK || data == null) return;
        Uri u = data.getData();
        if (u == null) return;
        try {
            getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
        }
        int idx = request - 700;
        fileRefs[idx] = u.toString();
        if (fileLabels[idx] != null) fileLabels[idx].setText(Files.name(this, u.toString()));
        if (fileLabels[idx] != null) {
            fileLabels[idx].setTextColor(p.primary);
            fileLabels[idx].animate().alpha(0.3f).setDuration(60).withEndAction(
                    () -> fileLabels[idx].animate().alpha(1f).setDuration(120).start()).start();
        }
        compute();
    }

    private boolean isOk(String out) {
        if (out == null) return false;
        String[] heads = {"Please enter", "Not valid", "Use a", "Cannot parse", "Input is empty", "Invalid input", "Calculation failed",
                "请输入", "請輸入", "不是有效", "颜色格式", "顏色格式", "日期格式", "表达式看不懂", "表達式看不懂", "输入不能为空", "輸入不能為空", "输入有问题", "輸入有問題", "计算出错", "計算出錯"};
        for (String h : heads) if (out.startsWith(h) || out.contains(h)) return false;
        return true;
    }

    private String firstHex(String s) {
        if (s == null) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("#([0-9a-fA-F]{6}|[0-9a-fA-F]{3})").matcher(s);
        return m.find() ? m.group() : null;
    }
}
