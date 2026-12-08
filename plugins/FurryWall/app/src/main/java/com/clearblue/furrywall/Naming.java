package com.clearblue.furrywall;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 把公开源标签整理成“角色名 · 作品名”，避免卡片全是编号。 */
public final class Naming {
    private static final Set<String> GENERIC = new HashSet<String>(Arrays.asList(
            "animated", "absurdres", "highres", "lowres", "1girl", "1boy", "2girls", "2boys",
            "multiple_girls", "multiple_boys", "solo", "solo_focus", "commentary", "commentary_request",
            "english_commentary", "translated", "bad_id", "artist_name", "copyright_request",
            "character_request", "scan", "official_art", "game_cg", "wallpaper", "sample", "tagme",
            "text", "watermark", "logo", "signature", "twitter_username", "web_address", "artist_unknown",
            "character_acting", "background_animation", "effects", "smears", "cgi",
            "running", "fighting", "explosions", "smoke", "debris", "beams", "liquid", "morphing",
            "creatures", "presumed", "animated_effects", "black_hair", "blonde_hair", "brown_hair",
            "blue_hair", "red_hair", "white_hair", "grey_hair", "pink_hair", "purple_hair", "green_hair",
            "multicolored_hair", "long_hair", "short_hair", "twintails", "ponytail", "braid", "bangs",
            "blue_eyes", "red_eyes", "green_eyes", "yellow_eyes", "purple_eyes", "heterochromia",
            "smile", "open_mouth", "blush", "looking_at_viewer", "simple_background", "white_background",
            "transparent_background", "photoshop", "medium", "large", "huge", "fabric", "meme", "dance",
            "sound", "video", "webm", "mp4", "arms_up", "black_shirt", "blunt_bangs", "cat_hair_ornament",
            "chromatic_aberration", "crying", "crying_with_eyes_open", "dot_nose", "film_grain",
            "frilled_sleeves", "frills", "glitch", "glowstick", "grey_background", "hair_ornament",
            "hairclip", "holding", "holding_glowstick", "hood", "hoodie", "long_sleeves",
            "looking_at_animal", "sidelocks", "straight-on", "tears", "teeth", "tongue", "violet_eyes",
            "purple_theme", "portrait", "screaming", "shirt", "food", "fruit", "apple", "bag",
            "shopping_bag", "black_gloves", "boots", "black_boots", "cape", "purple_cape", "cabbage",
            "cat", "goggles", "goggles_on_head", "jacket", "white_jacket", "white_skirt", "skirt",
            "speech_bubble", "spoken_exclamation_mark", "from_above", "full_body", "holding_bag",
            "long_skirt", "gloves", "1girls", "2others", "artist", "original", "spot_color"
    ));

    /** 常见角色标签 → 显示名 / 作品。标签是 Safebooru 的 lower_snake 写法。 */
    private static final Map<String, String[]> KNOWN = new HashMap<String, String[]>();
    private static final Set<String> KNOWN_SERIES = new HashSet<String>(Arrays.asList(
            "vocaloid", "reverse:1999", "hololive", "genshin_impact", "honkai", "arknights",
            "fate", "touhou", "blue_archive", "aikatsu!", "love_live!", "idolmaster", "umamusume",
            "pokemon", "digimon", "naruto", "one_piece", "bleach", "attack_on_titan", "demon_slayer",
            "jujutsu_kaisen", "chainsaw_man", "spy x family", "bocchi", "k_on", "persona",
            "final_fantasy", "nier", "league_of_legends", "overwatch", "valorant", "star_rail",
            "zenless_zone_zero", "wuthering_waves", "nikke", "azur_lane", "kemono_friends",
            "beastars", "splatoon", "kirby", "sonic", "zelda", "mario", "original"
    ));

