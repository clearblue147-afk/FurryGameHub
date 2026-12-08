package com.clearblue.filemanager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.Vector;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 远程文件：FTP / SFTP / SMB / WebDAV 四种协议的目录浏览与下载。
 * 全部跑在后台线程里，调用方自己包 Thread。
 */
public class RemoteClient {

    public static class Conn {
        public String proto = "ftp";
        public String host = "";
        public int port = 21;
        public String user = "";
        public String pass = "";
        public String path = "/";
    }

    public static class Entry {
        public String name;
        public String path;
        public boolean dir;
        public long size;
    }

    public static int defaultPort(String proto) {
        if ("sftp".equals(proto)) return 22;
        if ("smb".equals(proto)) return 445;
        if ("webdav".equals(proto)) return 80;
        return 21;
    }

    public static List<Entry> list(Conn c, String path) throws Exception {
        if ("ftp".equals(c.proto)) return ftpList(c, path);
        if ("sftp".equals(c.proto)) return sftpList(c, path);
        if ("smb".equals(c.proto)) return smbList(c, path);
        return davList(c, path);
    }

    public static boolean download(Conn c, String remotePath, File localFile) throws Exception {
        if ("ftp".equals(c.proto)) return ftpDownload(c, remotePath, localFile);
        if ("sftp".equals(c.proto)) return sftpDownload(c, remotePath, localFile);
        if ("smb".equals(c.proto)) return smbDownload(c, remotePath, localFile);
        return davDownload(c, remotePath, localFile);
    }

    private static String join(String base, String name) {
        if (base.endsWith("/")) return base + name;
        return base + "/" + name;
    }

    // ---------------- FTP ----------------

    private static org.apache.commons.net.ftp.FTPClient ftpConnect(Conn c) throws Exception {
        org.apache.commons.net.ftp.FTPClient f = new org.apache.commons.net.ftp.FTPClient();
        f.setConnectTimeout(10000);
        f.setDataTimeout(java.time.Duration.ofSeconds(30));
        f.connect(c.host, c.port <= 0 ? 21 : c.port);
        if (!f.login(c.user == null || c.user.length() == 0 ? "anonymous"
                : c.user, c.pass == null ? "" : c.pass)) {
            f.disconnect();
            throw new Exception("登录失败");
        }
        f.enterLocalPassiveMode();
        f.setFileType(org.apache.commons.net.ftp.FTPClient.BINARY_FILE_TYPE);
        f.setControlEncoding("UTF-8");
        return f;
    }

    private static List<Entry> ftpList(Conn c, String path) throws Exception {
        org.apache.commons.net.ftp.FTPClient f = ftpConnect(c);
        try {
            org.apache.commons.net.ftp.FTPFile[] files = f.listFiles(path);
            List<Entry> out = new ArrayList<Entry>();
            if (files == null) return out;
            for (org.apache.commons.net.ftp.FTPFile ff : files) {
                String n = ff.getName();
                if (n == null || n.equals(".") || n.equals("..")) continue;
                Entry e = new Entry();
                e.name = n;
                e.dir = ff.isDirectory();
                e.size = ff.getSize();
                e.path = join(path, n);
                out.add(e);
            }
            Collections.sort(out, SORT);
            return out;
        } finally {
            try {
                f.logout();
            } catch (Throwable ignored) {
            }
            try {
                f.disconnect();
            } catch (Throwable ignored) {
            }
        }
    }

    private static boolean ftpDownload(Conn c, String remotePath, File local) throws Exception {
        org.apache.commons.net.ftp.FTPClient f = ftpConnect(c);
        OutputStream out = new FileOutputStream(local, false);
        try {
            boolean ok = f.retrieveFile(remotePath, out);
            out.flush();
            return ok;
        } finally {
            try {
                out.close();
            } catch (Throwable ignored) {
            }
            try {
                f.logout();
            } catch (Throwable ignored) {
            }
            try {
                f.disconnect();
            } catch (Throwable ignored) {
            }
        }
    }

    // ---------------- SFTP ----------------

    private static com.jcraft.jsch.ChannelSftp sftpConnect(Conn c,
                                                          com.jcraft.jsch.Session[] holder)
            throws Exception {
        com.jcraft.jsch.JSch jsch = new com.jcraft.jsch.JSch();
        com.jcraft.jsch.Session s = jsch.getSession(c.user, c.host,
                c.port <= 0 ? 22 : c.port);
        s.setPassword(c.pass == null ? "" : c.pass);
        Properties cfg = new Properties();
        cfg.put("StrictHostKeyChecking", "no");
        s.setConfig(cfg);
        s.setTimeout(15000);
        s.connect(15000);
        holder[0] = s;
        com.jcraft.jsch.ChannelSftp ch = (com.jcraft.jsch.ChannelSftp) s.openChannel("sftp");
        ch.connect(15000);
        return ch;
    }

