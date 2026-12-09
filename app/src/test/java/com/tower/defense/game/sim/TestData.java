package com.tower.defense.game.sim;

import static org.junit.Assume.assumeTrue;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads the generated game data (app/src/main/assets/data) for JVM tests. That data is produced from the
 * user's own copy of the original SWF by reverse_engineering/tools/build_assets.sh and is not in the public
 * repository, so tests that need it are skipped (not failed) when it is missing.
 */
final class TestData {
    /** Gradle runs unit tests with the module directory (app/) as working directory. */
    static final File ASSETS = new File("src/main/assets");

    private static GameData data;
    private static Battle.AnimLengths lengths;

    private TestData() {
    }

    /** Skips the calling test when the generated data is not available. */
    static void assumeAvailable() {
        assumeTrue("generated game data missing (run reverse_engineering/tools/build_assets.sh)",
                new File(ASSETS, "data/units.json").isFile() && new File(ASSETS, "data/sprites.json").isFile());
    }

    static String read(String path) {
        try {
            return new String(Files.readAllBytes(new File(ASSETS, path).toPath()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static synchronized GameData gameData() {
        assumeAvailable();
        if (data == null) data = new GameData(TestData::read);
        return data;
    }

    /** Frame counts of the rendered animations, as BattleRenderer.frames() reports them in the app. */
    static synchronized Battle.AnimLengths animLengths() {
        assumeAvailable();
        if (lengths == null) {
            Map<String, Integer> n = new HashMap<>();
            JsonValue root = new JsonReader().parse(read("data/sprites.json"));
            for (JsonValue a = root.child; a != null; a = a.next) n.put(a.name, a.get("frames").size);
            lengths = name -> n.getOrDefault(name, 0);
        }
        return lengths;
    }
}
