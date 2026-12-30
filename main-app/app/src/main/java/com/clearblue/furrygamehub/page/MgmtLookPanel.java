package com.clearblue.furrygamehub.page;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Color;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.clearblue.furrygamehub.core.Bg;
import com.clearblue.furrygamehub.data.Audit;
import com.clearblue.furrygamehub.data.Mgmt;
import com.clearblue.furrygamehub.data.CloudCard;
import com.clearblue.furrygamehub.data.TitleStore;
import com.clearblue.furrygamehub.ui.FlowLayout;
import com.clearblue.furrygamehub.ui.GlassPages;
import com.clearblue.furrygamehub.ui.Sheet;
import com.clearblue.furrygamehub.ui.TitleLook;
import com.clearblue.furrygamehub.ui.Ui;

import java.util.Locale;

/** 管理层「称号脚手架」：编辑/分发称号、五处配色、有效期，以及关掉管理层的确认条。 */
final class MgmtLookPanel {

    private final MgmtActivity a;

    MgmtLookPanel(MgmtActivity a) {
        this.a = a;
    }

    void offSheet() {
        LinearLayout body = Sheet.body(a, a.p);
        body.addView(Sheet.title(a, a.p, a.tr("关掉管理层？", "關掉管理層？", "Turn off management?")));
        body.addView(Sheet.note(a, a.p, a.tr("设置里的「管理层」入口会消失，已发的称号、下载记录都还在。再用要重新选一次激活文件。",
                "設定裡的「管理層」入口會消失，已發的稱號、下載記錄都還在。再用要重新選一次啟用檔案。",
                "The settings entry disappears; titles and download counts stay. You would need the activation file again.")));
        TextView yes = Ui.tv(a, a.tr("确认关闭", "確認關閉", "Yes, turn it off"), 14, 0xFFFF5A5A, true);
        yes.setPadding(0, Ui.dp(a, 14), 0, Ui.dp(a, 4));
        yes.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Mgmt.off(a);
                Sheet.dismissTop(a);
                Toast.makeText(a, a.tr("管理层已关闭", "管理層已關閉", "Management turned off"),
                        Toast.LENGTH_SHORT).show();
                a.finish();
            }
        });
        body.addView(yes);
        TextView no = Ui.tv(a, a.tr("先算了", "先算了", "Not now"), 13, a.p.textSub);
        no.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 2));
        no.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(a); }
        });
        body.addView(no);
        Sheet.show(a, a.p, body);
    }

    /** 发称号的小弹层：文字 + 四样颜色（色块底、文字色、圆标色、头像框那一圈），下面有实时预览。 */
    void titleSheet(final String id) {
        titleSheet(id, false);
    }

    /** blank=true：不预填现有称号和配色，直接写新的（就是「再加一个称号」）。 */
    void titleSheet(final String id, final boolean blank) {
        final LinearLayout body = Sheet.body(a, a.p);
        body.addView(Sheet.title(a, a.p, a.tr("给 ", "給 ", "Title for ") + id));
        final EditText in = a.input(blank ? "" : TitleStore.get(a, id),
                a.tr("称号（最多 10 字，显示在名字后面）", "稱號（最多 10 字，顯示在名字後面）",
                        "Title (max 10 chars, shown after the name)"));
        in.setSingleLine(true);
        in.setInputType(InputType.TYPE_CLASS_TEXT);
        body.addView(in, a.wrapLp());

        /* 预设称号：平时只摆前五个，点「更多」把剩下的逐个补出来；
           「自定义」永远压在最后，点了就能自己起一个名字。 */
        final FlowLayout presets = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        presets.setPadding(0, Ui.dp(a, 10), 0, 0);
        final String[] P = TitleStore.PRESETS;
        final int FIRST = 5;

        final TextView customPill = a.pill(a.tr("自定义", "自訂", "Custom"), false);
        customPill.setTextSize(11.5f);
        customPill.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { customNameSheet(in); }
        });
        final TextView morePill = a.pill(a.tr("更多 ∨", "更多 ∨", "More ∨"), false);
        morePill.setTextSize(11.5f);

        final android.os.Handler ph = new android.os.Handler(android.os.Looper.getMainLooper());
        final Runnable[] reveal = new Runnable[1];
        final int[] at = {Math.min(FIRST, P.length)};
        reveal[0] = new Runnable() {
            @Override public void run() {
                if (at[0] >= P.length) return;
                final String t = P[at[0]++];
                presets.removeView(customPill);
                TextView c = a.pill(t, false);
                c.setTextSize(11.5f);
                c.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        in.setText(t);
                        in.setSelection(in.getText() == null ? 0 : in.getText().length());
                    }
                });
                presets.addView(c);
                presets.addView(customPill);
                if (at[0] < P.length) ph.postDelayed(reveal[0], 90);
            }
        };
        for (int i = 0; i < Math.min(FIRST, P.length); i++) {
            final String t = P[i];
            TextView c = a.pill(t, false);
            c.setTextSize(11.5f);
            c.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    in.setText(t);
                    in.setSelection(in.getText() == null ? 0 : in.getText().length());
                }
            });
            presets.addView(c);
        }
        if (P.length > FIRST) {
            morePill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    presets.removeView(morePill);
                    reveal[0].run();
                }
            });
            presets.addView(morePill);
        }
        presets.addView(customPill);
        body.addView(presets);

        /* 这个人已经有的称号：一个账号可以有多个，点一下载入到上面接着改，长按删掉一个 */
        final org.json.JSONArray mine = TitleStore.shownList(a, id);
        if (mine.length() > 0) {
            TextView mineTip = Ui.tv(a, a.tr("对方现在有 " + mine.length() + " 个称号：点一下载入，长按删掉一个",
                            "對方現在有 " + mine.length() + " 個稱號：點一下載入，長按刪掉一個",
                            "This account has " + mine.length() + " titles: tap to load, long-press to delete one"),
                    11, a.p.textSub);
            mineTip.setPadding(0, Ui.dp(a, 12), 0, 0);
            body.addView(mineTip);
        }
        final FlowLayout mineRow = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        mineRow.setPadding(0, Ui.dp(a, 7), 0, 0);
        body.addView(mineRow);

        /* 当前这套配色：本机发过的接着改，没发过就是默认那套 */
        /* 新称号的配色默认接上一次发出去时选的那套：一直是写死的金色，
           才会出现「两条称号明明不是一种颜色，发出去却一模一样」 */
        final int[] look = !blank && TitleStore.get(a, id).length() > 0
                ? TitleStore.style(a, id) : a.lastLook(a);

        final int ppx = Ui.dp(a, 46);
        LinearLayout prevBox = Ui.row(a);
        prevBox.setGravity(Gravity.CENTER_VERTICAL);
        prevBox.setPadding(0, Ui.dp(a, 12), 0, Ui.dp(a, 4));
        final ImageView prevAv = new ImageView(a);
        prevAv.setLayoutParams(new LinearLayout.LayoutParams(ppx, ppx));
        final LinearLayout chipBox = Ui.row(a);
        chipBox.setGravity(Gravity.CENTER_VERTICAL);
        prevBox.addView(prevAv);
        prevBox.addView(Ui.hspacer(a, Ui.dp(a, 10)));
        prevBox.addView(chipBox);
        body.addView(prevBox);
        TextView prevTip = Ui.tv(a, a.tr("预览：头像右下角的小圆标与外面那一圈都会跟着走",
                "預覽：頭像右下角的小圓標與外面那一圈都會跟著走",
                "Preview: the corner badge and the outer ring follow these colours"), 10.5f, a.p.textSub);
        body.addView(prevTip);

        final TextView contrastWarn = Ui.tv(a, "", 11, 0xFFC8861A);
        contrastWarn.setPadding(0, Ui.dp(a, 8), 0, 0);
        contrastWarn.setVisibility(View.GONE);
        final TextView fixFg = a.pill(a.tr("字色改成白/黑", "字色改成白/黑", "Fix text colour"), false);
        fixFg.setTextSize(11f);
        fixFg.setVisibility(View.GONE);

        final Runnable refresh = new Runnable() {
            @Override public void run() {
                String t = in.getText() == null ? "" : TitleStore.clean(in.getText().toString());
                Bitmap base = com.clearblue.furrygamehub.ui.DefaultAvatar.bitmap(ppx,
                        com.clearblue.furrygamehub.ui.DefaultAvatar.tintFor(id));
                prevAv.setImageBitmap(TitleLook.avatar(base, ppx, look, t.length() > 0));
                chipBox.removeAllViews();
                if (t.length() > 0) chipBox.addView(TitleLook.chip(a, a.p, t, look));
                /* 底色和字色挨太近时提前提醒：发出去以后在别人屏幕上就是一块糊住的色斑 */
                double ratio = TitleLook.contrast(look[1], look[0]);
                if (ratio < 3.0) {
                    contrastWarn.setText(a.tr("这套配色对比度只有 " + a.fmt1(ratio) + ":1，浅底白字在户外基本看不清，建议换个字色。",
                            "這套配色對比度只有 " + a.fmt1(ratio) + ":1，淺底白字在戶外基本看不清，建議換個字色。",
                            "Contrast is only " + a.fmt1(ratio) + ":1; light text on a light chip is unreadable outdoors."));
                    contrastWarn.setVisibility(View.VISIBLE);
                    fixFg.setVisibility(View.VISIBLE);
                } else {
                    contrastWarn.setVisibility(View.GONE);
                    fixFg.setVisibility(View.GONE);
                }
            }
        };
        in.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
            }
            @Override public void afterTextChanged(android.text.Editable e) {
                refresh.run();
            }
        });
        refresh.run();

        final Runnable fillMine = new Runnable() {
            @Override public void run() {
                mineRow.removeAllViews();
                for (int i = 0; i < mine.length(); i++) {
                    final org.json.JSONObject it = mine.optJSONObject(i);
                    if (it == null) continue;
                    final String t = TitleStore.clean(it.optString("t", ""));
                    if (t.length() == 0) continue;
                    final int at = i;
                    final int[] lk = TitleLook.unpack(it.optString("s", ""));
                    TextView chip = TitleLook.chip(a, a.p, t, lk);
                    chip.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            in.setText(t);
                            in.setSelection(in.getText() == null ? 0 : in.getText().length());
                            System.arraycopy(lk, 0, look, 0, Math.min(lk.length, look.length));
                            refresh.run();
                        }
                    });
                    chip.setOnLongClickListener(new View.OnLongClickListener() {
                        @Override public boolean onLongClick(View v) {
                            TitleStore.removeAt(a, id, at);
                            String rest = TitleStore.get(a, id);
                            if (rest.length() == 0) CloudCard.publishTitle(a, id, "", null);
                            else CloudCard.publishTitle(a, id, rest,
                                    TitleStore.style(a, id), null);
                            Sheet.dismissTop(a);
                            if (a.usersPanel != null) a.usersPanel.refresh();
                            Toast.makeText(a, a.tr("已删掉「" + t + "」",
                                    "已刪掉「" + t + "」", "Removed " + t + ""),
                                    Toast.LENGTH_SHORT).show();
                            return true;
                        }
                    });
                    mineRow.addView(chip);
                }
            }
        };
        fillMine.run();

        body.addView(colorRow(a.tr("称号底色", "稱號底色", "Chip background"), TitleLook.BG, look, 0, refresh));
        body.addView(colorRow(a.tr("文字颜色", "文字顏色", "Chip text"), TitleLook.FG, look, 1, refresh));
        body.addView(colorRow(a.tr("右下角圆标", "右下角圓標", "Corner badge"), TitleLook.ICON, look, 2, refresh));
        body.addView(colorRow(a.tr("圆标里的勾", "圓標裡的勾", "Badge tick"), TitleLook.TICK, look, 4, refresh));
        body.addView(colorRow(a.tr("头像框（那一圈）", "頭像框（那一圈）", "Avatar ring"), TitleLook.RING, look, 3, refresh));

        body.addView(contrastWarn);
        LinearLayout fixRow = Ui.row(a);
        fixRow.setPadding(0, Ui.dp(a, 6), 0, 0);
        fixRow.addView(fixFg);
        body.addView(fixRow);
        fixFg.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                /* 底色亮就用深字，底色暗就用白字：只换字色，其他四个颜色不动 */
                look[1] = TitleLook.lightBg(look[0]) ? 0xFF111111 : 0xFFFFFFFF;
                refresh.run();
            }
        });

        TextView ok = a.pill(a.tr("发出去", "發出去", "Grant"), true);
        TextView more = a.pill(a.tr("再加一个", "再加一個", "Add another"), false);
        LinearLayout r = Ui.row(a);
        r.setPadding(0, Ui.dp(a, 12), 0, 0);
        r.addView(ok);
        r.addView(Ui.hspacer(a, 8));
        r.addView(more);
        r.addView(Ui.hspacer(a, 8));
        TextView clear = a.pill(a.tr("撤销全部", "撤銷全部", "Revoke all"), false);
        r.addView(clear);
        body.addView(r);

        /* 再加一个：清空输入框、配色回到默认，写好发出去就是追加，不会顶掉已有的 */
        more.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                in.setText("");
                int[] def = TitleLook.defaults();
                System.arraycopy(def, 0, look, 0, Math.min(def.length, look.length));
                refresh.run();
                in.requestFocus();
                Toast.makeText(a, a.tr("写下一个称号，发出去会追加到对方的称号列表",
                                "寫下一個稱號，發出去會追加到對方的稱號列表",
                                "Type the next title; Grant appends it to their list"),
                        Toast.LENGTH_SHORT).show();
            }
        });

        /* 有效期：永久 / 7 / 30 / 90 天。到期之后各端都当没有这条，不用再手动撤 */
        final long[] expHold = new long[]{0L};
        final TextView expLine = Ui.tv(a, "", 11.5f, a.p.textSub);
        expLine.setPadding(0, Ui.dp(a, 8), 0, 0);
        final FlowLayout expRow = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        expRow.setPadding(0, Ui.dp(a, 6), 0, 0);
        final long[] days = new long[]{0L, 7L, 30L, 90L};
        final String[] dayNames = {a.tr("永久", "永久", "Forever"), a.tr("7 天", "7 天", "7 days"),
                a.tr("30 天", "30 天", "30 days"), a.tr("90 天", "90 天", "90 days")};
        final java.util.List<TextView> expChips = new java.util.ArrayList<TextView>();
        for (int i = 0; i < days.length; i++) {
            final int idx = i;
            TextView chip = a.pill(i == 0 ? "✓ " + dayNames[i] : dayNames[i], i == 0);
            chip.setTextSize(11f);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    expHold[0] = days[idx] == 0L ? 0L : System.currentTimeMillis() + days[idx] * 86400000L;
                    for (int k = 0; k < expChips.size(); k++) {
                        TextView c = expChips.get(k);
                        c.setText(k == idx ? "✓ " + dayNames[k] : dayNames[k]);
                    }
                    expLine.setText(days[idx] == 0L
                            ? a.tr("到期时间：永久有效", "到期時間：永久有效", "Expires: never")
                            : a.tr("到期时间：", "到期時間：", "Expires: ")
                            + com.clearblue.furrygamehub.data.When.stamp(expHold[0]));
                }
            });
            expChips.add(chip);
            expRow.addView(chip);
        }
        body.addView(Sheet.note(a, a.p, a.tr("有效期到了，各端都按「没有这个称号」显示，不用再手动撤。",
                "有效期到了，各端都按「沒有這個稱號」顯示，不用再手動撤。",
                "Once expired, every device treats the title as gone; no manual revoke needed.")));
        body.addView(expRow);
        body.addView(expLine);

        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String t = in.getText() == null ? "" : in.getText().toString();
                if (TitleStore.clean(t).length() == 0) {
                    Toast.makeText(a, a.tr("称号不能空", "稱號不能空", "Title cannot be empty"),
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                final String text = TitleStore.clean(t);
                TitleStore.put(a, id, text, look, expHold[0]);
                Sheet.dismissTop(a);
                Toast.makeText(a, a.tr("已保存，正在发到云端…",
                                "已儲存，正在發到雲端…", "Saved, sending to the cloud…"),
                        Toast.LENGTH_SHORT).show();
                MgmtActivity.saveLastLook(a, look);
                Audit.note(a, Audit.GRANT, id,
                        a.tr("称号=", "稱號=", "title=") + text + " · " + TitleLook.pack(look)
                                + (expHold[0] > 0L ? " · " + a.tr("到期 ", "到期 ", "expires ")
                                + com.clearblue.furrygamehub.data.When.stamp(expHold[0]) : ""));
                CloudCard.publishTitle(a, id, text, look, expHold[0], new CloudCard.Done() {
                    @Override public void ok(final String msg) {
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (a.usersPanel != null) a.usersPanel.refresh();
                                Toast.makeText(a, a.tr("称号已分发 · 正在云端回读核对…",
                                                        "稱號已分發 · 正在雲端回讀核對…",
                                                        "Title granted · verifying against the cloud…"),
                                                Toast.LENGTH_SHORT).show();
                                verifyTitle(id, text);
                            }
                        });
                    }
                    @Override public void fail(final String msg) {
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (a.usersPanel != null) a.usersPanel.refresh();
                                Toast.makeText(a, a.tr("云端这次没发出去：", "雲端這次沒發出去：",
                                                        "Could not reach the cloud: ") + msg,
                                                Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                });
                if (a.usersPanel != null) a.usersPanel.refresh();
            }
        });
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Sheet.dismissTop(a);
                a.revokeTitle(id);
            }
        });
        Sheet.show(a, a.p, body);
    }
    void verifyTitle(final String id, final String want) {
        Bg.run("mgmt", new Runnable() {
            @Override public void run() {
                org.json.JSONObject o = CloudCard.fetchTitle(a, id);
                String back = "";
                if (o != null) {
                    org.json.JSONArray tl = o.optJSONArray("tl");
                    if (tl != null && tl.length() == 0) back = "";
                    else if (tl != null) back = TitleStore.clean(o.optString("t", ""));
                    else back = TitleStore.clean(o.optString("t", ""));
                }
                final boolean same = TitleStore.clean(want).equals(back);
                final String shown = back.length() == 0
                        ? a.tr("无称号", "無稱號", "no title") : back;
                final boolean okNow = same;
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(a,
                                a.tr("云端回读：" + shown + (okNow ? " · 一致" : " · 不一致，对方手机可能还读不到，稍等再刷新"),
                                        "雲端回讀：" + shown + (okNow ? " · 一致" : " · 不一致，對方手機可能還讀不到，稍等再重新整理"),
                                        "Cloud reads back: " + shown + (okNow ? " · matches"
                                                : " · mismatch, the other phone may not see it yet — refresh in a moment")),
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    /** 一排色点：点哪个就把 look[index] 换成它，然后重画这排与预览。 */
    View colorRow(final String label, final int[] palette, final int[] look, final int index,
                          final Runnable onChange) {
        LinearLayout box = Ui.col(a);
        LinearLayout head = Ui.row(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(0, Ui.dp(a, 10), 0, 0);
        TextView l = Ui.tv(a, label, 11.5f, a.p.textSub);
        head.addView(l);
        final TextView hex = Ui.tv(a, colorText(look[index]), 10.5f, a.p.textSub);
        hex.setPadding(Ui.dp(a, 8), 0, 0, 0);
        hex.setClickable(true);
        head.addView(hex);
        box.addView(head);
        final FlowLayout flow = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        flow.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 2));
        final Runnable[] redraw = new Runnable[1];
        redraw[0] = new Runnable() {
            @Override public void run() {
                flow.removeAllViews();
                for (int i = 0; i < palette.length; i++) {
                    final int color = palette[i];
                    TextView dot = TitleLook.dot(a, a.p, color, look[index] == color);
                    dot.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            look[index] = color;
                            redraw[0].run();
                            onChange.run();
                        }
                    });
                    flow.addView(dot);
                    if (i == 0 && index == 3) {
                        TextView none = Ui.tv(a, a.tr("不描框", "不描框", "No ring"),
                                10.5f, a.p.textSub);
                        none.setPadding(Ui.dp(a, 6), 0, Ui.dp(a, 8), 0);
                        flow.addView(none);
                    }
                }
                /* 预设里没有的颜色：三原色滑杆 + 手输色码 */
                TextView custom = a.pill(a.tr("自定义…", "自訂…", "Custom…"), false);
                boolean inPreset = false;
                for (int c : palette) if (c == look[index]) inPreset = true;
                if (!inPreset) custom.setTextSize(10.5f);
                custom.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        colorSheet(label, look[index], new ColorDone() {
                            @Override public void picked(int color) {
                                look[index] = color;
                                redraw[0].run();
                                onChange.run();
                            }
                        });
                    }
                });
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                clp.leftMargin = Ui.dp(a, 2);
                flow.addView(custom, clp);
                hex.setText(colorText(look[index]));
            }
        };
        redraw[0].run();
        hex.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                colorSheet(label, look[index], new ColorDone() {
                    @Override public void picked(int color) {
                        look[index] = color;
                        redraw[0].run();
                        onChange.run();
                    }
                });
            }
        });
        box.addView(flow);
        return box;
    }

    /** 自定义称号名：写什么都行，确定后填进输入框，配色照上面那一排走。 */
    void customNameSheet(final EditText in) {
        LinearLayout body = Sheet.body(a, a.p);
        body.addView(Sheet.title(a, a.p, a.tr("自定义称号", "自訂稱號", "Custom title")));
        body.addView(Sheet.note(a, a.p, a.tr("最多 10 个字，确定后会填到上面的输入框，配色仍按你选的来。",
                "最多 10 個字，確定後會填到上面的輸入框，配色仍按你選的來。",
                "Up to 10 characters; it fills the field above and keeps the colours you picked.")));
        final EditText t = a.input(in.getText() == null ? "" : in.getText().toString(),
                a.tr("称号名，例如「档案管理员」", "稱號名，例如「檔案管理員」",
                        "Title, e.g. Archivist"));
        t.setSingleLine(true);
        t.setInputType(InputType.TYPE_CLASS_TEXT);
        body.addView(t, a.wrapLp());
        LinearLayout r = Ui.row(a);
        r.setPadding(0, Ui.dp(a, 12), 0, 0);
        TextView ok = a.pill(a.tr("就用这个", "就用這個", "Use it"), true);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String v2 = TitleStore.clean(t.getText() == null ? "" : t.getText().toString());
                if (v2.length() == 0) {
                    Toast.makeText(a, a.tr("称号不能空", "稱號不能空", "Title cannot be empty"),
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                in.setText(v2);
                in.setSelection(v2.length());
                Sheet.dismissTop(a);
            }
        });
        r.addView(ok);
        TextView cancel = a.pill(a.tr("取消", "取消", "Cancel"), false);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(a); }
        });
        r.addView(Ui.hspacer(a, 8));
        r.addView(cancel);
        body.addView(r);
        Sheet.show(a, a.p, body);
    }

    /** 颜色显示成 #RRGGBB；0 表示「自动/不描」。 */
    String colorText(int color) {
        if (color == 0) return a.tr("自动", "自動", "Auto");
        return String.format(Locale.US, "#%06X", 0xFFFFFF & color);
    }

    private interface ColorDone { void picked(int color); }

    /**
     * 自定义颜色：三条滑杆走红绿蓝，也可以直接在框里敲色码（#RRGGBB / RRGGBB / #RGB 都认）。
     * 上面一块实时预览，确定后回到称号那排色点。
     */
    void colorSheet(String label, final int init, final ColorDone cb) {
        LinearLayout body = Sheet.body(a, a.p);
        body.addView(Sheet.title(a, a.p, label));

        int alpha = (init >>> 24) & 0xFF;
        final int alphaNow = alpha == 0 ? 0xFF : alpha;
        final int[] rgb = {(init >> 16) & 0xFF, (init >> 8) & 0xFF, init & 0xFF};

        final View prev = new View(a);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 34));
        plp.topMargin = Ui.dp(a, 10);
        GradientDrawable pg = new GradientDrawable();
        pg.setCornerRadius(Ui.dp(a, 10));
        pg.setColor(Color.rgb(rgb[0], rgb[1], rgb[2]));
        prev.setBackground(pg);
        body.addView(prev, plp);

        final EditText hexIn = a.input(String.format(Locale.US, "#%02X%02X%02X", rgb[0], rgb[1], rgb[2]),
                a.tr("色码，例如 #2A211C 或 #39C", "色碼，例如 #2A211C 或 #39C",
                        "Hex code, e.g. #2A211C or #39C"));
        hexIn.setSingleLine(true);
        hexIn.setInputType(InputType.TYPE_CLASS_TEXT);
        body.addView(hexIn, a.wrapLp());

        final TextView[] val = new TextView[3];
        final SeekBar[] bars = new SeekBar[3];
        String[] names = {a.tr("红 R", "紅 R", "Red R"), a.tr("绿 G", "綠 G", "Green G"),
                a.tr("蓝 B", "藍 B", "Blue B")};
        final boolean[] guard = {false};
        final Runnable paint = new Runnable() {
            @Override public void run() {
                GradientDrawable g2 = new GradientDrawable();
                g2.setCornerRadius(Ui.dp(a, 10));
                g2.setColor(Color.rgb(rgb[0], rgb[1], rgb[2]));
                prev.setBackground(g2);
                guard[0] = true;
                hexIn.setText(String.format(Locale.US, "#%02X%02X%02X", rgb[0], rgb[1], rgb[2]));
                hexIn.setSelection(hexIn.getText() == null ? 0 : hexIn.getText().length());
                guard[0] = false;
            }
        };
        for (int i = 0; i < 3; i++) {
            final int at = i;
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(a, 6), 0, 0);
            TextView n = Ui.tv(a, names[i], 11.5f, a.p.textSub);
            n.setWidth(Ui.dp(a, 46));
            row.addView(n);
            SeekBar sb = new SeekBar(a);
            sb.setMax(255);
            sb.setProgress(rgb[i]);
            val[i] = Ui.tv(a, String.valueOf(rgb[i]), 11.5f, a.p.text);
            val[i].setWidth(Ui.dp(a, 34));
            val[i].setGravity(Gravity.END);
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int v, boolean fromUser) {
                    rgb[at] = v;
                    val[at].setText(String.valueOf(v));
                    if (fromUser) paint.run();
                }
                @Override public void onStartTrackingTouch(SeekBar s) {
                }
                @Override public void onStopTrackingTouch(SeekBar s) {
                }
            });
            row.addView(sb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(val[i]);
            bars[i] = sb;
            body.addView(row);
        }
        hexIn.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int x, int y, int z) {
            }
            @Override public void onTextChanged(CharSequence s, int x, int y, int z) {
            }
            @Override public void afterTextChanged(android.text.Editable e) {
                if (guard[0]) return;
                int c = parseColor(e == null ? "" : e.toString());
                if (c == 0) return;
                rgb[0] = (c >> 16) & 0xFF;
                rgb[1] = (c >> 8) & 0xFF;
                rgb[2] = c & 0xFF;
                guard[0] = true;
                for (int i = 0; i < 3; i++) {
                    bars[i].setProgress(rgb[i]);
                    val[i].setText(String.valueOf(rgb[i]));
                }
                GradientDrawable g3 = new GradientDrawable();
                g3.setCornerRadius(Ui.dp(a, 10));
                g3.setColor(Color.rgb(rgb[0], rgb[1], rgb[2]));
                prev.setBackground(g3);
                guard[0] = false;
            }
        });

        LinearLayout r = Ui.row(a);
        r.setPadding(0, Ui.dp(a, 12), 0, 0);
        TextView ok = a.pill(a.tr("用这个颜色", "用這個顏色", "Use a"), true);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                int c = (alphaNow << 24) | (rgb[0] << 16) | (rgb[1] << 8) | rgb[2];
                Sheet.dismissTop(a);
                cb.picked(c);
            }
        });
        r.addView(ok);
        TextView cancel = a.pill(a.tr("取消", "取消", "Cancel"), false);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(a); }
        });
        r.addView(Ui.hspacer(a, 8));
        r.addView(cancel);
        body.addView(r);
        body.addView(Ui.tv(a, a.tr("拖动三条滑杆或直接敲色码，确定后这份配色会跟着称号一起发出去。",
                        "拖動三條滑桿或直接敲色碼，確定後這份配色會跟著稱號一起發出去。",
                        "Drag the three sliders or type a hex code; the colour travels with the title."),
                10.5f, a.p.textSub));
        Sheet.show(a, a.p, body);
    }

    /** 认 #RRGGBB / RRGGBB / #RGB；认不出返回 0。 */
    int parseColor(String raw) {
        if (raw == null) return 0;
        String v = raw.trim().replace("#", "").replace(" ", "");
        if (v.length() == 3) {
            v = "" + v.charAt(0) + v.charAt(0) + v.charAt(1) + v.charAt(1) + v.charAt(2) + v.charAt(2);
        }
        if (v.length() != 6) return 0;
        try {
            return (int) (0xFF000000L | Long.parseLong(v, 16));
        } catch (Throwable t) {
            return 0;
        }
    }

    // ---------------------------------------------------------------- 小工具
}
