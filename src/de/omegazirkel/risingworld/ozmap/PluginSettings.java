package de.omegazirkel.risingworld.ozmap;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

import de.omegazirkel.risingworld.OZMap;
import de.omegazirkel.risingworld.tools.OZLogger;
import de.omegazirkel.risingworld.tools.settings.AdminSettingsEntry;
import de.omegazirkel.risingworld.tools.settings.AdminSettingsType;
import de.omegazirkel.risingworld.tools.settings.JsonSettingsFile;
import de.omegazirkel.risingworld.tools.settings.SettingsFileEditor;
import net.risingworld.api.World;

public class PluginSettings {
	private static PluginSettings instance = null;

	private static OZMap plugin;

	private static OZLogger logger() {
		return OZLogger.getInstance(plugin.getName());
	}

	// Settings
	public boolean enableWelcomeMessage = false;
	public String mapTileUrl = "";
    public String sourceMode = "automatic";
    private boolean localApproved;

    public boolean localSource() {
        return "local".equals(sourceMode)
                || ("automatic".equals(sourceMode) && mapTileUrl.isBlank() && localApproved);
    }

    public String externalSource() {
        return ("automatic".equals(sourceMode) || "external".equals(sourceMode)) ? mapTileUrl : "";
    }

    public boolean selectSource(String mode) {
        if (!validMode(mode)) return false;
        if ("local".equals(mode)) {
            try {
                var values = new LinkedHashMap<>(JsonSettingsFile.loadFlat(settingsFile));
                values.put("sourceMode", mode);
                values.put("localApproved", "true");
                JsonSettingsFile.writeFlatAtomically(settingsFile, values);
            } catch (IOException failure) {
                logger().error("Cannot save map source: " + failure);
                return false;
            }
        } else if (!SettingsFileEditor.writeValue(settingsFile, "sourceMode", mode)) return false;
        initSettings(settingsFile.toString());
        return sourceMode.equals(mode);
    }

    private static boolean validMode(String mode) {
        return mode.matches("automatic|external|local|disabled");
    }
	public boolean completeMap;
	public int explorationRadius;
	public Set<String> exploredOnlyLayers = Set.of();

	public static Set<String> restrictions(String value) {
		if (value.isBlank()) return Set.of();
		var ids = new java.util.HashSet<String>();
		for (String key : value.split(",", -1)) {
			String id = "[a-z0-9][a-z0-9._-]{0,63}";
			if (!key.strip().matches(id + ":" + id)) return Set.of("*");
			ids.add(key.strip());
		}
		return Set.copyOf(ids);
	}
	public Runnable onChange = () -> {};
	private Path settingsFile;
	private java.util.Map<String, String> currentSettings = new LinkedHashMap<>();
	private java.util.Map<String, String> defaultSettings = new LinkedHashMap<>();

	// END Settings

	public static PluginSettings getInstance(OZMap p) {
		if (plugin != p) instance = null;
		plugin = p;
		return getInstance();
	}

	public static PluginSettings getInstance() {

		if (instance == null) {
			instance = new PluginSettings();
		}
		return instance;
	}

	private PluginSettings() {
	}

	public Path worldFile() {
		Path pluginPath = Path.of(plugin.getPath() != null ? plugin.getPath() : ".");
		return pluginPath.resolve("settings." + safeWorldName() + ".json");
	}

	public void initSettings() {
		initSettings(worldFile().toString());
	}

	// Standalone mode reads the same setting without linking the Tools editor.
	public void loadStandalone() {
		Path file = worldFile();
		Path defaults = file.resolveSibling("settings.default.json");
		try {
			if (Files.notExists(file) && Files.exists(defaults)) Files.copy(defaults, file);
			var settings = readJson(file);
			if (!settings.has("enableWelcomeMessage")) settings = readJson(defaults);
			enableWelcomeMessage = settings.has("enableWelcomeMessage")
					&& settings.get("enableWelcomeMessage").getAsBoolean();
		} catch (IOException | RuntimeException ex) {
			System.err.println("Cannot read " + file + ": " + ex.getMessage());
		}
	}

	private static com.google.gson.JsonObject readJson(Path file) throws IOException {
		return com.google.gson.JsonParser.parseString(Files.readString(file)).getAsJsonObject();
	}

