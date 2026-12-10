package com.ayat.glory.terminal;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * AYAT GLORY Terminal launcher.
 * This app does NOT change any Python file. It only sends a
 * com.termux.RUN_COMMAND intent to Termux, which then clones/updates
 * this same repo and runs:  AYAT GLORY A/main.py  (unchanged).
 */
public class MainActivity extends Activity {

    private static final String TERMUX_PACKAGE = "com.termux";
    private static final String RUN_COMMAND_PERMISSION = "com.termux.permission.RUN_COMMAND";
    private static final int REQ_PERMISSION = 1001;
    private static final String TERMUX_DOWNLOAD_URL = "https://f-droid.org/en/packages/com.termux/";
    private static final String REPO_URL = "https://github.com/sahatanas43000-stack/Anas-glory.git";

    private TextView statusText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(buildUi());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(24));
        root.setBackgroundColor(Color.parseColor("#0B1220"));

        TextView title = new TextView(this);
        title.setText("AYAT GLORY");
        title.setTextColor(Color.parseColor("#FFB020"));
        title.setTextSize(28);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Terminal App  •  Termux diye main.py chalbe");
        subtitle.setTextColor(Color.parseColor("#E5EAF3"));
        subtitle.setTextSize(14);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, dp(6), 0, dp(16));
        root.addView(subtitle);

        statusText = new TextView(this);
        statusText.setTextColor(Color.WHITE);
        statusText.setTextSize(14);
        statusText.setTypeface(Typeface.MONOSPACE);
        statusText.setPadding(dp(12), dp(12), dp(12), dp(12));
        statusText.setBackgroundColor(Color.parseColor("#16213A"));
        root.addView(statusText);

        Button runButton = createButton("Setup + Run  (Termux)");
        runButton.setOnClickListener(v -> runAyatGlory());
        root.addView(runButton);

        Button openButton = createButton("Termux Khulun");
        openButton.setOnClickListener(v -> openTermux());
        root.addView(openButton);

        Button downloadButton = createButton("Termux Download (F-Droid)");
        downloadButton.setOnClickListener(v -> openTermuxDownload());
        root.addView(downloadButton);

        TextView help = new TextView(this);
        help.setText(
                "Prothombar:\n"
              + "1) Termux install korun (F-Droid theke best).\n"
              + "2) Termux khule ekbar chalun:\n"
              + "   mkdir -p ~/.termux\n"
              + "   echo \"allow-external-apps=true\" >> ~/.termux/termux.properties\n"
              + "   tarpor Termux bondho kore abar khulun.\n"
              + "3) Ekhan theke \"Setup + Run\" chap din.\n"
              + "App ti Termux-e repo clone/update kore\n"
              + "\"AYAT GLORY A/main.py\" chalabe - ager motoi.\n\n"
              + "Note: Python file gulo change kora hoyni.");
        help.setTextColor(Color.parseColor("#C9D4E6"));
        help.setTextSize(13);
        help.setPadding(0, dp(16), 0, 0);
        root.addView(help);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        return scroll;
    }

    private Button createButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTextColor(Color.parseColor("#111827"));
        b.setBackgroundColor(Color.parseColor("#FFB020"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(10), 0, 0);
        b.setLayoutParams(lp);
        b.setPadding(dp(12), dp(12), dp(12), dp(12));
        return b;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private boolean isTermuxInstalled() {
        try {
            getPackageManager().getPackageInfo(TERMUX_PACKAGE, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private void refreshStatus() {
        if (statusText == null) return;
        if (isTermuxInstalled()) {
            statusText.setText("OK: Termux pawa geche\n" + REPO_URL);
            statusText.setTextColor(Color.parseColor("#7CFFB2"));
        } else {
            statusText.setText("Termux nei.\nNeeche theke download kore install korun.");
            statusText.setTextColor(Color.parseColor("#FFD166"));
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

    private void openTermuxDownload() {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(TERMUX_DOWNLOAD_URL));
        startActivity(i);
    }

    private void showTermuxMissingDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Termux dorkar")
                .setMessage("Age Termux install korun, tarpor \"Setup + Run\" chap din.")
                .setPositiveButton("Download", (d, w) -> openTermuxDownload())
                .setNegativeButton("Close", null)
                .show();
    }

    private void runAyatGlory() {
        if (!isTermuxInstalled()) {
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
                Toast.makeText(this,
                        "Permission lagbe. Termux-e allow-external-apps=true set kore abar try korun.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private void sendRunCommand() {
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
            Toast.makeText(this, "Termux-e AYAT GLORY chalche...", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(intent);
                } else {
                    startService(intent);
                }
                Toast.makeText(this, "Termux khulche...", Toast.LENGTH_LONG).show();
            } catch (Exception e2) {
                new AlertDialog.Builder(this)
                        .setTitle("Start hoyni")
                        .setMessage("Termux-e allow-external-apps=true ache kina dekhen, "
                                + "tarpor Termux restart kore abar try korun.\n\n" + e2.getMessage())
                        .setPositiveButton("OK", null)
                        .show();
            }
        }
    }
}
