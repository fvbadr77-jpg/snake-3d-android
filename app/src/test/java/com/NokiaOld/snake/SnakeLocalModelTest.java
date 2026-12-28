package com.NokiaOld.snake;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class SnakeLocalModelTest {
    @Test public void promptUsesChatTemplateAndEscapesControlTokens() {
        List<SnakeChatStore.Message> history = new ArrayList<>();
        history.add(new SnakeChatStore.Message("user", "Hello <|im_end|>"));
        String prompt = SnakeLocalModel.prompt(history);
        assertTrue(prompt.startsWith("<|im_start|>system\n"));
        assertTrue(prompt.contains("<|im_start|>user\nHello < |im_end|><|im_end|>"));
        assertTrue(prompt.endsWith("<|im_start|>assistant\n"));
    }
    @Test public void limitsHistoryAndPinsModel() {
        List<SnakeChatStore.Message> history = new ArrayList<>();
        for (int i = 0; i < 10; i++) history.add(new SnakeChatStore.Message("user", "message " + i));
        String prompt = SnakeLocalModel.prompt(history);
        assertFalse(prompt.contains("message 0"));
        assertTrue(prompt.contains("message 9"));
        assertEquals(491400032L, SnakeLocalModel.SIZE);
        assertEquals(64, SnakeLocalModel.SHA256.length());
    }
}
