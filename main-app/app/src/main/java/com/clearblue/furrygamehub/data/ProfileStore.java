package com.clearblue.furrygamehub.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * 本机个人资料：名称、ID、简介、自定义标签、头像与背景图。
 *
 * 全部只存在这台设备上，不进库包、不上传；
 * 头像和背景图按裁剪后的 PNG 放在私有目录 profile/ 下，换图直接覆盖，不留旧文件。
 */
public final class ProfileStore {

    private static final String PREF = "fgh_profile";
    private static final String KEY_NAME = "name";
    private static final String KEY_ID = "uid";
    private static final String KEY_BIO = "bio";
    private static final String KEY_TAGS = "tags";
    private static final String KEY_FIRST = "first_use";
    private static final String KEY_AVATAR = "avatar_ver";
    private static final String KEY_BANNER = "banner_ver";
    private static final String KEY_RECS = "recs";
    private static final String KEY_TAG_COLORS = "tag_colors";
    private static final String KEY_PUB = "pub_";
    private static final String KEY_UI = "ui_";

    private ProfileStore() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    // ------------------------------------------------------- 按账号隔离

    /**
     * 名称、简介、标签、推荐语、各栏公开开关、头像与背景图都跟着账号走。
     *
     * 做法：键名统一加「|账号ID」后缀；头像/背景图文件也按 ID 命名。
     * 老版本只有一个全局键，升级后第一次被读到就归给「原本那个账号」，
     * 这样老用户资料不会丢，而后来新注册的账号一律从空白开始，不会变成复制品。
     */
    /**
     * 升级到「按账号隔离」的那一份旧全局资料，到底归哪个账号。
     *
     * 必须尽早定下来：以前是「谁先读就归谁」，结果新注册的账号先读到，
     * 旧账号的名称、简介、头像全被搬到了新账号名下，老账号看起来就空了。
     * 现在改成按账号表里最早建的那个（at 最小）来认，并且在进主界面之前就封好。
     */
    public static synchronized void sealLegacy(Context c) {
        SharedPreferences p = sp(c);
        if (p.getBoolean("legacy_sealed_v3", false)) return;
        String cur = id(c);
        String owner = guessOwner(c, cur);
        if (owner.length() == 0) owner = cur;
        p.edit().putString("legacy_owner", owner)
                .putBoolean("legacy_sealed_v2", true)
                .putBoolean("legacy_sealed_v3", true).apply();
        if (owner.length() == 0) return;

        /* 只补「真正的主人」缺的那几项，别再去删谁身上的键：
           以前那版会拿旧值跟别人的副本比一样就删，结果把人家自己的资料一起删没了。 */
        for (String base : new String[]{"name", "bio", "tags", "recs", "tag_colors"}) {
            String k = base + "|" + owner;
            String legacy = p.getString(base, "");
            if (!p.contains(k) && legacy != null && legacy.length() > 0) {
                p.edit().putString(k, legacy).apply();
            }
        }
        for (String base : new String[]{"avatar_ver", "banner_ver"}) {
            String k = base + "|" + owner;
            if (!p.contains(k) && p.contains(base)) {
                p.edit().putInt(k, p.getInt(base, 0)).apply();
            }
        }
        for (String base : new String[]{"pub_fav", "pub_web", "pub_history", "pub_rec"}) {
            String k = base + "|" + owner;
            if (!p.contains(k) && p.contains(base)) {
                p.edit().putBoolean(k, p.getBoolean(base, false)).apply();
            }
        }

        /* 旧版的 avatar.png / banner.png 挪给主人（只在主人那边没有时才挪，绝不覆盖）。 */
        File d = dir(c);
        for (String base : new String[]{"avatar.png", "banner.png"}) {
            File mineF = new File(d, owner + "-" + base);
            File legacyF = new File(d, base);
            if (!mineF.isFile() && legacyF.isFile() && legacyF.length() > 1024) {
                legacyF.renameTo(mineF);
            }
        }
    }

