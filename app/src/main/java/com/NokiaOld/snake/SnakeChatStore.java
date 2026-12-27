package com.NokiaOld.snake;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

final class SnakeChatStore {
    static final class Message {
        final String role, text;
        Message(String role, String text) { this.role = role; this.text = text; }
    }
    private final SharedPreferences prefs;
    final ArrayList<Message> messages = new ArrayList<>();
    String topic;
    SnakeChatStore(Context context) {
        prefs = context.getSharedPreferences("snake_chat", Context.MODE_PRIVATE);
        topic = prefs.getString("topic", null);
        try {
            JSONArray a = new JSONArray(prefs.getString("messages", "[]"));
            for (int i = Math.max(0, a.length() - 24); i < a.length(); i++) {
                JSONObject m = a.getJSONObject(i);
                String role = m.getString("role"), text = m.getString("text");
                if ((role.equals("user") || role.equals("assistant")) && !text.isEmpty())
                    messages.add(new Message(role, text.substring(0, Math.min(1200, text.length()))));
            }
        } catch (Exception ignored) { messages.clear(); topic = null; }
    }
    void add(String role, String text, String newTopic) {
        messages.add(new Message(role, text));
        while (messages.size() > 24) messages.remove(0);
        if (newTopic != null) topic = newTopic;
        save();
    }
    void clear() { messages.clear(); topic = null; save(); }
    private void save() {
        JSONArray a = new JSONArray();
        for (Message m : messages) {
            try { a.put(new JSONObject().put("role", m.role).put("text", m.text)); }
            catch (Exception ignored) {}
        }
        prefs.edit().putString("messages", a.toString()).putString("topic", topic).apply();
    }
    boolean online() { return prefs.getBoolean("online", false); }
    void setOnline(boolean value) { prefs.edit().putBoolean("online", value).apply(); }
    boolean readAloud() { return prefs.getBoolean("readAloud", false); }
    void setReadAloud(boolean value) { prefs.edit().putBoolean("readAloud", value).apply(); }
    List<Message> recent() {
        int from = Math.max(0, messages.size() - 8);
        return new ArrayList<>(messages.subList(from, messages.size()));
    }
}
