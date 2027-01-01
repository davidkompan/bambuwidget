package sk.bambuwidget;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Context;
import android.content.res.Configuration;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.widget.CompoundButton;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Switch;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.ValueCallback;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;

/** Sign-in and a simple status list; the widget itself lives on the home screen. */
public class MainActivity extends Activity {
    private LinearLayout root;
    private boolean dark;
    /** On a sign-in screen: kept when the user switches to the mail / authenticator app and back. */
    private boolean signingIn;
    /** Sign-in opened from Accounts › Add account (can be cancelled). */
    private boolean adding;
    private int fg, muted;

    /** Dark or light, from the app setting or (for "system") the phone's night mode. */
    static boolean isDark(Context c) {
        String t = Store.theme(c);
        if ("dark".equals(t)) return true;
        if ("light".equals(t)) return false;
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }
    private final Cloud.Login login = new Cloud.Login();

    @Override
    protected void onCreate(Bundle b) {
        dark = isDark(this);
        setTheme(dark ? android.R.style.Theme_Material : android.R.style.Theme_Material_Light);
        fg = dark ? 0xFFE6E8EC : 0xFF1D1F24;
        muted = dark ? 0xFF9097A3 : 0xFF5C6270;
        super.onCreate(b);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(dark ? 0xFF15171C : 0xFFF5F6F8);
        sv.setFitsSystemWindows(true);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        root.setPadding(pad, pad, pad, pad);
        sv.addView(root);
        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        WatchService.apply(this);
        if (signingIn) return;
        if (!Store.signedIn(this)) showLogin(Store.accounts(this).isEmpty() ? null : "Your sign-in has expired. Please sign in again.");
        else showStatus();
    }

