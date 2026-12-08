package com.clearblue.furrygamehub.lite;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Domestic and overseas Furry sites. Names only; every tap opens the system browser. */
final class SitesPage {

    private final Activity a;
    private final Ui.Palette p;
    private final Data data;
    private final List<Data.Site> shown = new ArrayList<>(180);
    private TextView[] tabs;
    private int section = 0;
    private SiteAdapter adapter;
    private TextView empty;

    SitesPage(Activity a, Ui.Palette p, Data data) {
        this.a = a;
        this.p = p;
        this.data = data;
    }

    View build() {
        LinearLayout root = Ui.col(a);
        root.setBackgroundColor(p.bg);
        root.setPadding(Ui.dp(a, 16), Ui.dp(a, 22), Ui.dp(a, 16), Ui.dp(a, 10));
        root.addView(Ui.tv(a, a.getString(R.string.sites_title), 24, p.text, true));

        LinearLayout tabRow = Ui.row(a);
        tabRow.setPadding(0, Ui.dp(a, 14), 0, Ui.dp(a, 12));
        tabs = new TextView[2];
        int[] labels = {R.string.site_tab_domestic, R.string.site_tab_foreign};
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView tab = Ui.tv(a, a.getString(labels[i]), 13, p.text, false);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(Ui.dp(a, 15), Ui.dp(a, 8), Ui.dp(a, 15), Ui.dp(a, 8));
            tab.setBackground(Ui.bg(p.chipBg, Ui.dp(a, 999)));
            Ui.click(tab, new Runnable() {
                @Override public void run() {
                    section = index;
                    paintTabs();
                    rebuild();
                }
            });
            tabs[i] = tab;
            tabRow.addView(tab);
            if (i == 0) {
                View gap = new View(a);
                gap.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(a, 8), 1));
                tabRow.addView(gap);
            }
        }
        root.addView(tabRow);

        ListView list = new ListView(a);
        list.setDivider(new ColorDrawable(p.divider));
        list.setDividerHeight(1);
        list.setSelector(new ColorDrawable(0));
        list.setCacheColorHint(0);
        adapter = new SiteAdapter();
        list.setAdapter(adapter);
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        empty = Ui.tv(a, a.getString(R.string.empty), 14, p.textSub, false);
        empty.setGravity(Gravity.CENTER);
        empty.setVisibility(View.GONE);
        root.addView(empty, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        paintTabs();
        rebuild();
        return root;
    }

    private void paintTabs() {
        if (tabs == null) return;
        for (int i = 0; i < tabs.length; i++) {
            boolean on = i == section;
            tabs[i].setTextColor(on ? p.onPrimary : p.text);
            tabs[i].setTypeface(tabs[i].getTypeface(),
                    on ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            tabs[i].setBackground(Ui.bg(on ? p.primary : p.chipBg, Ui.dp(a, 999)));
        }
    }

    private void rebuild() {
        List<Data.Site> source = section == 0 ? data.domestic : data.foreign;
        shown.clear();
        shown.addAll(source);
        adapter.notifyDataSetChanged();
        empty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void open(String link) {
        if (TextUtils.isEmpty(link)) {
            Ui.toast(a, a.getString(R.string.open_failed));
            return;
        }
        Uri uri = Uri.parse(link);
        String scheme = uri.getScheme();
        if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
            Ui.toast(a, a.getString(R.string.open_failed));
            return;
        }
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (ActivityNotFoundException e) {
            Ui.toast(a, a.getString(R.string.open_failed));
        }
    }

    private final class SiteAdapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int position) { return shown.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convert, ViewGroup parent) {
            TextView row;
            if (convert instanceof TextView) {
                row = (TextView) convert;
            } else {
                row = Ui.tv(a, "", 15.5f, p.text, true);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinHeight(Ui.dp(a, 56));
                row.setPadding(Ui.dp(a, 4), Ui.dp(a, 12), Ui.dp(a, 4), Ui.dp(a, 12));
                row.setSingleLine(true);
                row.setEllipsize(TextUtils.TruncateAt.END);
            }
            final Data.Site site = shown.get(position);
            row.setText(site.name);
            row.setTextColor(p.text);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { open(site.link); }
            });
            return row;
        }
    }
}
