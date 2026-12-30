package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.core.Bg;

import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.data.CloudCard;
import com.clearblue.furrygamehub.data.Msg;
import com.clearblue.furrygamehub.data.ProfileStore;
import com.clearblue.furrygamehub.data.When;
import com.clearblue.furrygamehub.data.Xp;
import com.clearblue.furrygamehub.ui.Bars;
import com.clearblue.furrygamehub.ui.Pages;
import com.clearblue.furrygamehub.ui.Palette;
import com.clearblue.furrygamehub.ui.Sheet;
import com.clearblue.furrygamehub.ui.Spin;
import com.clearblue.furrygamehub.ui.Ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 留言板：一处公开内容（合集或名片）的留言与点赞。
 *
 * 纯文字、不带图；留言要 10 级才解锁（点赞不限等级），每人每处最多 2 条，
 * 一条最多 80 字。点赞开关在合集页上，默认开着。
 */
public class MsgBoardActivity extends Activity {

    public static final String EXTRA_ROOT = "root";
    public static final String EXTRA_KEY = "key";
    public static final String EXTRA_LV = "lv";
    public static final String EXTRA_ALLOW = "allow";

    private Palette p;
    private LinearLayout listBox;
    private TextView status;
    private LinearLayout foot;
    private View spin;
    private String root;
    private String key;
    private int ownerLv;
    private boolean allow = true;
    private Msg.Board board;
    /** 排序：false 最新在上（默认），true 最早在上。 */
    private boolean oldestFirst = false;
    /** 只看回复我的。 */
    private boolean onlyToMe = false;
    /** 正在回复谁；空着就是直接留言。 */
    private String replyUid = "";
    private String replyName = "";

