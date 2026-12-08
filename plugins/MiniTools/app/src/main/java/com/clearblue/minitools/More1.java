package com.clearblue.minitools;

import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.charset.Charset;
import java.util.Locale;
import java.util.zip.Adler32;
import java.util.zip.CRC32;

/** 校验、摘要、字符集与几种少见编码，共 54 个工具。 */
final class More1 {

    private More1() {}

    private static void t(String id, String zh, String tw, String en,
                          String dzh, String dtw, String den, Tool.Fn fn) {
        Tools.add(new Tool(id, "code", zh, tw, en, dzh, dtw, den, new Tool.In[]{Gen.txt()}, fn));
    }

    private static final String B58 = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
    private static final String B62 = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";

    static void addAll() {
        String[] algo = {"MD5", "SHA-1", "SHA-256", "SHA-512"};
        String[] azh = {"MD5 摘要", "SHA-1 摘要", "SHA-256 摘要", "SHA-512 摘要"};
        String[] atw = {"MD5 摘要", "SHA-1 摘要", "SHA-256 摘要", "SHA-512 摘要"};
        String[] aen = {"MD5 digest", "SHA-1 digest", "SHA-256 digest", "SHA-512 digest"};
        for (int i = 0; i < algo.length; i++) {
            final String a = algo[i];
            t("hx." + i, azh[i] + "（十六进制）", atw[i] + "（十六進位）", aen[i] + " (hex)",
                    "对文本做 " + a + " 摘要，输出小写十六进制。", "對文字做 " + a + " 摘要，輸出小寫十六進位。",
                    "Compute the " + a + " digest of the text and print lowercase hex.",
                    (c, in) -> Kit.digest(a, Gen.s(in, 0)));
            t("hb." + i, azh[i] + "（Base64）", atw[i] + "（Base64）", aen[i] + " (base64)",
                    "对文本做 " + a + " 摘要，输出 Base64，适合放进报文或文件名。",
                    "對文字做 " + a + " 摘要，輸出 Base64，適合放進報文或檔名。",
                    "Compute the " + a + " digest and print it as base64.",
                    (c, in) -> Base64.encodeToString(
                            digestBytes(a, Gen.s(in, 0)), Base64.NO_WRAP));
        }

        // ---- 校验和 ----
        Tools.add(new Tool("sum.crc32", "code", "CRC-32 校验", "CRC-32 校驗", "CRC-32",
                "把文本按 UTF-8 算 CRC-32，输出 8 位十六进制。", "把文字按 UTF-8 算 CRC-32，輸出 8 位十六進位。",
                "CRC-32 of the UTF-8 bytes, as 8 hex digits.", new Tool.In[]{Gen.txt()}, (c, in) -> {
            CRC32 crc = new CRC32();
            crc.update(Gen.s(in, 0).getBytes(Charset.forName("UTF-8")));
            return String.format(Locale.US, "%08x", crc.getValue());
        }, false));
        Tools.add(new Tool("sum.adler32", "code", "Adler-32 校验", "Adler-32 校驗", "Adler-32",
                "把文本按 UTF-8 算 Adler-32。", "把文字按 UTF-8 算 Adler-32。",
                "Adler-32 of the UTF-8 bytes.", new Tool.In[]{Gen.txt()}, (c, in) -> {
            Adler32 a = new Adler32();
            a.update(Gen.s(in, 0).getBytes(Charset.forName("UTF-8")));
            return String.format(Locale.US, "%08x", a.getValue());
        }, false));
        t("sum.fnv", "FNV-1a 32 位", "FNV-1a 32 位", "FNV-1a 32",
                "非加密哈希，常用于哈希表和布隆过滤器。", "非加密雜湊，常用於雜湊表和布隆過濾器。",
                "A fast non-cryptographic hash, often used in hash tables and bloom filters.",
                (c, in) -> {
                    int h = 0x811c9dc5;
                    for (byte b : Gen.s(in, 0).getBytes(Charset.forName("UTF-8"))) {
                        h ^= (b & 0xFF);
                        h *= 0x01000193;
                    }
                    return String.format(Locale.US, "%08x", h);
                });
        t("sum.djb2", "djb2 哈希", "djb2 雜湊", "djb2 hash",
                "经典的字符串哈希，输出无符号十进制。", "經典的字串雜湊，輸出無符號十進位。",
                "The classic string hash, printed as an unsigned decimal.",
                (c, in) -> {
                    long h = 5381;
                    for (byte b : Gen.s(in, 0).getBytes(Charset.forName("UTF-8"))) h = ((h << 5) + h + (b & 0xFF)) & 0xFFFFFFFFL;
                    return String.valueOf(h);
                });
        t("sum.sdbm", "sdbm 哈希", "sdbm 雜湊", "sdbm hash",
                "另一种常见字符串哈希，输出无符号十进制。", "另一種常見字串雜湊，輸出無符號十進位。",
                "Another common string hash, printed as an unsigned decimal.",
                (c, in) -> {
                    long h = 0;
                    for (byte b : Gen.s(in, 0).getBytes(Charset.forName("UTF-8"))) h = ((b & 0xFF) + (h << 6) + (h << 16) - h) & 0xFFFFFFFFL;
                    return String.valueOf(h);
                });
        t("sum.javahash", "Java 字符串哈希", "Java 字串雜湊", "Java string hash",
                "就是 String.hashCode() 的值，调试 HashMap 时用。", "就是 String.hashCode() 的值，除錯 HashMap 時用。",
                "Exactly String.hashCode(), handy when debugging hash maps.",
                (c, in) -> String.valueOf(Gen.s(in, 0).hashCode()));
        t("sum.xor8", "逐字节异或校验", "逐位元組互斥或校驗", "Byte XOR check",
                "所有字节异或后输出两位十六进制，串口协议常用。", "所有位元組互斥或後輸出兩位十六進位，串列埠協定常用。",
                "XOR of every byte, as two hex digits; common in serial protocols.",
                (c, in) -> String.format(Locale.US, "%02x", xor(Gen.s(in, 0))));
        t("sum.sum8", "逐字节求和校验", "逐位元組求和校驗", "Byte sum check",
                "所有字节相加取低 8 位，输出两位十六进制。", "所有位元組相加取低 8 位，輸出兩位十六進位。",
                "Sum of every byte, low 8 bits, as two hex digits.",
                (c, in) -> String.format(Locale.US, "%02x", sum(Gen.s(in, 0))));

        // ---- 字符集互转 ----
        String[] cs = {"UTF-8", "GBK", "ISO-8859-1", "UTF-16BE", "Big5", "Shift_JIS"};
        String[] czh = {"UTF-8", "GBK", "ISO-8859-1", "UTF-16BE", "Big5", "Shift_JIS"};
        for (int i = 0; i < cs.length; i++) {
            for (int j = 0; j < cs.length; j++) {
                if (i == j) continue;
                final String from = cs[i], to = cs[j];
                Tools.add(new Tool("cs." + i + "_" + j, "code",
                        czh[i] + " 字节按 " + czh[j] + " 读", czh[i] + " 位元組按 " + czh[j] + " 讀",
                        czh[i] + " bytes read as " + czh[j],
                        "把文本按 " + from + " 编码得到字节，再按 " + to + " 解码，用来查乱码或抓包里的错位。",
                        "把文字按 " + from + " 編碼得到位元組，再按 " + to + " 解碼，用來查亂碼或抓包裡的錯位。",
                        "Encode the text as " + from + " then decode those bytes as " + to + "; useful for mojibake hunting.",
                        new Tool.In[]{Gen.txt()}, (c, in) -> {
                            byte[] raw = Gen.s(in, 0).getBytes(Charset.forName(from));
                            return L.t(c, "结果：", "結果：", "Result: ") + new String(raw, Charset.forName(to))
                                    + "\n" + L.t(c, "原始字节：", "原始位元組：", "Bytes: ") + Kit.hex(raw);
                        }, false));
            }
        }

        // ---- Base58 / Base62 / Ascii85 / QP ----
        t("b58.e", "Base58 编码", "Base58 編碼", "Base58 encode",
                "比特币用的字母表，去掉了 0OIl 这些容易看错的字符。", "比特幣用的字母表，去掉了 0OIl 這些容易看錯的字元。",
                "The Bitcoin alphabet, without the easily confused 0OIl characters.",
                (c, in) -> baseX(Gen.s(in, 0).getBytes(Charset.forName("UTF-8")), B58));
        t("b58.d", "Base58 解码", "Base58 解碼", "Base58 decode",
                "把 Base58 还原成文本，非法字符会直接提示。", "把 Base58 還原成文字，非法字元會直接提示。",
                "Turn Base58 back into text; invalid characters are reported.",
                (c, in) -> new String(unbaseX(Gen.d(in, 0), B58), Charset.forName("UTF-8")));
        t("b62.e", "Base62 编码", "Base62 編碼", "Base62 encode",
                "只用数字和大小写字母，适合短链接。", "只用數字和大小寫字母，適合短連結。",
                "Digits plus letters only, handy for short links.",
                (c, in) -> baseX(Gen.s(in, 0).getBytes(Charset.forName("UTF-8")), B62));
        t("b62.d", "Base62 解码", "Base62 解碼", "Base62 decode",
                "把 Base62 还原成文本。", "把 Base62 還原成文字。",
                "Turn Base62 back into text.",
                (c, in) -> new String(unbaseX(Gen.d(in, 0), B62), Charset.forName("UTF-8")));
        t("a85.e", "Ascii85 编码", "Ascii85 編碼", "Ascii85 encode",
                "PDF 里常见的编码，四个字节变五个字符。", "PDF 裡常見的編碼，四個位元組變五個字元。",
                "The encoding used inside PDFs: four bytes become five characters.",
                (c, in) -> ascii85(Gen.s(in, 0).getBytes(Charset.forName("UTF-8")), true));
        t("a85.d", "Ascii85 解码", "Ascii85 解碼", "Ascii85 decode",
                "把 Ascii85 还原成文本。", "把 Ascii85 還原成文字。",
                "Decode Ascii85 back into text.",
                (c, in) -> ascii85(Gen.d(in, 0).getBytes(Charset.forName("UTF-8")), false));
        t("qp.e", "Quoted-Printable 编码", "Quoted-Printable 編碼", "Quoted-Printable encode",
                "邮件里把中文和特殊字符转成 =XX 的形式。", "郵件裡把中文和特殊字元轉成 =XX 的形式。",
                "Turn non-ASCII characters into =XX escapes, as in mail headers.",
                (c, in) -> qp(Gen.s(in, 0), true));
        t("qp.d", "Quoted-Printable 解码", "Quoted-Printable 解碼", "Quoted-Printable decode",
                "把 =XX 还原成原始字符。", "把 =XX 還原成原始字元。",
                "Turn =XX escapes back into characters.",
                (c, in) -> qp(Gen.d(in, 0), false));
    }

