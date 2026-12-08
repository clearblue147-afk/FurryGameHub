package com.winlator.execompat;


import org.bouncycastle.asn1.ASN1Encodable;
import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.ASN1OctetString;
import org.bouncycastle.asn1.ASN1Sequence;
import org.bouncycastle.asn1.ASN1String;
import org.bouncycastle.asn1.cms.Attribute;
import org.bouncycastle.asn1.cms.ContentInfo;
import org.bouncycastle.asn1.x509.AlgorithmIdentifier;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.SignerInformation;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.tsp.TimeStampToken;
import org.bouncycastle.tsp.TimeStampTokenInfo;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.security.MessageDigest;
import java.security.Security;
import java.security.cert.X509Certificate;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** PE Authenticode：内嵌签名、RFC3161 时间戳与同名 .cat 目录签名校验。 */
public final class Authenticode {
    public static final int NONE = 0, BAD = 1, PARTIAL = 2, CHAIN_OK = 3, TRUSTED = 4;

    private static final String OID_TIMESTAMP = "1.2.840.113549.1.9.16.2.14";
    private static final String OID_CODE_SIGNING = "1.3.6.1.5.5.7.3.3";
    private static final String OID_TIME_STAMPING = "1.3.6.1.5.5.7.3.8";
    private static final String OID_ANY_EKU = "2.5.29.37.0";

    public static final class Info {
        public int state = NONE;
        public String detail = "";
        public String signer = "";
        public String issuer = "";
        public String digest = "";
        public int chainLength;
        public int signerCount;
        public boolean timestamp;
        public boolean timestampValid;
        public boolean timestampTrusted;
        public String timestampTime = "";
        public boolean chainTrusted;
        public boolean catalogVerified;
        public String catalogMember = "";
        public int memberCount;
        public String firstMember = "";
        public boolean catalogHashMatched;
        public boolean catalogPageMatched;
        public String sampleMember = "";
        public final List<String> memberNames = new ArrayList<>();
    }

    private static final class SignerCheck {
        boolean ok;
        X509Certificate cert;
        int count;
        boolean chainTrusted;
        List<X509Certificate> chain = new ArrayList<>();
    }

    private static final class TimestampCheck {
        boolean present;
        boolean valid;
        boolean chainTrusted;
        String time = "";
        String reason = "";
    }

    private Authenticode() {}

    /** 内嵌签名；同目录同名 .cat 优先，其次扫描少量其他 .cat，取信任级别更高且覆盖该文件的结果。 */
    public static Info verify(File pe) {
        Info embedded = verifyEmbedded(pe);
        Info best = embedded;
        List<File> localCandidates = candidateCatalogs(pe);
        for (File cat : localCandidates) {
            Info catalog = verifyCatalog(pe, cat);
            if (catalog.catalogVerified) {
                if (catalog.state >= embedded.state || !embedded.catalogVerified) return catalog;
                best = embedded;
                break;
            }
            if (catalog.state > best.state) best = catalog;
        }
        if (best.catalogVerified) return best;
        for (File cat : catRootCatalogs(pe)) {
            boolean dup = false;
            for (File old : localCandidates) if (old.getAbsolutePath().equals(cat.getAbsolutePath())) { dup = true; break; }
            if (dup) continue;
            Info catalog = verifyCatalog(pe, cat);
            if (catalog.catalogVerified) return catalog;
            if (catalog.catalogHashMatched && best.state < catalog.state) best = catalog;
            else if (catalog.state > best.state) best = catalog;
        }
        return best;
    }

