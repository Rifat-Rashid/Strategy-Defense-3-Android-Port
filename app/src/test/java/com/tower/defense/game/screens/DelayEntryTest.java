package com.tower.defense.game.screens;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DelayEntryTest {

    private static DelayEntry typed(int start, String... keys) {
        DelayEntry e = new DelayEntry();
        e.open(start);
        for (String k : keys) e.press(k);
        return e;
    }

    @Test
    public void opensWithTheCurrentValueSelected() {
        DelayEntry e = typed(60);
        assertEquals("60", e.text());
        assertTrue(e.fresh());
        assertTrue(e.valid());
    }

    @Test
    public void firstDigitReplacesTheValue() {
        DelayEntry e = typed(60, "1", "2", "0");
        assertEquals("120", e.text());
        assertFalse(e.fresh());
        assertEquals(DelayEntry.Result.ACCEPT, e.press(DelayEntry.OK));
        assertEquals(120, e.value());
    }

    @Test
    public void deleteEditsTheCurrentValueInsteadOfReplacingIt() {
        DelayEntry e = typed(60, DelayEntry.DEL, "5");
        assertEquals("65", e.text());
    }

    @Test
    public void atMostThreeDigitsAndNoLeadingZero() {
        assertEquals("123", typed(60, "1", "2", "3", "4").text());
        assertEquals("5", typed(60, "0", "5").text());
    }

    @Test
    public void okOnlyAcceptsTenToOneHundredEighty() {
        assertEquals(DelayEntry.Result.EDITING, typed(60, "9").press(DelayEntry.OK));
        assertEquals(DelayEntry.Result.EDITING, typed(60, "1", "8", "1").press(DelayEntry.OK));
        assertEquals(DelayEntry.Result.EDITING, typed(60, DelayEntry.DEL, DelayEntry.DEL).press(DelayEntry.OK));
        assertEquals(DelayEntry.Result.ACCEPT, typed(60, "1", "0").press(DelayEntry.OK));
        assertEquals(DelayEntry.Result.ACCEPT, typed(60, "1", "8", "0").press(DelayEntry.OK));
    }

    @Test
    public void cancelAndUnknownKeys() {
        DelayEntry e = typed(60, "7");
        assertEquals(DelayEntry.Result.CANCEL, e.press(DelayEntry.CANCEL));
        assertEquals(DelayEntry.Result.EDITING, e.press("X"));
        assertEquals("7", e.text());
    }
}
