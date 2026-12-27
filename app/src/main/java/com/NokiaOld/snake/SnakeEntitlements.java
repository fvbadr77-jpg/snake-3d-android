package com.NokiaOld.snake;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Locale;

/** Device-local unlocks and coin balance. Play purchases are restored separately. */
final class SnakeEntitlements {
    static final String[] PRODUCTS = {"snake_ai_pro", "snake_ai_premium", "snake_ai_ultra"};
    private final SharedPreferences prefs;
    SnakeEntitlements(Context context) {
        prefs = context.getSharedPreferences("snake_ai", Context.MODE_PRIVATE);
    }
    static int codeTier(String code) {
        if (code == null) return 0;
        switch (code.trim().toUpperCase(Locale.ROOT)) {
            case "PLAN1212FR": return SnakeAi.PRO;
            case "PLAN7832AS": return SnakeAi.PREMIUM;
            case "PLAN1122HG": return SnakeAi.ULTRA;
            default: return 0;
        }
    }
    int tier() { return Math.max(prefs.getInt("codeTier", 0), prefs.getInt("paidTier", 0)); }
    void redeem(int tier) {
        if (tier > 0 && tier <= SnakeAi.ULTRA) {
            prefs.edit().putInt("codeTier", Math.max(tier, prefs.getInt("codeTier", 0))).commit();
            claimDaily();
        }
    }
    void setVerifiedPaidTier(int tier) {
        int before = tier();
        prefs.edit().putInt("paidTier", Math.max(0, Math.min(SnakeAi.ULTRA, tier))).commit();
        if (before >= SnakeAi.ULTRA && tier() < SnakeAi.ULTRA)
            prefs.edit().remove("lastCoinDay").commit();
        claimDaily();
    }
    int coins() { return prefs.getInt("coins", 0); }
    synchronized boolean claimDaily() {
        if (tier() < SnakeAi.ULTRA) return false;
        long day = System.currentTimeMillis() / 86400000L;
        long last = prefs.getLong("lastCoinDay", -1L);
        if (day <= last) return false;
        long days = last < 0 ? 1 : day - last;
        long balance = coins() + Math.min(days, Integer.MAX_VALUE) * 79L;
        prefs.edit().putLong("lastCoinDay", day)
                .putInt("coins", (int) Math.min(Integer.MAX_VALUE, balance))
                .commit();
        return true;
    }
    boolean aiEnabled() { return tier() > 0 && prefs.getBoolean("aiEnabled", false); }
    void setAiEnabled(boolean enabled) { prefs.edit().putBoolean("aiEnabled", enabled && tier() > 0).apply(); }
    static int productTier(String id) {
        for (int i = 0; i < PRODUCTS.length; i++) if (PRODUCTS[i].equals(id)) return i + 1;
        return 0;
    }
}
