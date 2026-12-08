package com.clearblue.translator;

import android.content.Context;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** 离线翻译：ML Kit 的本地模型，按语言对下载，下载完不联网也能用。 */
public final class LocalEngine {

    private static Translator cached;
    private static String cachedKey;

    public static String tag(String code) {
        if (code == null) return null;
        String c = code.toLowerCase(Locale.ROOT);
        if (c.equals("auto")) return null;
        if (c.equals("lzh")) return TranslateLanguage.CHINESE;
        if (c.equals("yue") || c.equals("zh-hk")) return TranslateLanguage.CHINESE;
        if (c.equals("nan") || c.equals("hak") || c.equals("wuu") || c.equals("hsn")
                || c.equals("gan") || c.equals("cjy") || c.equals("czh") || c.equals("cdo")
                || c.equals("mnp") || c.equals("cpx")) return TranslateLanguage.CHINESE;
        if (c.equals("iw")) c = "he";
        if (c.contains("-")) c = c.substring(0, c.indexOf('-'));
        return TranslateLanguage.fromLanguageTag(c);
    }

    public static boolean supports(String code) {
        return tag(code) != null;
    }

    public static String translate(Context ctx, String text, String sl, String tl) {
        try {
            String s = tag(sl);
            String t = tag(tl);
            if (t == null) return null;
            if (s == null) s = TranslateLanguage.ENGLISH;
            String key = s + ">" + t;
            if (cached == null || !key.equals(cachedKey)) {
                TranslatorOptions o = new TranslatorOptions.Builder()
                        .setSourceLanguage(s).setTargetLanguage(t).build();
                final Translator tr = Translation.getClient(o);
                Tasks.await(tr.downloadModelIfNeeded(
                        new DownloadConditions.Builder().build()), 90, TimeUnit.SECONDS);
                cached = tr;
                cachedKey = key;
            }
            return Tasks.await(cached.translate(text), 60, TimeUnit.SECONDS);
        } catch (Throwable e) {
            return null;
        }
    }

    /** 悬浮窗专用：不触发模型下载，只用已经下载好的模型，最多等 8 秒。 */
    public static String translateQuick(String text, String sl, String tl) {
        try {
            String s = tag(sl);
            String t = tag(tl);
            if (t == null) return null;
            if (s == null) s = TranslateLanguage.ENGLISH;
            TranslatorOptions o = new TranslatorOptions.Builder()
                    .setSourceLanguage(s).setTargetLanguage(t).build();
            Translator tr = Translation.getClient(o);
            try {
                return Tasks.await(tr.translate(text), 8, TimeUnit.SECONDS);
            } finally {
                try { tr.close(); } catch (Throwable ignored) {}
            }
        } catch (Throwable e) {
            return null;
        }
    }

    public static boolean download(Context ctx, String sl, String tl) {
        try {
            String s = tag(sl);
            String t = tag(tl);
            if (t == null) return false;
            if (s == null) s = TranslateLanguage.ENGLISH;
            TranslatorOptions o = new TranslatorOptions.Builder()
                    .setSourceLanguage(s).setTargetLanguage(t).build();
            Tasks.await(Translation.getClient(o).downloadModelIfNeeded(
                    new DownloadConditions.Builder().build()), 120, TimeUnit.SECONDS);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
