package com.ayat.glory.terminal;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.content.SharedPreferences;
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


import com.chaquo.python.PyObject;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;

/**
 * AYAT GLORY - in-app terminal. Python (AYAT GLORY A/main.py) runs INSIDE
 * this APK via Chaquopy - no Termux window. main.py source is NOT changed.
 */
public class MainActivity extends Activity {

    private static final int RED = Color.parseColor("#D92323");
    private static final int RED_DARK = Color.parseColor("#B91C1C");
    private static final int GREEN = Color.parseColor("#1E8E3E");
    private static final int NAVY = Color.parseColor("#111827");
    private static final int DARK = Color.parseColor("#111827");
    private static final int GRAY = Color.parseColor("#6B7280");

    // ANSI terminal stream support.
    private static final int TERM_GREEN = Color.rgb(80, 220, 120), TERM_WHITE = Color.rgb(225, 231, 235);
    private static final int TERM_RED = Color.rgb(255, 95, 95), TERM_YELLOW = Color.rgb(255, 205, 90);
    private static final int TERM_BLUE = Color.rgb(100, 170, 255), TERM_CYAN = Color.rgb(80, 220, 220);
    private static final int TERM_MAGENTA = Color.rgb(220, 140, 255), TERM_MUTED = Color.rgb(145, 155, 165);
    private final StringBuilder pendingLine = new StringBuilder();
    private final java.util.ArrayList<Integer> pendingColors = new java.util.ArrayList<>();
    private int currentTermColor = TERM_WHITE;
    private boolean boldTermText = false;
    private String escapeCarry = "";

    private TextView terminalText;
    private TextView statusText;
    private EditText inputBox;
    private ScrollView terminalScroll;
    private boolean engineStarted = false;
    private PyObject bridge = null;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable poller = new Runnable() {
        @Override public void run() {
            if (bridge != null) {
                try {
                    String out = bridge.callAttr("drain_output").toString();
                    if (out != null && !out.isEmpty()) appendRaw(out);
                    boolean running = bridge.callAttr("is_running").toBoolean();
                    if (engineStarted && !running) { engineStarted = false; refreshStatus(); }
                } catch (Exception ignored) { }
            }
            ui.postDelayed(this, 120);
        }
    };