    /** 显式指定 .cat 文件校验；适用于系统目录签名或用户自备目录。 */
    public static Info verifyCatalog(File pe, File cat) {
        Info out = new Info();
        if (pe == null || !pe.isFile() || cat == null || !cat.isFile()) {
            out.detail = ExeText.t("没有可用的 .cat 目录文件", "沒有可用的 .cat 目錄檔案", "No .cat catalog file available");
            return out;
        }
        try {
            if (cat.length() <= 0 || cat.length() > 64L * 1024 * 1024) {
                out.state = BAD;
                out.detail = ExeText.t(".cat 文件大小异常", "cat 檔案大小異常", ".cat file size is invalid");
                return out;
            }
            byte[] catBytes = readAll(cat);
            CMSSignedData cms = new CMSSignedData(catBytes);
            Object content = cms.getSignedContent() == null ? null : cms.getSignedContent().getContent();
            if (content == null) {
                out.state = BAD;
                out.detail = ExeText.t(".cat 没有目录内容", ".cat 沒有目錄內容", ".cat has no catalog content");
                return out;
            }
            ASN1Encodable root = content instanceof byte[]
                    ? org.bouncycastle.asn1.ASN1Primitive.fromByteArray((byte[]) content)
                    : (ASN1Encodable) content;
            List<Member> members = new ArrayList<>();
            collectMembers(root, members, 0);
            out.memberCount = members.size();
            if (!members.isEmpty()) out.firstMember = members.get(0).name;
            for (Member m : members) {
                if (out.memberNames.size() < 12) out.memberNames.add(m.name);
                if (looksLikeFileName(m.name) && out.sampleMember.isEmpty()) out.sampleMember = m.name;
            }
            if (members.isEmpty()) {
                out.state = BAD;
                out.detail = ExeText.t(".cat 里没有可识别的成员哈希", ".cat 裡沒有可辨識的成員雜湊", ".cat has no recognizable member hashes");
                return out;
            }

            Member matched = null;
            String digest = null;
            boolean pageMatched = false;
            for (Member m : members) {
                boolean byName = nameMatches(pe.getName(), m.name);
                // 部分微软 catalog 的成员名就是文件哈希（如 <<Obsolete>> 项），允许按整文件哈希匹配。
                if (!byName && !looksLikeHexHash(m.name)) continue;
                String alg = digestForLength(m.hash.length);
                if (alg != null) {
                    byte[] actual = hashWholeFile(pe, alg);
                    if (actual != null && MessageDigest.isEqual(m.hash, actual)) {
                        matched = m;
                        digest = alg;
                        break;
                    }
                }
                // PageHashes=true 的 catalog 存的是按 4096 字节分页的摘要串；整文件不匹配时再按分页比对。
                for (String pageAlg : new String[]{"SHA-1", "SHA-256", "SHA-384", "SHA-512"}) {
                    if (matchesPageHashes(pe, m.hash, pageAlg)) {
                        matched = m;
                        digest = pageAlg + " page";
                        pageMatched = true;
                        break;
                    }
                }
                if (matched != null) break;
            }
            if (matched == null) {
                out.state = BAD;
                out.detail = ExeText.t(".cat 未覆盖该文件，或文件已被修改", ".cat 未涵蓋此檔案，或檔案已被修改",
                        "The .cat does not cover this file, or the file was modified");
                return out;
            }
            out.digest = digest;
            out.catalogMember = matched.name;
            out.catalogHashMatched = true;
            out.catalogPageMatched = pageMatched;

            SignerCheck sc = verifySigners(cms);
            out.signerCount = sc.count;
            if (!sc.ok || sc.cert == null) {
                out.state = BAD;
                out.detail = ExeText.t("目录成员哈希匹配，但目录签名验证失败", "目錄成員雜湊符合，但目錄簽章驗證失敗",
                        "Catalog member hash matches, but catalog signature verification failed");
                return out;
            }
            out.signer = sc.cert.getSubjectX500Principal().getName();
            out.issuer = sc.cert.getIssuerX500Principal().getName();
            out.chainLength = sc.chain.size();
            out.chainTrusted = sc.chainTrusted;
            if (!certificateUsable(sc.cert, OID_CODE_SIGNING)) {
                // 证书过期时仍保留哈希匹配、签名者与链长度，便于 UI 区分“内容被改”和“证书过期”。
                out.state = BAD;
                out.detail = ExeText.t("目录成员哈希匹配，但签名证书已过期或用途不符", "目錄成員雜湊符合，但簽章憑證已過期或用途不符",
                        "Catalog member hash matches, but the signing certificate is expired or has wrong usage");
                return out;
            }
            out.chainTrusted = sc.chainTrusted;
            out.state = sc.chainTrusted ? TRUSTED : (sc.chain.size() > 0
                    && sc.chain.get(sc.chain.size() - 1).getSubjectX500Principal()
                    .equals(sc.chain.get(sc.chain.size() - 1).getIssuerX500Principal()) ? CHAIN_OK : PARTIAL);
            out.catalogVerified = true;
            out.detail = ExeText.t(
                    "目录签名有效，" + digest + "，成员 " + matched.name + "，证书链 " + out.chainLength + " 级，根证书"
                            + (out.chainTrusted ? "已信任" : "未在系统信任库"),
                    "目錄簽章有效，" + digest + "，成員 " + matched.name + "，憑證鏈 " + out.chainLength + " 級，根憑證"
                            + (out.chainTrusted ? "已信任" : "未在系統信任庫"),
                    "Catalog signature valid, " + digest + ", member " + matched.name + ", chain " + out.chainLength
                            + " level(s), root " + (out.chainTrusted ? "trusted" : "not in system trust store"));
            return out;
        } catch (Exception ex) {
            out.state = BAD;
            out.detail = ExeText.t(".cat 校验失败：" + ex.getMessage(), ".cat 驗證失敗：" + ex.getMessage(),
                    "Catalog verification failed: " + ex.getMessage());
            return out;
        }
    }

