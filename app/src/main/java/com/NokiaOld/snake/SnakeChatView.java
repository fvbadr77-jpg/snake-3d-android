package com.NokiaOld.snake;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Locale;
import java.util.function.Supplier;

/** Text and optional device speech interface for Snake Ai. */
final class SnakeChatView extends LinearLayout {
    static final int VOICE_REQUEST = 7119;
    private static final int BG = 0xFF0B1023, PANEL = 0xFF171F39, EDGE = 0xFF303B5A;
    private static final int WHITE = 0xFFF1F5FF, MUTED = 0xFFA4B3D1, LIME = 0xFFB5F75C;
    private final Activity activity;
    private final SnakeChatStore store;
    private final SnakeChatClient client = new SnakeChatClient();
    private final SnakeLocalModel local;
    private final Supplier<SnakeChat.Context> context;
    private final ScrollView scroll;
    private final LinearLayout messages;
    private final EditText input;
    private final TextView mode, send, clear, modelButton;
    private TextToSpeech speech;
    private boolean speechReady, pending, downloading, closed;
    private boolean waitingForMemory, foreground = true;
    private long availableMemory;
    private TextView waitStatus;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable pollMemory = new Runnable() {
        @Override public void run() {
            if (closed || !foreground || !waitingForMemory) return;
            SnakeLocalModel.MemoryStatus status = local.memoryStatus();
            availableMemory = status.available;
            if (!status.supported) {
                waitingForMemory = false; pending = false;
                store.add("assistant", "On-device AI is unavailable on this device.", null);
                render();
            } else if (status.ready) {
                waitingForMemory = false;
                startLocalReply();
            } else {
                if (waitStatus != null) waitStatus.setText(memoryMessage());
                handler.postDelayed(this, 5000);
            }
        }
    };

