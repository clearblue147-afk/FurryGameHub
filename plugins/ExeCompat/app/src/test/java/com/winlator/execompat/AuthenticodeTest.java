package com.winlator.execompat;

import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.DEROctetString;
import org.bouncycastle.asn1.DERSequence;
import org.bouncycastle.asn1.DERUTF8String;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.ExtendedKeyUsage;
import org.bouncycastle.asn1.x509.KeyPurposeId;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.CMSSignedDataGenerator;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.cert.jcajce.JcaCertStore;

import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.math.BigInteger;
import java.nio.file.Files;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Security;
import java.security.cert.X509Certificate;
import java.util.Collections;
import java.util.Date;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** 用自签代码签名证书生成最小目录，验证成员名、SHA-256 摘要和签名链解析。 */
public class AuthenticodeTest {
    @Test
    public void catalogMemberHashAndSignatureAreVerified() throws Exception {
        if (Security.getProvider("BC") == null) Security.addProvider(new BouncyCastleProvider());
        File dir = Files.createTempDirectory("execompat-cat").toFile();
        File exe = new File(dir, "sample.exe");
        byte[] payload = "catalog sample payload".getBytes("UTF-8");
        try (FileOutputStream out = new FileOutputStream(exe)) { out.write(payload); }
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(payload);
        File cat = new File(dir, "sample.cat");
        try (FileOutputStream out = new FileOutputStream(cat)) {
            out.write(buildCatalog(exe.getName(), digest));
        }

        Authenticode.Info info = Authenticode.verifyCatalog(exe, cat);
        assertEquals(info.detail, Authenticode.CHAIN_OK, info.state);
        assertTrue(info.catalogVerified);
        assertEquals("SHA-256", info.digest);
        assertEquals("sample.exe", info.catalogMember);

        File other = new File(dir, "other.exe");
        try (FileOutputStream out = new FileOutputStream(other)) { out.write("different".getBytes("UTF-8")); }
        Authenticode.Info bad = Authenticode.verifyCatalog(other, cat);
        assertEquals(Authenticode.BAD, bad.state);
    }

    @Test
    public void catalogPageHashesMatchMultiPageFile() throws Exception {
        if (Security.getProvider("BC") == null) Security.addProvider(new BouncyCastleProvider());
        File dir = Files.createTempDirectory("execompat-page").toFile();
        File exe = new File(dir, "paged.exe");
        byte[] payload = new byte[4096 * 2 + 123];
        for (int i = 0; i < payload.length; i++) payload[i] = (byte) (i * 31 + 7);
        try (FileOutputStream out = new FileOutputStream(exe)) { out.write(payload); }
        java.io.ByteArrayOutputStream pages = new java.io.ByteArrayOutputStream();
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        for (int off = 0; off < payload.length; off += 4096) {
            md.reset();
            md.update(payload, off, Math.min(4096, payload.length - off));
            pages.write(md.digest());
        }
        File cat = new File(dir, "paged.cat");
        try (FileOutputStream out = new FileOutputStream(cat)) {
            out.write(buildCatalog(exe.getName(), pages.toByteArray()));
        }
        Authenticode.Info info = Authenticode.verifyCatalog(exe, cat);
        assertEquals(info.detail, Authenticode.CHAIN_OK, info.state);
        assertTrue(info.catalogPageMatched);
        assertTrue(info.digest.contains("page"));
    }

    @Test
    public void realMicrosoftCatalogMembersAreParsed() throws Exception {
        File dir = Files.createTempDirectory("execompat-realcat").toFile();
        File cat = new File(dir, "real.cat");
        try (java.io.InputStream in = AuthenticodeTest.class.getResourceAsStream("/realcatalog/real.cat");
             FileOutputStream out = new FileOutputStream(cat)) {
            if (in == null) throw new AssertionError("missing realcatalog/real.cat");
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
        File pe = new File(dir, "sspicli.dll");
        try (FileOutputStream out = new FileOutputStream(pe)) { out.write("not the signed file".getBytes("UTF-8")); }
        Authenticode.Info info = Authenticode.verifyCatalog(pe, cat);
        assertTrue(info.detail + " first=" + info.firstMember, info.memberCount > 0);
        assertEquals("sspicli.dll", info.sampleMember);
    }

    @Test
    public void realMicrosoftCatalogHashEntryMatchesRealFile() throws Exception {
        File dir = Files.createTempDirectory("execompat-realhash").toFile();
        File cat = new File(dir, "realhash.cat");
        copyResource("/realcatalog/realhash.cat", cat);
        File pe = new File(dir, "x86_microsoft-windows-m..ditevtlog.resources_31bf3856ad364e35_6.1.7601.22983_da-dk_b62d7ea0e0c17a99.manifest");
        copyResource("/realcatalog/realhash.manifest", pe);
        Authenticode.Info info = Authenticode.verifyCatalog(pe, cat);
        assertTrue(info.detail + " member=" + info.catalogMember, info.catalogHashMatched);
        assertEquals("SHA-1", info.digest);
    }

    private static void copyResource(String path, File dest) throws Exception {
        try (java.io.InputStream in = AuthenticodeTest.class.getResourceAsStream(path);
             FileOutputStream out = new FileOutputStream(dest)) {
            if (in == null) throw new AssertionError("missing " + path);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }

    private static byte[] buildCatalog(String name, byte[] hash) throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        KeyPair kp = kpg.generateKeyPair();
        X500Name subject = new X500Name("CN=ExeCompat Test Catalog");
        Date from = new Date(System.currentTimeMillis() - 3600_000L);
        Date to = new Date(System.currentTimeMillis() + 86_400_000L);
        JcaX509v3CertificateBuilder builder = new JcaX509v3CertificateBuilder(
                subject, BigInteger.valueOf(1), from, to, subject, kp.getPublic());
        builder.addExtension(Extension.extendedKeyUsage, false,
                new ExtendedKeyUsage(KeyPurposeId.id_kp_codeSigning).getEncoded());
        X509Certificate cert = new JcaX509CertificateConverter().setProvider("BC")
                .getCertificate(builder.build(new JcaContentSignerBuilder("SHA256withRSA")
                        .setProvider("BC").build(kp.getPrivate())));

        byte[] content = new DERSequence(new DERSequence(new org.bouncycastle.asn1.ASN1Encodable[]{
                new DERUTF8String(name), new DEROctetString(hash)})).getEncoded();
        CMSSignedDataGenerator gen = new CMSSignedDataGenerator();
        gen.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider("BC").build())
                .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider("BC").build(kp.getPrivate()), cert));
        gen.addCertificates(new JcaCertStore(Collections.singletonList(cert)));
        CMSSignedData signed = gen.generate(new CMSProcessableByteArray(
                new ASN1ObjectIdentifier("1.3.6.1.4.1.311.12.1.1"), content), true);
        return signed.getEncoded();
    }
}