    public static Info verifyEmbedded(File pe) {
        Info out = new Info();
        if (pe == null || !pe.isFile()) return out;
        try {
            byte[] head = read(pe, 0, 4096);
            if (head.length < 64 || head[0] != 'M' || head[1] != 'Z') return out;
            int peOff = i32(head, 0x3C);
            if (peOff <= 0 || peOff + 24 > head.length) return out;
            int ns = i16(head, peOff + 6);
            int optSize = i16(head, peOff + 20);
            byte[] opt = read(pe, peOff + 24, Math.min(optSize, 240));
            int magic = i16(opt, 0);
            int dd = magic == 0x20B ? 112 : 96;
            if (opt.length < dd + 40) return out;
            int certOff = i32(opt, dd + 32);
            int certSize = i32(opt, dd + 36);
            if (certOff <= 0 || certSize <= 0 || certOff >= pe.length()) {
                out.state = NONE;
                out.detail = ExeText.t("无 Authenticode 证书表", "無 Authenticode 憑證表", "No Authenticode certificate table");
                return out;
            }
            if (certOff + certSize > pe.length()) {
                out.state = BAD;
                out.detail = ExeText.t("证书表越界，PE 可能被截断", "憑證表越界，PE 可能被截斷", "Certificate table exceeds file size; PE may be truncated");
                return out;
            }

            byte[] der = null;
            int p = certOff;
            while (p + 8 <= certOff + certSize) {
                byte[] wh = read(pe, p, 8);
                int len = i32(wh, 0);
                int rev = i16(wh, 4);
                int type = i16(wh, 6);
                if (len < 8 || p + len > certOff + certSize) break;
                if (type == 0x0002 && (rev == 0x0200 || rev == 0x0100)) {
                    der = read(pe, p + 8, len - 8);
                    break;
                }
                p += (len + 7) & ~7;
            }
            if (der == null || der.length == 0) {
                out.state = BAD;
                out.detail = ExeText.t("证书表里没有 PKCS#7 数据", "憑證表裡沒有 PKCS#7 資料", "No PKCS#7 data in certificate table");
                return out;
            }

            CMSSignedData cms = new CMSSignedData(der);
            Object content = cms.getSignedContent() == null ? null : cms.getSignedContent().getContent();
            if (content == null) {
                out.state = BAD;
                out.detail = ExeText.t("PKCS#7 没有内嵌 SpcIndirectDataContent", "PKCS#7 沒有內嵌 SpcIndirectDataContent", "PKCS#7 has no embedded SpcIndirectDataContent");
                return out;
            }

            ASN1Sequence spc = content instanceof byte[]
                    ? ASN1Sequence.getInstance(org.bouncycastle.asn1.ASN1Primitive.fromByteArray((byte[]) content))
                    : ASN1Sequence.getInstance(content);
            if (spc == null || spc.size() < 2) {
                out.state = BAD;
                out.detail = ExeText.t("SpcIndirectDataContent 结构异常", "SpcIndirectDataContent 結構異常", "Malformed SpcIndirectDataContent");
                return out;
            }
            ASN1Sequence digInfo = ASN1Sequence.getInstance(spc.getObjectAt(1));
            AlgorithmIdentifier alg = AlgorithmIdentifier.getInstance(digInfo.getObjectAt(0));
            byte[] expected = ASN1OctetString.getInstance(digInfo.getObjectAt(1)).getOctets();
            String jca = digestName(alg.getAlgorithm().getId());
            if (jca == null) {
                out.state = BAD;
                out.detail = ExeText.t("不支持的摘要算法：" + alg.getAlgorithm().getId(),
                        "不支援的摘要演算法：" + alg.getAlgorithm().getId(),
                        "Unsupported digest algorithm: " + alg.getAlgorithm().getId());
                return out;
            }
            out.digest = jca;

            byte[] actual = hashImage(pe, peOff, optSize, dd, certOff, certSize, jca);
            if (actual == null || !MessageDigest.isEqual(expected, actual)) {
                out.state = BAD;
                out.detail = ExeText.t("Authenticode 摘要不匹配：文件可能被修改或签名损坏",
                        "Authenticode 摘要不符：檔案可能被修改或簽章損壞",
                        "Authenticode digest mismatch: file changed or signature corrupted");
                return out;
            }

            SignerCheck sc = verifySigners(cms);
            out.signerCount = sc.count;
            if (!sc.ok || sc.cert == null) {
                out.state = BAD;
                out.detail = ExeText.t("签名者公钥验证失败", "簽署者公鑰驗證失敗", "Signer public-key verification failed");
                return out;
            }
            out.signer = sc.cert.getSubjectX500Principal().getName();
            out.issuer = sc.cert.getIssuerX500Principal().getName();
            if (!certificateUsable(sc.cert, OID_CODE_SIGNING)) {
                out.state = BAD;
                out.detail = ExeText.t("签名证书已过期、尚未生效或用途不符", "簽章憑證已過期、尚未生效或用途不符",
                        "Signer certificate is expired, not yet valid, or has wrong usage");
                return out;
            }
            out.chainLength = sc.chain.size();
            out.chainTrusted = sc.chainTrusted;
            out.state = sc.chainTrusted ? TRUSTED : (sc.chain.size() > 0
                    && sc.chain.get(sc.chain.size() - 1).getSubjectX500Principal()
                    .equals(sc.chain.get(sc.chain.size() - 1).getIssuerX500Principal()) ? CHAIN_OK : PARTIAL);

            TimestampCheck ts = checkTimestamp(cms.getSignerInfos().getSigners());
            out.timestamp = ts.present;
            out.timestampValid = ts.valid;
            out.timestampTrusted = ts.chainTrusted;
            out.timestampTime = ts.time;
            out.detail = ExeText.t(
                    "签名有效，" + jca + "，证书链 " + out.chainLength + " 级，" + out.signerCount + " 个签名者，"
                            + timestampText(ts) + "，根证书" + (out.chainTrusted ? "已信任" : "未在系统信任库"),
                    "簽章有效，" + jca + "，憑證鏈 " + out.chainLength + " 級，" + out.signerCount + " 個簽署者，"
                            + timestampText(ts) + "，根憑證" + (out.chainTrusted ? "已信任" : "未在系統信任庫"),
                    "Signature valid, " + jca + ", chain " + out.chainLength + " level(s), " + out.signerCount
                            + " signer(s), " + timestampText(ts) + ", root "
                            + (out.chainTrusted ? "trusted" : "not in system trust store"));
            return out;
        } catch (Exception ex) {
            out.state = BAD;
            out.detail = ExeText.t("Authenticode 校验失败：" + ex.getMessage(),
                    "Authenticode 驗證失敗：" + ex.getMessage(),
                    "Authenticode verification failed: " + ex.getMessage());
            return out;
        }
    }