	public void initSettings(String filePath) {
		onChange.run();
        sourceMode = "disabled";
		completeMap = false;
		exploredOnlyLayers = Set.of("*");
		mapTileUrl = "";
		explorationRadius = 0;
		settingsFile = Path.of(filePath);
		Path defaultSettingsFile = settingsFile.resolveSibling("settings.default.json");
		try {
			JsonSettingsFile.prepareWorldSettings(settingsFile);
			java.util.Map<String, String> settings = JsonSettingsFile.loadFlat(settingsFile);
			java.util.Map<String, String> defaults = JsonSettingsFile.loadFlat(defaultSettingsFile);

			int radius = Integer.parseInt(settings.getOrDefault("explorationRadius", "0"));
			explorationRadius = radius >= 0 && radius <= 5 ? radius : 0;
			exploredOnlyLayers = restrictions(settings.getOrDefault("exploredOnlyLayers", ""));
			localApproved = "true".equals(settings.get("localApproved"));
            String mode = settings.getOrDefault("sourceMode", "automatic");
            sourceMode = validMode(mode) ? mode : "disabled";
            mapTileUrl = settings.getOrDefault("mapTileUrl", "").strip();
			completeMap = "true".equals(settings.get("completeMap"));
			enableWelcomeMessage = settings.getOrDefault("enableWelcomeMessage",
					defaults.getOrDefault("enableWelcomeMessage", "false")).contentEquals("true");

			logger().info(plugin.getName() + " Plugin settings loaded");
			logger().info("Sending welcome message on login is: " + String.valueOf(enableWelcomeMessage));
			currentSettings = settings;
			defaultSettings = defaults;

		} catch (IOException ex) {
			logger().error("IOException on initSettings: " + ex.getMessage());
			ex.printStackTrace();
		} catch (NumberFormatException ex) {
			logger().error("NumberFormatException on initSettings: " + ex.getMessage());
			ex.printStackTrace();
		}
	}

	public List<AdminSettingsEntry> adminSettingsEntries() {
		return Arrays.asList(
				AdminSettingsEntry.group("playerMessages", "Player messages",
						"Messages sent directly to players by this plugin."),
				entry("enableWelcomeMessage", "Welcome message",
						"If true, this plugin sends a welcome message when a player joins.",
						AdminSettingsType.BOOLEAN),
				AdminSettingsEntry.group("terrain", text("terrain", "label"), text("terrain", "desc")),
				new AdminSettingsEntry("sourceMode", text("sourceMode", "label"), text("sourceMode", "desc"),
                        sourceMode, "automatic", AdminSettingsType.SELECT, false,
                        this::selectSource,
                        java.util.List.of("automatic", "local", "external", "disabled")),
                entry("mapTileUrl", AdminSettingsType.STRING),
				entry("completeMap", AdminSettingsType.BOOLEAN),
				entry("exploredOnlyLayers", AdminSettingsType.STRING),
				entry("explorationRadius", AdminSettingsType.INTEGER));
	}

	private String text(String key, String suffix) {
		return de.omegazirkel.risingworld.tools.I18n.getInstance(plugin)
				.get("tc.setting." + key.toLowerCase(java.util.Locale.ROOT) + "." + suffix);
	}

	private AdminSettingsEntry entry(String key, AdminSettingsType type) {
		return entry(key, text(key, "label"), text(key, "desc"), type);
	}

	private AdminSettingsEntry entry(String key, String label, String description, AdminSettingsType type) {
		return new AdminSettingsEntry(
				key,
				label,
				description,
				currentSettings.getOrDefault(key, defaultSettings.getOrDefault(key, "")),
				defaultSettings.getOrDefault(key, ""),
				type,
				false,
				value -> {
					if ("sourceMode".equals(key) && !validMode(value)) return false;
                    if ("explorationRadius".equals(key) && !value.matches("[0-5]"))
						return false;
					if ("exploredOnlyLayers".equals(key) && restrictions(value).contains("*"))
						return false;
					return SettingsFileEditor.writeValue(settingsFile, key, value);
				});
	}

	private static String safeWorldName() {
		String world;
		try {
			world = World.getName();
		} catch (LinkageError ex) {
			world = "default";
		}
		return (world == null || world.isBlank() ? "default" : world).replaceAll("[^A-Za-z0-9._-]", "_");
	}
}
