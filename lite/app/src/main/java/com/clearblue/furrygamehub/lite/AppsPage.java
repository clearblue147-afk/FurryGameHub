package com.clearblue.furrygamehub.lite;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The whole 18,172-row index, paginated 50 at a time. Rows only show name, audit state and platforms. */
final class AppsPage {

    private final Activity a;
    private final Ui.Palette p;
    private final Data data;
    private final List<Data.App> shown = new ArrayList<>(64);

    private ListView list;
    private AppAdapter adapter;
    private TextView empty;
    private TextView pageLabel;
    private TextView prev;
    private TextView next;
    private TextView[] tabs;
    private int audit = 0; // 0 all, 1 reviewed, 2 unreviewed
    private int page = 0;
    private int pages = 1;
    private String query = "";

    AppsPage(Activity a, Ui.Palette p, Data data) {
        this.a = a;
        this.p = p;
        this.data = data;
    }

    View build() {
        LinearLayout root = Ui.col(a);
        root.setBackgroundColor(p.bg);
        root.setPadding(Ui.dp(a, 16), Ui.dp(a, 22), Ui.dp(a, 16), 0);

        root.addView(Ui.tv(a, a.getString(R.string.apps_title), 24, p.text, true));

        LinearLayout tabRow = Ui.row(a);
        tabRow.setPadding(0, Ui.dp(a, 14), 0, Ui.dp(a, 12));
        tabs = new TextView[3];
        int[] labels = {R.string.tab_all, R.string.tab_reviewed, R.string.tab_unreviewed};
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView tab = Ui.tv(a, a.getString(labels[i]), 13, p.text, false);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(Ui.dp(a, 15), Ui.dp(a, 8), Ui.dp(a, 15), Ui.dp(a, 8));
            tab.setBackground(Ui.bg(p.chipBg, Ui.dp(a, 999)));
            Ui.click(tab, new Runnable() {
                @Override public void run() {
                    audit = index;
                    page = 0;
                    paintTabs();
                    rebuild();
                }
            });
            tabs[i] = tab;
            tabRow.addView(tab);
            if (i < 2) tabRow.addView(space(a, 8, 0));
        }
        root.addView(tabRow);

