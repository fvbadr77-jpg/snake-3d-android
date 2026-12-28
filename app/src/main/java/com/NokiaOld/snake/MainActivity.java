package com.NokiaOld.snake;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.opengl.GLSurfaceView;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.text.util.Linkify;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public final class MainActivity extends Activity {
    private static final int BG = 0xFF0B1023, PANEL = 0xFF171F39, EDGE = 0xFF303B5A;
    private static final int WHITE = 0xFFF1F5FF, MUTED = 0xFFA4B3D1, LIME = 0xFFB5F75C;
    private final Game game = new Game();
    private final SnakeRenderer renderer = new SnakeRenderer();
    private final DebugLog log = new DebugLog();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private BoardView board;
    private TextView scoreText, bestText, statusText, action, playerText, instruction;
    private Icon restart;
    private SharedPreferences prefs;
    private int best;
    private boolean resumed;
    private IntroSequence intro;
    private FrameLayout layers;
    private LinearLayout gameRoot, milestoneLayer;
    private boolean milestoneSeen, milestonePreview, resumeAfterMilestone;
    private PhoneArt phoneArt;
    private PhoneGame phoneGame;
    private PhonePlayView phoneView;
    private LinearLayout phoneLayer;
    private TextView phoneStatus, phoneAction;
    private boolean phoneModern;
    private SnakeEntitlements aiAccess;
    private SnakeBilling aiBilling;
    private SnakeChatView chatView;
    private SnakeAccounts accounts;
    private SnakeTerminalView terminalView;
    private SnakeUpdates.Release pendingUpdate;
    private AlertDialog updateDialog;
    private boolean updateChecking, manualUpdateCheck;
    private static final long UPDATE_INTERVAL = 6L * 60 * 60 * 1000;
    private static final long UPDATE_SNOOZE = 24L * 60 * 60 * 1000;
    private final Runnable showPendingUpdate = new Runnable() {
        @Override public void run() {
            if (!resumed || pendingUpdate == null) return;
            if (!hasWindowFocus() || intro != null || game.phase == Game.RUNNING
                    || phoneLayer != null || milestoneLayer != null || chatView != null || terminalView != null
                    || aiDialog != null || bossDialog != null || updateDialog != null) {
                handler.postDelayed(this, 4000);
                return;
            }
            SnakeUpdates.Release release = pendingUpdate;
            pendingUpdate = null;
            prefs.edit().putString("updatePromptTag", release.tag)
                    .putLong("updatePromptTime", System.currentTimeMillis()).apply();
            updateDialog = new AlertDialog.Builder(MainActivity.this)
                    .setTitle("Snake update available")
                    .setMessage(release.tag + " is available on GitHub. Downloading and installing are optional. "
                            + "Android may need free storage to install the APK. Snake will not clear your files.")
                    .setNegativeButton("Later", null)
                    .setPositiveButton("View download", (d, which) -> {
                        try {
                            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(release.url())));
                        } catch (android.content.ActivityNotFoundException e) {
                            Toast.makeText(MainActivity.this, "No browser is available.", Toast.LENGTH_LONG).show();
                        }
                    }).create();
            updateDialog.setOnDismissListener(d -> updateDialog = null);
            updateDialog.show();
        }
    };
    private int previousSoftInputMode;
    private TextView aiTalk;
    private AlertDialog aiDialog;
    private TextView aiStatus, aiToggle;
    private final TextView[] aiBuy = new TextView[3];
    private static final String[] AI_NAMES = {"Snake Pro", "Snake Premium", "Snake ULTRA"};
    private static final String[] AI_TARGETS = {"20", "90", "129"};
    private boolean bossPromptSeen, phoneBossPromptSeen, bossPromptPhone;
    private AlertDialog bossDialog;

    private final Runnable phoneStep = new Runnable() {
        @Override public void run() {
            if (!resumed || phoneGame == null || phoneGame.phase != Game.RUNNING) return;
            int beforeScore = phoneGame.score;
            phoneGame.tick();
            if (!phoneBossPromptSeen && beforeScore < 10 && phoneGame.score >= 10
                    && phoneGame.phase == Game.RUNNING) {
                phoneBossPromptSeen = true;
                phoneGame.phase = Game.PAUSED;
                phoneView.invalidate();
                refreshPhone();
                showBossPrompt(true);
                return;
            }
            phoneView.invalidate();
            refreshPhone();
            schedulePhone();
        }
    };

    private final Runnable introStep = new Runnable() {
        @Override public void run() {
            if (!resumed || intro == null) return;
            Game.Snapshot before = intro.snapshot();
            boolean collected = intro.advance();
            renderer.show(before, intro.snapshot(), IntroSequence.STEP_MS);
            if (collected) {
                statusText.setText("Apple collected!");
                handler.postDelayed(finishIntro, 700);
            } else handler.postDelayed(this, IntroSequence.STEP_MS);
        }
    };
    private final Runnable finishIntro = this::endIntro;

    private final Runnable step = new Runnable() {
        @Override public void run() {
            if (!resumed || game.phase != Game.RUNNING) return;
            Game.Snapshot before = game.snapshot();
            if (aiAccess.aiEnabled()) game.turn(SnakeAi.choose(before, aiAccess.tier()));
            game.tick();
            Game.Snapshot after = game.snapshot();
            log.detail("Tick | head=" + Game.x(after.cells[0]) + "," + Game.z(after.cells[0])
                    + " | direction=" + after.direction + " | food=" + Game.x(after.food)
                    + "," + Game.z(after.food));
            if (after.score > before.score) log.event("Apple collected | score=" + after.score);
            if (after.phase == Game.OVER) log.event("Game over | score=" + after.score);
            if (after.phase == Game.WON) log.event("Board completed");
            if (game.score > best) {
                best = game.score;
                prefs.edit().putInt("best", best).apply();
            }
            if (!bossPromptSeen && before.score < 10 && after.score >= 10
                    && after.phase == Game.RUNNING) {
                bossPromptSeen = true;
                game.phase = Game.PAUSED;
                snap();
                refreshLabels();
                showBossPrompt(false);
                return;
            }
            if (!milestoneSeen && before.score < 60 && after.score >= 60
                    && after.phase == Game.RUNNING) {
                milestoneSeen = true;
                milestonePreview = false;
                resumeAfterMilestone = true;
                game.phase = Game.PAUSED;
                renderer.show(after, after, 0);
                refreshLabels();
                log.event("Score 60 scene opened");
                showMilestone();
                return;
            }
            renderer.show(before, after, game.phase == Game.RUNNING ? game.intervalMillis() : 0);
            refreshLabels();
            schedule();
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        prefs = getSharedPreferences("snake", MODE_PRIVATE);
        accounts = new SnakeAccounts(this);
        aiAccess = new SnakeEntitlements(this);
        aiBilling = new SnakeBilling(this, aiAccess);
        aiBilling.listen(message -> {
            if (aiDialog != null && aiDialog.isShowing()) refreshAiPanel(message);
        });
        best = prefs.getInt("best", 0);
        log.verbose = prefs.getBoolean("verbose", false);
        log.event("Session started");
        if (state != null) {
            game.restore(state.getIntArray("cells"), state.getInt("dir"), state.getInt("food", -1),
                    state.getInt("score"), state.getInt("phase"));
            game.boss.restore(state.getInt("bossCell", -1));
            bossPromptSeen = state.getBoolean("bossPromptSeen", game.score >= 10);
            milestoneSeen = state.getBoolean("milestoneSeen", game.score >= 60);
            milestonePreview = state.getBoolean("milestonePreview", false);
            resumeAfterMilestone = state.getBoolean("resumeAfterMilestone", false);
        }
        buildUi();
        if (state == null) beginIntro();
        else snap();
        refreshLabels();
        if (state != null && state.getBoolean("milestoneShowing", false)) {
            showMilestone();
            if (state.getBoolean("phoneShowing", false)) openPhone(state.getBoolean("phoneModern"), state);
        } else if (state != null && state.getBoolean("phoneShowing", false)) {
            openPhone(state.getBoolean("phoneModern"), state);
        }
        if (state != null && state.getBoolean("chatShowing", false) && aiAccess.tier() > 0) openChat();
        if (state != null && state.getBoolean("terminalShowing", false) && chatView == null) openTerminal();
        if (state != null && state.getBoolean("bossDialogShowing", false)) {
            showBossPrompt(state.getBoolean("bossPromptPhone", false));
        }
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    private TextView text(String value, float size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setIncludeFontPadding(false);
        if (bold) v.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        return v;
    }
    private GradientDrawable shape(int fill, float radius, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }
    private void clickable(View v, int fill, float radius, int stroke) {
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF),
                shape(fill, radius, stroke), null));
    }
    private void gap(LinearLayout l, int amount, boolean horizontal) {
        l.addView(new View(this), new LinearLayout.LayoutParams(horizontal ? dp(amount) : 1,
                horizontal ? 1 : dp(amount)));
    }

    private void buildUi() {
        LinearLayout root = column();
        root.setBackgroundColor(BG);
        root.setPadding(dp(16), dp(10), dp(16), dp(12));
        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets b = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout());
                v.setPadding(dp(16) + b.left, dp(10) + b.top, dp(16) + b.right, dp(12) + b.bottom);
                return insets;
            });
        }
        layers = new FrameLayout(this);
        gameRoot = root;
        layers.addView(root, new FrameLayout.LayoutParams(-1, -1));
        setContentView(layers);
        LinearLayout header = row();
        LinearLayout brand = column();
        TextView eyebrow = text("NEON ARCADE", 11, LIME, true);
        eyebrow.setLetterSpacing(0.19f);
        brand.addView(eyebrow);
        brand.addView(text("Snake", 34, WHITE, true));
        playerText = text("", 12, MUTED, false);
        playerText.setSingleLine(true);
        playerText.setEllipsize(TextUtils.TruncateAt.END);
        brand.addView(playerText);
        header.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        TextView profileButton = headerButton("Profile");
        profileButton.setOnClickListener(v -> openProfile());
        header.addView(profileButton, dp(62), dp(42));
        gap(header, 5, true);
        TextView consoleButton = headerButton("Console");
        consoleButton.setOnClickListener(v -> openConsole());
        header.addView(consoleButton, dp(68), dp(42));
        gap(header, 5, true);
        restart = new Icon(this, Icon.RESET, "Restart game");
        clickable(restart, PANEL, 18, EDGE);
        restart.setOnClickListener(v -> {
            if (intro != null) endIntro();
            game.reset();
            milestoneSeen = false;
            bossPromptSeen = false;
            handler.removeCallbacks(step);
            log.event("Game reset");
            snap();
            refreshLabels();
        });
        header.addView(restart, dp(48), dp(48));
        root.addView(header, -1, -2);
        gap(root, 12, false);

        boolean landscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout stats = row();
        LinearLayout scoreCard = statCard("SCORE", false);
        LinearLayout bestCard = statCard("BEST", true);
        stats.addView(scoreCard, new LinearLayout.LayoutParams(0, -2, 1));
        gap(stats, 10, true);
        stats.addView(bestCard, new LinearLayout.LayoutParams(0, -2, 1));
        board = new BoardView(this);
        board.setRenderer(renderer);
        board.setContentDescription("3D Snake board. Swipe to steer.");

        LinearLayout controls = makeControls();
        if (landscape) {
            LinearLayout body = row();
            body.addView(board, new LinearLayout.LayoutParams(0, -1, 1));
            gap(body, 12, true);
            LinearLayout side = column();
            side.setGravity(Gravity.CENTER_VERTICAL);
            side.addView(stats, -1, -2);
            gap(side, 8, false);
            side.addView(controls, -1, -2);
            body.addView(side, dp(244), -1);
            root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        } else {
            root.addView(stats, -1, -2);
            root.addView(board, new LinearLayout.LayoutParams(-1, 0, 1));
            root.addView(controls, -1, -2);
        }
    }

    private LinearLayout statCard(String label, boolean isBest) {
        LinearLayout card = column();
        card.setPadding(dp(14), dp(9), dp(12), dp(9));
        card.setBackground(shape(PANEL, 16, EDGE));
        TextView caption = text(label, 10, isBest ? 0xFFBDA3FF : LIME, true);
        caption.setLetterSpacing(0.14f);
        card.addView(caption);
        TextView number = text("0", 23, WHITE, true);
        card.addView(number);
        if (isBest) bestText = number; else scoreText = number;
        return card;
    }

    private LinearLayout makeControls() {
        LinearLayout panel = row();
        panel.setPadding(dp(2), dp(4), 0, 0);
        LinearLayout info = column();
        info.setGravity(Gravity.CENTER_VERTICAL);
        statusText = text("Ready to play", 17, WHITE, true);
        info.addView(statusText);
        gap(info, 5, false);
        instruction = text("Swipe or use the arrows to steer.", 13, MUTED, false);
        info.addView(instruction);
        gap(info, 10, false);
        action = text("Play game", 15, BG, true);
        action.setGravity(Gravity.CENTER);
        clickable(action, LIME, 14, 0);
        action.setOnClickListener(v -> {
            if (intro != null) { endIntro(); return; }
            handler.removeCallbacks(step);
            if (game.phase == Game.OVER || game.phase == Game.WON) {
                milestoneSeen = false;
                bossPromptSeen = false;
            }
            game.toggle();
            log.event(game.phase == Game.RUNNING ? "Game started or resumed" : "Game paused");
            snap();
            refreshLabels();
            schedule();
        });
        info.addView(action, -1, dp(44));
        gap(info, 5, false);
        TextView phoneGames = headerButton("Phone games");
        phoneGames.setOnClickListener(v -> choosePhoneGame());
        info.addView(phoneGames, -1, dp(36));
        gap(info, 5, false);
        TextView aiButton = headerButton("Snake Ai");
        aiButton.setOnClickListener(v -> openSnakeAi());
        info.addView(aiButton, -1, dp(36));
        gap(info, 5, false);
        TextView talk = headerButton("Talk to Snake Ai");
        talk.setOnClickListener(v -> {
            if (aiAccess.tier() > 0) openChat();
            else {
                Toast.makeText(this, "Unlock a Snake Ai plan to chat.", Toast.LENGTH_SHORT).show();
                openSnakeAi();
            }
        });
        info.addView(talk, -1, dp(36));
        gap(info, 5, false);
        TextView terminal = headerButton("Login / Terminal");
        terminal.setOnClickListener(v -> openTerminal());
        info.addView(terminal, -1, dp(36));
        panel.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
        gap(panel, 12, true);
        LinearLayout pad = column();
        pad.setGravity(Gravity.CENTER);
        addPadRow(pad, -1, Game.UP, -1);
        gap(pad, 3, false);
        addPadRow(pad, Game.LEFT, -1, Game.RIGHT);
        gap(pad, 3, false);
        addPadRow(pad, -1, Game.DOWN, -1);
        panel.addView(pad, -2, -2);
        return panel;
    }

    private void addPadRow(LinearLayout pad, int a, int b, int c) {
        LinearLayout line = row();
        int[] dirs = {a, b, c};
        for (int i = 0; i < 3; i++) {
            if (i > 0) gap(line, 3, true);
            int dir = dirs[i];
            View key;
            if (dir < 0) key = new View(this);
            else {
                String name = new String[]{"Up", "Right", "Down", "Left"}[dir];
                key = new Icon(this, dir, "Steer " + name.toLowerCase(java.util.Locale.ROOT));
                clickable(key, PANEL, 12, EDGE);
                key.setOnClickListener(v -> steer(dir));
            }
            line.addView(key, dp(42), dp(42));
        }
        pad.addView(line, -2, -2);
    }

    private void refreshLabels() {
        String account = accounts.current();
        playerText.setText(account.isEmpty()
                ? prefs.getString("name", "Guest") + " · @" + prefs.getString("username", "guest")
                : "Signed in · @" + account);
        scoreText.setText(String.valueOf(game.score));
        bestText.setText(String.valueOf(best));
        if (intro != null) {
            statusText.setText("Opening intro");
            instruction.setText("Watch the snake collect an apple.");
            action.setText("Skip intro");
            return;
        }
        instruction.setText("Swipe or use the arrows to steer.");
        switch (game.phase) {
            case Game.RUNNING: statusText.setText(aiAccess.aiEnabled() ? "Snake Ai · " + AI_NAMES[aiAccess.tier() - 1]
                    : game.boss.active() ? "Hard · Boss mode" : "Playing"); action.setText("Pause"); break;
            case Game.PAUSED: statusText.setText("Paused"); action.setText("Resume"); break;
            case Game.OVER: statusText.setText("Game over"); action.setText("Play again"); break;
            case Game.WON: statusText.setText("You won!"); action.setText("Play again"); break;
            default: statusText.setText("Ready to play"); action.setText("Play game");
        }
    }
    private void snap() {
        Game.Snapshot s = game.snapshot();
        renderer.show(s, s, 0);
    }
    private void showBossPrompt(boolean phone) {
        if (bossDialog != null && bossDialog.isShowing()) return;
        bossPromptPhone = phone;
        LinearLayout content = column();
        content.setPadding(dp(20), dp(20), dp(20), dp(18));
        TextView caption = text("SCORE 10 · SNAKE BOSS", 12, 0xFFFF6680, true);
        content.addView(caption);
        gap(content, 10, false);
        TextView message = text("WHAT THE FUCK YOU THINK YOUR FUCKING DOING?", 23, WHITE, true);
        content.addView(message);
        gap(content, 18, false);
        TextView sorry = text("Yes Im sorry", 16, BG, true);
        sorry.setGravity(Gravity.CENTER);
        clickable(sorry, LIME, 14, 0);
        content.addView(sorry, -1, dp(48));
        gap(content, 8, false);
        TextView defy = text("FUCK YOU IDGAF GET A JOB YOU MOTHERFUCKER", 15, WHITE, true);
        defy.setGravity(Gravity.CENTER);
        defy.setPadding(dp(8), dp(8), dp(8), dp(8));
        clickable(defy, 0xFF9D2945, 14, 0);
        content.addView(defy, -1, -2);
        bossDialog = new AlertDialog.Builder(this).setView(content).setCancelable(false).create();
        sorry.setOnClickListener(v -> finishBossPrompt(false));
        defy.setOnClickListener(v -> finishBossPrompt(true));
        bossDialog.show();
    }
    private void finishBossPrompt(boolean hard) {
        if (bossDialog != null) bossDialog.dismiss();
        bossDialog = null;
        if (bossPromptPhone && phoneGame != null) {
            if (hard) phoneGame.enableBoss();
            phoneGame.phase = resumed ? Game.RUNNING : Game.PAUSED;
            phoneView.invalidate();
            refreshPhone();
            schedulePhone();
        } else {
            if (hard) game.enableBoss();
            game.phase = resumed ? Game.RUNNING : Game.PAUSED;
            snap();
            refreshLabels();
            schedule();
        }
        log.event(hard ? "Boss mode started" : "Boss challenge dismissed");
    }
    private void showMilestone() {
        if (milestoneLayer != null) return;
        milestoneLayer = column();
        milestoneLayer.setBackgroundColor(BG);
        milestoneLayer.setClickable(true);
        milestoneLayer.setFocusableInTouchMode(true);
        milestoneLayer.setPadding(dp(16), dp(18), dp(16), dp(18));
        if (Build.VERSION.SDK_INT >= 30) {
            milestoneLayer.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets b = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout());
                v.setPadding(dp(16) + b.left, dp(18) + b.top, dp(16) + b.right, dp(18) + b.bottom);
                return insets;
            });
        }
        TextView score = text(milestonePreview ? "SCORE 60 · PREVIEW" : "SCORE 60", 12, LIME, true);
        score.setLetterSpacing(0.18f);
        score.setGravity(Gravity.CENTER);
        milestoneLayer.addView(score, -1, -2);
        gap(milestoneLayer, 10, false);
        TextView title = text("Did you know what’s missing?", 29, WHITE, true);
        title.setGravity(Gravity.CENTER);
        milestoneLayer.addView(title, -1, -2);
        if (phoneArt == null) phoneArt = new PhoneArt(this);
        MilestoneArtView art = new MilestoneArtView(this, phoneArt);
        milestoneLayer.addView(art, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout choices = row();
        TextView classic = headerButton("Play classic");
        classic.setOnClickListener(v -> openPhone(false, null));
        choices.addView(classic, new LinearLayout.LayoutParams(0, dp(44), 1));
        gap(choices, 8, true);
        TextView color = headerButton("Play color");
        color.setOnClickListener(v -> openPhone(true, null));
        choices.addView(color, new LinearLayout.LayoutParams(0, dp(44), 1));
        milestoneLayer.addView(choices, -1, -2);
        TextView credits = text("Image credits & videos", 12, MUTED, false);
        credits.setGravity(Gravity.CENTER);
        credits.setOnClickListener(v -> openCredits());
        milestoneLayer.addView(credits, -1, dp(36));
        TextView next = text("Continue game", 16, BG, true);
        next.setGravity(Gravity.CENTER);
        clickable(next, LIME, 16, 0);
        next.setOnClickListener(v -> closeMilestone());
        milestoneLayer.addView(next, -1, dp(52));
        gameRoot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        board.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
        layers.addView(milestoneLayer, new FrameLayout.LayoutParams(-1, -1));
        milestoneLayer.requestApplyInsets();
        milestoneLayer.requestFocus();
        title.announceForAccessibility("Score 60. Did you know what’s missing?");
    }
    private void closeMilestone() {
        if (milestoneLayer == null) return;
        layers.removeView(milestoneLayer);
        milestoneLayer = null;
        gameRoot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        board.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        if (resumeAfterMilestone && game.phase == Game.PAUSED) game.phase = Game.RUNNING;
        milestonePreview = false;
        resumeAfterMilestone = false;
        log.event("Score 60 scene closed");
        snap();
        refreshLabels();
        schedule();
    }
    private void openCredits() {
        TextView credit = text("Classic 3310 photograph by J-P Kärnä, edited by Ausis. "
                + "CC BY-SA 3.0. Resized for display with a game overlay.\n"
                + "https://commons.wikimedia.org/wiki/File:Nokia_3310.png\n"
                + "https://creativecommons.org/licenses/by-sa/3.0/\n\n"
                + "Color 3310 photograph by bijutoha. CC0 1.0. Resized and displayed with a game overlay.\n"
                + "https://commons.wikimedia.org/wiki/File:Nokia_3310_2017.png\n"
                + "https://creativecommons.org/publicdomain/zero/1.0/\n\n"
                + "Original 3310 Snake II handheld footage\n"
                + "https://www.youtube.com/watch?v=WIQxLnCLzHM", 14, WHITE, false);
        credit.setPadding(dp(20), dp(16), dp(20), dp(16));
        Linkify.addLinks(credit, Linkify.WEB_URLS);
        credit.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        ScrollView scroll = new ScrollView(this);
        scroll.addView(credit);
        new AlertDialog.Builder(this).setTitle("Image credits & videos").setView(scroll)
                .setPositiveButton("Done", null)
                .setNeutralButton("Watch color gameplay", (d, which) -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW,
                                Uri.parse("https://www.youtube.com/watch?v=7hEZYA0FVso")));
                    } catch (android.content.ActivityNotFoundException e) {
                        Toast.makeText(this, "No app available to open the video", Toast.LENGTH_SHORT).show();
                    }
                }).show();
    }
    private void openPhone(boolean modern, Bundle saved) {
        if (phoneLayer != null) return;
        if (phoneArt == null) phoneArt = new PhoneArt(this);
        phoneModern = modern;
        phoneGame = new PhoneGame();
        phoneBossPromptSeen = false;
        if (saved != null) {
            phoneGame.restore(saved.getIntArray("phoneCells"), saved.getInt("phoneDir"),
                    saved.getInt("phoneFood", -1), saved.getInt("phoneScore"), saved.getInt("phonePhase"));
            phoneGame.boss.restore(saved.getInt("phoneBossCell", -1));
            phoneBossPromptSeen = saved.getBoolean("phoneBossPromptSeen", phoneGame.score >= 10);
        }
        if (milestoneLayer != null) milestoneLayer.setVisibility(View.GONE);
        else {
            gameRoot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            board.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
        }
        phoneLayer = column();
        phoneLayer.setBackgroundColor(BG);
        phoneLayer.setClickable(true);
        phoneLayer.setPadding(dp(16), dp(12), dp(16), dp(12));
        if (Build.VERSION.SDK_INT >= 30) {
            phoneLayer.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets b = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout());
                v.setPadding(dp(16) + b.left, dp(12) + b.top, dp(16) + b.right, dp(12) + b.bottom);
                return insets;
            });
        }
        LinearLayout header = row();
        TextView title = text(modern ? "Color Snake" : "Classic Snake", 24, WHITE, true);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView back = headerButton("Back");
        back.setOnClickListener(v -> closePhone());
        header.addView(back, dp(62), dp(42));
        phoneLayer.addView(header, -1, -2);
        phoneStatus = text("", 14, LIME, true);
        phoneLayer.addView(phoneStatus);
        phoneLayer.addView(text("Swipe or tap 2 / 4 / 6 / 8 to steer.", 12, MUTED, false));
        phoneView = new PhonePlayView(this, phoneArt, phoneGame, modern, this::steer);
        phoneLayer.addView(phoneView, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout controls = row();
        LinearLayout actions = column();
        phoneAction = headerButton("Pause");
        clickable(phoneAction, LIME, 14, 0);
        phoneAction.setTextColor(BG);
        phoneAction.setOnClickListener(v -> {
            if (phoneGame.phase == Game.OVER || phoneGame.phase == Game.WON) phoneBossPromptSeen = false;
            phoneGame.toggle(); phoneView.invalidate(); refreshPhone(); schedulePhone();
        });
        actions.addView(phoneAction, -1, dp(44));
        gap(actions, 6, false);
        TextView reset = headerButton("Restart");
        reset.setOnClickListener(v -> {
            phoneBossPromptSeen = false; phoneGame.reset(); phoneGame.toggle(); phoneView.invalidate(); refreshPhone(); schedulePhone();
        });
        actions.addView(reset, -1, dp(42));
        controls.addView(actions, new LinearLayout.LayoutParams(0, -2, 1));
        gap(controls, 12, true);
        LinearLayout pad = column();
        addPadRow(pad, -1, Game.UP, -1); gap(pad, 3, false);
        addPadRow(pad, Game.LEFT, -1, Game.RIGHT); gap(pad, 3, false);
        addPadRow(pad, -1, Game.DOWN, -1);
        controls.addView(pad, -2, -2);
        phoneLayer.addView(controls, -1, -2);
        layers.addView(phoneLayer, new FrameLayout.LayoutParams(-1, -1));
        phoneLayer.requestApplyInsets();
        refreshPhone();
        schedulePhone();
    }
    private void refreshPhone() {
        if (phoneGame == null) return;
        String state = phoneGame.phase == Game.RUNNING ? (phoneGame.boss.active() ? "Hard · Boss mode" : "Playing")
                : phoneGame.phase == Game.PAUSED ? "Paused"
                : phoneGame.phase == Game.READY ? "Ready" : phoneGame.phase == Game.WON ? "You won" : "Game over";
        phoneStatus.setText(state + " · Score " + phoneGame.score);
        phoneAction.setText(phoneGame.phase == Game.RUNNING ? "Pause"
                : phoneGame.phase == Game.PAUSED ? "Resume" : phoneGame.phase == Game.READY ? "Start" : "Play again");
    }
    private void schedulePhone() {
        handler.removeCallbacks(phoneStep);
        if (resumed && phoneGame != null && phoneGame.phase == Game.RUNNING)
            handler.postDelayed(phoneStep, phoneGame.interval());
    }
    private void closePhone() {
        if (phoneLayer == null) return;
        handler.removeCallbacks(phoneStep);
        layers.removeView(phoneLayer);
        phoneLayer = null; phoneGame = null; phoneView = null;
        if (milestoneLayer != null) milestoneLayer.setVisibility(View.VISIBLE);
        else {
            gameRoot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            board.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        }
    }
    private void choosePhoneGame() {
        pauseForDialog();
        new AlertDialog.Builder(this).setTitle("Phone games")
                .setItems(new String[]{"Classic 3310", "Color 3310"}, (dialog, which) -> openPhone(which == 1, null))
                .setNegativeButton("Cancel", null)
                .setNeutralButton("Credits & videos", (dialog, which) -> openCredits()).show();
    }
    @Override public void onBackPressed() {
        if (terminalView != null) closeTerminal();
        else if (chatView != null) closeChat();
        else if (phoneLayer != null) closePhone();
        else if (milestoneLayer != null) closeMilestone();
        else super.onBackPressed();
    }
    private void pauseForDialog() {
        if (intro != null) endIntro();
        if (game.phase == Game.RUNNING) {
            game.phase = Game.PAUSED;
            handler.removeCallbacks(step);
            snap();
            refreshLabels();
            log.event("Game paused for dialog");
        }
    }
    private void openSnakeAi() {
        pauseForDialog();
        aiAccess.claimDaily();
        ScrollView scroll = new ScrollView(this);
        LinearLayout panel = column();
        panel.setPadding(dp(20), dp(10), dp(20), dp(16));
        scroll.addView(panel);
        panel.addView(text("Choose a lifetime plan or enter an unlock code. Snake Ai plays the 3D board.", 14, MUTED, false));
        gap(panel, 12, false);
        EditText code = new EditText(this);
        code.setSingleLine(true);
        code.setHint("Unlock code");
        code.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        panel.addView(code);
        TextView redeem = headerButton("Redeem code");
        redeem.setOnClickListener(v -> {
            int tier = SnakeEntitlements.codeTier(code.getText().toString());
            if (tier == 0) { code.setError("Code not recognized"); return; }
            aiAccess.redeem(tier);
            code.setText("");
            refreshAiPanel(AI_NAMES[tier - 1] + " unlocked.");
        });
        panel.addView(redeem, -1, dp(44));
        gap(panel, 12, false);
        for (int i = 0; i < 3; i++) {
            final int tier = i + 1;
            panel.addView(text(AI_NAMES[i] + " · target " + AI_TARGETS[i] + " SAR/USD", 16, WHITE, true));
            String description = i == 0 ? "Shortest-path planner"
                    : i == 1 ? "Path planner with tail and space checks"
                    : "Cycle-aware planner · 79 coins per UTC day";
            panel.addView(text(description, 13, MUTED, false));
            aiBuy[i] = headerButton("Buy with Google Play");
            aiBuy[i].setOnClickListener(v -> aiBilling.buy(tier));
            panel.addView(aiBuy[i], -1, dp(44));
            gap(panel, 10, false);
        }
        aiStatus = text("", 13, LIME, false);
        panel.addView(aiStatus);
        TextView restore = headerButton("Restore Play purchases");
        restore.setOnClickListener(v -> aiBilling.restore());
        panel.addView(restore, -1, dp(44));
        gap(panel, 8, false);
        aiToggle = headerButton("Enable Snake Ai");
        aiToggle.setOnClickListener(v -> {
            if (aiAccess.tier() == 0) return;
            aiAccess.setAiEnabled(!aiAccess.aiEnabled());
            refreshAiPanel(aiAccess.aiEnabled() ? "Snake Ai enabled." : "Snake Ai disabled.");
            refreshLabels();
        });
        panel.addView(aiToggle, -1, dp(46));
        gap(panel, 8, false);
        aiTalk = headerButton("Talk to Snake Ai");
        aiTalk.setOnClickListener(v -> {
            if (aiAccess.tier() > 0) { if (aiDialog != null) aiDialog.dismiss(); openChat(); }
        });
        panel.addView(aiTalk, -1, dp(46));
        aiDialog = new AlertDialog.Builder(this).setTitle("Snake Ai").setView(scroll)
                .setPositiveButton("Close", null).create();
        aiDialog.setOnDismissListener(d -> { aiDialog = null; aiStatus = null; aiToggle = null; aiTalk = null; });
        aiDialog.show();
        refreshAiPanel("");
        aiBilling.connect();
    }
    private void refreshAiPanel(String message) {
        if (aiStatus == null) return;
        int tier = aiAccess.tier();
        String status = (tier == 0 ? "No plan unlocked" : AI_NAMES[tier - 1] + " owned")
                + " · Coins " + aiAccess.coins();
        status += "\nCheckout uses Google Play when products are available.";
        if (message != null && !message.isEmpty()) status += "\n" + message;
        aiStatus.setText(status);
        aiToggle.setText(aiAccess.aiEnabled() ? "Disable Snake Ai" : "Enable Snake Ai");
        aiToggle.setEnabled(tier > 0);
        if (aiTalk != null) aiTalk.setEnabled(tier > 0);
        for (int i = 0; i < 3; i++) if (aiBuy[i] != null) {
            String price = aiBilling.price(i + 1);
            aiBuy[i].setText(tier >= i + 1 ? "Owned" : price == null ? "Buy with Google Play" : "Buy · " + price);
            aiBuy[i].setEnabled(tier < i + 1 && price != null);
        }
    }
    private void openTerminal() {
        if (terminalView != null || chatView != null) return;
        pauseForDialog();
        previousSoftInputMode = getWindow().getAttributes().softInputMode;
        getWindow().setSoftInputMode((previousSoftInputMode & ~android.view.WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST)
                | android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        gameRoot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        board.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
        terminalView = new SnakeTerminalView(this, accounts, new SnakeTerminalView.Host() {
            @Override public String command(String command) { return terminalCommand(command); }
            @Override public void closeTerminal() { MainActivity.this.closeTerminal(); }
            @Override public void checkUpdates() {
                closeTerminal();
                checkForUpdates(true);
            }
            @Override public void accountChanged() {
                log.event("Local account session changed");
                refreshLabels();
            }
        });
        layers.addView(terminalView, new FrameLayout.LayoutParams(-1, -1));
        terminalView.requestApplyInsets();
    }
    private String terminalCommand(String command) {
        if (!SnakeAccounts.owner(accounts.current())) return "Owner sign-in required.";
        switch (command) {
            case "status":
                String[] phases = {"Ready", "Playing", "Paused", "Game over", "Won"};
                return "Game " + (game.phase >= 0 && game.phase < phases.length ? phases[game.phase] : "Unknown")
                        + " | Snake Ai " + (aiAccess.aiEnabled() ? "on" : "off")
                        + " | Boss " + (game.boss.active() ? "on" : "off");
            case "score": return "Score " + game.score + " | Best " + best;
            case "version": return "Snake " + BuildConfig.VERSION_NAME + " (build " + BuildConfig.VERSION_CODE + ")";
            case "memory":
                android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
                if (am == null) return "Memory information unavailable.";
                android.app.ActivityManager.MemoryInfo info = new android.app.ActivityManager.MemoryInfo();
                am.getMemoryInfo(info);
                return "Available " + info.availMem / (1024 * 1024) + " MiB | Total "
                        + info.totalMem / (1024 * 1024) + " MiB";
            case "logs": return log.contents();
            case "debug on":
            case "debug off":
                log.verbose = command.equals("debug on");
                prefs.edit().putBoolean("verbose", log.verbose).apply();
                log.event(log.verbose ? "Debug logging enabled" : "Debug logging disabled");
                return log.verbose ? "Debug logging on." : "Debug logging off.";
            default: return "Unknown command. Type help.";
        }
    }
    private void closeTerminal() {
        if (terminalView == null) return;
        android.view.inputmethod.InputMethodManager ime = (android.view.inputmethod.InputMethodManager)
                getSystemService(INPUT_METHOD_SERVICE);
        if (ime != null) ime.hideSoftInputFromWindow(terminalView.getWindowToken(), 0);
        terminalView.close();
        layers.removeView(terminalView);
        terminalView = null;
        getWindow().setSoftInputMode(previousSoftInputMode);
        gameRoot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        board.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
    }
    private void openChat() {
        if (chatView != null || aiAccess.tier() == 0) return;
        pauseForDialog();
        previousSoftInputMode = getWindow().getAttributes().softInputMode;
        getWindow().setSoftInputMode((previousSoftInputMode & ~android.view.WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST)
                | android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        gameRoot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        board.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
        chatView = new SnakeChatView(this, () -> new SnakeChat.Context(game.score, best, aiAccess.tier(), game.boss.active()),
                this::closeChat);
        layers.addView(chatView, new FrameLayout.LayoutParams(-1, -1));
        chatView.requestApplyInsets();
    }
    private void closeChat() {
        if (chatView == null) return;
        android.view.inputmethod.InputMethodManager ime = (android.view.inputmethod.InputMethodManager)
                getSystemService(INPUT_METHOD_SERVICE);
        if (ime != null) ime.hideSoftInputFromWindow(chatView.getWindowToken(), 0);
        chatView.close();
        layers.removeView(chatView);
        chatView = null;
        getWindow().setSoftInputMode(previousSoftInputMode);
        gameRoot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        board.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == SnakeChatView.VOICE_REQUEST && result == RESULT_OK && chatView != null)
            chatView.voiceResult(data);
    }
    private void openProfile() {
        pauseForDialog();
        LinearLayout fields = column();
        fields.setPadding(dp(24), dp(8), dp(24), 0);
        fields.addView(text("Player name", 14, WHITE, true));
        EditText name = new EditText(this);
        name.setSingleLine(true);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(24)});
        name.setText(prefs.getString("name", "Guest"));
        name.setSelection(name.length());
        fields.addView(name);
        gap(fields, 12, false);
        fields.addView(text("Username", 14, WHITE, true));
        EditText username = new EditText(this);
        username.setSingleLine(true);
        username.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        username.setFilters(new InputFilter[]{new InputFilter.LengthFilter(20)});
        username.setText(prefs.getString("username", "guest"));
        username.setSelection(username.length());
        fields.addView(username);
        gap(fields, 8, false);
        fields.addView(text("Saved on this device.", 12, MUTED, false));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Player profile")
                .setView(fields).setNegativeButton("Cancel", null).setPositiveButton("Save", null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String player = name.getText().toString().trim();
            String user = username.getText().toString().trim();
            if (player.isEmpty()) { name.setError("Enter a player name"); return; }
            if (!user.matches("[A-Za-z0-9_]{3,20}")) {
                username.setError("Use 3–20 letters, numbers or underscores");
                return;
            }
            prefs.edit().putString("name", player).putString("username", user).apply();
            log.event("Player profile updated");
            refreshLabels();
            dialog.dismiss();
        }));
        dialog.show();
    }
    private void openConsole() {
        pauseForDialog();
        LinearLayout panel = column();
        panel.setPadding(dp(20), dp(4), dp(20), dp(8));
        CheckBox debug = new CheckBox(this);
        debug.setText("Debug logging");
        debug.setChecked(log.verbose);
        panel.addView(debug);
        TextView hint = text("Session events are kept in memory.", 12, MUTED, false);
        panel.addView(hint);
        gap(panel, 8, false);
        TextView updates = headerButton("Check for Snake updates");
        panel.addView(updates, -1, dp(42));
        gap(panel, 8, false);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(shape(BG, 12, EDGE));
        TextView output = text(log.contents(), 12, WHITE, false);
        output.setTypeface(Typeface.MONOSPACE);
        output.setPadding(dp(12), dp(12), dp(12), dp(12));
        output.setTextIsSelectable(true);
        scroll.addView(output);
        int height = Math.min(dp(240), getResources().getDisplayMetrics().heightPixels / 3);
        panel.addView(scroll, -1, height);
        gap(panel, 8, false);
        TextView preview = headerButton("Preview score 60 scene");
        preview.setVisibility(log.verbose ? View.VISIBLE : View.GONE);
        panel.addView(preview, -1, dp(42));
        debug.setOnCheckedChangeListener((button, checked) -> {
            log.verbose = checked;
            preview.setVisibility(checked ? View.VISIBLE : View.GONE);
            prefs.edit().putBoolean("verbose", checked).apply();
            log.event(checked ? "Debug logging enabled" : "Debug logging disabled");
            output.setText(log.contents());
            scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
        });
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Game console").setView(panel)
                .setPositiveButton("Done", null).setNegativeButton("Clear", null)
                .setNeutralButton("Replay intro", (d, which) -> beginIntro()).create();
        dialog.setOnShowListener(d -> {
            updates.setOnClickListener(v -> {
                dialog.dismiss();
                checkForUpdates(true);
            });
            preview.setOnClickListener(v -> {
                dialog.dismiss();
                milestonePreview = true;
                resumeAfterMilestone = false;
                showMilestone();
            });
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v -> {
                log.clear();
                output.setText(log.contents());
            });
            scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
        });
        dialog.show();
    }
    private TextView headerButton(String label) {
        TextView button = text(label, 12, WHITE, true);
        button.setGravity(Gravity.CENTER);
        clickable(button, PANEL, 14, EDGE);
        button.setFocusable(true);
        return button;
    }
    private void beginIntro() {
        handler.removeCallbacks(introStep);
        handler.removeCallbacks(finishIntro);
        intro = new IntroSequence();
        Game.Snapshot s = intro.snapshot();
        renderer.show(s, s, 0);
        log.event("Intro started");
        if (resumed) handler.postDelayed(introStep, 450);
        refreshLabels();
    }
    private void endIntro() {
        if (intro == null) return;
        handler.removeCallbacks(introStep);
        handler.removeCallbacks(finishIntro);
        intro = null;
        log.event("Intro ended");
        snap();
        refreshLabels();
    }
    private void steer(int direction) {
        if (phoneGame != null) { phoneGame.turn(direction); return; }
        if (intro != null) return;
        if (aiAccess.aiEnabled() && game.phase == Game.RUNNING) {
            aiAccess.setAiEnabled(false);
            refreshLabels();
            Toast.makeText(this, "Snake Ai off · manual control", Toast.LENGTH_SHORT).show();
        }
        boolean accepted = game.turn(direction);
        log.detail("Turn " + direction + (accepted ? " queued" : " ignored"));
    }
    private void schedule() {
        handler.removeCallbacks(step);
        if (resumed && game.phase == Game.RUNNING) handler.postDelayed(step, game.intervalMillis());
    }
    private void checkForUpdates(boolean manual) {
        if (updateChecking) {
            if (manual) {
                manualUpdateCheck = true;
                Toast.makeText(this, "Checking for updates…", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        long now = System.currentTimeMillis();
        long last = prefs.getLong("updateCheckTime", 0);
        if (!manual && last > 0 && now >= last && now - last < UPDATE_INTERVAL) return;
        updateChecking = true;
        manualUpdateCheck = manual;
        prefs.edit().putLong("updateCheckTime", now).apply();
        SnakeUpdates.check((release, failed) -> {
            updateChecking = false;
            boolean requested = manualUpdateCheck;
            manualUpdateCheck = false;
            if (isFinishing() || isDestroyed()) return;
            if (failed) {
                if (requested && resumed) Toast.makeText(this, "Could not check GitHub. Try again later.", Toast.LENGTH_LONG).show();
                return;
            }
            if (release == null || !SnakeUpdates.isNewer(release.tag, BuildConfig.VERSION_NAME)) {
                if (requested && resumed) Toast.makeText(this, "No newer debug release found.", Toast.LENGTH_SHORT).show();
                return;
            }
            long prompted = prefs.getLong("updatePromptTime", 0);
            boolean snoozed = release.tag.equals(prefs.getString("updatePromptTag", ""))
                    && now >= prompted && now - prompted < UPDATE_SNOOZE;
            if (requested || !snoozed) {
                pendingUpdate = release;
                handler.removeCallbacks(showPendingUpdate);
                if (resumed) handler.postDelayed(showPendingUpdate, 800);
            }
        });
    }
    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        aiAccess.claimDaily();
        aiBilling.connect();
        board.onResume();
        checkForUpdates(false);
        if (pendingUpdate != null) {
            handler.removeCallbacks(showPendingUpdate);
            handler.postDelayed(showPendingUpdate, 800);
        }
        if (chatView != null) chatView.hostResume();
        if (intro != null) handler.postDelayed(introStep, 450);
        schedule();
        schedulePhone();
    }
    @Override protected void onDestroy() {
        handler.removeCallbacks(showPendingUpdate);
        if (updateDialog != null) updateDialog.dismiss();
        if (aiBilling != null) aiBilling.close();
        if (chatView != null) { chatView.close(); chatView = null; }
        if (terminalView != null) { terminalView.close(); terminalView = null; }
        super.onDestroy();
    }
    @Override protected void onPause() {
        resumed = false;
        handler.removeCallbacks(showPendingUpdate);
        if (chatView != null) chatView.hostPause();
        handler.removeCallbacks(step);
        handler.removeCallbacks(phoneStep);
        if (phoneGame != null && phoneGame.phase == Game.RUNNING) {
            phoneGame.phase = Game.PAUSED;
            refreshPhone();
        }
        if (intro != null) endIntro();
        if (game.phase == Game.RUNNING) {
            game.phase = Game.PAUSED;
            snap();
            refreshLabels();
        }
        board.onPause();
        super.onPause();
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        Game.Snapshot s = game.snapshot();
        out.putIntArray("cells", s.cells);
        out.putInt("dir", s.direction);
        out.putInt("food", s.food);
        out.putInt("score", s.score);
        out.putInt("phase", s.phase);
        out.putBoolean("chatShowing", chatView != null);
        out.putBoolean("terminalShowing", terminalView != null);
        out.putInt("bossCell", game.boss.cell());
        out.putBoolean("bossPromptSeen", bossPromptSeen);
        out.putBoolean("bossDialogShowing", bossDialog != null && bossDialog.isShowing());
        out.putBoolean("bossPromptPhone", bossPromptPhone);
        out.putBoolean("milestoneSeen", milestoneSeen);
        out.putBoolean("milestoneShowing", milestoneLayer != null);
        out.putBoolean("milestonePreview", milestonePreview);
        out.putBoolean("resumeAfterMilestone", resumeAfterMilestone);
        out.putBoolean("phoneShowing", phoneLayer != null);
        if (phoneGame != null) {
            out.putInt("phoneBossCell", phoneGame.boss.cell());
            out.putBoolean("phoneBossPromptSeen", phoneBossPromptSeen);
            out.putBoolean("phoneModern", phoneModern);
            out.putIntArray("phoneCells", phoneGame.cells());
            out.putInt("phoneDir", phoneGame.direction);
            out.putInt("phoneFood", phoneGame.food);
            out.putInt("phoneScore", phoneGame.score);
            out.putInt("phonePhase", phoneGame.phase);
        }
    }
    @Override public boolean onKeyDown(int code, KeyEvent event) {
        int dir;
        if (phoneGame != null && event.getRepeatCount() == 0) {
            switch (code) {
                case KeyEvent.KEYCODE_2: case KeyEvent.KEYCODE_NUMPAD_2: steer(Game.UP); return true;
                case KeyEvent.KEYCODE_6: case KeyEvent.KEYCODE_NUMPAD_6: steer(Game.RIGHT); return true;
                case KeyEvent.KEYCODE_8: case KeyEvent.KEYCODE_NUMPAD_8: steer(Game.DOWN); return true;
                case KeyEvent.KEYCODE_4: case KeyEvent.KEYCODE_NUMPAD_4: steer(Game.LEFT); return true;
                default: break;
            }
        }
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_UP: case KeyEvent.KEYCODE_W: dir = Game.UP; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_D: dir = Game.RIGHT; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: case KeyEvent.KEYCODE_S: dir = Game.DOWN; break;
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_A: dir = Game.LEFT; break;
            default: return super.onKeyDown(code, event);
        }
        if (event.getRepeatCount() == 0) steer(dir);
        return true;
    }

    private final class BoardView extends GLSurfaceView {
        private float downX, downY;
        private boolean steered;
        BoardView(Context context) {
            super(context);
            setEGLContextClientVersion(2);
            setEGLConfigChooser(8, 8, 8, 8, 16, 0);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getX(); downY = e.getY(); steered = false; return true;
                case MotionEvent.ACTION_MOVE:
                case MotionEvent.ACTION_UP:
                    float dx = e.getX() - downX, dy = e.getY() - downY;
                    if (!steered && Math.max(Math.abs(dx), Math.abs(dy)) >= dp(22)) {
                        steer(Math.abs(dx) > Math.abs(dy)
                                ? (dx > 0 ? Game.RIGHT : Game.LEFT) : (dy > 0 ? Game.DOWN : Game.UP));
                        steered = true;
                    }
                    if (e.getActionMasked() == MotionEvent.ACTION_UP && !steered) performClick();
                    return true;
                case MotionEvent.ACTION_CANCEL: return true;
                default: return true;
            }
        }
        @Override public boolean performClick() { super.performClick(); return true; }
    }

    private final class Icon extends View {
        static final int RESET = 4;
        final int kind;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        Icon(Context context, int kind, String description) {
            super(context);
            this.kind = kind;
            setContentDescription(description);
            setFocusable(true);
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.save();
            canvas.translate(getWidth() / 2f, getHeight() / 2f);
            float scale = getResources().getDisplayMetrics().density;
            canvas.scale(scale, scale);
            p.setColor(WHITE);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.3f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            if (kind == RESET) {
                canvas.drawArc(-10, -10, 10, 10, 30, 280, false, p);
                path.reset(); path.moveTo(-10, -8); path.lineTo(-10, -1); path.lineTo(-3, -3);
                canvas.drawPath(path, p);
            } else {
                canvas.rotate(kind * 90);
                path.reset(); path.moveTo(-7, 3); path.lineTo(0, -4); path.lineTo(7, 3);
                canvas.drawPath(path, p);
            }
            canvas.restore();
        }
    }
}
