package com.NokiaOld.snake;

import org.junit.Test;
import static org.junit.Assert.*;

public class SnakeAccountsTest {
    @Test public void ownerCodeIsExactAndReserved() {
        assertTrue(SnakePasswords.ownerCode("TERMINAL222HR".toCharArray()));
        assertFalse(SnakePasswords.ownerCode("terminal222hr".toCharArray()));
        assertFalse(SnakePasswords.ownerCode("TERMINAL222H".toCharArray()));
        assertEquals("owner", SnakeAccounts.normalize(" Owner "));
        assertTrue(SnakeAccounts.owner("owner"));
        assertFalse(SnakeAccounts.validName("../owner"));
    }
    @Test public void passwordRecordsVerifyOnlyTheRightPassword() throws Exception {
        String record = SnakePasswords.hash("a long password".toCharArray(), SnakePasswords.SHA256);
        assertFalse(record.contains("a long password"));
        assertTrue(SnakePasswords.verify("a long password".toCharArray(), record));
        assertFalse(SnakePasswords.verify("wrong password".toCharArray(), record));
        assertFalse(SnakePasswords.verify("anything".toCharArray(), "bad:record"));
    }
}