        final EditText search = new EditText(a);
        search.setSingleLine(true);
        search.setTextSize(14);
        search.setTextColor(p.text);
        search.setHintTextColor(p.textSub);
        search.setHint(a.getString(R.string.search_hint));
        search.setBackground(Ui.bg(p.surface, Ui.dp(a, 12)));
        search.setPadding(Ui.dp(a, 14), Ui.dp(a, 9), Ui.dp(a, 14), Ui.dp(a, 9));
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        search.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    android.view.inputmethod.InputMethodManager im =
                            (android.view.inputmethod.InputMethodManager) a.getSystemService(Activity.INPUT_METHOD_SERVICE);
                    if (im != null) im.hideSoftInputFromWindow(v.getWindowToken(), 0);
                    v.clearFocus();
                    return true;
                }
                return false;
            }
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int after) {}
            @Override public void onTextChanged(CharSequence s, int st, int before, int c) {}
            @Override public void afterTextChanged(Editable s) {
                query = s.toString().trim();
                page = 0;
                rebuild();
            }
        });
        root.addView(search, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout listBox = new FrameLayout(a);
        list = new ListView(a);
        list.setDivider(new ColorDrawable(p.divider));
        list.setDividerHeight(1);
        list.setSelector(new ColorDrawable(0));
        list.setCacheColorHint(0);
        adapter = new AppAdapter();
        list.setAdapter(adapter);
        listBox.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        empty = Ui.tv(a, a.getString(R.string.empty), 14, p.textSub, false);
        empty.setGravity(Gravity.CENTER);
        empty.setVisibility(View.GONE);
        listBox.addView(empty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout.LayoutParams lbp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        lbp.topMargin = Ui.dp(a, 10);
        root.addView(listBox, lbp);

        LinearLayout pager = Ui.row(a);
        pager.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
        prev = Ui.tv(a, a.getString(R.string.page_prev), 13, p.primary, false);
        prev.setGravity(Gravity.START);
        prev.setPadding(Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8));
        Ui.click(prev, new Runnable() {
            @Override public void run() {
                if (page > 0) { page--; rebuild(); }
            }
        });
        pager.addView(prev, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        pageLabel = Ui.tv(a, "", 12.5f, p.textSub, false);
        pageLabel.setGravity(Gravity.CENTER);
        pager.addView(pageLabel);

        next = Ui.tv(a, a.getString(R.string.page_next), 13, p.primary, false);
        next.setGravity(Gravity.END);
        next.setPadding(Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8));
        Ui.click(next, new Runnable() {
            @Override public void run() {
                if (page + 1 < pages) { page++; rebuild(); }
            }
        });
        pager.addView(next, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(pager);

        paintTabs();
        rebuild();
        return root;
    }

    private void paintTabs() {
        if (tabs == null) return;
        for (int i = 0; i < tabs.length; i++) {
            boolean on = i == audit;
            tabs[i].setTextColor(on ? p.onPrimary : p.text);
            tabs[i].setTypeface(tabs[i].getTypeface(),
                    on ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            tabs[i].setBackground(Ui.bg(on ? p.primary : p.chipBg, Ui.dp(a, 999)));
        }
    }

    private void rebuild() {
        List<Data.App> match = new ArrayList<>(64);
        String needle = query.toLowerCase(Locale.ROOT);
        for (Data.App app : data.apps) {
            if (audit == 1 && !app.reviewed) continue;
            if (audit == 2 && app.reviewed) continue;
            if (needle.length() > 0 && !app.name.toLowerCase(Locale.ROOT).contains(needle)) continue;
            match.add(app);
        }
        pages = Math.max(1, (match.size() + 49) / 50);
        if (page >= pages) page = pages - 1;
        if (page < 0) page = 0;
        int from = page * 50;
        int to = Math.min(match.size(), from + 50);
        shown.clear();
        if (from < to) shown.addAll(match.subList(from, to));
        adapter.notifyDataSetChanged();
        empty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        list.setVisibility(shown.isEmpty() ? View.GONE : View.VISIBLE);
        pageLabel.setText(a.getString(R.string.page_format, page + 1, pages));
        prev.setAlpha(page > 0 ? 1f : 0.35f);
        next.setAlpha(page + 1 < pages ? 1f : 0.35f);
    }

    private static View space(Activity a, int w, int h) {
        View v = new View(a);
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(a, w), Ui.dp(a, h)));
        return v;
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

    private final class AppAdapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int position) { return shown.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convert, ViewGroup parent) {
            LinearLayout row;
            if (convert instanceof LinearLayout) {
                row = (LinearLayout) convert;
            } else {
                row = Ui.row(a);
                row.setMinimumHeight(Ui.dp(a, 58));
                row.setPadding(Ui.dp(a, 4), Ui.dp(a, 10), Ui.dp(a, 4), Ui.dp(a, 10));
            }
            row.removeAllViews();
            final Data.App app = shown.get(position);

            TextView name = Ui.tv(a, app.name, 15.5f, p.text, true);
            name.setMaxLines(2);
            name.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(name, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            LinearLayout right = Ui.col(a);
            right.setGravity(Gravity.END);
            right.addView(Ui.status(a, p, app.reviewed));
            TextView platform = Ui.tv(a, Data.platformLabel(a, app.platforms), 11, p.textSub, false);
            platform.setMaxLines(1);
            platform.setEllipsize(TextUtils.TruncateAt.END);
            platform.setMaxWidth(Ui.dp(a, 150));
            platform.setGravity(Gravity.END);
            platform.setPadding(0, Ui.dp(a, 5), 0, 0);
            right.addView(platform);

            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.leftMargin = Ui.dp(a, 10);
            row.addView(right, rlp);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { open(app.link); }
            });
            return row;
        }
    }
}