    /**
     * 旧全局资料到底是谁的。
     *
     * 顺序：谁的 <ID>-avatar.png / -banner.png 是真图 → 谁的副本跟旧全局值一模一样 →
     * 旧版当时那个 uid（还在账号表里）→ 账号表里最早的。头像文件最硬：只有真改过图的人才有。
     */
    private static String guessOwner(Context c, String cur) {
        SharedPreferences p = sp(c);
        File d = dir(c);
        java.util.LinkedHashSet<String> cands = new java.util.LinkedHashSet<String>();
        if (cur.length() > 0) cands.add(cur);
        try {
            org.json.JSONArray all = Account.all(c);
            for (int i = 0; i < all.length(); i++) {
                org.json.JSONObject o = all.optJSONObject(i);
                if (o != null && o.optString("id", "").length() > 0) cands.add(o.optString("id"));
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ProfileStore"); }
        if (cands.isEmpty()) return cur;

        /* 1）身上那份副本跟旧全局值一模一样的，才有资格当主人（有图的那个优先）。 */
        java.util.ArrayList<String> same = new java.util.ArrayList<String>();
        for (String id : cands) {
            for (String base : new String[]{"name", "bio", "recs"}) {
                String legacy = p.getString(base, "");
                if (legacy != null && legacy.length() > 0
                        && legacy.equals(p.getString(base + "|" + id, ""))) {
                    same.add(id);
                    break;
                }
            }
        }
        if (!same.isEmpty()) {
            for (String id : same) if (picTime(d, id) > 0L) return id;
            if (same.contains(cur)) return cur;
            String e = earliestAccount(c);
            if (same.contains(e)) return e;
            return same.get(same.size() - 1);
        }

        /* 2）谁有真的头像/背景图文件，谁能当主人（只有真改过图的人才有）。 */
        String bestPic = "";
        long bestAt = 0L;
        for (String id : cands) {
            long t = picTime(d, id);
            if (t > bestAt) {
                bestAt = t;
                bestPic = id;
            }
        }
        if (bestPic.length() > 0) return bestPic;

        /* 3）旧版当时那个 uid；还不行就账号表里最早的。 */
        if (cur.length() > 0 && Account.entry(c, cur) != null) return cur;
        String earliest = earliestAccount(c);
        return earliest.length() > 0 ? earliest : cur;
    }

    private static long picTime(File d, String id) {
        long t = 0L;
        for (String base : new String[]{"avatar.png", "banner.png"}) {
            File f = new File(d, id + "-" + base);
            if (f.isFile() && f.length() > 1024) t = Math.max(t, f.lastModified());
        }
        return t;
    }

    /** 账号表里最早建立的那个 ID（没有账号表就返回空串）。 */
    private static String earliestAccount(Context c) {
        try {
            org.json.JSONArray all = Account.all(c);
            String best = "";
            long bestAt = Long.MAX_VALUE;
            for (int i = 0; i < all.length(); i++) {
                org.json.JSONObject o = all.optJSONObject(i);
                if (o == null) continue;
                String id = o.optString("id", "");
                if (id.length() == 0) continue;
                /* 建号时间优先（cre）；没有 cre 的老条目退回 at。at 会被「最近用过」刷新，
                   单看 at 会把刚登录的老账号误判成最新建的。 */
                long at = o.optLong("cre", 0L);
                if (at <= 0L) at = o.optLong("at", 0L);
                if (at <= 0L) at = 1L;                 /* 没记时间的当最老 */
                if (at < bestAt) {
                    bestAt = at;
                    best = id;
                }
            }
            return best;
        } catch (Throwable t) {
            return "";
        }
    }

    private static String legacyOwner(Context c) {
        sealLegacy(c);
        SharedPreferences p = sp(c);
        String o = p.getString("legacy_owner", "");
        if (o == null || o.length() == 0) {
            o = id(c);
            p.edit().putString("legacy_owner", o).apply();
        }
        return o;
    }

    private static String mine(Context c, String base) {
        return base + "|" + id(c);
    }

    /** 先读本账号的键；没有就只在「老账号」身上继承一次旧的全局值。 */
    private static String getS(Context c, String base, String def) {
        SharedPreferences p = sp(c);
        String k = mine(c, base);
        if (p.contains(k)) return p.getString(k, def);
        if (id(c).equals(legacyOwner(c)) && p.contains(base)) {
            String v = p.getString(base, def);
            p.edit().putString(k, v).apply();
            return v;
        }
        return def;
    }

    private static void putS(Context c, String base, String v) {
        sp(c).edit().putString(mine(c, base), v).apply();
    }

    /**
     * 名字、简介这类个人信息：写的时候封起来，读的时候解开。
     * 老版本留下的明文值读到就顺手转成密文，用户不用做任何事。
     */
    private static String getSecret(Context c, String base, String def) {
        String raw = getS(c, base, def);
        if (raw == null || raw.length() == 0) return raw == null ? def : raw;
        if (raw.startsWith("enc:") || raw.startsWith("raw:")) {
            String plain = SecretBox.open(c, raw);
            return plain == null ? "" : plain;
        }
        putS(c, base, SecretBox.seal(c, raw));
        return raw;
    }

    private static void putSecret(Context c, String base, String v) {
        putS(c, base, (v == null || v.length() == 0) ? "" : SecretBox.seal(c, v));
    }

    /** 别的账号存着的那份也是密文，读的时候统一解。 */
    private static String openStored(Context c, String stored) {
        if (stored == null || stored.length() == 0) return "";
        if (stored.startsWith("enc:") || stored.startsWith("raw:")) {
            String plain = SecretBox.open(c, stored);
            return plain == null ? "" : plain;
        }
        return stored;
    }

    private static boolean getB(Context c, String base, boolean def) {
        SharedPreferences p = sp(c);
        String k = mine(c, base);
        if (p.contains(k)) return p.getBoolean(k, def);
        if (id(c).equals(legacyOwner(c)) && p.contains(base)) {
            boolean v = p.getBoolean(base, def);
            p.edit().putBoolean(k, v).apply();
            return v;
        }
        return def;
    }

    private static void putB(Context c, String base, boolean v) {
        sp(c).edit().putBoolean(mine(c, base), v).apply();
    }

    private static int getI(Context c, String base, int def) {
        SharedPreferences p = sp(c);
        String k = mine(c, base);
        if (p.contains(k)) return p.getInt(k, def);
        if (id(c).equals(legacyOwner(c)) && p.contains(base)) {
            int v = p.getInt(base, def);
            p.edit().putInt(k, v).apply();
            return v;
        }
        return def;
    }

    /** 首次使用时间：用来算「使用天数」，只写一次。 */
    public static void touch(Context c) {
        SharedPreferences p = sp(c);
        if (p.getLong(KEY_FIRST, 0L) <= 0L) {
            p.edit().putLong(KEY_FIRST, System.currentTimeMillis()).apply();
        }
        if (p.getString(KEY_ID, "").length() == 0) {
            p.edit().putString(KEY_ID, newId()).apply();
        }
    }

    /** 四位字母（大小写随机）+ 十位数字。 */
    public static String newId() {
        Random r = new Random();
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            char ch = (char) ('a' + r.nextInt(26));
            b.append(r.nextBoolean() ? Character.toUpperCase(ch) : ch);
        }
        for (int i = 0; i < 10; i++) b.append((char) ('0' + r.nextInt(10)));
        return b.toString();
    }

    public static String id(Context c) {
        touch(c);
        return sp(c).getString(KEY_ID, "");
    }

    /** 登录别的账号时把本机的 ID 换成它。 */
    public static void setId(Context c, String id) {
        if (id == null || id.length() == 0) return;
        sp(c).edit().putString(KEY_ID, id).apply();
    }

    /** 名称默认就是 ID。 */
    public static String name(Context c) {
        String n = getSecret(c, KEY_NAME, "");
        if (n == null || n.trim().length() == 0) return id(c);
        return n;
    }

    public static void setName(Context c, String name) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PROFILE);
        String v = clean(name, 24);
        if (v.length() > 24) v = v.substring(0, 24);
        putSecret(c, KEY_NAME, v);
        CloudCard.autoSync(c);
    }

    /** 名字退回默认：清空自定义值，读的时候自然回落到 ID。 */
    public static void resetName(Context c) {
        putS(c, KEY_NAME, "");
        CloudCard.autoSync(c);
    }

    public static String bio(Context c) {
        String b = getSecret(c, KEY_BIO, "");
        return b == null ? "" : b;
    }

    public static void setBio(Context c, String bio) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PROFILE);
        String v = soft(bio, 200);
        putSecret(c, KEY_BIO, v);
        CloudCard.autoSync(c);
    }

    /** 自定义标签：逗号分隔，最多 12 个，每个 12 字以内。 */
    public static List<String> tags(Context c) {
        String raw = getS(c, KEY_TAGS, "");
        List<String> out = new ArrayList<String>();
        if (raw == null || raw.length() == 0) return out;
        for (String s : raw.split(",")) {
            String v = s.trim();
            if (v.length() > 0) out.add(v);
        }
        return out;
    }

    public static void setTags(Context c, List<String> tags) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PROFILE);
        setTagsOnly(c, tags);
        CloudCard.autoSync(c);
    }

    /** 只落盘、不触发上传：内部流程（比如资料整理）批量写的时候用。 */
    public static void setTagsOnly(Context c, List<String> tags) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PROFILE);
        StringBuilder b = new StringBuilder();
        if (tags != null) {
            for (String t : tags) {
                String v = clean(t, 12).replace(",", "");
                if (v.length() == 0) continue;
                if (b.length() > 0) b.append(',');
                b.append(v);
                if (b.toString().split(",").length >= 12) break;
            }
        }
        putS(c, KEY_TAGS, b.toString());
        CloudCard.autoSync(c);
    }


    // ------------------------------------------------------- 输入规则

    /**
     * 只留「常规符号」：中英文、数字、空格，以及 , . · - _ ( ) [ ] / + & ' " ! ? : ; ~ 和换行。
     * 其余（emoji、控制符、各类花体/符号装饰、零宽字符等）一律剔除，避免签名区被塞满怪符号。
     */
    public static String clean(String src, int maxLen) {
        if (src == null) return "";
        StringBuilder b = new StringBuilder();
        int i = 0;
        while (i < src.length()) {
            int cp = src.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == '\n') {
                b.append('\n');
                continue;
            }
            if (Character.isWhitespace(cp)) {
                b.append(' ');
                continue;
            }
            if (Character.isLetterOrDigit(cp)) {
                b.appendCodePoint(cp);
                continue;
            }
            /* emoji 与它的连接符/变体选择符都留着，签名里可以正常放一只猫 */
            if (isEmoji(cp) || cp == 0x200D || cp == 0xFE0F || cp == 0x20E3) {
                b.appendCodePoint(cp);
                continue;
            }
            if (cp < 128 && ",.·-_()[]/+&'\"!?:;~".indexOf((char) cp) >= 0) b.appendCodePoint(cp);
        }
        String v = b.toString().trim();
        /* 按码点截断：手写「末尾是不是高位代理」只能挡掉一半情况，
           组合 emoji 的修饰符照样会被切掉。统一交给 Kotlin 那边的 Grapheme。 */
        if (maxLen > 0 && com.clearblue.furrygamehub.ktext.Grapheme.count(v) > maxLen) {
            v = com.clearblue.furrygamehub.ktext.Grapheme.safeCut(v, maxLen).toString();
        }
        return v;
    }

    /** emoji 大致所在的区段：箭头符号、各类符号、补充符号面，够覆盖日常用的那些。 */
    private static boolean isEmoji(int cp) {
        return (cp >= 0x2190 && cp <= 0x2BFF)
                || (cp >= 0x1F000 && cp <= 0x1FAFF)
                || (cp >= 0x1F900 && cp <= 0x1F9FF)
                || cp == 0x2764 || cp == 0x2665 || cp == 0x2666 || cp == 0x2660 || cp == 0x2663
                || (cp >= 0xFE00 && cp <= 0xFE0F);
    }

    /** 常规标点：英文半角、中文全角与常见排版符号。 */
    private static final String OK_PUNCT =
            ",.?!:;'\"()[]{}<>/\\-_+=&%@#*~^|`"           // 英文半角
            + "，。！？：；、（）【】《》〈〉「」『』〔〕…—～·“”‘’–―‐"  // 中文与排版
            + "％＃＠＆＊＋＝／＼｜﹏￥";                            // 全角常用

    private static boolean okPunct(char ch) {
        if (OK_PUNCT.indexOf(ch) >= 0) return true;
        // 全角 ASCII 标点区，汉字标点区
        if (ch >= '\uFF01' && ch <= '\uFF5E') return true;
        if (ch >= '\u3000' && ch <= '\u303F') return true;
        return false;
    }

    /**
     * 简介、推荐语这类要保留原意的话：中英文、数字、常规标点、换行都留；
     * emoji、花体装饰、零宽字符、罕见符号一律剔除。连续空行压成一行，最后按字数截断。
     * 实时输入时不做这层过滤（会让输入法重复出字），只在保存时跑一次。
     */
    public static String soft(String src, int maxLen) {
        if (src == null) return "";
        String s = src.replace("\r\n", "\n").replace('\r', '\n').replace("\t", "    ");
        StringBuilder b = new StringBuilder();
        int i = 0;
        while (i < s.length()) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == '\n') {
                b.append('\n');
                continue;
            }
            if (cp == ' ' || cp == 0x3000) {
                b.append(' ');
                continue;
            }
            if (Character.isLetterOrDigit(cp)) {
                b.appendCodePoint(cp);
                continue;
            }
            if (isEmoji(cp) || cp == 0x200D || cp == 0xFE0F || cp == 0x20E3) {
                b.appendCodePoint(cp);
                continue;
            }
            if (cp < 128 && okPunct((char) cp)) b.appendCodePoint(cp);
            else if (cp >= 128 && cp < 0x10000 && okPunct((char) cp)) b.appendCodePoint(cp);
        }
        String v = b.toString();
        while (v.indexOf("  ") >= 0) v = v.replace("  ", " ");
        while (v.indexOf("\n ") >= 0) v = v.replace("\n ", "\n");
        while (v.indexOf(" \n") >= 0) v = v.replace(" \n", "\n");
        while (v.indexOf("\n\n\n") >= 0) v = v.replace("\n\n\n", "\n\n");
        while (v.startsWith("\n")) v = v.substring(1);
        v = v.trim();
        if (maxLen > 0 && com.clearblue.furrygamehub.ktext.Grapheme.count(v) > maxLen) {
            v = com.clearblue.furrygamehub.ktext.Grapheme.safeCut(v, maxLen).toString().trim();
        }
        return v;
    }

    // ------------------------------------------------------- 公开开关

    /** 访客页是否展示某一栏：fav 内容收藏 / web 网页收藏 / history 浏览历史 / rec 推荐。 */
    public static boolean pub(Context c, String key) {
        /* 默认不公开：四栏要用户自己一项项打开，才不会把浏览记录之类的东西推上公开仓库。 */
        return getB(c, KEY_PUB + key, false);
    }

    public static void setPub(Context c, String key, boolean on) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PROFILE);
        putB(c, KEY_PUB + key, on);
        CloudCard.autoSync(c);
    }

    /** 精选照片：默认公开（这是自己特意挑的图），可以单独关掉。 */
    public static boolean photoPublic(Context c) {
        return getB(c, KEY_PUB + "photo", true);
    }

    public static void setPhotoPublic(Context c, boolean on) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PROFILE);
        putB(c, KEY_PUB + "photo", on);
        CloudCard.autoSync(c);
    }

    /** 名片分栏的固定几项，「精选照片」是排在简介前后的那一块，其余是页签。 */
    public static final String[] CARD_SECTIONS = {"photos", "rec", "fav", "web", "history"};

    /** 名片分栏顺序：用户自己排，默认精选照片在最前、其余按推荐/收藏/网页/浏览。 */
    public static java.util.List<String> sectionOrder(Context c) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        String raw = getS(c, KEY_UI + "sorder", "");
        if (raw != null && raw.trim().length() > 0) {
            for (String k : raw.split(",")) {
                String v = k == null ? "" : k.trim();
                if (v.length() == 0) continue;
                boolean known = false;
                for (String x : CARD_SECTIONS) if (x.equals(v)) known = true;
                if (known && !out.contains(v)) out.add(v);
            }
        }
        for (String x : CARD_SECTIONS) if (!out.contains(x)) out.add(x);
        return out;
    }

    public static void setSectionOrder(Context c, java.util.List<String> order) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PROFILE);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < order.size(); i++) {
            if (i > 0) b.append(',');
            b.append(order.get(i));
        }
        putS(c, KEY_UI + "sorder", b.toString());
    }

    /** 把某一栏往前/往后挪一位。dir 传 -1 或 +1，到头就不动。 */
    public static void moveSection(Context c, String key, int dir) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PROFILE);
        java.util.List<String> order = sectionOrder(c);
        int at = order.indexOf(key);
        int to = at + dir;
        if (at < 0 || to < 0 || to >= order.size()) return;
        order.remove(at);
        order.add(to, key);
        setSectionOrder(c, order);
    }

    /** 把某一栏挪到第 to 位（0 起算，越界就夹到两端）。 */
    public static void moveSectionTo(Context c, String key, int to) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PROFILE);
        java.util.List<String> order = sectionOrder(c);
        if (!order.remove(key)) return;
        if (to < 0) to = 0;
        if (to > order.size()) to = order.size();
        order.add(to, key);
        setSectionOrder(c, order);
    }

    /** 把某一栏提到最前。 */
    public static void moveSectionToTop(Context c, String key) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PROFILE);
        java.util.List<String> order = sectionOrder(c);
        order.remove(key);
        order.add(0, key);
        setSectionOrder(c, order);
    }

    /** 恢复默认顺序：photos, rec, fav, web, history。 */
    public static void resetSectionOrder(Context c) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PROFILE);
        java.util.List<String> order = new java.util.ArrayList<String>();
        for (String x : CARD_SECTIONS) order.add(x);
        setSectionOrder(c, order);
    }

    /** 精选照片置顶：其实就是「photos 是不是排在第一」。 */
    public static boolean pinPhotos(Context c) {
        java.util.List<String> order = sectionOrder(c);
        return !order.isEmpty() && "photos".equals(order.get(0));
    }

    public static void setPinPhotos(Context c, boolean on) {
        java.util.List<String> order = sectionOrder(c);
        order.remove("photos");
        if (on) order.add(0, "photos");
        else order.add(1, "photos");
        setSectionOrder(c, order);
    }

    // ------------------------------------------------------- 我的推荐

    /** 一条推荐：指向库里某个条目，附一句自己的推荐语。 */
    public static final class Rec {
        public String type;
        public int index;
        public String title;
        public String desc;
        public long time;
    }

    public static List<Rec> recs(Context c) {
        List<Rec> out = new ArrayList<Rec>();
        try {
            JSONArray arr = new JSONArray(getS(c, KEY_RECS, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Rec r = new Rec();
                r.type = o.optString("type", "");
                r.index = o.optInt("index", 0);
                r.title = o.optString("title", "");
                r.desc = o.optString("desc", "");
                r.time = o.optLong("time", 0L);
                if (r.title.length() > 0) out.add(r);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ProfileStore"); }
        return out;
    }

    private static void writeRecs(Context c, List<Rec> list) {
        JSONArray arr = new JSONArray();
        try {
            for (Rec r : list) {
                JSONObject o = new JSONObject();
                o.put("type", r.type);
                o.put("index", r.index);
                o.put("title", r.title);
                o.put("desc", r.desc);
                o.put("time", r.time);
                arr.put(o);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ProfileStore"); }
        putS(c, KEY_RECS, arr.toString());
    }

    public static boolean hasRec(Context c, String type, int index) {
        for (Rec r : recs(c)) if (r.type.equals(type) && r.index == index) return true;
        return false;
    }

    public static String recDesc(Context c, String type, int index) {
        for (Rec r : recs(c)) if (r.type.equals(type) && r.index == index) return r.desc;
        return "";
    }

    /** 新增或更新一条推荐（同一条目只保留一条）。 */
    public static void putRec(Context c, String type, int index, String title, String desc) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PROFILE);
        List<Rec> list = recs(c);
        String d = soft(desc, 200);
        for (Rec r : list) {
            if (r.type.equals(type) && r.index == index) {
                r.desc = d;
                r.title = title;
                r.time = System.currentTimeMillis();
                writeRecs(c, list);
                return;
            }
        }
        Rec r = new Rec();
        r.type = type;
        r.index = index;
        r.title = title;
        r.desc = d;
        r.time = System.currentTimeMillis();
        list.add(0, r);
        writeRecs(c, list);
        CloudCard.autoSync(c);
    }

    public static void removeRec(Context c, String type, int index) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PROFILE);
        List<Rec> list = recs(c);
        for (int i = 0; i < list.size(); i++) {
            Rec r = list.get(i);
            if (r.type.equals(type) && r.index == index) {
                list.remove(i);
                break;
            }
        }
        writeRecs(c, list);
        CloudCard.autoSync(c);
    }

    // ------------------------------------------------------- 标签配色

    /** 标签自定义底色；0 表示用主题默认色。 */
    public static int tagColor(Context c, String tag) {
        try {
            JSONObject o = new JSONObject(sp(c).getString(KEY_TAG_COLORS, "{}"));
            return o.optInt(tag, 0);
        } catch (Throwable t) {
            return 0;
        }
    }

    public static void setTagColor(Context c, String tag, int color) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PROFILE);
        try {
            JSONObject o = new JSONObject(sp(c).getString(KEY_TAG_COLORS, "{}"));
            if (color == 0) o.remove(tag);
            else o.put(tag, color);
            sp(c).edit().putString(KEY_TAG_COLORS, o.toString()).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ProfileStore"); }
        CloudCard.autoSync(c);
    }

    private static File dir(Context c) {
        File d = new File(c.getFilesDir(), "profile");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static File avatarFile(Context c) {
        return pic(c, "avatar.png");
    }

    public static File bannerFile(Context c) {
        return pic(c, "banner.png");
    }

    /** 头像/背景图按账号分文件：<ID>-avatar.png，互不覆盖。 */
    private static File pic(Context c, String base) {
        String uid = id(c);
        File f = new File(dir(c), uid + "-" + base);
        if (!f.exists() && uid.equals(legacyOwner(c))) {
            File old = new File(dir(c), base);
            if (old.isFile() && old.length() > 1024) old.renameTo(f);
        }
        return f;
    }

    /** 旧全局资料归哪个账号（收藏/历史这类按账号分文件时要用同一个归属）。 */
    public static String owner(Context c) {
        return legacyOwner(c);
    }

    /** 把一个账号在本机存的资料整份删掉（账号表里那条由 Account.remove 负责）。 */
    public static void dropAccount(Context c, String id) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PROFILE);
        if (id == null || id.length() == 0) return;
        SharedPreferences.Editor e = sp(c).edit();
        for (String base : new String[]{"name", "bio", "tags", "recs", "tag_colors",
                "avatar_ver", "banner_ver", "pub_fav", "pub_web", "pub_history", "pub_rec",
                "pub_photo"}) {
            e.remove(base + "|" + id);
        }
        e.apply();
        File d = dir(c);
        for (String base : new String[]{"avatar.png", "banner.png"}) {
            File f = new File(d, id + "-" + base);
            if (f.isFile()) f.delete();
        }
        try { PhotoStore.clearOf(c, id); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ProfileStore"); }
        Scope.drop(c, id, new String[]{"fgh_favorites", "fgh_web", "fgh_seen", "fgh_recent"});
    }

    /** 整理结果：清掉几个键、清了哪些。 */
    public static final class CleanReport {
        public final int count;
        public final String detail;

        CleanReport(int count, String detail) {
            this.count = count;
            this.detail = detail;
        }
    }

    /**
     * 清掉「旧的全局键」：这些键在迁移到「键|账号」之后就不该再被读了。
     * 只清已经有对应按账号副本的，当前账号的数据一个不动。
     */
    public static CleanReport cleanLegacy(Context c) {
        SharedPreferences p = sp(c);
        String owner = legacyOwner(c);
        if (owner == null || owner.length() == 0) return new CleanReport(0, "");
        String[] bases = new String[]{"name", "bio", "tags", "recs", "tag_colors",
                "avatar_ver", "banner_ver", "pub_fav", "pub_web", "pub_history", "pub_rec", "pub_photo"};
        SharedPreferences.Editor e = p.edit();
        java.util.List<String> gone = new java.util.ArrayList<String>();
        for (String b : bases) {
            if (!p.contains(b)) continue;
            if (!p.contains(b + "|" + owner)) continue;
            e.remove(b);
            gone.add(b);
        }
        e.apply();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < gone.size(); i++) {
            if (i > 0) sb.append("、");
            sb.append(gone.get(i));
        }
        return new CleanReport(gone.size(), sb.toString());
    }

    /** 别的账号在本机存的标签（逗号分隔原文）。 */
    public static java.util.List<String> tagsOf(Context c, String id) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        if (id == null || id.length() == 0) return out;
        String raw = sp(c).getString("tags|" + id, "");
        if (raw == null || raw.trim().length() == 0) return out;
        for (String t : raw.split(",")) {
            String v = t == null ? "" : t.trim();
            if (v.length() > 0) out.add(v);
        }
        return out;
    }

    /**
     * 新账号开号时，按用户勾的那几项从旧账号搬一份过来（标签 / 背景图）。
     * 只搬这两样，头像、简介、称号一律不搬，免得新账号长得像旧账号的复制品。
     */
    public static void inheritFrom(Context c, String fromId, boolean tags, boolean banner) {
        if (fromId == null || fromId.length() == 0) return;
        if (tags) {
            java.util.List<String> t = tagsOf(c, fromId);
            if (!t.isEmpty()) setTags(c, t);
        }
        if (banner) {
            File src = new File(dir(c), fromId + "-banner.png");
            File dst = bannerFile(c);
            if (src.isFile() && src.length() > 1024 && !src.equals(dst)) {
                try {
                    java.io.FileInputStream in = new java.io.FileInputStream(src);
                    java.io.FileOutputStream out = new java.io.FileOutputStream(dst);
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    in.close();
                    out.close();
                    bumpBanner(c);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ProfileStore"); }
            }
        }
    }

    /** 别的账号（不是当前这个）存着的名称；没有就返回空串。 */
    public static String nameOf(Context c, String id) {
        if (id == null || id.length() == 0) return "";
        return openStored(c, sp(c).getString(KEY_NAME + "|" + id, ""));
    }

    /** 别的账号存着的简介；没有就空串。 */
    public static String bioOf(Context c, String id) {
        if (id == null || id.length() == 0) return "";
        return openStored(c, sp(c).getString(KEY_BIO + "|" + id, ""));
    }

    /** 别的账号在本机存着的头像文件（按 ID 命名，读谁的都行）。 */
    public static File avatarFileOf(Context c, String id) {
        return new File(dir(c), id + "-avatar.png");
    }

    public static boolean hasAvatarOf(Context c, String id) {
        File f = avatarFileOf(c, id);
        return f.isFile() && f.length() > 1024;
    }

    public static boolean hasAvatar(Context c) {
        File f = avatarFile(c);
        return f.isFile() && f.length() > 1024;
    }

    public static boolean hasBanner(Context c) {
        File f = bannerFile(c);
        return f.isFile() && f.length() > 1024;
    }

    /** 换图后版本号 +1，页面据此丢掉旧的位图缓存。 */
    public static void bumpAvatar(Context c) {
        sp(c).edit().putInt(mine(c, KEY_AVATAR), getI(c, KEY_AVATAR, 0) + 1).apply();
    }

    public static void bumpBanner(Context c) {
        sp(c).edit().putInt(mine(c, KEY_BANNER), getI(c, KEY_BANNER, 0) + 1).apply();
    }





    public static void clearAvatar(Context c) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PROFILE);
        File f = avatarFile(c);
        if (f.isFile()) f.delete();
        bumpAvatar(c);
    }

    public static void clearBanner(Context c) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.PROFILE);
        File f = bannerFile(c);
        if (f.isFile()) f.delete();
        bumpBanner(c);
    }

    /** 使用天数：从第一次打开算起，当天算第 1 天。 */
    public static int days(Context c) {
        touch(c);
        long first = sp(c).getLong(KEY_FIRST, 0L);
        if (first <= 0L) return 1;
        SimpleDateFormat f = new SimpleDateFormat("yyyyMMdd", Locale.US);
        try {
            Date a = f.parse(f.format(new Date(first)));
            Date b = f.parse(f.format(new Date()));
            long diff = (b.getTime() - a.getTime()) / 86400000L;
            return (int) Math.max(1, diff + 1);
        } catch (Throwable t) {
            long diff = (System.currentTimeMillis() - first) / 86400000L;
            return (int) Math.max(1, diff + 1);
        }
    }

    /** 安装包下载完成次数：直接数下载中心里已完成的任务。 */
    public static int downloads(Context c) {
        int n = 0;
        try {
            for (Downloads.Task t : Downloads.all()) {
                if (t != null && t.state == Downloads.STATE_DONE) n++;
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ProfileStore"); }
        return n;
    }
}