    @SuppressWarnings("unchecked")
    private static List<Entry> sftpList(Conn c, String path) throws Exception {
        com.jcraft.jsch.Session[] holder = new com.jcraft.jsch.Session[1];
        com.jcraft.jsch.ChannelSftp ch = sftpConnect(c, holder);
        try {
            Vector<com.jcraft.jsch.ChannelSftp.LsEntry> list = ch.ls(path);
            List<Entry> out = new ArrayList<Entry>();
            for (com.jcraft.jsch.ChannelSftp.LsEntry le : list) {
                String n = le.getFilename();
                if (n == null || n.equals(".") || n.equals("..")) continue;
                Entry e = new Entry();
                e.name = n;
                e.dir = le.getAttrs().isDir();
                e.size = le.getAttrs().getSize();
                e.path = join(path, n);
                out.add(e);
            }
            Collections.sort(out, SORT);
            return out;
        } finally {
            try {
                ch.disconnect();
            } catch (Throwable ignored) {
            }
            try {
                if (holder[0] != null) holder[0].disconnect();
            } catch (Throwable ignored) {
            }
        }
    }

    private static boolean sftpDownload(Conn c, String remotePath, File local) throws Exception {
        com.jcraft.jsch.Session[] holder = new com.jcraft.jsch.Session[1];
        com.jcraft.jsch.ChannelSftp ch = sftpConnect(c, holder);
        try {
            InputStream in = ch.get(remotePath);
            OutputStream out = new FileOutputStream(local, false);
            try {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                out.flush();
                return true;
            } finally {
                try {
                    out.close();
                } catch (Throwable ignored) {
                }
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
        } finally {
            try {
                ch.disconnect();
            } catch (Throwable ignored) {
            }
            try {
                if (holder[0] != null) holder[0].disconnect();
            } catch (Throwable ignored) {
            }
        }
    }

    // ---------------- SMB ----------------

    private static final java.util.Comparator<Entry> SORT = new java.util.Comparator<Entry>() {
        @Override
        public int compare(Entry a, Entry b) {
            if (a.dir != b.dir) return a.dir ? -1 : 1;
            return a.name.compareToIgnoreCase(b.name);
        }
    };

    private static jcifs.CIFSContext smbContext(Conn c) throws Exception {
        Properties props = new Properties();
        props.setProperty("jcifs.smb.client.responseTimeout", "15000");
        props.setProperty("jcifs.resolveOrder", "DNS");
        jcifs.CIFSContext base =
                new jcifs.context.BaseContext(
                        new jcifs.config.PropertyConfiguration(props));
        if (c.user != null && c.user.length() > 0) {
            return base.withCredentials(
                    new jcifs.smb.NtlmPasswordAuthenticator(
                            null, c.user, c.pass == null ? "" : c.pass));
        }
        return base;
    }

    private static String smbUrl(Conn c, String path) {
        String p = path == null ? "/" : path;
        if (!p.startsWith("/")) p = "/" + p;
        return "smb://" + c.host + p;
    }

    private static List<Entry> smbList(Conn c, String path) throws Exception {
        jcifs.CIFSContext ctx = smbContext(c);
        jcifs.smb.SmbFile base =
                new jcifs.smb.SmbFile(smbUrl(c, path), ctx);
        jcifs.smb.SmbFile[] files = base.listFiles();
        List<Entry> out = new ArrayList<Entry>();
        if (files == null) return out;
        for (jcifs.smb.SmbFile f : files) {
            Entry e = new Entry();
            String n = f.getName();
            while (n.endsWith("/")) n = n.substring(0, n.length() - 1);
            if (n.length() == 0) continue;
            e.name = n;
            e.dir = f.isDirectory();
            e.size = f.length();
            e.path = join(path, n);
            out.add(e);
        }
        Collections.sort(out, SORT);
        return out;
    }

    private static boolean smbDownload(Conn c, String remotePath, File local) throws Exception {
        jcifs.CIFSContext ctx = smbContext(c);
        jcifs.smb.SmbFile f =
                new jcifs.smb.SmbFile(smbUrl(c, remotePath), ctx);
        InputStream in = f.getInputStream();
        OutputStream out = new FileOutputStream(local, false);
        try {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
            return true;
        } finally {
            try {
                out.close();
            } catch (Throwable ignored) {
            }
            try {
                in.close();
            } catch (Throwable ignored) {
            }
            try {
                f.close();
            } catch (Throwable ignored) {
            }
        }
    }

    // ---------------- WebDAV ----------------

    private static String davUrl(Conn c, String path) {
        String scheme = c.port == 443 ? "https" : "http";
        String base = scheme + "://" + c.host + (c.port > 0 ? ":" + c.port : "");
        String p = path == null ? "/" : path;
        if (!p.startsWith("/")) p = "/" + p;
        return base + p;
    }

    private static HttpURLConnection davOpen(Conn c, String url, String method) throws Exception {
        URL u = new URL(url);
        HttpURLConnection conn = (HttpURLConnection) u.openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        if (c.user != null && c.user.length() > 0) {
            String token = android.util.Base64.encodeToString(
                    (c.user + ":" + (c.pass == null ? "" : c.pass)).getBytes("UTF-8"),
                    android.util.Base64.NO_WRAP);
            conn.setRequestProperty("Authorization", "Basic " + token);
        }
        return conn;
    }

    private static List<Entry> davList(Conn c, String path) throws Exception {
        HttpURLConnection conn = davOpen(c, davUrl(c, path), "PROPFIND");
        conn.setRequestProperty("Depth", "1");
        conn.setRequestProperty("Content-Type", "application/xml; charset=utf-8");
        conn.setDoOutput(true);
        String body = "<?xml version=\"1.0\"?><d:propfind xmlns:d=\"DAV:\">"
                + "<d:prop><d:displayname/><d:getcontentlength/><d:resourcetype/>"
                + "</d:prop></d:propfind>";
        OutputStream os = conn.getOutputStream();
        os.write(body.getBytes("UTF-8"));
        os.flush();
        os.close();
        int code = conn.getResponseCode();
        if (code >= 400) throw new Exception("HTTP " + code);
        String xml = readAll(conn.getInputStream());
        return parseDav(xml, path);
    }

    private static List<Entry> parseDav(String xml, String basePath) throws Exception {
        List<Entry> out = new ArrayList<Entry>();
        Pattern block = Pattern.compile("<[^:>]*:?response[^>]*>([\\s\\S]*?)</[^:>]*:?response>",
                Pattern.CASE_INSENSITIVE);
        Matcher m = block.matcher(xml);
        String self = basePath.endsWith("/") ? basePath : basePath + "/";
        while (m.find()) {
            String seg = m.group(1);
            String href = tag(seg, "href");
            if (href == null) continue;
            href = URLDecoder.decode(href, "UTF-8");
            boolean dir = Pattern.compile("<[^:>]*:?collection",
                    Pattern.CASE_INSENSITIVE).matcher(seg).find();
            String sizeStr = tag(seg, "getcontentlength");
            long size = 0;
            try {
                if (sizeStr != null) size = Long.parseLong(sizeStr.trim());
            } catch (Throwable ignored) {
            }
            String name = href.endsWith("/") ? href.substring(0, href.length() - 1) : href;
            int slash = name.lastIndexOf('/');
            if (slash >= 0) name = name.substring(slash + 1);
            if (name.length() == 0) continue;
            // PROPFIND 会把自己也列出来，跳过
            String norm = href.startsWith("http") ? new URL(href).getPath() : href;
            if (norm.equals(self) || norm.equals(self.substring(0, self.length() - 1))) continue;
            Entry e = new Entry();
            e.name = name;
            e.dir = dir;
            e.size = size;
            e.path = join(basePath, name);
            out.add(e);
        }
        Collections.sort(out, SORT);
        return out;
    }

    private static String tag(String xml, String name) {
        Pattern p = Pattern.compile("<[^:>]*:?" + name + "[^>]*>([\\s\\S]*?)</[^:>]*:?" + name + ">",
                Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(xml);
        return m.find() ? m.group(1).trim() : null;
    }

    private static boolean davDownload(Conn c, String remotePath, File local) throws Exception {
        HttpURLConnection conn = davOpen(c, davUrl(c, remotePath), "GET");
        int code = conn.getResponseCode();
        if (code >= 400) throw new Exception("HTTP " + code);
        InputStream in = conn.getInputStream();
        OutputStream out = new FileOutputStream(local, false);
        try {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
            return true;
        } finally {
            try {
                out.close();
            } catch (Throwable ignored) {
            }
            try {
                in.close();
            } catch (Throwable ignored) {
            }
            conn.disconnect();
        }
    }

    private static String readAll(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) sb.append(new String(buf, 0, n, "UTF-8"));
        return sb.toString();
    }
}