    static {
        add("hatsune_miku", "Hatsune Miku", "Vocaloid");
        add("kagamine_rin", "Kagamine Rin", "Vocaloid");
        add("kagamine_len", "Kagamine Len", "Vocaloid");
        add("megurine_luka", "Megurine Luka", "Vocaloid");
        add("hoshimachi_suisei", "Hoshimachi Suisei", "Hololive");
        add("merel", "Merel", "Reverse:1999");
        add("vertin", "Vertin", "Reverse:1999");
        add("sonetto", "Sonetto", "Reverse:1999");
        add("matilda", "Matilda", "Reverse:1999");
        add("regulus", "Regulus", "Reverse:1999");
        add("sotheby", "Sotheby", "Reverse:1999");
        add("an_an", "An An", "Reverse:1999");
        add("hu_tao", "Hu Tao", "Genshin Impact");
        add("ganyu", "Ganyu", "Genshin Impact");
        add("raiden_shogun", "Raiden Shogun", "Genshin Impact");
        add("kamisato_ayaka", "Kamisato Ayaka", "Genshin Impact");
        add("yae_miko", "Yae Miko", "Genshin Impact");
        add("klee", "Klee", "Genshin Impact");
        add("mona", "Mona", "Genshin Impact");
        add("fischl", "Fischl", "Genshin Impact");
        add("venti", "Venti", "Genshin Impact");
        add("zhongli", "Zhongli", "Genshin Impact");
        add("xiao", "Xiao", "Genshin Impact");
        add("tartaglia", "Tartaglia", "Genshin Impact");
        add("nahida", "Nahida", "Genshin Impact");
        add("furina", "Furina", "Genshin Impact");
        add("artoria_pendragon", "Artoria Pendragon", "Fate");
        add("saber", "Saber", "Fate");
        add("rin_tosaka", "Rin Tohsaka", "Fate");
        add("asuka_langley", "Asuka Langley", "Evangelion");
        add("rei_ayanami", "Rei Ayanami", "Evangelion");
        add("rem", "Rem", "Re:Zero");
        add("ram", "Ram", "Re:Zero");
        add("emilia", "Emilia", "Re:Zero");
        add("megumin", "Megumin", "KonoSuba");
        add("aqua", "Aqua", "KonoSuba");
        add("darkness", "Darkness", "KonoSuba");
    }

    private Naming() {}

    private static void add(String tag, String name, String series) {
        KNOWN.put(tag, new String[]{name, series});
    }

    /** Safebooru：已知角色优先，其次角色_(作品)，再次作品名，最后独立标签。 */
    public static String fromSafebooru(String tags, String id) {
        return fromTags(tags, "Safebooru", "Anime");
    }

    /** Sakugabooru：同样先角色，作品名次之，最后独立标签。 */
    public static String fromSakugabooru(String tags, String id) {
        return fromTags(tags, "Sakugabooru", "Clip");
    }

    private static String fromTags(String tags, String fallback, String label) {
        String[] parts = tags == null ? new String[0] : tags.trim().split(" ");
        for (String p : parts) {
            String bare = p;
            int q = p.indexOf("_(");
            if (q > 0) bare = p.substring(0, q);
            String[] hit = KNOWN.get(bare);
            if (hit != null) return hit[0] + " · " + hit[1];
        }
        for (String p : parts) {
            if (p.endsWith("_(series)") && p.length() > 10) {
                String name = p.substring(0, p.length() - 9);
                if (!GENERIC.contains(name)) return pretty(name);
            }
        }
        for (String p : parts) {
            int q = p.indexOf("_(");
            if (q > 0 && p.endsWith(")")) {
                String name = p.substring(0, q);
                String show = p.substring(q + 2, p.length() - 1);
                if (!GENERIC.contains(name) && !GENERIC.contains(show)
                        && (KNOWN_SERIES.contains(show) || p.endsWith("_(series)"))) {
                    return pretty(name) + " · " + pretty(show);
                }
            }
            if (p.endsWith("_series") && p.length() > 7 && !GENERIC.contains(p.substring(0, p.length() - 7))) {
                return pretty(p.substring(0, p.length() - 7));
            }
        }
        for (String p : parts) {
            if (p.length() > 2 && !GENERIC.contains(p) && !p.startsWith("artist_")
                    && !p.matches("[0-9:]+")) {
                return pretty(p) + " · " + label;
            }
        }
        return fallback + " · " + label;
    }

    public static String pretty(String raw) {
        if (raw == null) return "";
        String s = raw.replace('_', ' ').trim();
        if (s.length() == 0) return s;
        String[] words = s.split(" ");
        StringBuilder b = new StringBuilder();
        for (String w : words) {
            if (w.length() == 0) continue;
            if (b.length() > 0) b.append(' ');
            b.append(w.substring(0, 1).toUpperCase(Locale.ROOT)).append(w.substring(1));
        }
        return b.toString();
    }
}
