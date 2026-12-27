package com.NokiaOld.snake;

import java.util.Locale;

/** Offline conversation about the game and its controls. */
final class SnakeChat {
    static final class Context {
        final int score, best, tier;
        final boolean boss;
        Context(int score, int best, int tier, boolean boss) {
            this.score = score; this.best = best; this.tier = tier; this.boss = boss;
        }
    }
    static final class Answer {
        final String text, topic;
        Answer(String text, String topic) { this.text = text; this.topic = topic; }
    }
    private static boolean words(String s, String pattern) {
        return s.matches("(?s).*\\b(?:" + pattern + ")\\b.*");
    }
    static Answer reply(String input, String previous, Context c) {
        String s = input.toLowerCase(Locale.ROOT).trim().replace('’', '\'');
        if (s.contains("مرحبا") || s.contains("هلا") || s.contains("السلام عليكم"))
            return new Answer("وعليكم السلام! أنا Snake Ai. اسألني عن اللعب أو الخطط أو وضع الزعيم.", "hello");
        if (s.contains("كيف العب") || s.contains("كيف ألعب"))
            return new Answer("اسحب على اللوحة أو استخدم الأسهم للتحرك. اجمع التفاح وتجنب الجدران وجسمك.", "controls");
        if (words(s, "hello|hi|hey|hiya|good morning|good evening"))
            return new Answer("Hey! I’m Snake Ai. Want a Snake tip, help with controls, or to talk about your game?", "hello");
        if (words(s, "your name|who are you|what are you|are you real"))
            return new Answer("I’m Snake Ai, the assistant in this Snake app. I can explain the game and your plans. In offline mode my replies use built-in game knowledge.", "identity");
        if (words(s, "how are you|how are you doing|what s up|whats up"))
            return new Answer("Ready for another round of Snake! How is your game going?", "hello");
        if (words(s, "thank you|thanks|thankyou"))
            return new Answer("You’re welcome! I’m here if you want another game tip.", previous);
        if (words(s, "score|best score|my points|my record"))
            return new Answer("Your current 3D score is " + c.score + " and your best saved score is " + c.best + ". Each apple adds 10 points.", "score");
        if (words(s, "boss|hard mode|hardmode"))
            return new Answer(c.boss ? "Boss mode is active. The board is faster and a moving boss patrols the edge. Give it space."
                    : "At score 10, the boss asks you a question. The second response starts faster boss mode with a moving obstacle.", "boss");
        if (words(s, "coin|coins|currency|daily|79"))
            return new Answer("ULTRA earns 79 Snake coins per UTC day. Missed days are credited when you reopen the app. Your balance is shown in Snake Ai plans.", "coins");
        if (words(s, "code|codes|redeem|unlock|locked"))
            return new Answer("Open Snake Ai plans, enter your code, and tap Redeem code. A higher plan also unlocks the lower plans.", "plans");
        if (words(s, "pay|payment|card|buy|purchase|price|refund"))
            return new Answer("Plans can use Google Play checkout when the store products and verification server are configured. Open Snake Ai plans to see availability and restore purchases.", "plans");
        if (words(s, "plan|plans|pro|premium|ultra|tier|tiers"))
            return new Answer("Pro uses shortest paths. Premium checks escape space and tail access. ULTRA also uses a cycle-aware planner and earns daily coins. Your current tier is "
                    + (c.tier == 3 ? "ULTRA" : c.tier == 2 ? "Premium" : c.tier == 1 ? "Pro" : "locked") + ".", "plans");
        if (words(s, "control|controls|steer|swipe|arrow|arrows|move|play|start"))
            return new Answer("Tap Play game on the 3D board, then swipe or use the arrow buttons. Manual steering switches Snake Ai play off.", "controls");
        if (words(s, "tip|tips|strategy|strategies|better|win|winning|survive|smart|smarter"))
            return new Answer("Keep room for your tail, avoid trapping yourself in corners, and plan a route before chasing an apple. Longer safe routes can beat a risky shortcut.", "tips");
        if (words(s, "apple|apples|food|fruit|eat|eating"))
            return new Answer("Collect an apple to grow and gain 10 points. A new apple appears in an open cell. Check the route back out before taking it.", "food");
        if (words(s, "ai|bot|automatic|autoplay|enable|disable"))
            return new Answer("Open Snake Ai plans and tap Enable Snake Ai, then start or resume the 3D game. Swipe or use an arrow to take manual control again.", "ai");
        if (words(s, "why|how so|explain|more|tell me more|what about") && previous != null) {
            switch (previous) {
                case "boss": return new Answer("The boss moves along the edge every two ticks. Touching it ends the run, so leave a route through the center.", "boss");
                case "plans": return new Answer("You can redeem a code in the plans screen. Purchases, when available, are restored through Google Play.", "plans");
                case "tips": case "food": return new Answer("Try following the open space around your tail. If an apple sits in a narrow pocket, leave it until you have a way out.", "tips");
                case "controls": case "ai": return new Answer("The arrow buttons and swipes steer the same snake. When AI play is enabled, either one returns control to you.", "controls");
                case "coins": return new Answer("ULTRA starts with 79 coins for the current UTC day. Later days are added when the app next opens.", "coins");
                case "score": return new Answer("Each apple adds 10 points. At 60, the game opens a handset scene.", "score");
                default: break;
            }
        }
        if (words(s, "help|what can you do|commands|topics"))
            return new Answer("Ask me about controls, scores, tips, boss mode, plans, codes, coins, or enabling AI play. Offline chat is focused on Snake.", "help");
        if (words(s, "bye|goodbye|see you"))
            return new Answer("See you on the next round!", "hello");
        return new Answer("I’m not sure how to answer that in offline chat. I can help with Snake controls, strategies, scores, boss mode, plans, and coins.", previous == null ? "help" : previous);
    }
}
