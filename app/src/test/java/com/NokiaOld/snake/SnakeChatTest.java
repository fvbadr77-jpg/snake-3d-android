package com.NokiaOld.snake;

import org.junit.Test;
import static org.junit.Assert.*;

public class SnakeChatTest {
    private final SnakeChat.Context context = new SnakeChat.Context(30, 80, SnakeAi.ULTRA, true);
    @Test public void answersGameQuestionsWithCurrentState() {
        assertTrue(SnakeChat.reply("What is my score?", null, context).text.contains("30"));
        assertTrue(SnakeChat.reply("How do I play?", null, context).text.contains("swipe"));
        assertTrue(SnakeChat.reply("Tell me about boss mode", null, context).text.contains("active"));
    }
    @Test public void remembersTopicForFollowUps() {
        SnakeChat.Answer first = SnakeChat.reply("Any tips?", null, context);
        SnakeChat.Answer next = SnakeChat.reply("Tell me more", first.topic, context);
        assertEquals("tips", next.topic);
        assertTrue(next.text.contains("tail"));
    }
    @Test public void explainsPlansAndOfflineLimits() {
        assertTrue(SnakeChat.reply("How do coins work?", null, context).text.contains("79"));
        assertTrue(SnakeChat.reply("What can you do?", null, context).text.contains("Offline"));
        assertTrue(SnakeChat.reply("An unrelated question about galaxies", null, context).text.contains("offline"));
    }
}