    private static SignerCheck verifySigners(CMSSignedData cms) {
        SignerCheck out = new SignerCheck();
        if (Security.getProvider("BC") == null) Security.addProvider(new BouncyCastleProvider());
        Collection<?> signers = cms.getSignerInfos().getSigners();
        if (signers.isEmpty()) return out;
        List<X509Certificate> pool = new ArrayList<>();
        try {
            for (Object m : cms.getCertificates().getMatches(null)) {
                pool.add(new JcaX509CertificateConverter().setProvider("BC")
                        .getCertificate((X509CertificateHolder) m));
            }
        } catch (Exception e) { Logs.warn("cms certificate pool", e); }
        boolean all = true;
        for (Object obj : signers) {
            SignerInformation si = (SignerInformation) obj;
            out.count++;
            Collection<?> matches = cms.getCertificates().getMatches(si.getSID());
            boolean verified = false;
            for (Object m : matches) {
                try {
                    X509Certificate c = new JcaX509CertificateConverter().setProvider("BC")
                            .getCertificate((X509CertificateHolder) m);
                    if (si.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider("BC").build(c))) {
                        verified = true;
                        if (out.cert == null) out.cert = c;
                        break;
                    }
                } catch (Exception e) { Logs.warn("signer verify", e); }
            }
            if (!verified) all = false;
        }
        out.ok = all && out.cert != null;
        if (out.cert != null) {
            out.chain = buildChain(out.cert, pool);
            if (!out.chain.isEmpty()) {
                X509Certificate root = out.chain.get(out.chain.size() - 1);
                boolean self = root.getSubjectX500Principal().equals(root.getIssuerX500Principal());
                out.chainTrusted = self && isSystemTrusted(root);
            }
        }
        return out;
    }

    /** 逐签名者校验 RFC3161 时间戳 token 的签名、用途、时间戳摘要与签名值。 */
    private static TimestampCheck checkTimestamp(Collection<?> signers) {
        TimestampCheck out = new TimestampCheck();
        if (Security.getProvider("BC") == null) Security.addProvider(new BouncyCastleProvider());
        for (Object obj : signers) {
            SignerInformation si = (SignerInformation) obj;
            try {
                org.bouncycastle.asn1.cms.AttributeTable attrs = si.getUnsignedAttributes();
                if (attrs == null) continue;
                org.bouncycastle.asn1.ASN1EncodableVector all =
                        attrs.getAll(new ASN1ObjectIdentifier(OID_TIMESTAMP));
                for (int i = 0; i < all.size(); i++) {
                    out.present = true;
                    Attribute attr = Attribute.getInstance(all.get(i));
                    if (attr == null || attr.getAttrValues().size() == 0) continue;
                    ContentInfo ci = ContentInfo.getInstance(attr.getAttrValues().getObjectAt(0));
                    TimeStampToken token = new TimeStampToken(ci);
                    TimeStampTokenInfo info = token.getTimeStampInfo();
                    String alg = digestName(info.getMessageImprintAlgOID().getId());
                    if (alg == null) { out.reason = "unsupported imprint algorithm"; continue; }
                    MessageDigest md = MessageDigest.getInstance(alg);
                    byte[] imprint = md.digest(si.getSignature());
                    if (!MessageDigest.isEqual(imprint, info.getMessageImprintDigest())) {
                        out.reason = "message imprint mismatch";
                        continue;
                    }
                    X509Certificate tsCert = null;
                    Collection<?> matches = token.getCertificates().getMatches(token.getSID());
                    for (Object m : matches) {
                        try {
                            X509Certificate c = new JcaX509CertificateConverter().setProvider("BC")
                                    .getCertificate((X509CertificateHolder) m);
                            token.validate(new JcaSimpleSignerInfoVerifierBuilder().setProvider("BC").build(c));
                            tsCert = c;
                            break;
                        } catch (Exception e) { Logs.warn("timestamp token verify", e); }
                    }
                    if (tsCert == null) { out.reason = "timestamp signer verification failed"; continue; }
                    if (!certificateUsable(tsCert, OID_TIME_STAMPING)) {
                        out.reason = "timestamp certificate usage invalid";
                        continue;
                    }
                    List<X509Certificate> pool = new ArrayList<>();
                    try {
                        for (Object m : token.getCertificates().getMatches(null)) {
                            pool.add(new JcaX509CertificateConverter().setProvider("BC")
                                    .getCertificate((X509CertificateHolder) m));
                        }
                    } catch (Exception e) { Logs.warn("timestamp certificate pool", e); }
                    List<X509Certificate> chain = buildChain(tsCert, pool);
                    if (!chain.isEmpty()) {
                        X509Certificate root = chain.get(chain.size() - 1);
                        boolean self = root.getSubjectX500Principal().equals(root.getIssuerX500Principal());
                        out.chainTrusted = self && isSystemTrusted(root);
                    }
                    out.valid = true;
                    out.time = formatTime(info.getGenTime());
                    out.reason = "";
                }
            } catch (Exception e) {
                out.reason = e.getMessage() == null ? e.toString() : e.getMessage();
                Logs.warn("timestamp token", e);
            }
        }
        return out;
    }

    private static String timestampText(TimestampCheck ts) {
        if (!ts.present) return ExeText.t("无时间戳", "無時間戳", "no timestamp");
        if (ts.valid) {
            String base = ExeText.t("时间戳有效 " + ts.time, "時間戳有效 " + ts.time, "valid timestamp " + ts.time);
            if (!ts.chainTrusted) base += ExeText.t("（TSA 根证书未在系统信任库）",
                    "（TSA 根憑證未在系統信任庫）", " (TSA root not in system trust store)");
            return base;
        }
        return ExeText.t("时间戳存在但校验失败" + (ts.reason.isEmpty() ? "" : "（" + ts.reason + "）"),
                "時間戳存在但驗證失敗" + (ts.reason.isEmpty() ? "" : "（" + ts.reason + "）"),
                "timestamp present but validation failed" + (ts.reason.isEmpty() ? "" : " (" + ts.reason + ")"));
    }

    private static String formatTime(Date d) {
        if (d == null) return "";
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(d);
    }

    private static boolean certificateUsable(X509Certificate cert, String requiredEku) {
        try {
            cert.checkValidity();
            List<String> eku = cert.getExtendedKeyUsage();
            if (eku == null || eku.isEmpty()) return true;
            return eku.contains(requiredEku) || eku.contains(OID_ANY_EKU);
        } catch (Exception e) { Logs.warn("certificate usage", e); return false; }
    }

    private static final class Member {
        String name;
        byte[] hash;
    }

    /** 目录成员结构在不同 Windows 版本里有额外属性，按“字符串 + 摘要长度字节串”识别并递归兜底。 */
    private static void collectMembers(ASN1Encodable node, List<Member> out, int depth) {
        if (node == null || depth > 8 || out.size() > 100000) return;
        ASN1Encodable value = node;
        if (node instanceof org.bouncycastle.asn1.ASN1TaggedObject) {
            value = ((org.bouncycastle.asn1.ASN1TaggedObject) node).getBaseObject();
        }
        if (value instanceof ASN1Sequence || value instanceof org.bouncycastle.asn1.ASN1Set) {
            int size = value instanceof ASN1Sequence
                    ? ((ASN1Sequence) value).size() : ((org.bouncycastle.asn1.ASN1Set) value).size();
            // 真实 Windows catalog 的条目是 SEQ { OCTET(成员哈希/占位), SET(属性) }，文件名藏在属性里。
            if (value instanceof ASN1Sequence && size >= 2) {
                ASN1Sequence seq = (ASN1Sequence) value;
                ASN1Encodable first = seq.getObjectAt(0);
                ASN1Encodable second = seq.getObjectAt(1);
                if (first instanceof ASN1OctetString && second instanceof org.bouncycastle.asn1.ASN1Set) {
                    List<String> names = new ArrayList<>();
                    List<byte[]> hashes = new ArrayList<>();
                    byte[] outerHash = decodeHexHash((ASN1OctetString) first);
                    if (outerHash == null) {
                        byte[] rawHash = ((ASN1OctetString) first).getOctets();
                        if (isPageHashBlob(rawHash)) outerHash = rawHash;
                    }
                    collectCatalogAttributes(second, names, hashes, depth + 1);
                    if (names.isEmpty() && outerHash != null) {
                        String hex = decodeHexText((ASN1OctetString) first);
                        if (hex != null) names.add(hex);
                    }
                    if (!names.isEmpty() && (outerHash != null || !hashes.isEmpty())) {
                        Member m = new Member();
                        m.name = bestCatalogName(names);
                        m.hash = outerHash != null ? outerHash : hashes.get(0);
                        out.add(m);
                        return;
                    }
                }
            }
            String name = null;
            byte[] hash = null;
            for (int i = 0; i < size; i++) {
                ASN1Encodable e = value instanceof ASN1Sequence
                        ? ((ASN1Sequence) value).getObjectAt(i) : ((org.bouncycastle.asn1.ASN1Set) value).getObjectAt(i);
                if (name == null && e instanceof ASN1String) {
                    String s = ((ASN1String) e).getString();
                    if (s != null && s.length() > 0 && s.length() < 512) name = s;
                } else if (name == null && e instanceof ASN1OctetString) {
                    String s = decodeCatalogName(((ASN1OctetString) e).getOctets());
                    if (s != null) name = s;
                } else if (hash == null && e instanceof ASN1OctetString) {
                    byte[] b = ((ASN1OctetString) e).getOctets();
                    if (digestForLength(b.length) != null || isPageHashBlob(b)) hash = b;
                }
            }
            if (name != null && hash != null) {
                Member m = new Member();
                m.name = name;
                m.hash = hash;
                out.add(m);
                return;
            }
            for (int i = 0; i < size; i++) {
                ASN1Encodable e = value instanceof ASN1Sequence
                        ? ((ASN1Sequence) value).getObjectAt(i) : ((org.bouncycastle.asn1.ASN1Set) value).getObjectAt(i);
                collectMembers(e, out, depth + 1);
            }
        }
    }

    private static void collectCatalogAttributes(ASN1Encodable node, List<String> names,
                                                 List<byte[]> hashes, int depth) {
        if (node == null || depth > 9 || names.size() > 20 || hashes.size() > 20) return;
        ASN1Encodable value = node;
        if (node instanceof org.bouncycastle.asn1.ASN1TaggedObject) {
            value = ((org.bouncycastle.asn1.ASN1TaggedObject) node).getBaseObject();
        }
        if (value instanceof ASN1Sequence || value instanceof org.bouncycastle.asn1.ASN1Set) {
            int size = value instanceof ASN1Sequence
                    ? ((ASN1Sequence) value).size() : ((org.bouncycastle.asn1.ASN1Set) value).size();
            for (int i = 0; i < size; i++) {
                ASN1Encodable e = value instanceof ASN1Sequence
                        ? ((ASN1Sequence) value).getObjectAt(i) : ((org.bouncycastle.asn1.ASN1Set) value).getObjectAt(i);
                collectCatalogAttributes(e, names, hashes, depth + 1);
            }
            return;
        }
        if (value instanceof ASN1String) {
            String s = ((ASN1String) value).getString();
            if (looksLikeFileName(s) && !names.contains(s)) names.add(s);
        } else if (value instanceof ASN1OctetString) {
            byte[] b = ((ASN1OctetString) value).getOctets();
            // 先按文件名解码：UTF-16 文件名长度可能正好是 48/64 字节，不能先当成 SHA-384/512。
            String s = decodeCatalogName(b);
            if (s != null && looksLikeFileName(s)) {
                if (!names.contains(s)) names.add(s);
            } else if (digestForLength(b.length) != null) {
                hashes.add(b);
            }
        }
    }

    private static String bestCatalogName(List<String> names) {
        String best = names.get(0);
        for (String n : names) {
            if (n != null && n.indexOf('.') > 0 && !n.equalsIgnoreCase("File")) { best = n; break; }
        }
        return best;
    }

    private static boolean looksLikeFileName(String s) {
        if (s == null) return false;
        s = s.trim();
        if (s.length() < 3 || s.length() > 260) return false;
        if (s.indexOf(':') >= 0) return false;
        if (s.matches("[0-9]+(\\.[0-9]+)+")) return false;
        int dot = s.lastIndexOf('.');
        if (dot <= 0 || dot >= s.length() - 1) return s.indexOf('/') >= 0 || s.indexOf('\\') >= 0;
        if (s.length() - dot - 1 > 5) return false;
        for (int i = dot + 1; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!Character.isLetterOrDigit(c)) return false;
        }
        return true;
    }

    private static String decodeHexText(ASN1OctetString value) {
        if (value == null) return null;
        byte[] raw = value.getOctets();
        if (raw == null) return null;
        for (String cs : new String[]{"UTF-16LE", "UTF-16BE"}) {
            try {
                String s = new String(raw, cs).replace("\u0000", "").trim();
                if (s.matches("[0-9A-Fa-f]{40}|[0-9A-Fa-f]{64}|[0-9A-Fa-f]{96}|[0-9A-Fa-f]{128}")) return s;
            } catch (Exception e) { Logs.warn("catalog hex", e); }
        }
        return null;
    }

    /** 真实 catalog 的成员哈希常以 UTF-16LE 十六进制字符串放在条目首字段。 */
    private static byte[] decodeHexHash(ASN1OctetString value) {
        if (value == null) return null;
        byte[] raw = value.getOctets();
        if (raw == null || raw.length < 8 || raw.length > 600) return null;
        String text = null;
        for (String cs : new String[]{"UTF-16LE", "UTF-16BE"}) {
            try {
                String s = new String(raw, cs).replace("\u0000", "").trim();
                if (s.matches("[0-9A-Fa-f]{40}|[0-9A-Fa-f]{64}|[0-9A-Fa-f]{96}|[0-9A-Fa-f]{128}")) {
                    text = s;
                    break;
                }
            } catch (Exception e) { Logs.warn("catalog hash", e); }
        }
        if (text == null) return null;
        byte[] out = new byte[text.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(text.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    /** Windows catalog 的文件名可能是 BMPSTRING，也可能是 UTF-16LE/BE 的 OCTET STRING。 */
    private static String decodeCatalogName(byte[] b) {
        if (b == null || b.length < 4 || b.length > 512 || (b.length & 1) != 0) return null;
        for (String cs : new String[]{"UTF-16LE", "UTF-16BE"}) {
            try {
                String s = new String(b, cs);
                s = s.replace("\u0000", "").trim();
                if (s.length() < 3 || s.length() > 260) continue;
                boolean ok = true;
                for (int i = 0; i < s.length(); i++) {
                    char c = s.charAt(i);
                    if (c < 0x20 || c == 0x7f) { ok = false; break; }
                }
                if (!ok) continue;
                if (s.indexOf('.') < 0 && s.indexOf('\\') < 0 && s.indexOf('/') < 0) continue;
                return s;
            } catch (Exception e) { Logs.warn("catalog name", e); }
        }
        return null;
    }

    private static boolean looksLikeHexHash(String s) {
        if (s == null) return false;
        String t = s.trim();
        return t.matches("[0-9A-Fa-f]{40}|[0-9A-Fa-f]{64}|[0-9A-Fa-f]{96}|[0-9A-Fa-f]{128}");
    }

    private static boolean nameMatches(String file, String member) {
        if (file == null || member == null) return false;
        String m = member.replace('\\', '/');
        int slash = m.lastIndexOf('/');
        if (slash >= 0) m = m.substring(slash + 1);
        return file.equalsIgnoreCase(m);
    }

    private static boolean isPageHashBlob(byte[] b) {
        if (b == null || b.length <= 0 || b.length > 16 * 1024 * 1024) return false;
        for (int size : new int[]{20, 32, 48, 64}) {
            if (b.length > size && b.length % size == 0) return true;
        }
        return false;
    }

    private static String digestForLength(int len) {
        switch (len) {
            case 20: return "SHA-1";
            case 32: return "SHA-256";
            case 48: return "SHA-384";
            case 64: return "SHA-512";
            default: return null;
        }
    }

    static boolean matchesPageHashes(File f, byte[] expected, String alg) {
        try {
            MessageDigest md = MessageDigest.getInstance(alg);
            int size = md.getDigestLength();
            if (size <= 0 || expected == null || expected.length <= size || expected.length % size != 0) return false;
            int pages = expected.length / size;
            if (pages < 2) return false;
            ByteArrayOutputStream out = new ByteArrayOutputStream(expected.length);
            int count = 0;
            try (InputStream in = new FileInputStream(f)) {
                byte[] page = new byte[4096];
                int n;
                while ((n = in.read(page)) > 0) {
                    if (count++ >= pages) return false;
                    md.reset();
                    md.update(page, 0, n);
                    out.write(md.digest());
                }
            }
            return count == pages && MessageDigest.isEqual(expected, out.toByteArray());
        } catch (Exception e) { Logs.warn("catalog page hash", e); return false; }
    }

    private static byte[] hashWholeFile(File f, String alg) {
        try (InputStream in = new FileInputStream(f)) {
            MessageDigest md = MessageDigest.getInstance(alg);
            byte[] buf = new byte[256 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            return md.digest();
        } catch (Exception e) { Logs.warn("catalog file hash", e); return null; }
    }

    private static final Map<String, CatRootCache> CATROOT_CACHE = new HashMap<>();
    private static final long CATROOT_TTL_MS = 60_000L;

    private static class CatRootCache {
        long scannedAt;
        List<File> files;
    }

    /** 从 Wine 前缀 drive_c 自动找 Windows/System32/CatRoot(2)，按 60 秒缓存，限 12 个/128 MB。 */
    private static List<File> catRootCatalogs(File pe) {
        File root = null;
        File cur = pe == null ? null : pe.getParentFile();
        for (int i = 0; i < 16 && cur != null; i++) {
            if ("drive_c".equalsIgnoreCase(cur.getName())) { root = cur; break; }
            cur = cur.getParentFile();
        }
        if (root == null) return new ArrayList<>();
        String key = root.getAbsolutePath();
        synchronized (CATROOT_CACHE) {
            CatRootCache cached = CATROOT_CACHE.get(key);
            long now = System.currentTimeMillis();
            if (cached != null && now - cached.scannedAt < CATROOT_TTL_MS) return cached.files;
            List<File> found = scanCatRoot(root);
            CatRootCache entry = new CatRootCache();
            entry.scannedAt = now;
            entry.files = found;
            CATROOT_CACHE.put(key, entry);
            return found;
        }
    }

    private static List<File> scanCatRoot(File root) {
        List<File> out = new ArrayList<>();
        long deadline = System.currentTimeMillis() + 250L;
        long total = 0;
        for (String sub : new String[]{"Windows/System32/CatRoot", "Windows/System32/CatRoot2"}) {
            File dir = new File(root, sub);
            if (!dir.isDirectory()) continue;
            total = collectCatFiles(dir, out, 1, total, deadline);
        }
        return out;
    }

    private static long collectCatFiles(File dir, List<File> out, int depth, long total, long deadline) {
        if (out.size() >= 12 || System.currentTimeMillis() > deadline) return total;
        File[] files = dir.listFiles();
        if (files == null) return total;
        for (File f : files) {
            if (out.size() >= 12 || System.currentTimeMillis() > deadline) break;
            if (f.isDirectory() && depth < 2) {
                total = collectCatFiles(f, out, depth + 1, total, deadline);
            } else if (f.isFile() && f.getName().toLowerCase(Locale.ENGLISH).endsWith(".cat") && validCatalog(f)) {
                if (total + f.length() > 128L * 1024 * 1024) break;
                total += f.length();
                out.add(f);
            }
        }
        return total;
    }

    private static List<File> candidateCatalogs(File pe) {
        List<File> out = new ArrayList<>();
        if (pe == null) return out;
        String n = pe.getName();
        int dot = n.lastIndexOf('.');
        String base = dot > 0 ? n.substring(0, dot) : n;
        File dir = pe.getParentFile();
        if (dir == null) return out;
        for (String ext : new String[]{".cat", ".CAT", ".Cat"}) {
            File f = new File(dir, base + ext);
            if (validCatalog(f)) out.add(f);
        }
        File[] all = dir.listFiles();
        if (all == null) return out;
        int added = 0;
        for (File f : all) {
            if (added >= 12 || !validCatalog(f)) continue;
            String name = f.getName();
            boolean same = false;
            for (File old : out) if (old.getAbsolutePath().equals(f.getAbsolutePath())) { same = true; break; }
            if (same) continue;
            if (name.toLowerCase(Locale.ENGLISH).endsWith(".cat")) {
                out.add(f);
                added++;
            }
        }
        return out;
    }

    private static boolean validCatalog(File f) {
        return f != null && f.isFile() && f.length() > 0 && f.length() <= 64L * 1024 * 1024;
    }

    private static List<X509Certificate> buildChain(X509Certificate leaf, List<X509Certificate> pool) {
        ArrayList<X509Certificate> chain = new ArrayList<>();
        chain.add(leaf);
        X509Certificate cur = leaf;
        for (int i = 0; i < 8; i++) {
            if (cur.getSubjectX500Principal().equals(cur.getIssuerX500Principal())) break;
            X509Certificate parent = null;
            for (X509Certificate c : pool) {
                if (c.getSubjectX500Principal().equals(cur.getIssuerX500Principal())) { parent = c; break; }
            }
            if (parent == null) break;
            try {
                parent.checkValidity();
                cur.verify(parent.getPublicKey());
            } catch (Exception e) { Logs.warn("certificate chain", e); break; }
            chain.add(parent);
            cur = parent;
        }
        return chain;
    }

    private static boolean isSystemTrusted(X509Certificate root) {
        try {
            java.security.KeyStore ks = java.security.KeyStore.getInstance("AndroidCAStore");
            ks.load(null, null);
            for (String alias : java.util.Collections.list(ks.aliases())) {
                java.security.cert.Certificate c = ks.getCertificate(alias);
                if (!(c instanceof X509Certificate)) continue;
                X509Certificate x = (X509Certificate) c;
                if (x.getSubjectX500Principal().equals(root.getSubjectX500Principal())
                        && java.util.Arrays.equals(x.getPublicKey().getEncoded(), root.getPublicKey().getEncoded())) return true;
            }
        } catch (Exception ignoredException1) { Logs.ignore(ignoredException1); }
        return false;
    }

    /**
     * Authenticode PE 哈希：头部到 SizeOfHeaders（跳过 CheckSum 4 字节和 Certificate Table
     * 数据目录项 8 字节），再按原始文件偏移顺序哈希各节区的原始数据；最后一个节区之后的
     * overlay/debug 数据不计入，证书表也不计入。
     */
    private static byte[] hashImage(File f, int peOff, int optSize, int dd, int certOff, int certSize, String jca) throws Exception {
        MessageDigest md = MessageDigest.getInstance(jca);
        long len = f.length();
        byte[] head = read(f, 0, Math.min(4096, (int) Math.min(len, 4096)));
        int szh = i32(head, peOff + 24 + 60);
        if (szh <= 0 || szh > len) szh = (int) Math.min(len, 4096);
        int checksumOff = peOff + 24 + 64;
        int certDirOff = peOff + 24 + dd + 32;
        try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(f, "r")) {
            hashFileRange(md, raf, 0, checksumOff, certOff, certSize);
            hashFileRange(md, raf, checksumOff + 4, certDirOff, certOff, certSize);
            hashFileRange(md, raf, certDirOff + 8, szh, certOff, certSize);

            int ns = i16(head, peOff + 6);
            List<long[]> secs = new ArrayList<>();
            for (int i = 0; i < ns; i++) {
                int o = peOff + 24 + optSize + i * 40;
                if (o + 40 > head.length) {
                    byte[] sh = read(f, o, 40);
                    secs.add(new long[]{i32(sh, 20), i32(sh, 16)});
                } else {
                    secs.add(new long[]{i32(head, o + 20), i32(head, o + 16)});
                }
            }
            secs.sort((a, b) -> Long.compare(a[0], b[0]));
            for (long[] sec : secs) {
                long start = sec[0], size = sec[1];
                if (start <= 0 || size <= 0 || start >= len) continue;
                hashFileRange(md, raf, start, Math.min(len, start + size), certOff, certSize);
            }
        }
        return md.digest();
    }

    private static void hashFileRange(MessageDigest md, java.io.RandomAccessFile raf, long start, long end,
                                      int certOff, int certSize) throws Exception {
        if (start < 0) start = 0;
        if (end <= start) return;
        long certEnd = (long) certOff + certSize;
        if (start >= certOff && start < certEnd) start = certEnd;
        if (start >= end) return;
        if (end > certOff && start < certOff) end = certOff;
        if (end <= start) return;
        raf.seek(start);
        byte[] buf = new byte[256 * 1024];
        long pos = start;
        while (pos < end) {
            int n = raf.read(buf, 0, (int) Math.min(buf.length, end - pos));
            if (n <= 0) break;
            md.update(buf, 0, n);
            pos += n;
        }
    }

    private static String digestName(String oid) {
        switch (oid) {
            case "1.3.14.3.2.26": return "SHA-1";
            case "2.16.840.1.101.3.4.2.1": return "SHA-256";
            case "2.16.840.1.101.3.4.2.2": return "SHA-384";
            case "2.16.840.1.101.3.4.2.3": return "SHA-512";
            case "1.2.840.113549.2.5": return "MD5";
            default: return null;
        }
    }

    private static byte[] read(File f, long off, int len) throws Exception {
        if (len <= 0) return new byte[0];
        byte[] b = new byte[len];
        try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(f, "r")) {
            raf.seek(off);
            raf.readFully(b);
        }
        return b;
    }

    private static byte[] readAll(File f) throws Exception {
        if (f.length() > Integer.MAX_VALUE) throw new Exception("file too large");
        byte[] b = new byte[(int) f.length()];
        try (InputStream in = new FileInputStream(f)) {
            int off = 0;
            while (off < b.length) {
                int n = in.read(b, off, b.length - off);
                if (n <= 0) break;
                off += n;
            }
        }
        return b;
    }

    private static int i16(byte[] b, int p) { return (b[p] & 0xFF) | ((b[p + 1] & 0xFF) << 8); }
    private static int i32(byte[] b, int p) { return (b[p] & 0xFF) | ((b[p + 1] & 0xFF) << 8) | ((b[p + 2] & 0xFF) << 16) | ((b[p + 3] & 0xFF) << 24); }
}
