package com.winlator.core;

import java.util.ArrayList;

/** 组件与列表的多镜像地址。任何一个可用就继续；GitHub 直连失败会自动换下一个。 */
public final class MirrorSources {
    private static final String REPO = "brunodev85/winlator";
    private static final String BRANCH = "main";

    private MirrorSources() {}

    public static String[] component(String relative) {
        String path = "installable_components/" + relative;
        String raw = "https://raw.githubusercontent.com/" + REPO + "/" + BRANCH + "/" + path;
        ArrayList<String> list = new ArrayList<>();
        list.add(raw);
        // 已实测可直连的代理/CDN，放在前面优先命中
        list.add("https://gh-proxy.com/" + raw);
        list.add("https://gcore.jsdelivr.net/gh/" + REPO + "@" + BRANCH + "/" + path);
        list.add("https://fastly.jsdelivr.net/gh/" + REPO + "@" + BRANCH + "/" + path);
        list.add("https://testingcf.jsdelivr.net/gh/" + REPO + "@" + BRANCH + "/" + path);
        list.add("https://cdn.jsdelivr.net/gh/" + REPO + "@" + BRANCH + "/" + path);
        list.add("https://ghproxy.imciel.com/" + raw);
        // 其余镜像作为兜底，网络环境不同可能可用
        list.add("https://ghproxy.net/" + raw);
        list.add("https://ghfast.top/" + raw);
        list.add("https://mirror.ghproxy.com/" + raw);
        list.add("https://github.moeyy.xyz/" + raw);
        list.add("https://gh.llkk.cc/" + raw);
        list.add("https://ghproxy.cc/" + raw);
        list.add("https://cdn.gitmirror.com/gh/" + REPO + "@" + BRANCH + "/" + path);
        list.add("https://raw.gitmirror.com/" + REPO + "/" + BRANCH + "/" + path);
        list.add("https://gitmirror.com/gh/" + REPO + "@" + BRANCH + "/" + path);
        return list.toArray(new String[0]);
    }

    public static String[] inputControls(String relative) {
        String path = "input_controls/" + relative;
        String raw = "https://raw.githubusercontent.com/" + REPO + "/" + BRANCH + "/" + path;
        ArrayList<String> list = new ArrayList<>();
        list.add(raw);
        list.add("https://gh-proxy.com/" + raw);
        list.add("https://gcore.jsdelivr.net/gh/" + REPO + "@" + BRANCH + "/" + path);
        list.add("https://fastly.jsdelivr.net/gh/" + REPO + "@" + BRANCH + "/" + path);
        list.add("https://testingcf.jsdelivr.net/gh/" + REPO + "@" + BRANCH + "/" + path);
        list.add("https://cdn.jsdelivr.net/gh/" + REPO + "@" + BRANCH + "/" + path);
        list.add("https://ghproxy.imciel.com/" + raw);
        list.add("https://ghproxy.net/" + raw);
        list.add("https://ghfast.top/" + raw);
        list.add("https://mirror.ghproxy.com/" + raw);
        list.add("https://github.moeyy.xyz/" + raw);
        list.add("https://gh.llkk.cc/" + raw);
        list.add("https://cdn.gitmirror.com/gh/" + REPO + "@" + BRANCH + "/" + path);
        list.add("https://raw.gitmirror.com/" + REPO + "/" + BRANCH + "/" + path);
        return list.toArray(new String[0]);
    }

    public static String label(int index, int total) {
        return "镜像 " + (index + 1) + "/" + total;
    }
}
