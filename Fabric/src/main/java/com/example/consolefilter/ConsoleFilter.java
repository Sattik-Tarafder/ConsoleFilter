package com.example.consolefilter;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class ConsoleFilter implements ModInitializer {
	public static final String MOD_ID = "consolefilter";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static final List<String> filterKeyword = new CopyOnWriteArrayList<>();
	public static volatile boolean saveFilteredLogs = true;

	@Override
	public void onInitialize() {
		LOGGER.info("ConsoleFilter Mod initialized");
		loadConfig();
	}

	public static synchronized void loadConfig() {
		Path configPath = Path.of("config", "consolefilter", "filter_config.txt");

		List<String> defaultConfig = Arrays.asList(
				"# Save filtered logs to logs/filtered.log (true/false)",
				"SaveFilteredLogs = true",
				"# Add the keywords you want to filter separated by commas",
				"Filters = [fell from a high place, drowned]"
		);

		List<String> defaultFilters = Arrays.asList("fell from a high place", "drowned");

		try {
			if (!Files.exists(configPath)) {
				Files.createDirectories(configPath.getParent());
				Files.write(configPath, defaultConfig);
			}

			List<String> lines = Files.readAllLines(configPath);
			boolean filterLoaded = false;

			for (String line : lines) {
				line = line.trim();

				if (line.startsWith("SaveFilteredLogs")) {
					int eq = line.indexOf('=');
					if (eq != -1) {
						String val = line.substring(eq + 1).trim();
						saveFilteredLogs = Boolean.parseBoolean(val);
					}
				} else if (line.startsWith("Filters")) {
					int start = line.indexOf('[');
					int end = line.indexOf(']');

					if (start != -1 && end != -1 && end > start) {
						String[] keywords = line.substring(start + 1, end).split(",");

						filterKeyword.clear();

						for (String keyword : keywords) {
							String trimmed = keyword.trim();
							if (!trimmed.isEmpty()) {
								filterKeyword.add(trimmed);
							}
						}
						filterLoaded = true;
						LOGGER.info("Filters loaded from config: {}", filterKeyword);
					} else {
						LOGGER.warn("'Filters' line malformed. Resetting config...");
					}
				}
			}

			if (!filterLoaded) {
				saveFilteredLogs = true;
				filterKeyword.clear();
				filterKeyword.addAll(defaultFilters);
				saveConfig();
				LOGGER.info("Config reset. Default filters applied: {}", filterKeyword);
			}

		} catch (IOException e) {
			LOGGER.error("Failed to read/create config file", e);
		}
	}

	public static synchronized void saveConfig() {
		Path configPath = Path.of("config", "consolefilter", "filter_config.txt");
		List<String> lines = Arrays.asList(
				"# Save filtered logs to logs/filtered.log (true/false)",
				"SaveFilteredLogs = " + saveFilteredLogs,
				"# Add the keywords you want to filter separated by commas",
				"Filters = [" + String.join(", ", filterKeyword) + "]"
		);

		try {
			if (configPath.getParent() != null && !Files.exists(configPath.getParent())) {
				Files.createDirectories(configPath.getParent());
			}
			Files.write(configPath, lines);
			LOGGER.info("Filters saved to config: {} (saveFilteredLogs={})", filterKeyword, saveFilteredLogs);
		} catch (IOException e) {
			LOGGER.error("Failed to save config file", e);
		}
	}

	public static void setSaveFilteredLogs(boolean enabled) {
		saveFilteredLogs = enabled;
		saveConfig();
	}

	public static boolean addFilter(String keyword) {
		if (keyword == null || keyword.isBlank()) {
			return false;
		}
		String trimmed = keyword.trim();
		if (!filterKeyword.contains(trimmed)) {
			filterKeyword.add(trimmed);
			saveConfig();
			return true;
		}
		return false;
	}

	public static boolean removeFilter(String keyword) {
		if (keyword == null) {
			return false;
		}
		String trimmed = keyword.trim();
		boolean removed = filterKeyword.remove(trimmed);
		if (removed) {
			saveConfig();
		}
		return removed;
	}

	public static void clearFilters() {
		filterKeyword.clear();
		saveConfig();
	}

	public static String testFilter(String message) {
		if (message == null) return null;
		for (String keyword : filterKeyword) {
			if (message.contains(keyword)) {
				return keyword;
			}
		}
		return null;
	}
}