    private static final String PREFS_NAME = "anas_terminal_state";
    private static final String PREF_LOG = "terminal_log";
    private static final int MAX_SAVED_LOG_CHARS = 250000;

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        setContentView(buildUi());
        restoreTerminalLog();
        if (terminalText.length() == 0) printInitialScreen();
        attachPythonBridgeIfRunning();
        refreshStatus();
    }

    @Override protected void onResume() {
        super.onResume();
        attachPythonBridgeIfRunning();
        ui.removeCallbacks(poller);
        ui.post(poller);
    }

    @Override protected void onPause() {
        saveTerminalLog();
        ui.removeCallbacks(poller);
        super.onPause();
    }

    @Override protected void onDestroy() {
        saveTerminalLog();
        ui.removeCallbacks(poller);
        super.onDestroy();
    }

    private void attachPythonBridgeIfRunning() {
        try {
            if (Python.isStarted()) {
                bridge = Python.getInstance().getModule("bridge");
                engineStarted = bridge.callAttr("is_running").toBoolean();
            }
        } catch (Exception ignored) { engineStarted = false; }
    }

    private void restoreTerminalLog() {
        String saved = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getString(PREF_LOG, "");
        if (saved != null && !saved.isEmpty()) terminalText.setText(saved);
    }

    private void saveTerminalLog() {
        if (terminalText == null) return;
        CharSequence current = terminalText.getText();
        int start = Math.max(0, current.length() - MAX_SAVED_LOG_CHARS);
        String saved = current.subSequence(start, current.length()).toString();
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit().putString(PREF_LOG, saved).apply();
    }

    private void appendRaw(String text) {
        if (terminalText == null || text == null || text.isEmpty()) return;

        // Keep an incomplete ANSI escape sequence until the next poll delivers its remainder.
        String input = escapeCarry + text;
        escapeCarry = "";
        int i = 0;

        while (i < input.length()) {
            char ch = input.charAt(i);

            if (ch == 27) {
                if (i + 1 >= input.length()) {
                    escapeCarry = input.substring(i);
                    break;
                }
                if (input.charAt(i + 1) == '[') {
                    int end = i + 2;
                    while (end < input.length()
                            && !(input.charAt(end) >= '@' && input.charAt(end) <= '~')) {
                        end++;
                    }
                    if (end >= input.length()) {
                        escapeCarry = input.substring(i);
                        break;
                    }
                    handleTerminalEscape(input.substring(i + 2, end), input.charAt(end));
                    i = end + 1;
                    continue;
                }
                // Ignore unsupported one-character terminal escapes safely.
                i += 2;
                continue;
            }

            if (ch == '\r') {
                if (i + 1 < input.length() && input.charAt(i + 1) == '\n') {
                    flushPendingLine();
                    i += 2;
                } else {
                    pendingLine.setLength(0);
                    pendingColors.clear();
                    i++;
                }
                continue;
            }
            if (ch == '\n') {
                flushPendingLine();
                i++;
                continue;
            }
            if (ch == '\b') {
                if (pendingLine.length() > 0) {
                    pendingLine.setLength(pendingLine.length() - 1);
                    pendingColors.remove(pendingColors.size() - 1);
                }
                i++;
                continue;
            }
            if (ch == '\t' || ch >= 32) {
                pendingLine.append(ch);
                pendingColors.add(currentTermColor);
            }
            i++;
        }
    }

    private void handleTerminalEscape(String params, char command) {
        if (command == 'm') {
            String[] codes = params.isEmpty() ? new String[]{"0"} : params.split(";");
            for (String value : codes) {
                int code;
                try { code = value.isEmpty() ? 0 : Integer.parseInt(value); } catch (NumberFormatException ignored) { continue; }
                switch (code) {
                    case 0: currentTermColor = TERM_WHITE; boldTermText = false; break;
                    case 1: boldTermText = true; break;
                    case 22: boldTermText = false; break;
                    case 31: currentTermColor = TERM_RED; break;
                    case 32: currentTermColor = TERM_GREEN; break;
                    case 33: currentTermColor = TERM_YELLOW; break;
                    case 34: currentTermColor = TERM_BLUE; break;
                    case 35: currentTermColor = TERM_MAGENTA; break;
                    case 36: currentTermColor = TERM_CYAN; break;
                    case 37: currentTermColor = TERM_WHITE; break;
                    case 90: currentTermColor = TERM_MUTED; break;
                    case 91: currentTermColor = Color.rgb(255,120,120); break;
                    case 92: currentTermColor = Color.rgb(130,255,160); break;
                    case 93: currentTermColor = Color.rgb(255,225,130); break;
                    case 94: currentTermColor = Color.rgb(140,190,255); break;
                    case 95: currentTermColor = Color.rgb(235,165,255); break;
                    case 96: currentTermColor = Color.rgb(140,245,245); break;
                    case 97: currentTermColor = Color.WHITE; break;
                    case 39: currentTermColor = TERM_WHITE; break;
                }
            }
        } else if (command == 'K') { pendingLine.setLength(0); pendingColors.clear(); }
        else if (command == 'J' && ("2".equals(params) || "3".equals(params))) {
            terminalText.setText(""); pendingLine.setLength(0); pendingColors.clear();
        }
        // Consume cursor-control sequences so raw escape codes never pollute the log.
    }

    private void flushPendingLine() {
        SpannableStringBuilder line = new SpannableStringBuilder(pendingLine.toString());
        int start = 0;
        while (start < pendingColors.size()) {
            int color = pendingColors.get(start), end = start + 1;
            while (end < pendingColors.size() && pendingColors.get(end) == color) end++;
            line.setSpan(new ForegroundColorSpan(color), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            start = end;
        }
        if (boldTermText && line.length() > 0)
            line.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, line.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        appendStyledLine(line);
        pendingLine.setLength(0); pendingColors.clear();
    }

    private void appendStyledLine(CharSequence line) {
        boolean wasAtBottom = true;
        if (terminalScroll != null && terminalScroll.getChildCount() > 0) {
            View content = terminalScroll.getChildAt(0);
            int range = Math.max(0, content.getHeight() - terminalScroll.getHeight());
            wasAtBottom = terminalScroll.getScrollY() >= range - dp(32);
        }
        terminalText.append(line);
        terminalText.append("\n");
        saveTerminalLog();
        if (terminalScroll != null && wasAtBottom) terminalScroll.post(() -> terminalScroll.fullScroll(View.FOCUS_DOWN));
    }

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
        logo.setText("N");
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
        titleBox.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView title = new TextView(this);
        title.setText("ANAS GLORY");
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
        join.setOnClickListener(v -> startActivity(
                new Intent(Intent.ACTION_VIEW, Uri.parse(CHANNEL_URL))));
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
        terminalScroll.setVerticalScrollBarEnabled(true);
        terminalScroll.setSmoothScrollingEnabled(true);
        terminalScroll.setBackground(roundedBg(Color.parseColor("#080D12"), Color.parseColor("#263442"), dp(14)));
        terminalScroll.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        lp.bottomMargin = dp(10);
        terminalScroll.setLayoutParams(lp);
        terminalText = new TextView(this);
        terminalText.setTextColor(TERM_WHITE);
        terminalText.setTextSize(13);
        terminalText.setTypeface(Typeface.create("monospace", Typeface.NORMAL));
        terminalText.setTextIsSelectable(true);
        terminalText.setLineSpacing(dp(2), 1.08f);
        terminalText.setGravity(Gravity.TOP | Gravity.START);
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
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(42), 1f);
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
        prefix.setText("~ $");
        prefix.setTextColor(TERM_GREEN);
        prefix.setTextSize(15);
        prefix.setTypeface(Typeface.DEFAULT_BOLD);
        prefix.setPadding(0, 0, dp(8), 0);
        row.addView(prefix);

        inputBox = new EditText(this);
        inputBox.setHint("Enter Guild ID, choice or command...");
        inputBox.setTextColor(TERM_WHITE);
        inputBox.setHintTextColor(TERM_MUTED);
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
            appendLine("[ANAS] Terminal cleared.", GREEN);
        });
        addBottomButton(row, clear, false);

        Button copy = textButton("COPY", Color.WHITE, RED, RED);
        copy.setTypeface(Typeface.DEFAULT_BOLD);
        copy.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newPlainText("ANAS GLORY", terminalText.getText()));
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
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1f);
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

    private void printInitialScreen() {
        appendLine("\u2554\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2557", RED);
        appendLine("\u2551   ANAS GLORY ENGINE   \u2551", RED);
        appendLine("\u2551      \u2551", RED);
        appendLine("\u255a\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u255d", RED);
        appendLine("[AYAT] Python engine runs inside this app.", TERM_MUTED);
        appendLine("[AYAT] Press RESTART to start main.py.", TERM_GREEN);
        appendLine("", DARK);
    }

    private void appendLine(String line, int color) {
        if (terminalText == null) return;

        // Follow new output only when the user is already at the bottom.
        // If they have scrolled up to read older logs, keep their position.
        boolean wasAtBottom = true;
        if (terminalScroll != null && terminalScroll.getChildCount() > 0) {
            View content = terminalScroll.getChildAt(0);
            int scrollRange = Math.max(0, content.getHeight() - terminalScroll.getHeight());
            wasAtBottom = terminalScroll.getScrollY() >= scrollRange - dp(32);
        }

        SpannableStringBuilder sb = new SpannableStringBuilder();
        int start = sb.length();
        sb.append(line).append("\n");
        sb.setSpan(new ForegroundColorSpan(color), start, start + line.length(),
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        terminalText.append(sb);
        saveTerminalLog();

        if (terminalScroll != null && wasAtBottom) {
            terminalScroll.post(() -> terminalScroll.fullScroll(View.FOCUS_DOWN));
        }
    }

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
        appendLine("~ $ " + text, TERM_GREEN);
        inputBox.setText("");
        if (bridge == null || !engineStarted) {
            appendLine("[AYAT] Age RESTART chap din, tarpor input din.", RED);
            return;
        }
        try {
            bridge.callAttr("push_input", text);
        } catch (Exception e) {
            appendLine("[AYAT] Input pathate parini: " + e.getMessage(), RED);
        }
    }

    private void refreshStatus() {
        if (statusText == null) return;
        if (engineStarted) {
            statusText.setText("\u25cf RUNNING \u00b7 IN-APP PYTHON");
            statusText.setTextColor(GREEN);
        } else {
            statusText.setText("\u25cf READY \u00b7 TAP RESTART");
            statusText.setTextColor(GREEN);
        }
    }

    private void startEngine() {
        try {
            if (!Python.isStarted()) {
                Python.start(new AndroidPlatform(this));
            }
            if (bridge == null) {
                bridge = Python.getInstance().getModule("bridge");
            }
            String result = bridge.callAttr("start", getFilesDir().getAbsolutePath()).toString();
            engineStarted = true;
            refreshStatus();
            appendLine("[AYAT] main.py start hoise (" + result + ") - ekhanei output dekhabe.", GREEN);
            Toast.makeText(this, "ANAS GLORY app-er vitorei chalche", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            appendLine("[AYAT] Start hoyni: " + e.getMessage(), RED);
            Toast.makeText(this, "Start hoyni: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