    // ---------- 实现 ----------

    private static byte[] digestBytes(String algo, String text) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance(algo);
            return md.digest(text.getBytes(Charset.forName("UTF-8")));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static int xor(String s) {
        int v = 0;
        for (byte b : s.getBytes(Charset.forName("UTF-8"))) v ^= (b & 0xFF);
        return v & 0xFF;
    }

    private static int sum(String s) {
        int v = 0;
        for (byte b : s.getBytes(Charset.forName("UTF-8"))) v = (v + (b & 0xFF)) & 0xFF;
        return v;
    }

    static String baseX(byte[] data, String alphabet) {
        BigInteger n = new BigInteger(1, data);
        BigInteger base = BigInteger.valueOf(alphabet.length());
        StringBuilder sb = new StringBuilder();
        while (n.signum() > 0) {
            BigInteger[] qr = n.divideAndRemainder(base);
            sb.append(alphabet.charAt(qr[1].intValue()));
            n = qr[0];
        }
        for (int i = 0; i < data.length && data[i] == 0; i++) sb.append(alphabet.charAt(0));
        if (sb.length() == 0) sb.append(alphabet.charAt(0));
        return sb.reverse().toString();
    }

    static byte[] unbaseX(String s, String alphabet) {
        BigInteger n = BigInteger.ZERO;
        BigInteger base = BigInteger.valueOf(alphabet.length());
        for (int i = 0; i < s.length(); i++) {
            int d = alphabet.indexOf(s.charAt(i));
            if (d < 0) throw new IllegalArgumentException("char");
            n = n.multiply(base).add(BigInteger.valueOf(d));
        }
        byte[] raw = n.signum() == 0 ? new byte[0] : n.toByteArray();
        if (raw.length > 1 && raw[0] == 0) {
            byte[] cut = new byte[raw.length - 1];
            System.arraycopy(raw, 1, cut, 0, cut.length);
            raw = cut;
        }
        return raw;
    }

