package com.NokiaOld.snake;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Account screen and a command interface for the game. No operating-system shell is exposed. */
final class SnakeTerminalView extends LinearLayout {
    interface Host {
        String command(String command);
        void closeTerminal();
        void checkUpdates();
        void accountChanged();
    }
    private static final int BG = 0xFF0B1023, PANEL = 0xFF171F39, EDGE = 0xFF303B5A;
    private static final int WHITE = 0xFFF1F5FF, MUTED = 0xFFA4B3D1, LIME = 0xFFB5F75C;
    private static final ExecutorService AUTH = Executors.newSingleThreadExecutor();
    private final Activity activity;
    private final SnakeAccounts accounts;
    private final Host host;
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean closed, busy;
    private EditText username, password, input;
    private TextView error, output;
    private ScrollView outputScroll;

    SnakeTerminalView(Activity activity, SnakeAccounts accounts, Host host) {
        super(activity);
        this.activity = activity; this.accounts = accounts; this.host = host;
        setOrientation(VERTICAL); setBackgroundColor(BG); setClickable(true);
        setFocusableInTouchMode(true);
        setPadding(dp(16), dp(12), dp(16), dp(12));
        if (Build.VERSION.SDK_INT >= 30) {
            setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets b = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(dp(16) + b.left, dp(12) + b.top, dp(16) + b.right, dp(12) + b.bottom);
                return insets;
            });
        }
        showScreen();
    }
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private TextView label(String text, int size, int color, boolean bold) {
        TextView t = new TextView(activity); t.setText(text); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }
    private TextView button(String text, Runnable action, boolean primary) {
        TextView t = label(text, 15, primary ? BG : WHITE, true);
        t.setGravity(Gravity.CENTER); t.setBackgroundColor(primary ? LIME : PANEL);
        t.setFocusable(true); t.setOnClickListener(v -> action.run());
        return t;
    }
    private void space(LinearLayout parent, int height) {
        parent.addView(new android.view.View(activity), 1, dp(height));
    }
    private EditText field(String hint, boolean secret) {
        EditText e = new EditText(activity);
        e.setSingleLine(true); e.setHint(hint); e.setTextColor(WHITE); e.setHintTextColor(MUTED);
        e.setInputType(InputType.TYPE_CLASS_TEXT | (secret ? InputType.TYPE_TEXT_VARIATION_PASSWORD
                : InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS));
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(secret ? 128 : 20)});
        e.setSaveEnabled(false); return e;
    }
    private void showScreen() {
        removeAllViews();
        LinearLayout header = new LinearLayout(activity);
        header.addView(button("Back", host::closeTerminal, false), dp(70), dp(44));
        TextView title = label("Snake Terminal", 22, WHITE, true);
        title.setGravity(Gravity.CENTER);
        header.addView(title, new LayoutParams(0, dp(44), 1));
        addView(header, -1, -2);
        space(this, 12);
        String current = accounts.current();
        if (SnakeAccounts.owner(current)) { showTerminal(); return; }
        ScrollView scroll = new ScrollView(activity);
        LinearLayout body = new LinearLayout(activity); body.setOrientation(VERTICAL);
        scroll.addView(body); addView(scroll, new LayoutParams(-1, 0, 1));
        if (!current.isEmpty()) {
            body.addView(label("Signed in as " + current, 19, WHITE, true));
            space(body, 8);
            body.addView(label("The terminal is available to the local owner account.", 15, MUTED, false));
            space(body, 12);
            body.addView(button("Sign out", () -> { accounts.logout(); host.accountChanged(); showScreen(); }, false), -1, dp(46));
            return;
        }
        body.addView(label("Sign in", 20, WHITE, true));
        space(body, 6);
        body.addView(label("Use a local account, or sign in as owner with the owner code.", 15, MUTED, false));
        space(body, 10);
        username = field("Username", false); body.addView(username, -1, -2);
        password = field("Password or owner code", true); body.addView(password, -1, -2);
        error = label("", 14, 0xFFFF8298, false); body.addView(error);
        space(body, 8);
        body.addView(button("Sign in", () -> authenticate(false), true), -1, dp(46));
        space(body, 8);
        body.addView(button("Create local account", () -> authenticate(true), false), -1, dp(46));
        password.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_DONE) { authenticate(false); return true; }
            return false;
        });
        password.setImeOptions(EditorInfo.IME_ACTION_DONE);
    }
    private void authenticate(boolean create) {
        if (busy || closed) return;
        String name = SnakeAccounts.normalize(username.getText().toString());
        if (!SnakeAccounts.validName(name)) { error.setText("Enter a username with 3–20 letters, numbers or underscores."); return; }
        char[] secret = new char[password.length()];
        TextUtils.getChars(password.getText(), 0, secret.length, secret, 0);
        password.setText("");
        busy = true; error.setText("Checking…");
        AUTH.execute(() -> {
            String result;
            try { result = create ? accounts.register(name, secret) : accounts.login(name, secret); }
            catch (RuntimeException e) { result = "Account storage is unavailable."; }
            finally { Arrays.fill(secret, '\0'); }
            final String message = result;
            main.post(() -> {
                if (closed) return;
                busy = false;
                if (message != null) { error.setText(message); return; }
                if (create) { error.setTextColor(LIME); error.setText("Account created. Enter your password to sign in."); }
                else { accounts.beginSession(name); host.accountChanged(); showScreen(); }
            });
        });
    }
    private void showTerminal() {
        LinearLayout row = new LinearLayout(activity);
        row.addView(label("Signed in as owner", 15, LIME, true), new LayoutParams(0, -2, 1));
        row.addView(button("Sign out", () -> { accounts.logout(); host.accountChanged(); showScreen(); }, false),
                dp(90), dp(36));
        addView(row, -1, -2);
        space(this, 8);
        outputScroll = new ScrollView(activity); outputScroll.setBackgroundColor(PANEL);
        output = label("Snake Terminal\nType help for available commands.\n", 14, WHITE, false);
        output.setTypeface(Typeface.MONOSPACE); output.setTextIsSelectable(true);
        output.setPadding(dp(10), dp(10), dp(10), dp(10));
        outputScroll.addView(output); addView(outputScroll, new LayoutParams(-1, 0, 1));
        space(this, 8);
        LinearLayout composer = new LinearLayout(activity);
        input = field("Enter command", false); input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(120)});
        composer.addView(input, new LayoutParams(0, -2, 1));
        composer.addView(button("Run", this::runCommand, true), dp(64), dp(44));
        addView(composer, -1, -2);
        input.setImeOptions(EditorInfo.IME_ACTION_GO);
        input.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_GO) { runCommand(); return true; }
            return false;
        });
        requestFocus();
    }
    private void runCommand() {
        if (!SnakeAccounts.owner(accounts.current())) { showScreen(); return; }
        String command = input.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
        input.setText("");
        if (command.isEmpty()) return;
        if (command.equals("logout")) { accounts.logout(); host.accountChanged(); showScreen(); return; }
        if (command.equals("exit")) { host.closeTerminal(); return; }
        if (command.equals("updates")) { host.checkUpdates(); return; }
        if (command.equals("clear")) { output.setText(""); return; }
        String response = command.equals("help")
                ? "help, status, score, version, memory, logs, debug on, debug off, clear, updates, logout, exit"
                : host.command(command);
        String text = output.getText() + "> " + command + "\n" + response + "\n";
        output.setText(text.length() > 12000 ? text.substring(text.length() - 10000) : text);
        outputScroll.post(() -> outputScroll.fullScroll(FOCUS_DOWN));
    }
    void close() {
        closed = true;
        if (password != null) password.setText("");
    }
}