    // ---------- UI helpers ----------
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView text(String s, int sizeSp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(6), 0, dp(6));
        root.addView(t);
        return t;
    }

    private EditText field(String hint, int type) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(type);
        e.setTextColor(fg);
        e.setHintTextColor(muted);
        e.setSingleLine(type != (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE));
        root.addView(e, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return e;
    }

    private Button button(String label, View.OnClickListener l) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        root.addView(btn, lp);
        return btn;
    }

    /** Runs network work off the UI thread. */
    private interface Work { void run() throws Exception; }

    private void background(final Button btn, final TextView error, final Work work, final Runnable done) {
        btn.setEnabled(false);
        error.setText("");
        new Thread(new Runnable() {
            @Override
            public void run() {
                String err = null;
                try { work.run(); } catch (Exception e) { err = e.getMessage() != null ? e.getMessage() : e.toString(); }
                final String fErr = err;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        btn.setEnabled(true);
                        if (fErr != null) error.setText(fErr); else done.run();
                    }
                });
            }
        }).start();
    }

    private void signedIn(Cloud.Session s, String label) {
        Store.addAccount(this, s, label);
        adding = false;
        Updater.schedule(this);
        Store.setRefreshing(this, true);
        refreshNow();
    }

    /** Cancel button on the sign-in screens while adding a further account. */
    private void cancelButton() {
        if (!adding || !Store.signedIn(this)) return;
        button("Cancel", new View.OnClickListener() {
            @Override
            public void onClick(View v) { adding = false; showStatus(); }
        });
    }

    // ---------- screens ----------
    private void showLogin(String message) {
        root.removeAllViews();
        signingIn = true;
        text(adding ? "Add a Bambu Lab account" : "Sign in to Bambu Lab", 20, fg, true);
        if (adding) text("Printers of all accounts are shown together in the widget.", 14, muted, false);
        final EditText email = field("Email", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        final EditText password = field("Password", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        final CheckBox china = new CheckBox(this);
        china.setText("China account (bambulab.cn)");
        china.setTextColor(muted);
        root.addView(china);
        final TextView error = new TextView(this);
        final Button go = button("Sign in", null);
        go.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final Cloud.Session[] out = new Cloud.Session[1];
                background(go, error, new Work() {
                    public void run() throws Exception {
                        out[0] = login.start(email.getText().toString(), password.getText().toString(), china.isChecked() ? "china" : "global");
                    }
                }, new Runnable() {
                    public void run() {
                        if (out[0] != null) { signedIn(out[0], login.email); showStatus(); }
                        else showCode(login.need);
                    }
                });
            }
        });
        button("Sign in with a token instead", new View.OnClickListener() {
            @Override
            public void onClick(View v) { showToken(); }
        });
        cancelButton();
        error.setTextColor(0xFFDC3C3C);
        error.setPadding(0, dp(10), 0, 0);
        if (message != null) error.setText(message);
        root.addView(error);
    }

    private void showCode(final String kind) {
        root.removeAllViews();
        signingIn = true;
        boolean email = "code".equals(kind);
        text(email ? "Code from email" : "Authenticator code", 20, fg, true);
        text(email ? "Bambu Lab has emailed you a one-time code." : "Enter the current code from your authenticator app (2FA).", 14, muted, false);
        final EditText code = field("Code", InputType.TYPE_CLASS_NUMBER);
        final TextView error = new TextView(this);
        final Button go = button("Verify", null);
        go.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final Cloud.Session[] out = new Cloud.Session[1];
                background(go, error, new Work() {
                    public void run() throws Exception {
                        out[0] = "code".equals(kind) ? login.verifyCode(code.getText().toString()) : login.verifyTfa(code.getText().toString());
                    }
                }, new Runnable() {
                    public void run() { signedIn(out[0], login.email); showStatus(); }
                });
            }
        });
        button("Back", new View.OnClickListener() {
            @Override
            public void onClick(View v) { showLogin(null); }
        });
        error.setTextColor(0xFFDC3C3C);
        root.addView(error);
    }

    private void guide(String title, String body) {
        text(title, 15, fg, true).setPadding(0, dp(10), 0, 0);
        text(body, 14, fg, false).setPadding(0, dp(2), 0, dp(4));
    }

    private void showToken() {
        root.removeAllViews();
        signingIn = true;
        text("Sign in with a token", 20, fg, true);
        text("Use this if you sign in to Bambu Lab with Google or Apple, if you do not want to type your password here, or if the "
                + "normal sign-in is blocked. The token is the key your browser receives after you sign in to Bambu Lab. "
                + "You need a computer for about two minutes.", 14, muted, false);
        guide("1. Sign in on the computer", "Open bambulab.com or makerworld.com (both use the same account) in Chrome, Edge or Firefox and "
                + "sign in the way you always do. Stay on that page.");
        guide("2. Open the developer tools", "Press F12. On a laptop it can be Fn + F12, on a Mac Cmd + Option + I. A panel opens at the side or "
                + "at the bottom of the window.");
        guide("3. Find the cookies", "Chrome and Edge: click the Application tab at the top of the panel; if you do not see it, click the » arrow "
                + "next to the tabs. Firefox: click the Storage tab. In the list on the left open Cookies and click the address of the page "
                + "(https://bambulab.com or https://makerworld.com).");
        guide("4. Copy the token", "In the table find the row whose name is exactly token (type token in the filter box above the table). "
                + "Click the row, then select the whole value and copy it with Ctrl + C. It is one long text without spaces.");
        guide("5. Bring it to the phone", "Use a way only you can read: an email to yourself, a private note that syncs, or a QR code. "
                + "Copy it on the phone, paste it below and tap Use token. Then delete the message.");
        guide("It does not work?", "No row named token: you are not signed in on that page, sign in and press F5. "
                + "Token refused: the value was copied only partly, or you signed out in the browser since then; copy it again. "
                + "Account from mainland China: use bambulab.cn and tick China account.");
        text("Keep the token private: anyone who has it can use your Bambu account until it expires (about 3 months). "
                + "It is stored only on this phone and sent only to Bambu Lab. When it expires, the app asks for a new one.", 13, 0xFFE6A028, false);
        final EditText token = field("Paste the token here", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        final CheckBox china = new CheckBox(this);
        china.setText("China account (bambulab.cn)");
        china.setTextColor(muted);
        root.addView(china);
        final EditText name = field("Account name (optional, e.g. Work)", InputType.TYPE_CLASS_TEXT);
        final TextView error = new TextView(this);
        final Button go = button("Use token", null);
        go.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final Cloud.Session[] out = new Cloud.Session[1];
                background(go, error, new Work() {
                    public void run() throws Exception {
                        out[0] = Cloud.fromToken(china.isChecked() ? "china" : "global", token.getText().toString(), 0);
                    }
                }, new Runnable() {
                    public void run() { signedIn(out[0], name.getText().toString()); showStatus(); }
                });
            }
        });
        button("Back", new View.OnClickListener() {
            @Override
            public void onClick(View v) { showLogin(null); }
        });
        error.setTextColor(0xFFDC3C3C);
        root.addView(error);
    }

    private void refreshNow() {
        Updater.runInBackground(getApplicationContext(), new Runnable() {
            @Override
            public void run() {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() { if (!signingIn && Store.signedIn(MainActivity.this)) showStatus(); }
                });
            }
        });
    }

    private void heading(String s) {
        TextView t = text(s, 16, fg, true);
        t.setPadding(0, dp(22), 0, dp(4));
    }

    private static final int[] INTERVALS = { 0, 2, 5, 15, 30, 60 };
    private static final String[] INTERVAL_NAMES = {
            "Only when I tap the widget", "Every 2 minutes", "Every 5 minutes",
            "Every 15 minutes (recommended)", "Every 30 minutes", "Every 60 minutes" };
    private static final String[] INTERVAL_HELP = {
            "No background activity at all, so no battery use. The widget shows the state from the last tap.",
            "Highest battery use. An alarm wakes the phone every 2 minutes; each update switches on the mobile radio "
                    + "and the processor for several seconds. Turn off battery optimization for this app (below), otherwise "
                    + "Android may skip or delay updates. While the phone is asleep, Android still allows such alarms only "
                    + "about every 10 minutes.",
            "Moderate battery use. Works like the 2 minute option, with fewer wake-ups. Turn off battery optimization "
                    + "for this app (below). While the phone is asleep, Android may stretch the interval to about 10 minutes.",
            "Low battery use. The shortest interval Android allows for battery friendly background work: Android "
                    + "groups the update with other apps' work, so the radio wakes up less often. Updates may come later "
                    + "while the phone is asleep. Battery optimization can stay on.",
            "Very low battery use. Same mechanism as 15 minutes, half as often.",
            "Minimal battery use. Same mechanism as 15 minutes, a quarter as often." };

    private void showStatus() {
        root.removeAllViews();
        signingIn = false;
        adding = false;
        text("Bambu Widget", 20, fg, true);

        JSONArray ps = Store.shownPrinters(this);
        for (int i = 0; i < ps.length(); i++) {
            JSONObject p = ps.optJSONObject(i);
            if (p == null) continue;
            String extra = p.optLong("endsAt", 0) > 0
                    ? ", ends " + DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(p.optLong("endsAt"))) : "";
            TextView t = text(p.optString("name") + ": " + p.optString("label") + "  " + p.optInt("percent") + " %" + extra, 15, fg, false);
            if ("red".equals(p.optString("color"))) t.setTextColor(0xFFDC3C3C);
        }
        long at = Store.updatedAt(this);
        String msg = Store.message(this);
        text((Store.refreshing(this) ? "Updating…" : at > 0 ? "Updated " + DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(at)) : "")
                + (msg.length() > 0 ? "\n" + msg : ""), 13, muted, false);
        button("Update now", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Store.setRefreshing(MainActivity.this, true);
                showStatus();
                refreshNow();
            }
        });
        text("Add the widget to your home screen: long-press an empty spot, choose Widgets, then Bambu Widget. "
                + "Tap the widget to update it now, tap \"Printers\" to open this app.", 13, muted, false);

        // ---- printers shown ----
        heading("Printers in the widget");
        text("Tick the printers to show in the widget and the notification; the arrows change their order.", 13, muted, false);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        root.addView(box);
        fillPrinters(box);

        watchSection();

        // ---- update frequency ----
        heading("Update frequency");
        text("Every update briefly connects to Bambu Cloud, reads the printers and disconnects. What costs battery "
                + "is waking the phone and the mobile radio: after each update the radio stays in a high power state for "
                + "a few seconds. Fewer updates mean less battery use.", 13, muted, false);
        final RadioGroup group = new RadioGroup(this);
        final TextView help = new TextView(this);
        int current = Store.interval(this);
        for (int i = 0; i < INTERVALS.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(1000 + i);
            rb.setText(INTERVAL_NAMES[i]);
            rb.setTextColor(fg);
            group.addView(rb);
            if (INTERVALS[i] == current) { rb.setChecked(true); help.setText(INTERVAL_HELP[i]); }
        }
        root.addView(group);
        help.setTextColor(0xFFE6A028);
        help.setTextSize(13);
        help.setPadding(0, dp(4), 0, 0);
        root.addView(help);
        group.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup g, int id) {
                int i = id - 1000;
                Store.setInterval(MainActivity.this, INTERVALS[i]);
                help.setText(INTERVAL_HELP[i]);
                Updater.schedule(MainActivity.this);
            }
        });

        // ---- status bar notification ----
        heading("Status bar notification");
        text("Shows a permanent notification with one line per printer (state, progress, end time), updated at the "
                + "frequency above. It does not use extra battery by itself, it only shows what the updates fetch. "
                + "On Android 14 and newer it can be swiped away; it comes back with the next update.", 13, muted, false);
        final Switch sw = new Switch(this);
        sw.setText("Show permanent notification");
        sw.setTextColor(fg);
        sw.setChecked(Store.notification(this));
        root.addView(sw);
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on) {
                Store.setNotification(MainActivity.this, on);
                if (on && Build.VERSION.SDK_INT >= 33
                        && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[] { "android.permission.POST_NOTIFICATIONS" }, 1);
                }
                Notifier.update(MainActivity.this);
            }
        });

        // ---- battery ----
        heading("Battery optimization");
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        boolean exempt = pm.isIgnoringBatteryOptimizations(getPackageName());
        text(exempt
                ? "Battery optimization is OFF for this app: Android lets it update in the background as scheduled."
                : "Battery optimization is ON for this app. That is fine for 15 minutes and more. For 2 or 5 minute "
                        + "updates turn it off, otherwise Android may delay or skip them while the screen is off.",
                13, exempt ? 0xFF51A34F : muted, false);
        if (!exempt) {
            button("Turn off battery optimization for this app", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    try {
                        startActivity(new Intent("android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
                                Uri.parse("package:" + getPackageName())));
                    } catch (Exception e) {
                        startActivity(new Intent("android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS"));
                    }
                }
            });
        }
        text("Some phones (Samsung, Xiaomi, Huawei, OnePlus and others) have their own extra battery savers that stop "
                + "background apps. If updates stop, also allow this app there: Settings › Apps › Bambu Widget › Battery "
                + "› Unrestricted (names differ by brand). Step by step guides per brand: dontkillmyapp.com", 13, muted, false);

        // ---- appearance ----
        heading("Appearance");
        text("Colors of this app and of the widget. The status bar notification always follows the phone's setting.", 13, muted, false);
        final String[] themes = { "system", "dark", "light" };
        final String[] themeNames = { "System", "Dark", "Light" };
        RadioGroup tg = new RadioGroup(this);
        tg.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < themes.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(2000 + i);
            rb.setText(themeNames[i]);
            rb.setTextColor(fg);
            tg.addView(rb);
            if (themes[i].equals(Store.theme(this))) rb.setChecked(true);
        }
        root.addView(tg);
        tg.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup g, int id) {
                Store.setTheme(MainActivity.this, themes[id - 2000]);
                WidgetProvider.updateAll(MainActivity.this);
                recreate();
            }
        });

        // ---- accounts ----
        heading("Accounts");
        text("Printers of all accounts are shown together. Add an account to also see printers bound to another "
                + "Bambu Lab account (for example a work account).", 13, muted, false);
        final List<Cloud.Session> accounts = Store.accounts(this);
        JSONArray all = Store.printers(this);
        for (final Cloud.Session a : accounts) {
            int count = 0;
            for (int i = 0; i < all.length(); i++) if (a.id.equals(all.optJSONObject(i).optString("accountId"))) count++;
            text(a.label, 15, fg, true).setPadding(0, dp(10), 0, 0);
            TextView sub = text(("china".equals(a.region) ? "China" : "Global") + " \u00B7 "
                    + (a.expired ? "sign-in expired" : count + (count == 1 ? " printer" : " printers")), 13, a.expired ? 0xFFDC3C3C : muted, false);
            sub.setPadding(0, 0, 0, 0);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            root.addView(row);
            if (a.expired) {
                row.addView(smallButton("Sign in again", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) { adding = true; showLogin(null); }
                }));
            }
            row.addView(smallButton("Remove", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setMessage("Remove " + a.label + " and its printers from Bambu Widget?")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Remove", new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface d, int w) {
                                    Store.removeAccount(MainActivity.this, a.id);
                                    changedAccounts();
                                }
                            }).show();
                }
            }));
        }
        button("Add account", new View.OnClickListener() {
            @Override
            public void onClick(View v) { adding = true; showLogin(null); }
        });
        button(accounts.size() > 1 ? "Sign out of all accounts" : "Sign out", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Store.signOut(MainActivity.this);
                changedAccounts();
            }
        });
    }

    // ---------- Garmin watch face ----------
    /** Link of the watch face in the Connect IQ store; the install button is shown once it is filled in. */
    private static final String WATCH_FACE_URL = "";

    private static final String[] STYLES = { "A", "B", "C", "D", "E" };
    private static final String[] STYLE_NAMES = {
            "A: Rings (up to 8 printers)", "B: Edge ring (up to 8)", "C: Stacked time (up to 6)", "D: List (up to 6)", "E: Next print (up to 8)" };
    /** The watch face drawn live. The official build adds it in assets/watch; without it a sample picture is shown. */
    private WebView live;
    private ImageView sample;
    private int waits;
    /** Says which names are too long for the chosen style. */
    private TextView nameHint;
    private boolean previewLow;

    private void watchSection() {
        heading("Garmin watch");
        text("Shows up to " + Store.WATCH_MAX + " printers on the watch face. This does not change the widget or the "
                + "notification. The watch reads the last update about every 5 minutes. Android shows a small permanent "
                + "notification while this is on.", 13, muted, false);
        Switch on = new Switch(this);
        on.setText("Send printers to the watch");
        on.setTextColor(fg);
        on.setChecked(Store.watch(this));
        root.addView(on);
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        root.addView(box);
        fillWatch(box);
        on.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                Store.setWatch(MainActivity.this, checked);
                if (checked && Build.VERSION.SDK_INT >= 33
                        && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[] { "android.permission.POST_NOTIFICATIONS" }, 1);
                }
                // Preselect the first printers the first time.
                if (checked && Store.watchCount(MainActivity.this) == 0) {
                    JSONArray ps = Store.shownPrinters(MainActivity.this);
                    for (int i = 0; i < ps.length() && i < Store.WATCH_MAX; i++) {
                        Store.setWatchShown(MainActivity.this, ps.optJSONObject(i).optString("serial"), true);
                    }
                }
                WatchService.apply(MainActivity.this);
                fillWatch(box);
            }
        });
        if (WATCH_FACE_URL.length() > 0) {
            button("Install watch face", new View.OnClickListener() {
                @Override
                public void onClick(View v) { open(WATCH_FACE_URL); }
            });
        }
    }

    private void open(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(this, "No app can open " + url, Toast.LENGTH_LONG).show();
        }
    }

    private void updatePreview() {
        if (live != null) {
            live.evaluateJavascript("window.show && show(" + WatchService.payload(this) + "," + previewLow + ")", null);
            live.removeCallbacks(checkNames);
            live.postDelayed(checkNames, 400);
        }
        if (sample == null) return;
        String style = Store.watchStyle(this);
        int count = Math.min(Store.watchCount(this), style.equals("C") || style.equals("D") ? 6 : Store.WATCH_MAX);
        String name = (previewLow ? (style.equals("B") ? "lowB" : "low") : style) + count;
        try {
            InputStream in = getAssets().open("previews/" + name + ".webp");
            try {
                sample.setImageBitmap(BitmapFactory.decodeStream(in));
            } finally {
                in.close();
            }
        } catch (IOException e) {
            sample.setImageDrawable(null);
        }
    }

    /** Asks the preview which names do not fit, so the answer is right for every style and number of printers. */
    private final Runnable checkNames = new Runnable() {
        @Override
        public void run() {
            if (live == null || previewLow) return;
            live.evaluateJavascript("window.longNames ? longNames() : null", new ValueCallback<String>() {
                @Override
                public void onReceiveValue(String value) {
                    if (live == null || nameHint == null) return;
                    try {
                        JSONArray names = new JSONArray(value);
                        waits = 0;
                        StringBuilder list = new StringBuilder();
                        for (int i = 0; i < names.length(); i++) list.append(i > 0 ? ", " : "").append(names.getString(i));
                        nameHint.setText(names.length() == 0 ? "All names fit in this style."
                                : "Too long for this style: " + list + ". The watch moves the text letter by letter, like an LED sign. "
                                        + "For a name you can read at a glance, make it shorter, tick fewer printers or choose another style.");
                        nameHint.setTextColor(names.length() == 0 ? muted : 0xFFE6A028);
                    } catch (JSONException e) {
                        live.removeCallbacks(checkNames); // Still loading, or this phone's WebView is too old.
                        if (++waits < 15) live.postDelayed(checkNames, 400); else showSample();
                    }
                }
            });
        }
    };

    /** Puts the sample picture in the place of the live preview. */
    private void showSample() {
        ViewGroup box = (ViewGroup) live.getParent();
        int at = box.indexOfChild(live);
        ViewGroup.LayoutParams lp = live.getLayoutParams();
        box.removeView(live);
        live.destroy();
        live = null;
        sample = new ImageView(this);
        sample.setContentDescription("Sample of the watch face");
        box.addView(sample, at, lp);
        updatePreview();
    }

    private void removePreview() {
        sample = null;
        nameHint = null;
        if (live == null) return;
        live.removeCallbacks(checkNames);
        if (live.getParent() != null) ((ViewGroup) live.getParent()).removeView(live);
        live.destroy();
        live = null;
    }

    @Override
    protected void onDestroy() {
        removePreview();
        super.onDestroy();
    }

    private boolean hasLivePreview() {
        try {
            getAssets().open("watch/index.html").close();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private void addPreview(LinearLayout box) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(260), dp(260));
        lp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        lp.topMargin = dp(12);
        waits = 0;
        if (hasLivePreview()) {
            try {
                live = new WebView(this);
            } catch (Exception e) {
                live = null; // No WebView on this phone.
            }
        }
        if (live == null) {
            sample = new ImageView(this);
            sample.setContentDescription("Sample of the watch face");
            box.addView(sample, lp);
            return;
        }
        live.setBackgroundColor(Color.TRANSPARENT);
        live.setVerticalScrollBarEnabled(false);
        live.setHorizontalScrollBarEnabled(false);
        live.getSettings().setJavaScriptEnabled(true);
        live.getSettings().setBlockNetworkLoads(true);
        live.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView v, String url) { updatePreview(); }
        });
        live.setContentDescription("Live preview of the watch face");
        box.addView(live, lp);
        live.loadUrl("file:///android_asset/watch/index.html");
    }

    /** Preview, style, and one row per printer: check box, name on the watch, up arrow. */
    private void fillWatch(final LinearLayout box) {
        removePreview();
        box.removeAllViews();
        if (!Store.watch(this)) return;
        addPreview(box);
        CheckBox low = new CheckBox(this);
        low.setText("Show the always-on display");
        low.setTextColor(muted);
        low.setChecked(previewLow);
        low.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) { previewLow = checked; updatePreview(); }
        });
        box.addView(low);

        RadioGroup sg = new RadioGroup(this);
        for (int i = 0; i < STYLES.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(3000 + i);
            rb.setText(STYLE_NAMES[i]);
            rb.setTextColor(fg);
            sg.addView(rb);
            if (STYLES[i].equals(Store.watchStyle(this))) rb.setChecked(true);
        }
        sg.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup g, int id) {
                Store.setWatchStyle(MainActivity.this, STYLES[id - 3000]);
                updatePreview();
            }
        });
        box.addView(sg);

        TextView head = new TextView(this);
        head.setText("Printers and their names on the watch");
        head.setTextColor(fg);
        head.setTextSize(15);
        head.setPadding(0, dp(12), 0, 0);
        box.addView(head);
        nameHint = new TextView(this);
        nameHint.setTextColor(muted);
        nameHint.setTextSize(13);
        nameHint.setText("Short names are the easiest to read. A name that does not fit moves letter by letter, like an LED sign.");
        box.addView(nameHint);

        final JSONArray all = Store.watchPrinters(this);
        for (int i = 0; i < all.length(); i++) {
            final JSONObject p = all.optJSONObject(i);
            final String serial = p.optString("serial");
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            CheckBox cb = new CheckBox(this);
            cb.setText(p.optString("name"));
            cb.setTextColor(fg);
            cb.setChecked(Store.watchShown(this, serial));
            cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton b, boolean checked) {
                    if (checked && Store.watchCount(MainActivity.this) >= Store.WATCH_MAX) {
                        b.setChecked(false);
                        Toast.makeText(MainActivity.this, "The watch shows at most " + Store.WATCH_MAX + " printers.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Store.setWatchShown(MainActivity.this, serial, checked);
                    updatePreview();
                }
            });
            row.addView(cb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            EditText name = new EditText(this);
            name.setSingleLine(true);
            name.setTextColor(fg);
            name.setTextSize(15);
            name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            name.setFilters(new InputFilter[] { new InputFilter.LengthFilter(Store.WATCH_NAME) });
            name.setContentDescription("Name of " + p.optString("name") + " on the watch");
            name.setText(Store.watchName(this, p));
            name.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
                @Override
                public void onTextChanged(CharSequence s, int a, int b, int c) { }
                @Override
                public void afterTextChanged(Editable e) {
                    Store.setWatchName(MainActivity.this, serial, e.toString());
                    updatePreview();
                }
            });
            row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.addView(arrow("\u25B2", i > 0, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    List<String> order = new ArrayList<String>();
                    for (int k = 0; k < all.length(); k++) order.add(all.optJSONObject(k).optString("serial"));
                    order.add(index - 1, order.remove(index));
                    Store.setWatchOrder(MainActivity.this, order);
                    fillWatch(box);
                }
            }));
            box.addView(row);
        }
        TextView info = new TextView(this);
        long at = Store.watchReadAt(this);
        info.setText("When more printers are ticked than the style shows, the first ones are used.\n"
                + (at > 0 ? "Last read by the watch: " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(at))
                        : "The watch has not read the printers yet."));
        info.setTextColor(muted);
        info.setTextSize(13);
        box.addView(info);
        updatePreview();
    }

    /** After removing accounts: reschedule, redraw the widget and notification, show the right screen. */
    private void changedAccounts() {
        Updater.schedule(this);
        WidgetProvider.updateAll(this);
        if (Store.signedIn(this)) { Notifier.update(this); showStatus(); }
        else { Notifier.cancel(this); showLogin(null); }
    }

    private Button smallButton(String label, View.OnClickListener l) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(label);
        b.setTextColor(0xFF388BFD);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }

    /** One row per printer: show / hide check box and up / down arrows. */
    private void fillPrinters(final LinearLayout box) {
        box.removeAllViews();
        final JSONArray all = Store.printers(this);
        Set<String> hidden = Store.hidden(this);
        boolean multi = Store.accounts(this).size() > 1;
        if (all.length() == 0) {
            TextView t = new TextView(this);
            t.setText("No printers loaded yet. Tap Update now.");
            t.setTextColor(muted);
            box.addView(t);
            return;
        }
        for (int i = 0; i < all.length(); i++) {
            final JSONObject p = all.optJSONObject(i);
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            CheckBox cb = new CheckBox(this);
            String sub = p.optString("model");
            if (multi && p.optString("account").length() > 0) sub += (sub.length() > 0 ? " \u00B7 " : "") + p.optString("account");
            cb.setText(p.optString("name") + (sub.length() > 0 ? "\n" + sub : ""));
            cb.setTextColor(fg);
            cb.setChecked(!hidden.contains(p.optString("serial")));
            cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton b, boolean on) {
                    Store.setHidden(MainActivity.this, p.optString("serial"), !on);
                    printersChanged(box);
                }
            });
            row.addView(cb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.addView(arrow("\u25B2", i > 0, new View.OnClickListener() {
                @Override
                public void onClick(View v) { move(all, index, -1, box); }
            }));
            row.addView(arrow("\u25BC", i < all.length() - 1, new View.OnClickListener() {
                @Override
                public void onClick(View v) { move(all, index, 1, box); }
            }));
            box.addView(row);
        }
    }

    private Button arrow(String label, boolean enabled, View.OnClickListener l) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(label);
        b.setTextColor(enabled ? fg : (muted & 0x00FFFFFF) | 0x40000000);
        b.setEnabled(enabled);
        b.setMinWidth(0);
        b.setMinimumWidth(dp(44));
        b.setOnClickListener(l);
        return b;
    }

    private void move(JSONArray all, int index, int delta, LinearLayout box) {
        List<String> order = new ArrayList<String>();
        for (int i = 0; i < all.length(); i++) order.add(all.optJSONObject(i).optString("serial"));
        int j = index + delta;
        if (j < 0 || j >= order.size()) return;
        String s = order.get(index);
        order.set(index, order.get(j));
        order.set(j, s);
        Store.setOrder(this, order);
        printersChanged(box);
    }

    private void printersChanged(LinearLayout box) {
        fillPrinters(box);
        WidgetProvider.updateAll(this);
        Notifier.update(this);
    }
}
