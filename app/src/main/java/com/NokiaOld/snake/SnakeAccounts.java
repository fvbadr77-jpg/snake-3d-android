package com.NokiaOld.snake;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import java.security.GeneralSecurityException;
import java.util.Locale;

/** Device-local accounts. The reserved owner identity uses the local unlock code. */
final class SnakeAccounts {
    private final SharedPreferences prefs;
    SnakeAccounts(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences("snake_accounts", Context.MODE_PRIVATE);
    }
    static String normalize(String name) { return name == null ? "" : name.trim().toLowerCase(Locale.ROOT); }
    static boolean validName(String name) { return name != null && name.matches("[a-z0-9_]{3,20}"); }
    static boolean owner(String name) { return "owner".equals(name); }
    String current() {
        String name = prefs.getString("session", "");
        return owner(name) || (validName(name) && prefs.contains("account." + name)) ? name : "";
    }
    void beginSession(String name) { prefs.edit().putString("session", name).apply(); }
    void logout() { prefs.edit().remove("session").apply(); }

    synchronized String login(String name, char[] password) {
        String blocked = blocked();
        if (blocked != null) return blocked;
        if (!validName(name) || password.length == 0 || password.length > 128) return failed();
        boolean valid = owner(name) ? SnakePasswords.ownerCode(password)
                : SnakePasswords.verify(password, prefs.getString("account." + name, null));
        if (!valid) return failed();
        prefs.edit().remove("failures").remove("lockedUntil").apply();
        return null;
    }
    synchronized String register(String name, char[] password) {
        if (!validName(name) || owner(name) || "guest".equals(name))
            return "Choose 3–20 letters, numbers or underscores. Owner and guest are reserved.";
        if (password.length < 8 || password.length > 128) return "Use a password of 8–128 characters.";
        if (prefs.contains("account." + name)) return "That local username already exists.";
        int count = 0;
        for (String key : prefs.getAll().keySet()) if (key.startsWith("account.")) count++;
        if (count >= 50) return "This device has reached the local account limit.";
        try {
            String algorithm = Build.VERSION.SDK_INT >= 26 ? SnakePasswords.SHA256 : SnakePasswords.SHA1;
            String record = SnakePasswords.hash(password, algorithm);
            if (!prefs.edit().putString("account." + name, record).commit()) return "Could not save the account.";
            return null;
        } catch (GeneralSecurityException e) { return "Password storage is unavailable on this device."; }
    }
    private String blocked() {
        long until = prefs.getLong("lockedUntil", 0), now = System.currentTimeMillis();
        if (until > now && until - now <= 30000) return "Too many attempts. Wait a moment and try again.";
        if (until != 0) prefs.edit().remove("lockedUntil").remove("failures").apply();
        return null;
    }
    private String failed() {
        int failures = prefs.getInt("failures", 0) + 1;
        if (failures >= 5) {
            prefs.edit().putInt("failures", 0).putLong("lockedUntil", System.currentTimeMillis() + 30000).apply();
            return "Too many attempts. Wait 30 seconds and try again.";
        }
        prefs.edit().putInt("failures", failures).apply();
        return "Invalid username or password/code.";
    }
}
