package com.NokiaOld.snake;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.net.ssl.HttpsURLConnection;

/** Private, on-device Qwen model. The model is downloaded only after the player opts in. */
final class SnakeLocalModel {
    static final long SIZE = 491400032L;
    static final long REQUIRED_AVAILABLE_RAM = 1536L * 1024 * 1024;
    static final String SHA256 = "74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db";
    static final String URL_STRING = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/"
            + "9217f5db79a29953eb74d5343926648285ec7e67/qwen2.5-0.5b-instruct-q4_k_m.gguf";
    interface Progress { void update(int percent); }
    interface Done { void finish(String error); }
    interface Reply { void finish(String text); }
    private static boolean triedLoad, loaded;
    private static native byte[] nativeGenerate(String path, byte[] prompt);
    private static native void nativeCancel();
    private static native void nativeRelease();
    private final Context app;
    private final File dir, model, partial;
    private static final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicBoolean canceled = new AtomicBoolean();
    private volatile boolean modelLoaded;
    private boolean closed;

    SnakeLocalModel(Context context) {
        app = context.getApplicationContext();
        dir = new File(app.getFilesDir(), "snake-model");
        model = new File(dir, "qwen2.5-0.5b-instruct-q4_k_m.gguf");
        partial = new File(dir, "qwen.partial");
    }
    static synchronized boolean nativeAvailable() {
        if (!triedLoad) {
            triedLoad = true;
            try { System.loadLibrary("snake_llm"); loaded = true; }
            catch (UnsatisfiedLinkError | SecurityException ignored) { loaded = false; }
        }
        return loaded;
    }
    boolean supported() {
        ActivityManager am = (ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        if (am != null) am.getMemoryInfo(info);
        return nativeAvailable() && (am == null || (!am.isLowRamDevice() && info.totalMem >= 1536L * 1024 * 1024));
    }
    static boolean enoughMemory(long available, boolean lowMemory) {
        return !lowMemory && available >= REQUIRED_AVAILABLE_RAM;
    }
    static final class MemoryStatus {
        final boolean supported, ready;
        final long available;
        MemoryStatus(boolean supported, boolean ready, long available) {
            this.supported = supported; this.ready = ready; this.available = available;
        }
    }
    MemoryStatus memoryStatus() {
        ActivityManager am = (ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null || !nativeAvailable()) return new MemoryStatus(false, false, 0);
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(info);
        boolean supported = !am.isLowRamDevice() && info.totalMem >= REQUIRED_AVAILABLE_RAM;
        // A loaded model already uses RAM. Requiring another 1.5 GiB would prevent further replies.
        return new MemoryStatus(supported, supported && (modelLoaded || enoughMemory(info.availMem, info.lowMemory)), info.availMem);
    }
    boolean hasDownloadSpace() {
        File files = app.getFilesDir();
        long offset = partial.isFile() && partial.length() <= SIZE ? partial.length() : 0;
        return files.getUsableSpace() >= SIZE - offset + 64L * 1024 * 1024;
    }
    boolean installed() { return model.isFile() && model.length() == SIZE; }
    void download(Progress progress, Done done) {
        canceled.set(false);
        worker.execute(() -> {
            String error = null;
            try { downloadFile(progress); }
            catch (Exception e) {
                error = canceled.get() ? "Download canceled."
                        : e.getMessage() == null ? "Download failed. Tap to retry." : e.getMessage();
            }
            final String result = error;
            main.post(() -> { if (!closed) done.finish(result); });
        });
    }
    private void downloadFile(Progress progress) throws Exception {
        if (!supported()) throw new Exception("This device does not meet the local model requirements.");
        if (!dir.exists() && !dir.mkdirs()) throw new Exception("Could not create model storage.");
        long offset = partial.isFile() ? partial.length() : 0;
        if (offset > SIZE) { if (!partial.delete()) throw new Exception("Could not reset download."); offset = 0; }
        if (dir.getUsableSpace() < SIZE - offset + 64L * 1024 * 1024)
            throw new Exception("Not enough free storage. Free at least 550 MB.");
        if (offset < SIZE) {
            HttpsURLConnection connection = openDownload(offset);
            try {
                int status = connection.getResponseCode();
                if (status == 206) {
                    String range = connection.getHeaderField("Content-Range");
                    if (range == null || !range.startsWith("bytes " + offset + "-"))
                        throw new Exception("Invalid download range.");
                } else if (status == 200) offset = 0;
                else throw new Exception("Download failed (HTTP " + status + ").");
                try (InputStream in = connection.getInputStream(); FileOutputStream out = new FileOutputStream(partial, offset > 0)) {
                    byte[] buf = new byte[128 * 1024];
                    long total = offset; int n, last = -1;
                    while ((n = in.read(buf)) != -1) {
                        if (canceled.get() || Thread.currentThread().isInterrupted()) throw new Exception("Download canceled.");
                        total += n;
                        if (total > SIZE) throw new Exception("Download size is invalid.");
                        out.write(buf, 0, n);
                        int percent = (int) (total * 100 / SIZE);
                        if (percent != last) { last = percent; postProgress(progress, percent); }
                    }
                }
            } finally { connection.disconnect(); }
        }
        if (partial.length() != SIZE) throw new Exception("Download was incomplete. Tap to resume.");
        postProgress(progress, 100);
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new FileInputStream(partial)) {
            byte[] buf = new byte[128 * 1024]; int n;
            while ((n = in.read(buf)) != -1) {
                if (canceled.get()) throw new Exception("Download canceled.");
                digest.update(buf, 0, n);
            }
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : digest.digest()) hex.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
        if (!SHA256.equals(hex.toString())) {
            partial.delete(); throw new Exception("Model checksum failed. Please download again.");
        }
        if (model.exists() && !model.delete()) throw new Exception("Could not replace the model.");
        if (!partial.renameTo(model)) throw new Exception("Could not save the model.");
    }
    private HttpsURLConnection openDownload(long offset) throws Exception {
        URL url = new URL(URL_STRING);
        for (int i = 0; i < 7; i++) {
            if (!"https".equalsIgnoreCase(url.getProtocol())) throw new Exception("Unsafe download redirect.");
            HttpsURLConnection c = (HttpsURLConnection) url.openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(20000); c.setReadTimeout(45000);
            c.setRequestProperty("User-Agent", "Snake-Android/1.6");
            if (offset > 0) c.setRequestProperty("Range", "bytes=" + offset + "-");
            int status = c.getResponseCode();
            if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                String location = c.getHeaderField("Location"); c.disconnect();
                if (location == null) throw new Exception("Invalid download redirect.");
                url = new URL(url, location);
            } else return c;
        }
        throw new Exception("Too many download redirects.");
    }
    private void postProgress(Progress progress, int value) {
        main.post(() -> { if (!closed) progress.update(value); });
    }
    void generate(List<SnakeChatStore.Message> history, Reply reply) {
        String prompt = prompt(history);
        canceled.set(false);
        worker.execute(() -> {
            String output = null;
            try {
                if (!canceled.get() && nativeAvailable() && installed()) {
                    byte[] bytes = nativeGenerate(model.getAbsolutePath(), prompt.getBytes(StandardCharsets.UTF_8));
                    if (bytes != null) {
                        modelLoaded = true;
                        output = new String(bytes, StandardCharsets.UTF_8).trim();
                    }
                }
            } catch (RuntimeException | LinkageError ignored) {}
            final String result = output;
            main.post(() -> { if (!closed) reply.finish(result); });
        });
    }
    static String prompt(List<SnakeChatStore.Message> history) {
        StringBuilder p = new StringBuilder("<|im_start|>system\nYou are Snake Ai, a friendly, age-appropriate game assistant. "
                + "Give short, helpful replies. You can discuss Snake gameplay and ordinary topics. "
                + "Do not claim to control the game or access private information.<|im_end|>\n");
        int start = Math.max(0, history.size() - 5);
        for (int i = start; i < history.size(); i++) {
            SnakeChatStore.Message m = history.get(i);
            int limit = i == history.size() - 1 ? 600 : 240;
            String text = m.text.substring(0, Math.min(limit, m.text.length())).replace("<|", "< |");
            p.append("<|im_start|>").append(m.role.equals("user") ? "user" : "assistant")
                    .append("\n").append(text).append("<|im_end|>\n");
        }
        return p.append("<|im_start|>assistant\n").toString();
    }
    void remove(Done done) {
        canceled.set(false);
        worker.execute(() -> {
            String error = null;
            try {
                if (nativeAvailable()) nativeRelease();
                modelLoaded = false;
                if ((model.exists() && !model.delete()) || (partial.exists() && !partial.delete()))
                    error = "Could not remove the model.";
            } catch (RuntimeException | LinkageError e) { error = "Could not remove the model."; }
            final String result = error;
            main.post(() -> { if (!closed) done.finish(result); });
        });
    }
    void cancel() {
        canceled.set(true);
        if (nativeAvailable()) nativeCancel();
    }
    void close() {
        closed = true;
        cancel();
        worker.execute(() -> {
            if (nativeAvailable()) nativeRelease();
            modelLoaded = false;
        });
    }
}
