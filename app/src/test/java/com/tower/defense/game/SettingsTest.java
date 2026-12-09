package com.tower.defense.game;

import static org.junit.Assert.assertEquals;

import com.badlogic.gdx.utils.Array;

import org.junit.Test;

public class SettingsTest {

    @Test
    public void validDelayKeepsTheOriginalRange() {
        assertEquals(10, Settings.validDelay(10));
        assertEquals(180, Settings.validDelay(180));
        assertEquals(60, Settings.validDelay(9));
        assertEquals(60, Settings.validDelay(181));
        assertEquals(60, Settings.validDelay(0));
        assertEquals(60, Settings.validDelay(-5));
    }

    @Test
    public void scoresRoundTrip() {
        Array<Settings.Score> list = new Array<>();
        Settings.insertScore(list, "ANA", "HARD", 1200, "CLASSIC", 5L);
        Settings.insertScore(list, "BO", "EASY", 300, "NEAR", 6L);
        Array<Settings.Score> back = Settings.parseScores(Settings.formatScores(list));
        assertEquals(2, back.size);
        assertEquals("ANA", back.get(0).name);
        assertEquals("HARD", back.get(0).level);
        assertEquals(1200, back.get(0).score);
        assertEquals("CLASSIC", back.get(0).map);
        assertEquals(5L, back.get(0).time);
        assertEquals("BO", back.get(1).name);
    }

    @Test
    public void scoresAreSortedHighestFirstAndCappedAtTen() {
        Array<Settings.Score> list = new Array<>();
        for (int k = 1; k <= 12; k++) Settings.insertScore(list, "P" + k, "NORMAL", k * 100, "CLASSIC", k);
        assertEquals(Settings.MAX_SCORES, list.size);
        assertEquals(1200, list.first().score);
        assertEquals(300, list.peek().score);
    }

    @Test
    public void equalScoresKeepInsertionOrder() {
        Array<Settings.Score> list = new Array<>();
        Settings.insertScore(list, "FIRST", "EASY", 500, "CLASSIC", 1);
        Settings.insertScore(list, "SECOND", "EASY", 500, "CLASSIC", 2);
        assertEquals("FIRST", list.get(0).name);
        assertEquals("SECOND", list.get(1).name);
    }

    @Test
    public void namesCannotBreakTheStorageFormat() {
        Array<Settings.Score> list = new Array<>();
        Settings.insertScore(list, " A|B\nC ", "EASY", 1, "CLASSIC", 1);
        Settings.insertScore(list, "   ", "EASY", 2, "CLASSIC", 2);
        assertEquals("PLAYER", list.get(0).name);
        assertEquals("A B C", list.get(1).name);
        assertEquals(2, Settings.parseScores(Settings.formatScores(list)).size);
    }

    @Test
    public void malformedStoredLinesAreSkipped() {
        String text = "ANA|HARD|100|CLASSIC|1\n"
                + "broken line\n"
                + "BO|EASY|notanumber|NEAR|2\n"
                + "\n"
                + "CY|EASY|50|NEAR|3\n";
        Array<Settings.Score> list = Settings.parseScores(text);
        assertEquals(2, list.size);
        assertEquals("CY", list.get(1).name);
    }
}
