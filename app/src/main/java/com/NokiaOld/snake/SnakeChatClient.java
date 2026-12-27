package com.NokiaOld.snake;

import android.os.Handler;
import android.os.Looper;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.net.ssl.HttpsURLConnection;

final class SnakeChatClient {
    interface Callback { void finished(String response); }
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean closed;
    static boolean available() { return !BuildConfig.SNAKE_CHAT_URL.isEmpty(); }
    void send(List<SnakeChatStore.Message> messages, Callback callback) {
        worker.execute(() -> {
            String response = null;
            HttpsURLConnection c = null;
            try {
                URL url = new URL(BuildConfig.SNAKE_CHAT_URL);
                if (!"https".equalsIgnoreCase(url.getProtocol())) throw new IllegalStateException();
                c = (HttpsURLConnection) url.openConnection();
                c.setInstanceFollowRedirects(false);
                c.setRequestMethod("POST"); c.setDoOutput(true);
                c.setConnectTimeout(12000); c.setReadTimeout(45000);
                c.setRequestProperty("Content-Type", "application/json");
                JSONArray a = new JSONArray();
                for (SnakeChatStore.Message m : messages)
                    a.put(new JSONObject().put("role", m.role)
                            .put("content", m.text.substring(0, Math.min(m.text.length(), 600))));
                byte[] body = new JSONObject().put("messages", a).toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream out = c.getOutputStream()) { out.write(body); }
                if (c.getResponseCode() != 200) throw new IllegalStateException();
                try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                    byte[] buffer = new byte[1024]; int n;
                    while ((n = in.read(buffer)) != -1) {
                        if (out.size() + n > 8192) throw new IllegalStateException();
                        out.write(buffer, 0, n);
                    }
                    response = new JSONObject(out.toString("UTF-8")).getString("reply").trim();
                    if (response.isEmpty() || response.length() > 1200) response = null;
                }
            } catch (Exception ignored) {
                response = null;
            } finally { if (c != null) c.disconnect(); }
            final String result = response;
            main.post(() -> { if (!closed) callback.finished(result); });
        });
    }
    void close() { closed = true; worker.shutdownNow(); }
}
