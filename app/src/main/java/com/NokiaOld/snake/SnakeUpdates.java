package com.NokiaOld.snake;

import android.os.Handler;
import android.os.Looper;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Checks published GitHub debug releases. All downloads and installs remain user initiated. */
final class SnakeUpdates {
    private static final String API = "https://api.github.com/repos/fvbadr77-jpg/snake-3d-android/releases?per_page=30";
    private static final String RELEASES = "https://github.com/fvbadr77-jpg/snake-3d-android/releases/tag/";
    private static final Pattern VERSION = Pattern.compile("^v?(\\d{1,6})\\.(\\d{1,6})(?:\\.(\\d{1,6}))?(?:-debug)?$");
    private static final Pattern APK = Pattern.compile("^Snake-(\\d+\\.\\d+\\.\\d+)-debug\\.apk$", Pattern.CASE_INSENSITIVE);

    static final class Version implements Comparable<Version> {
        final int major, minor, patch;
        Version(int major, int minor, int patch) { this.major = major; this.minor = minor; this.patch = patch; }
        @Override public int compareTo(Version other) {
            int result = Integer.compare(major, other.major);
            if (result == 0) result = Integer.compare(minor, other.minor);
            if (result == 0) result = Integer.compare(patch, other.patch);
            return result;
        }
        @Override public String toString() { return major + "." + minor + "." + patch; }
    }
    static Version version(String value) {
        if (value == null) return null;
        Matcher m = VERSION.matcher(value);
        if (!m.matches()) return null;
        return new Version(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)),
                m.group(3) == null ? 0 : Integer.parseInt(m.group(3)));
    }
    static boolean isNewer(String candidate, String installed) {
        Version a = version(candidate), b = version(installed);
        return a != null && b != null && a.compareTo(b) > 0;
    }
    static boolean matchesAsset(String name, String tag) {
        if (name == null || tag == null || !tag.endsWith("-debug")) return false;
        Matcher m = APK.matcher(name);
        Version t = version(tag);
        return m.matches() && t != null && version(m.group(1)) != null && t.compareTo(version(m.group(1))) == 0;
    }
    static String releaseUrl(String tag) {
        return tag != null && tag.startsWith("v") && tag.endsWith("-debug") && version(tag) != null
                ? RELEASES + tag : null;
    }
    static final class Release {
        final String tag;
        Release(String tag) { this.tag = tag; }
        String url() { return releaseUrl(tag); }
    }
    interface Callback { void complete(Release release, boolean failed); }
    static void check(Callback callback) {
        Handler main = new Handler(Looper.getMainLooper());
        Thread thread = new Thread(() -> {
            Release release = null;
            boolean failed = false;
            try { release = fetch(); }
            catch (Exception e) { failed = true; }
            final Release result = release;
            final boolean error = failed;
            main.post(() -> callback.complete(result, error));
        }, "snake-release-check");
        thread.setDaemon(true);
        thread.start();
    }
    private static Release fetch() throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(API).openConnection();
        c.setConnectTimeout(12000); c.setReadTimeout(15000);
        c.setInstanceFollowRedirects(false);
        c.setRequestProperty("Accept", "application/vnd.github+json");
        c.setRequestProperty("User-Agent", "Snake-Android/" + BuildConfig.VERSION_NAME);
        try {
            if (c.getResponseCode() != 200) throw new Exception("Release check unavailable");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buffer = new byte[8192]; int n;
                while ((n = in.read(buffer)) != -1) {
                    if (out.size() + n > 2 * 1024 * 1024) throw new Exception("Release response too large");
                    out.write(buffer, 0, n);
                }
            }
            JSONArray releases = new JSONArray(out.toString(StandardCharsets.UTF_8.name()));
            Release best = null;
            for (int i = 0; i < releases.length(); i++) {
                JSONObject r = releases.optJSONObject(i);
                if (r == null || r.optBoolean("draft", false)) continue;
                String tag = r.optString("tag_name", "");
                if (releaseUrl(tag) == null) continue;
                JSONArray assets = r.optJSONArray("assets");
                if (assets == null) continue;
                for (int j = 0; j < assets.length(); j++) {
                    JSONObject asset = assets.optJSONObject(j);
                    if (asset != null && "uploaded".equals(asset.optString("state"))
                            && matchesAsset(asset.optString("name"), tag)) {
                        if (best == null || isNewer(tag, best.tag)) best = new Release(tag);
                        break;
                    }
                }
            }
            return best;
        } finally { c.disconnect(); }
    }
}
