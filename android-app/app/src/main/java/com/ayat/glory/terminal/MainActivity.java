package com.ayat.glory.terminal;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * AYAT GLORY - in-app terminal style UI (like the reference screenshot).
 * Python files are NOT changed. The real engine (AYAT GLORY A/main.py)
 * is started through Termux RUN_COMMAND, exactly as before.
 */
public class MainActivity extends Activity {

    private static final String TERMUX_PACKAGE = "com.termux";
    private static final String RUN_COMMAND_PERMISSION = "com.termux.permission.RUN_COMMAND";
    private static final int REQ_PERMISSION = 1001;
    private static final String TERMUX_DOWNLOAD_URL = "https://f-droid.org/en/packages/com.termux/";
    private static final String REPO_URL = "https://github.com/sahatanas43000-stack/Anas-glory.git";
    private static final String CHANNEL_URL = "https://t.me/ayat_vai2";

    private static final int RED = Color.parseColor("#D92323");
    private static final int RED_DARK = Color.parseColor("#B91C1C");
    private static final int GREEN = Color.parseColor("#1E8E3E");
    private static final int NAVY = Color.parseColor("#111827");
    private static final int DARK = Color.parseColor("#111827");
    private static final int GRAY = Color.parseColor("#6B7280");

    private TextView terminalText;
    private TextView statusText;
    private EditText inputBox;
    private ScrollView terminalScroll;
    private boolean engineStarted = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(buildUi());
        printInitialScreen();
        refreshStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    // ---------------------------------------------------------------- UI
    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(10), dp(10), dp(10), dp(10));
        root.setBackgroundColor(Color.parseColor("#FFF1F4"));

        root.addView(buildHeader());
        root.addView(buildTerminalCard());
        root.addView(buildQuickRow());
        root.addView(buildInputRow());
        root.addView(buildBottomRow());
        return root;
    }

    private View buildHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12), dp(10), dp(12), dp(10));
        header.setBackground(roundedBg(Color.WHITE, Color.parseColor("#F3C2C2"), dp(18)));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hp.bottomMargin = dp(10);
        header.setLayoutParams(hp);

        TextView logo = new TextView(this);
        logo.setText("A");
        logo.setTextColor(Color.WHITE);
        logo.setTextSize(22);
        logo.setTypeface(Typeface.DEFAULT_BOLD);
        logo.setGravity(Gravity.CENTER);
        GradientDrawable logoBg = new GradientDrawable();
        logoBg.setShape(GradientDrawable.OVAL);
        logoBg.setColor(Color.parseColor("#6D28D9"));
        logoBg.setStroke(dp(2), RED);
        logo.setBackground(logoBg);
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(dp(48), dp(48));
        logoLp.rightMargin = dp(10);
        logo.setLayoutParams(logoLp);
        header.addView(logo);

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        titleBox.setLayoutParams(titleLp);

        TextView title = new TextView(this);
        title.setText("AYAT GLORY");
        title.setTextColor(RED_DARK);
        title.setTextSize(19);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        titleBox.addView(title);

        statusText = new TextView(this);
        statusText.setText("READY");
        statusText.setTextColor(GREEN);
        statusText.setTextSize(11);
        statusText.setTypeface(Typeface.DEFAULT_BOLD);
        titleBox.addView(statusText);
        header.addView(titleBox);

        Button join = textButton("JOIN \u2197", RED, Color.WHITE, RED);
        LinearLayout.LayoutParams joinLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(42));
        joinLp.rightMargin = dp(8);
        join.setLayoutParams(joinLp);
        join.setPadding(dp(16), 0, dp(16), 0);
        join.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(CHANNEL_URL));
            startActivity(i);
        });
        header.addView(join);

        Button minimize = textButton("\u2014", Color.WHITE, RED, RED);
        minimize.setLayoutParams(new LinearLayout.LayoutParams(dp(42), dp(42)));
        minimize.setTextSize(18);
        minimize.setOnClickListener(v -> moveTaskToBack(true));
        header.addView(minimize);

        return header;
    }

    private View buildTerminalCard() {
        terminalScroll = new ScrollView(this);
        terminalScroll.setFillViewport(true);
        terminalScroll.setBackground(roundedBg(Color.WHITE, Color.parseColor("#F3C2C2"), dp(18)));
        terminalScroll.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        lp.bottomMargin = dp(10);
        terminalScroll.setLayoutParams(lp);

        terminalText = new TextView(this);
        terminalText.setTextColor(DARK);
        terminalText.setTextSize(13);
        terminalText.setTypeface(Typeface.MONOSPACE);
        terminalText.setLineSpacing(0f, 1.15f);
        terminalScroll.addView(terminalText);
        return terminalScroll;
    }

    private View buildQuickRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowLp.bottomMargin = dp(8);
        row.setLayoutParams(rowLp);

        String[] labels = {"1", "2", "3", "BD", "IND"};
        for (int i = 0; i < labels.length; i++) {
            final String value = labels[i];
            Button b = textButton(value, Color.parseColor("#FFF1F2"), RED, Color.parseColor("#F3B3B3"));
            b.setTextSize(15);
            b.setTypeface(Typeface.DEFAULT_BOLD);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, dp(42), 1f);
            if (i > 0) lp.leftMargin = dp(8);
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> quickSend(value));
            row.addView(b);
        }
        return row;
    }

    private View buildInputRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(4), dp(6), dp(4));
        row.setBackground(roundedBg(Color.WHITE, Color.parseColor("#F3C2C2"), dp(28)));
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowLp.bottomMargin = dp(8);
        row.setLayoutParams(rowLp);

        TextView prefix = new TextView(this);
        prefix.setText("AYAT>");
        prefix.setTextColor(RED_DARK);
        prefix.setTextSize(15);
        prefix.setTypeface(Typeface.DEFAULT_BOLD);
        prefix.setPadding(0, 0, dp(8), 0);
        row.addView(prefix);

        inputBox = new EditText(this);
        inputBox.setHint("Enter Guild ID, choice or command...");
        inputBox.setTextColor(DARK);
        inputBox.setHintTextColor(GRAY);
        inputBox.setTextSize(14);
        inputBox.setSingleLine(true);
        inputBox.setBackground(null);
        inputBox.setImeOptions(EditorInfo.IME_ACTION_SEND);
        inputBox.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        inputBox.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_SEND || action == EditorInfo.IME_ACTION_DONE) {
                onSend();
                return true;
            }
            return false;
        });
        row.addView(inputBox);

        Button send = textButton("SEND", RED, Color.WHITE, RED);
        send.setPadding(dp(18), dp(10), dp(18), dp(10));
        send.setTypeface(Typeface.DEFAULT_BOLD);
        send.setOnClickListener(v -> onSend());
        row.addView(send);
        return row;
    }

    private View buildBottomRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);

        Button restart = textButton("RESTART", RED, Color.WHITE, RED);
        restart.setTypeface(Typeface.DEFAULT_BOLD);
        restart.setOnClickListener(v -> startEngine());
        addBottomButton(row, restart, true);

        Button clear = textButton("CLEAR", Color.WHITE, RED, RED);
        clear.setTypeface(Typeface.DEFAULT_BOLD);
        clear.setOnClickListener(v -> {
            terminalText.setText("");
            appendLine("[AYAT] Terminal cleared.", GREEN);
        });
        addBottomButton(row, clear, false);

        Button copy = textButton("COPY", Color.WHITE, RED, RED);
        copy.setTypeface(Typeface.DEFAULT_BOLD);
        copy.setOnClickListener(v -> {
            ClipboardManager clipboard =
                    (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(
                    ClipData.newPlainText("AYAT GLORY", terminalText.getText()));
            Toast.makeText(this, "Terminal log copy hoise", Toast.LENGTH_SHORT).show();
        });
        addBottomButton(row, copy, false);

        Button exit = textButton("EXIT", NAVY, Color.WHITE, NAVY);
        exit.setTypeface(Typeface.DEFAULT_BOLD);
        exit.setOnClickListener(v -> {
            engineStarted = false;
            refreshStatus();
            finishAffinity();
        });
        addBottomButton(row, exit, false);
        return row;
    }

    private void addBottomButton(LinearLayout row, Button b, boolean first) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, dp(48), 1f);
        if (!first) lp.leftMargin = dp(8);
        b.setLayoutParams(lp);
        row.addView(b);
    }

    private Button textButton(String text, int fill, int textColor, int stroke) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(textColor);
        b.setBackground(roundedBg(fill, stroke, dp(14)));
        b.setPadding(dp(6), dp(6), dp(6), dp(6));
        return b;
    }

    private GradientDrawable roundedBg(int fill, int stroke, int radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radiusPx);
        if (stroke != fill) d.setStroke(Math.max(1, dp(1)), stroke);
        return d;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    // ---------------------------------------------------------------- terminal log
    private void printInitialScreen() {
        appendLine("\u2554\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2557", RED);
        appendLine("\u2551   AYAT GLORY VIP ENGINE   \u2551", RED);
        appendLine("\u2551   Channel: t.me/ayat_vai2   \u2551", RED);
        appendLine("\u255a\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u255d", RED);
        appendLine("[AYAT] Syncing Glory package...", DARK);
        appendLine("[AYAT] Preparing Termux...", RED);
        appendLine("[AYAT] Ready. RESTART chap dile main.py chalbe.", GREEN);
        appendLine("", DARK);
        appendLine("\u2554\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2557", DARK);
        appendLine("\u2502  AYAT BR GLORY BOT \u00b7 SETUP  \u2502", RED);
        appendLine("\u251c\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u255d", DARK);
        appendLine("\u2502Select Your Country / Region: \u2502", DARK);
        appendLine("\u2502 [1] Bangladesh (BD)         \u2502", RED);
        appendLine("\u2502 [2] India (IND)             \u2502", DARK);
        appendLine("\u255a\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u255d", DARK);
        appendLine("AYAT> Choice (1/2) [1]:", RED);
    }

    private void appendLine(String line, int color) {
        if (terminalText == null) return;
        SpannableStringBuilder sb = new SpannableStringBuilder();
        int start = sb.length();
        sb.append(line).append("\n");
        sb.setSpan(new ForegroundColorSpan(color), start, start + line.length(),
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        terminalText.append(sb);
        if (terminalScroll != null) {
            terminalScroll.post(() -> terminalScroll.fullScroll(View.FOCUS_DOWN));
        }
    }

    // ---------------------------------------------------------------- actions
    private void quickSend(String value) {
        inputBox.setText(value);
        onSend();
    }

    private void onSend() {
        String text = inputBox.getText().toString().trim();
        if (text.isEmpty()) {
            inputBox.requestFocus();
            return;
        }
        appendLine("AYAT> " + text, RED);
        inputBox.setText("");

        if (!engineStarted) {
            appendLine("[AYAT] Age RESTART diye Termux-e main.py start korun.", RED);
            appendLine("[AYAT] Termux khulle okhanei input din (main.py unchanged).", DARK);
        } else {
            appendLine("[AYAT] Termux window khulche - okhane input din.", DARK);
            openTermux();
        }
    }

    private void refreshStatus() {
        if (statusText == null) return;
        if (engineStarted) {
            statusText.setText("\u25cf RUNNING \u00b7 BACKGROUND ACTIVE");
            statusText.setTextColor(GREEN);
        } else if (isTermuxInstalled()) {
            statusText.setText("\u25cf READY \u00b7 TAP RESTART");
            statusText.setTextColor(GREEN);
        } else {
            statusText.setText("\u25cf TERMUX NOT FOUND");
            statusText.setTextColor(RED);
        }
    }

    private boolean isTermuxInstalled() {
        try {
            getPackageManager().getPackageInfo(TERMUX_PACKAGE, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private void openTermux() {
        Intent launch = getPackageManager().getLaunchIntentForPackage(TERMUX_PACKAGE);
        if (launch != null) {
            startActivity(launch);
        } else {
            showTermuxMissingDialog();
        }
    }

    private void showTermuxMissingDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Termux dorkar")
                .setMessage("Age Termux (F-Droid theke) install korun, "
                        + "tarpor RESTART chap din.\n\n"
                        + "Termux-e ekbar chalun:\n"
                        + "mkdir -p ~/.termux\n"
                        + "echo \"allow-external-apps=true\" >> ~/.termux/termux.properties\n"
                        + "tarpor Termux restart korun.")
                .setPositiveButton("Download", (d, w) -> startActivity(
                        new Intent(Intent.ACTION_VIEW, Uri.parse(TERMUX_DOWNLOAD_URL))))
                .setNegativeButton("Close", null)
                .show();
    }

    private void startEngine() {
        if (!isTermuxInstalled()) {
            appendLine("[AYAT] Termux pawa jaini. Age Termux install korun.", RED);
            showTermuxMissingDialog();
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && checkSelfPermission(RUN_COMMAND_PERMISSION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{RUN_COMMAND_PERMISSION}, REQ_PERMISSION);
            return;
        }
        sendRunCommand();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                sendRunCommand();
            } else {
                appendLine("[AYAT] Permission lagbe. Termux-e allow-external-apps=true set korun.", RED);
                Toast.makeText(this,
                        "Permission lagbe. Termux-e allow-external-apps=true set kore abar try korun.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private void sendRunCommand() {
        appendLine("[AYAT] Syncing encrypted Glory package...", DARK);
        appendLine("[AYAT] Launching main.py...", RED);

        String script =
                "mkdir -p \"$HOME/.termux\"\n"
              + "grep -qx 'allow-external-apps=true' \"$HOME/.termux/termux.properties\" 2>/dev/null || echo 'allow-external-apps=true' >> \"$HOME/.termux/termux.properties\"\n"
              + "command -v git >/dev/null 2>&1 || pkg install -y git\n"
              + "command -v python >/dev/null 2>&1 || pkg install -y python\n"
              + "if [ ! -d \"$HOME/Anas-glory/.git\" ]; then git clone " + REPO_URL + " \"$HOME/Anas-glory\"; fi\n"
              + "cd \"$HOME/Anas-glory\" && git pull --ff-only || true\n"
              + "cd \"$HOME/Anas-glory/AYAT GLORY A\"\n"
              + "python -m pip install --upgrade pip\n"
              + "pip install -r requirements.txt\n"
              + "exec python main.py\n";

        Intent intent = new Intent();
        intent.setAction("com.termux.RUN_COMMAND");
        intent.setComponent(new ComponentName(TERMUX_PACKAGE, "com.termux.app.RunCommandService"));
        intent.putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash");
        intent.putExtra("com.termux.RUN_COMMAND_ARGUMENTS", new String[]{"-c", script});
        intent.putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home");
        intent.putExtra("com.termux.RUN_COMMAND_BACKGROUND", false);

        try {
            startService(intent);
            engineStarted = true;
            refreshStatus();
            appendLine("[AYAT] Vault unlocked successfully!", GREEN);
            Toast.makeText(this, "Termux-e AYAT GLORY chalche...", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(intent);
                } else {
                    startService(intent);
                }
                engineStarted = true;
                refreshStatus();
                Toast.makeText(this, "Termux khulche...", Toast.LENGTH_LONG).show();
            } catch (Exception e2) {
                new AlertDialog.Builder(this)
                        .setTitle("Start hoyni")
                        .setMessage("Termux-e allow-external-apps=true ache kina dekhen, "
                                + "tarpor Termux restart kore abar RESTART chap din.\n\n" + e2.getMessage())
                        .setPositiveButton("OK", null)
                        .show();
            }
        }
    }
}
