import java.nio.file.Files;
import java.nio.file.Path;

import de.omegazirkel.risingworld.MavenTemplate;
import de.omegazirkel.risingworld.template.PluginSettings;
import net.jiw.unity.runtime.PluginTimerManager;

/** Run with the packaged JAR, API and test fixtures only (no Maven dependencies). */
public class StandaloneSmoke {
    public static void main(String[] args) throws Exception {
        Path directory = Path.of("target/standalone");
        Files.createDirectories(directory.resolve("i18n"));
        for (String file : new String[] {"settings.default.json", "i18n/en.json", "i18n/de.json"}) {
            Files.copy(Path.of("dist/MavenTemplate", file), directory.resolve(file),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        for (int i = 0; i < 2; i++) {
            var plugin = new MavenTemplate();
            plugin.onEnable();
            var settings = PluginSettings.getInstance();
            if (settings.enableWelcomeMessage != (i == 1)) throw new AssertionError();
            Files.writeString(settings.worldFile(), "{\"enableWelcomeMessage\": " + (i == 0) + "}");
            Files.setLastModifiedTime(settings.worldFile(), java.nio.file.attribute.FileTime.fromMillis(123456 + i * 10000));
            PluginTimerManager.active.getTask().run();
            if (settings.enableWelcomeMessage != (i == 0)) throw new AssertionError();
            plugin.onDisable();
            if (PluginTimerManager.active != null) throw new AssertionError();
        }
    }
}