    private static String ascii85(byte[] data, boolean encode) {
        if (encode) {
            StringBuilder sb = new StringBuilder();
            int i = 0;
            while (i < data.length) {
                int len = Math.min(4, data.length - i);
                long v = 0;
                for (int k = 0; k < 4; k++) v = (v << 8) | (k < len ? (data[i + k] & 0xFF) : 0);
                char[] out = new char[5];
                for (int k = 4; k >= 0; k--) {
                    out[k] = (char) ('!' + (v % 85));
                    v /= 85;
                }
                sb.append(out, 0, len + 1);
                i += len;
            }
            return sb.toString();
        }
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        int i = 0;
        String s = new String(data, Charset.forName("ISO-8859-1"));
        while (i < s.length()) {
            int len = Math.min(5, s.length() - i);
            long v = 0;
            for (int k = 0; k < 5; k++) {
                int d = k < len ? (s.charAt(i + k) - '!') : 84;
                if (d < 0 || d > 84) throw new IllegalArgumentException("char");
                v = v * 85 + d;
            }
            for (int k = 3; k >= 0 && k >= 4 - (len - 1); k--) bo.write((int) ((v >> (8 * k)) & 0xFF));
            i += len;
        }
        return new String(bo.toByteArray(), Charset.forName("ISO-8859-1"));
    }

    private static String qp(String s, boolean encode) {
        if (encode) {
            StringBuilder sb = new StringBuilder();
            for (byte b : s.getBytes(Charset.forName("UTF-8"))) {
                int v = b & 0xFF;
                if (v == 0x20) sb.append('_');
                else if (v >= 33 && v <= 126 && v != '=' && v != '_' && v != '?') sb.append((char) v);
                else sb.append('=').append(String.format(Locale.US, "%02X", v));
            }
            return sb.toString();
        }
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '_') bo.write(' ');
            else if (ch == '=') {
                if (i + 2 >= s.length()) throw new IllegalArgumentException("qp");
                bo.write(Integer.parseInt(s.substring(i + 1, i + 3), 16));
                i += 2;
            } else bo.write(ch);
        }
        return new String(bo.toByteArray(), Charset.forName("UTF-8"));
    }
}