    public static void open(Context c, String root, String key, int ownerLv, boolean allow) {
        try {
            Intent i = new Intent(c, MsgBoardActivity.class);
            i.putExtra(EXTRA_ROOT, root);
            i.putExtra(EXTRA_KEY, key);
            i.putExtra(EXTRA_LV, ownerLv);
            i.putExtra(EXTRA_ALLOW, allow);
            c.startActivity(i);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MsgBoardActivity"); }
    }

    public static void open(Context c, String root, String key, int ownerLv) {
        open(c, root, key, ownerLv, true);
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        /* 弹窗里改完数据关掉以后，这一页跟着重画；版本号没变就不动 */
        if (hasFocus) {
            com.clearblue.furrygamehub.data.Rev.touch(this, new Runnable() {
                @Override public void run() { reload(); }
            });
        }
    }

    private String tr(String zh, String tw, String en) {
        return L10n.tr(this, zh, tw, en);
    }

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(com.clearblue.furrygamehub.LocaleHelper.wrap(base));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Palette.of(this);
        Bars.edgeToEdge(getWindow());
        try { Bars.sync(this); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MsgBoardActivity"); }
        root = getIntent().getStringExtra(EXTRA_ROOT);
        key = getIntent().getStringExtra(EXTRA_KEY);
        ownerLv = getIntent().getIntExtra(EXTRA_LV, 0);
        allow = getIntent().getBooleanExtra(EXTRA_ALLOW, true);
        if (root == null || root.length() == 0) root = Msg.CARD;
        setContentView(build());
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
        reload();
    }

    private View build() {
        LinearLayout root0 = Ui.col(this);
        if (!com.clearblue.furrygamehub.ui.SpringStyle.paintPaper(this, root0)) root0.setBackgroundColor(p.bg);
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        int pad = Ui.dp(this, 16);
        head.setPadding(pad, Ui.dp(this, 14), pad, Ui.dp(this, 6));
        TextView back = Ui.tv(this, tr("‹ 返回", "‹ 返回", "‹ Back"), 14, p.textSub, true);
        back.setPadding(Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        head.addView(back);
        String title = Msg.CARD.equals(root) ? tr("名片留言", "名片留言", "Card messages")
                : tr("合集留言", "合集留言", "List messages");
        head.addView(Ui.tv(this, title, 17, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root0.addView(head);

        status = Ui.tv(this, "", 12, p.textSub);
        status.setPadding(pad, 0, pad, Ui.dp(this, 4));
        root0.addView(status);

        ScrollView sv = new ScrollView(this);
        listBox = Ui.col(this);
        listBox.setPadding(pad, 0, pad, Ui.dp(this, 16));
        sv.addView(listBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root0.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        foot = Ui.col(this);
        foot.setPadding(pad, Ui.dp(this, 8), pad, Ui.dp(this, 16));
        root0.addView(foot);
        return root0;
    }

    private void reload() {
        listBox.removeAllViews();
        foot.removeAllViews();
        String me = ProfileStore.id(this);
        int lv = Xp.level(this, me);
        TextView note = Ui.tv(this, lv >= Xp.UNLOCK
                        ? tr("你已 " + lv + " 级，可以留言；点赞不限等级", "你已 " + lv + " 級，可以留言；點讚不限等級",
                        "Level " + lv + ": you can post; liking needs no level")
                        : tr("留言需要 " + Xp.UNLOCK + " 级，你当前 " + lv + " 级（每天签到 +5 经验）；点赞随时可以",
                        "留言需要 " + Xp.UNLOCK + " 級，你目前 " + lv + " 級（每天簽到 +5 經驗）；點讚隨時可以",
                        "Posting needs level " + Xp.UNLOCK + " (you are " + lv + "); liking works at any level"),
                12, lv >= Xp.UNLOCK ? p.textSub : p.primary);
        note.setPadding(0, 0, 0, Ui.dp(this, 8));
        listBox.addView(note);

        spin = Spin.of(this, p, 26, Spin.colorOf(this, p));
        listBox.addView(spin, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
        final View spinLocal = spin;
        status.setText(tr("正在读取…", "正在讀取…", "Loading…"));
        Msg.fetch(this, root, key, new Msg.OnBoard() {
            @Override public void done(Msg.Board b) {
                board = b;
                /* 看了就把这一块标成已读：之后有新留言才会再提醒 */
                try {
                    long top = 0L;
                    if (b != null) for (int i = 0; i < b.items.size(); i++) {
                        if (b.items.get(i).at > top) top = b.items.get(i).at;
                    }
                    com.clearblue.furrygamehub.data.MsgWatch.markSeen(MsgBoardActivity.this, root + key, top);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MsgBoardActivity"); }
                status.setText("");
                try { listBox.removeView(spinLocal); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MsgBoardActivity"); }
                listBox.removeAllViews();
                renderBody();
            }
        });
    }

    private void renderBody() {
        int pad = 0;
        String me = ProfileStore.id(this);
        int lv = Xp.level(this, me);
        TextView note = Ui.tv(this, lv >= Xp.UNLOCK
                        ? tr("你已 " + lv + " 级，可以留言；点赞不限等级", "你已 " + lv + " 級，可以留言；點讚不限等級",
                        "Level " + lv + ": you can post; liking needs no level")
                        : tr("留言需要 " + Xp.UNLOCK + " 级，你当前 " + lv + " 级（每天签到 +5 经验）；点赞随时可以",
                        "留言需要 " + Xp.UNLOCK + " 級，你目前 " + lv + " 級（每天簽到 +5 經驗）；點讚隨時可以",
                        "Posting needs level " + Xp.UNLOCK + " (you are " + lv + "); liking works at any level"),
                12, lv >= Xp.UNLOCK ? p.textSub : p.primary);
        note.setPadding(0, 0, 0, Ui.dp(this, 8));
        listBox.addView(note);

        if (!allow) {
            LinearLayout off = Pages.card(this, p);
            off.addView(Ui.tv(this, tr("作者关闭了这里的留言与点赞，只读。", "作者關閉了這裡的留言與點讚，只讀。",
                    "The author turned interaction off; read only."), 12, p.textSub));
            listBox.addView(off);
            listBox.addView(Ui.spacer(this, 12));
        }
        int likes = board == null ? 0 : board.likes.size();
        boolean liked = board != null && board.liked(me);
        LinearLayout bar = Ui.row(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        bar.setBackground(Pages.cardBg(this, p, 12));
        TextView cnt = Ui.tv(this, (liked ? "♥ " : "♡ ") + likes, 14, liked ? p.primary : p.textSub, true);
        bar.addView(cnt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(Ui.tv(this, tr("点赞", "點讚", "Like"), 12, p.textSub));
        Ui.clickable(this, bar, p, 12);
        bar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                /* 点赞不看等级：随时可以点。只有留言需要 10 级 */
                /* 连点两下会「点赞 + 取消赞」来回发两次云端请求，这里也挡一下 */
                Ui.once(bar, new Runnable() {
                    @Override public void run() {
                status.setText(tr("正在提交…", "正在提交…", "Sending…"));
                Msg.toggleLike(MsgBoardActivity.this, root, key, new CloudCard.Done() {
                    @Override public void ok(String msg) {
                        Bg.ui(new Runnable() { @Override public void run() { reload(); } });
                    }
                    @Override public void fail(String msg) {
                        final String line = why(msg);
                        Bg.ui(new Runnable() { @Override public void run() { status.setText(line); } });
                    }
                });
                    }
                });
            }
        });
        if (allow) {
            listBox.addView(bar);
            listBox.addView(Ui.spacer(this, 12));
        }

        /* 排序与筛选：留言没有单独的点赞，所以「热度」这一档不做，只给时间与「回复我的」两种。 */
        if (board != null && board.items.size() > 1) {
            LinearLayout sortRow = Ui.row(this);
            sortRow.setGravity(Gravity.CENTER_VERTICAL);
            sortRow.setPadding(0, 0, 0, Ui.dp(this, 8));
            TextView order = Ui.tv(this, oldestFirst
                            ? tr("最早在上（点一下换回最新）", "最早在上（點一下換回最新）", "Oldest first (tap to flip)")
                            : tr("最新在上（点一下换成最早）", "最新在上（點一下換成最早）", "Newest first (tap to flip)"),
                    11, p.textSub);
            order.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
            Ui.clickable(this, order, p, 8);
            order.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    oldestFirst = !oldestFirst;
                    renderBody();
                }
            });
            sortRow.addView(order, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            final String mid = ProfileStore.id(this);
            boolean hasToMe = false;
            for (int i = 0; i < board.items.size(); i++) {
                if (mid != null && mid.equals(board.items.get(i).ru)) { hasToMe = true; break; }
            }
            if (hasToMe) {
                TextView filt = Ui.tv(this, onlyToMe
                        ? tr("只看回复我的 ✓", "只看回覆我的 ✓", "Only replies to me ✓")
                        : tr("只看回复我的", "只看回覆我的", "Only replies to me"), 11, p.primary);
                filt.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), 0, Ui.dp(this, 4));
                Ui.clickable(this, filt, p, 8);
                filt.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        onlyToMe = !onlyToMe;
                        renderBody();
                    }
                });
                sortRow.addView(filt);
            }
            listBox.addView(sortRow);
        }

        int shown = 0;
        if (board != null) {
            final String mid = ProfileStore.id(this);
            int from = oldestFirst ? 0 : board.items.size() - 1;
            int to = oldestFirst ? board.items.size() : -1;
            int step = oldestFirst ? 1 : -1;
            for (int i = from; i != to; i += step) {
                Msg.Item it = board.items.get(i);
                if (onlyToMe && (mid == null || !mid.equals(it.ru))) continue;
                shown++;
                LinearLayout card = Ui.col(this);
                card.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
                card.setBackground(Pages.cardBg(this, p, 12));
                LinearLayout top = Ui.row(this);
                top.setGravity(Gravity.CENTER_VERTICAL);
                TextView nm = Ui.tv(this, (it.name.length() == 0 ? it.uid : it.name), 12.5f, p.text, true);
                top.addView(nm, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView lvTag = Ui.tv(this, "Lv." + it.lv, 10.5f, p.primary, true);
                top.addView(lvTag);
                final String myId = com.clearblue.furrygamehub.data.ProfileStore.id(this);
                if (myId != null && myId.equals(it.uid)) {
                    final long at = it.at;
                    TextView del = Ui.tv(this, tr("删除", "刪除", "Delete"), 10.5f, 0xFFD93B3B, true);
                    del.setPadding(Ui.dp(this, 10), Ui.dp(this, 2), 0, Ui.dp(this, 2));
                    del.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) { confirmDelete(at); }
                    });
                    top.addView(del);
                } else if (allow && lv >= Xp.UNLOCK) {
                    final String tu = it.uid;
                    final String tn = it.name.length() == 0 ? it.uid : it.name;
                    TextView rep = Ui.tv(this, tr("回复", "回覆", "Reply"), 10.5f, p.primary, true);
                    rep.setPadding(Ui.dp(this, 10), Ui.dp(this, 2), 0, Ui.dp(this, 2));
                    rep.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            replyUid = tu;
                            replyName = tn;
                            renderBody();
                        }
                    });
                    top.addView(rep);
                }
                if (it.ru.length() > 0) {
                    TextView rel = Ui.tv(this, "↳ " + tr("回复 ", "回覆 ", "to ")
                            + (it.rn.length() == 0 ? it.ru : it.rn), 11, p.primary);
                    rel.setPadding(0, Ui.dp(this, 3), 0, 0);
                    card.addView(rel);
                }
                card.addView(top);
                TextView tx = Ui.tv(this, it.text, 13, p.text);
                tx.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
                card.addView(tx);
                card.addView(Ui.tv(this, When.stamp(it.at), 10.5f, p.textSub));
                listBox.addView(card, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                listBox.addView(Ui.spacer(this, 8));
            }
        }

        /* 一条都没显示时别留一片空白：用户会以为留言没加载出来。
           「只看回复我的」筛空了是另一句，别混成「还没有人留言」。 */
        if (shown == 0) {
            LinearLayout none = Ui.col(this);
            none.setPadding(Ui.dp(this, 12), Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 18));
            none.setBackground(Pages.cardBg(this, p, 12));
            none.addView(Ui.tv(this, onlyToMe
                            ? tr("还没有人回复你", "還沒有人回覆你", "No replies to you yet")
                            : tr("这里还没有留言，说第一句吧", "這裡還沒有留言，說第一句吧",
                            "No messages here yet — be the first"),
                    12.5f, p.textSub));
            if (onlyToMe) {
                TextView all2 = Ui.tv(this, tr("看全部留言", "看全部留言", "Show all messages"), 11.5f, p.primary, true);
                all2.setPadding(0, Ui.dp(this, 8), 0, 0);
                all2.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { onlyToMe = false; renderBody(); }
                });
                none.addView(all2);
            }
            listBox.addView(none);
        }

        // 底部：写留言
        foot.removeAllViews();
        if (allow && lv >= Xp.UNLOCK) {
            if (replyUid.length() > 0) {
                LinearLayout rl = Ui.row(this);
                rl.setGravity(Gravity.CENTER_VERTICAL);
                TextView rtip = Ui.tv(this, tr("回复 ", "回覆 ", "Replying to ") + replyName, 11.5f, p.primary);
                rl.addView(rtip, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView cancel = Ui.tv(this, tr("取消", "取消", "Cancel"), 11.5f, p.textSub);
                cancel.setPadding(Ui.dp(this, 8), Ui.dp(this, 2), 0, Ui.dp(this, 2));
                cancel.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        replyUid = "";
                        replyName = "";
                        renderBody();
                    }
                });
                rl.addView(cancel);
                foot.addView(rl);
            }
            final EditText input = new EditText(this);
            input.setHint(tr("写一句（最多 80 字）", "寫一句（最多 80 字）", "Say something (80 chars max)"));
            input.setTextSize(13);
            input.setTextColor(p.text);
            input.setHintTextColor(p.textSub);
            input.setInputType(InputType.TYPE_CLASS_TEXT);
            foot.addView(input);
            LinearLayout send = Ui.row(this);
            send.setGravity(Gravity.CENTER_VERTICAL);
            TextView btn = Ui.tv(this, tr("发出", "發出", "Send"), 13, p.primary, true);
            btn.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
            send.addView(btn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            send.addView(Ui.tv(this, tr("每人每处 2 条", "每人每處 2 條", "2 per person"), 11, p.textSub));
            foot.addView(send);
            btn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    /* 每处只有 2 条额度：手指重一下就会白白用掉一条，所以这一下要防连点 */
                    Ui.once(btn, new Runnable() {
                        @Override public void run() {
                    String t = input.getText() == null ? "" : input.getText().toString();
                    if (t.trim().length() == 0) return;
                    status.setText(tr("正在发出…", "正在發出…", "Sending…"));
                    final String ru = replyUid;
                    final String rn = replyName;
                    CloudCard.Done done = new CloudCard.Done() {
                        @Override public void ok(String msg) {
                            Bg.ui(new Runnable() { @Override public void run() {
                                com.clearblue.furrygamehub.data.Audit.noteLocal(MsgBoardActivity.this,
                                        com.clearblue.furrygamehub.data.Audit.MSG_SEND,
                                        (ru.length() == 0 ? tr("在 ", "在 ", "On ")
                                                : tr("回复 ", "回覆 ", "Reply on ")) + key);
                                replyUid = "";
                                replyName = "";
                                reload();
                            } });
                        }
                        @Override public void fail(String msg) {
                            final String line = why(msg);
                            Bg.ui(new Runnable() { @Override public void run() { status.setText(line); } });
                        }
                    };
                    if (ru.length() == 0) Msg.send(MsgBoardActivity.this, root, key, t, done);
                    else Msg.reply(MsgBoardActivity.this, root, key, t, ru, rn, done);
                        }
                    });
                }
            });
        } else if (allow) {
            foot.addView(Ui.tv(this, tr("到 10 级之后这里会出现输入框", "到 10 級之後這裡會出現輸入框",
                    "The input appears once you reach level 10"), 11.5f, p.textSub));
        }
    }

    private String why(String code) {
        if ("dup".equals(code)) {
            return tr("你在这里已经留言 2 条了", "你在這裡已經留言 2 條了", "You already posted 2 messages here");
        }
        if ("lowlevel".equals(code)) {
            return tr("等级不够：留言需要 10 级（点赞随时可点）", "等級不夠：留言需要 10 級（點讚隨時可點）",
                    "Level too low: messages need level 10 (likes are always open)");
        }
        if ("empty".equals(code)) return tr("写点字再发", "寫點字再發", "Write something first");
        if ("noid".equals(code)) return tr("还没有账号 ID", "還沒有帳號 ID", "No account ID yet");
        return tr("没发出去，检查网络或云端设置", "沒發出去，檢查網路或雲端設定",
                "Not sent; check the network or MQ settings");
    }

    /** 删自己的一条留言，先问一句，删完重新拉一遍。 */
    private void confirmDelete(final long at) {
        LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, tr("删掉这条留言？", "刪掉這條留言？", "Delete this message?")));
        box.addView(Sheet.note(this, p, tr("删掉之后别人那边也会消失，撤不回来。",
                "刪掉之後別人那邊也會消失，撤不回來。",
                "It disappears everywhere and cannot be undone.")));
        LinearLayout yes = Sheet.row(this, p, tr("删掉", "刪掉", "Delete"), null, 0xFFD93B3B);
        yes.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Sheet.dismissTop(MsgBoardActivity.this);
                status.setText(tr("正在删除…", "正在刪除…", "Deleting…"));
                com.clearblue.furrygamehub.data.Msg.remove(MsgBoardActivity.this, root, key, at,
                        new com.clearblue.furrygamehub.data.CloudCard.Done() {
                    @Override public void ok(String msg) {
                        Bg.ui(new Runnable() { @Override public void run() {
                            status.setText("");
                            com.clearblue.furrygamehub.data.Audit.noteLocal(MsgBoardActivity.this,
                                    com.clearblue.furrygamehub.data.Audit.MSG_DEL,
                                    tr("在 ", "在 ", "On ") + key + tr(" 删了一条", " 刪了一條", " deleted one"));
                            reload();
                        } });
                    }
                    @Override public void fail(String why) {
                        final String line = tr("没删掉：网络不通，过会儿再试", "沒刪掉：網路不通，過會兒再試",
                                "Not deleted: network issue, try again");
                        Bg.ui(new Runnable() { @Override public void run() { status.setText(line); } });
                    }
                });
            }
        });
        box.addView(yes);
        LinearLayout no = Sheet.row(this, p, tr("先算了", "先算了", "Keep it"), null, p.textSub);
        no.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(MsgBoardActivity.this); }
        });
        box.addView(no);
        Sheet.show(this, p, box);
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        /* 清单里声明了 configChanges，系统不会重建；不重建的话横屏后还是竖屏那套宽度，
           内容被拉扁、搜索框被挤。这里主动按新窗口重算一次。 */
        Ui.rebuildOnConfigChange(this);
    }
}