    SnakeChatView(Activity activity, Supplier<SnakeChat.Context> context, Runnable back) {
        super(activity);
        this.activity = activity; this.context = context;
        store = new SnakeChatStore(activity);
        local = new SnakeLocalModel(activity);
        setOrientation(VERTICAL);
        setBackgroundColor(BG);
        setClickable(true);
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
        LinearLayout header = row();
        TextView backButton = button("Back", PANEL, WHITE);
        backButton.setOnClickListener(v -> back.run());
        header.addView(backButton, dp(66), dp(44));
        TextView title = label("Snake Ai Chat", 22, WHITE, true);
        title.setGravity(Gravity.CENTER);
        header.addView(title, new LayoutParams(0, dp(44), 1));
        clear = button("Clear", PANEL, WHITE);
        clear.setOnClickListener(v -> new AlertDialog.Builder(activity)
                .setMessage("Clear the chat history on this device?")
                .setNegativeButton("Cancel", null).setPositiveButton("Clear", (d, w) -> {
                    store.clear(); welcome(); render();
                }).show());
        header.addView(clear, dp(66), dp(44));
        addView(header, -1, -2);

        LinearLayout options = row();
        mode = button("", PANEL, WHITE);
        mode.setOnClickListener(v -> changeMode());
        options.addView(mode, new LayoutParams(0, dp(40), 1));
        CheckBox read = new CheckBox(activity);
        read.setText("Read aloud"); read.setTextColor(MUTED);
        read.setChecked(store.readAloud());
        read.setOnCheckedChangeListener((b, checked) -> {
            store.setReadAloud(checked);
            if (checked) initSpeech();
            else if (speech != null) speech.stop();
        });
        options.addView(read, -2, dp(40));
        addView(options, -1, -2);
        modelButton = button("", LIME, BG);
        modelButton.setOnClickListener(v -> manageModel());
        addView(modelButton, -1, dp(42));
        updateMode();

        scroll = new ScrollView(activity);
        scroll.setFillViewport(false);
        messages = column();
        messages.setPadding(0, dp(8), 0, dp(8));
        scroll.addView(messages);
        addView(scroll, new LayoutParams(-1, 0, 1));
        LinearLayout composer = row();
        input = new EditText(activity);
        input.setHint("Message Snake Ai");
        input.setTextColor(WHITE); input.setHintTextColor(MUTED);
        input.setTextSize(16); input.setMinLines(1); input.setMaxLines(4);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(600)});
        input.setBackground(shape(PANEL, EDGE, 14));
        input.setPadding(dp(12), dp(10), dp(12), dp(10));
        composer.addView(input, new LayoutParams(0, -2, 1));
        send = button("Send", LIME, BG);
        send.setOnClickListener(v -> send());
        LayoutParams sendParams = new LayoutParams(dp(68), dp(44));
        sendParams.leftMargin = dp(6);
        composer.addView(send, sendParams);
        addView(composer, -1, -2);
        LinearLayout voiceRow = row();
        TextView voice = button("Voice input", PANEL, WHITE);
        voice.setOnClickListener(v -> voice());
        voiceRow.addView(voice, dp(110), dp(40));
        TextView hint = label("  Uses your device’s speech service", 12, MUTED, false);
        voiceRow.addView(hint, new LayoutParams(0, -2, 1));
        addView(voiceRow, -1, -2);
        welcome(); render();
        if (store.readAloud()) initSpeech();
    }
    private int dp(float x) { return Math.round(x * getResources().getDisplayMetrics().density); }
    private LinearLayout row() { LinearLayout l = new LinearLayout(activity); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private LinearLayout column() { LinearLayout l = new LinearLayout(activity); l.setOrientation(VERTICAL); return l; }
    private TextView label(String s, int size, int color, boolean bold) {
        TextView t = new TextView(activity); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }
    private GradientDrawable shape(int fill, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(fill); d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }
    private TextView button(String s, int fill, int color) {
        TextView t = label(s, 14, color, true); t.setGravity(Gravity.CENTER);
        t.setBackground(shape(fill, fill == PANEL ? EDGE : 0, 12));
        t.setPadding(dp(5), 0, dp(5), 0); t.setClickable(true); t.setFocusable(true); return t;
    }
    private void welcome() {
        if (store.messages.isEmpty())
            store.add("assistant", "Hey! I’m Snake Ai. Ask me about the game, or type a message to start.", "hello");
    }
    private void updateMode() {
        mode.setText(store.online() && SnakeChatClient.available() ? "Online chat · change"
                : local.installed() ? "On-device AI" : "Offline game tips");
        mode.setContentDescription("Chat mode settings");
        if (!downloading) modelButton.setText(local.installed() ? "Manage on-device AI" : "Install on-device AI · 491 MB");
    }
    private void changeMode() {
        if (pending) return;
        if (store.online()) {
            store.setOnline(false); updateMode(); return;
        }
        if (!SnakeChatClient.available()) {
            new AlertDialog.Builder(activity).setTitle(local.installed() ? "On-device AI" : "Offline game tips")
                    .setMessage(local.installed() ? "The AI model runs on this device. Your chat stays here."
                            : "Install the on-device AI model for generated conversation. Until then, built-in Snake tips are available.")
                    .setPositiveButton("OK", null).show();
            return;
        }
        new AlertDialog.Builder(activity).setTitle("Enable online chat?")
                .setMessage("Your next messages and up to seven recent chat messages will be sent to the configured server and its AI provider. You can switch back to offline anytime.")
                .setNegativeButton("Cancel", null).setPositiveButton("Enable", (d, w) -> {
                    store.setOnline(true); updateMode();
                }).show();
    }
    private void manageModel() {
        if (pending) return;
        if (downloading) { local.cancel(); modelButton.setText("Canceling download…"); return; }
        if (local.installed()) {
            new AlertDialog.Builder(activity).setTitle("On-device AI")
                    .setMessage("Qwen2.5 0.5B runs on this device. Remove its 491 MB model file?")
                    .setNegativeButton("Keep", null).setPositiveButton("Remove", (d, w) -> {
                        downloading = true; modelButton.setEnabled(false); modelButton.setText("Removing model…");
                        local.remove(error -> {
                            downloading = false; modelButton.setEnabled(true); updateMode();
                            if (error != null) Toast.makeText(activity, error, Toast.LENGTH_LONG).show();
                        });
                    }).show();
            return;
        }
        if (!local.supported()) {
            new AlertDialog.Builder(activity).setTitle("Model unavailable")
                    .setMessage("On-device AI needs a supported 64-bit or ARM device and at least 1.5 GB of RAM.")
                    .setPositiveButton("OK", null).show();
            return;
        }
        if (!local.hasDownloadSpace()) {
            new AlertDialog.Builder(activity).setTitle("Not enough storage")
                    .setMessage("Free space is needed for the 491 MB model and temporary files. "
                            + "Snake will not delete or clean your files. You can retry when space is available.")
                    .setPositiveButton("OK", null).show();
            return;
        }
        new AlertDialog.Builder(activity).setTitle("Install on-device AI?")
                .setMessage("Download the Qwen2.5 0.5B model from Hugging Face. It uses 491 MB of data and storage. Wi-Fi is recommended. After installation, replies run on this device.")
                .setNegativeButton("Cancel", null).setPositiveButton("Download", (d, w) -> {
                    downloading = true; modelButton.setText("Downloading · 0% · tap to cancel");
                    local.download(percent -> modelButton.setText("Downloading · " + percent + "% · tap to cancel"), error -> {
                        downloading = false; updateMode();
                        if (error != null) Toast.makeText(activity, error, Toast.LENGTH_LONG).show();
                        else Toast.makeText(activity, "On-device AI is ready.", Toast.LENGTH_LONG).show();
                    });
                }).show();
    }
    private void render() {
        messages.removeAllViews();
        waitStatus = null;
        for (SnakeChatStore.Message m : store.messages) {
            boolean user = m.role.equals("user");
            TextView bubble = label((user ? "You" : "Snake Ai") + "\n" + m.text, 15, WHITE, false);
            bubble.setBackground(shape(user ? 0xFF283A59 : PANEL, EDGE, 14));
            bubble.setPadding(dp(12), dp(9), dp(12), dp(9));
            LayoutParams p = new LayoutParams(-1, -2);
            p.setMargins(user ? dp(32) : 0, dp(4), user ? 0 : dp(32), dp(4));
            messages.addView(bubble, p);
        }
        if (waitingForMemory) {
            waitStatus = label(memoryMessage(), 14, MUTED, false);
            messages.addView(waitStatus);
            TextView cancel = button("Cancel waiting", PANEL, WHITE);
            cancel.setOnClickListener(v -> {
                waitingForMemory = false; pending = false;
                handler.removeCallbacks(pollMemory);
                store.add("assistant", "The AI request was canceled while waiting for RAM.", null);
                render();
            });
            messages.addView(cancel, dp(140), dp(40));
        } else if (pending) messages.addView(label("Snake Ai is replying…", 14, MUTED, false));
        send.setAlpha(pending ? .5f : 1f); send.setEnabled(!pending); clear.setEnabled(!pending);
        scroll.post(() -> scroll.smoothScrollTo(0, messages.getHeight()));
    }
    private void send() {
        if (pending) return;
        String text = input.getText().toString().trim();
        if (text.isEmpty()) return;
        input.setText("");
        store.add("user", text, null);
        if (store.online() && SnakeChatClient.available()) {
            pending = true; render();
            client.send(store.recent(), reply -> {
                if (closed) return;
                pending = false;
                if (reply == null) {
                    Toast.makeText(activity, "Online chat unavailable. Using an offline reply.", Toast.LENGTH_LONG).show();
                    offline(text);
                } else {
                    store.add("assistant", reply, null); render(); speak(reply);
                }
            });
        } else if (local.installed()) {
            SnakeLocalModel.MemoryStatus status = local.memoryStatus();
            pending = true;
            if (!status.supported) {
                pending = false;
                store.add("assistant", "On-device AI is unavailable on this device.", null);
                render();
            } else if (!status.ready) {
                waitingForMemory = true;
                availableMemory = status.available;
                render();
                if (foreground) handler.postDelayed(pollMemory, 5000);
            } else startLocalReply();
        } else offline(text);
    }
    private String memoryMessage() {
        return "Waiting for 1.5 GB of available RAM. Android reports about "
                + (availableMemory / (1024 * 1024)) + " MiB available. "
                + "Snake will retry while this screen is open. No apps or files will be cleared.";
    }
    private void startLocalReply() {
        render();
        local.generate(store.recent(), reply -> {
                if (closed) return;
                pending = false;
                if (reply == null || reply.isEmpty()) {
                    Toast.makeText(activity, "Local AI could not reply. Please try again.", Toast.LENGTH_LONG).show();
                    store.add("assistant", "Local AI could not reply. Please try again.", null);
                    render();
                } else {
                    store.add("assistant", reply, null); render(); speak(reply);
                }
        });
    }
    private void offline(String text) {
        SnakeChat.Answer answer = SnakeChat.reply(text, store.topic, context.get());
        store.add("assistant", answer.text, answer.topic);
        render(); speak(answer.text);
    }
    private void voice() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "Talk to Snake Ai");
        try { activity.startActivityForResult(i, VOICE_REQUEST); }
        catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(activity, "Speech input is unavailable on this device.", Toast.LENGTH_LONG).show();
        }
    }
    void voiceResult(Intent data) {
        if (data == null) return;
        java.util.ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (results != null && !results.isEmpty()) {
            input.setText(results.get(0)); input.setSelection(input.length()); input.requestFocus();
        }
    }
    private void initSpeech() {
        if (speech != null) return;
        speech = new TextToSpeech(activity, status -> {
            if (status == TextToSpeech.SUCCESS && speech != null && !closed) {
                int result = speech.setLanguage(Locale.getDefault());
                speechReady = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED;
            }
        });
    }
    private void speak(String text) {
        if (store.readAloud() && speechReady && speech != null)
            speech.speak(text, TextToSpeech.QUEUE_FLUSH, null, "snake-reply");
    }
    void close() {
        closed = true; handler.removeCallbacks(pollMemory); client.close(); local.close();
        if (speech != null) { speech.stop(); speech.shutdown(); speech = null; }
    }
    void hostPause() {
        foreground = false;
        handler.removeCallbacks(pollMemory);
    }
    void hostResume() {
        foreground = true;
        if (waitingForMemory) {
            handler.removeCallbacks(pollMemory);
            handler.post(pollMemory);
        }
    }
}
