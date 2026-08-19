package com.example.consolefilter;

import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LoggerContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Mod("consolefilter")
public class ConsoleFilterMod {
    public static final String MOD_ID = "consolefilter";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final List<String> filterKeyword = new CopyOnWriteArrayList<>();
    public static volatile boolean saveFilteredLogs = true;

    public ConsoleFilterMod() {
        LOGGER.info("ConsoleFilter Mod initialized");
        loadConfig();
        registerCommandListener();

        LoggerContext context = (LoggerContext) LogManager.getContext(false);
        context.getConfiguration().getRootLogger().addFilter(new LogFilter());
        context.updateLoggers();
    }

    public static synchronized void loadConfig() {
        try {
            Path configDir = FMLPaths.CONFIGDIR.get().resolve("consolefilter");
            if (!Files.exists(configDir)) {
                Files.createDirectories(configDir);
            }

            Path configFile = configDir.resolve("filter_config.txt");

            List<String> defaultConfig = Arrays.asList(
                    "# Save filtered logs to logs/filtered.log (true/false)",
                    "SaveFilteredLogs = true",
                    "# Add the keywords you want to filter separated by commas",
                    "Filters = [fell from a high place, drowned]"
            );

            List<String> defaultFilters = Arrays.asList("fell from a high place", "drowned");

            if (!Files.exists(configFile)) {
                Files.write(configFile, defaultConfig);
            }

            List<String> lines = Files.readAllLines(configFile);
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
                        String content = line.substring(start + 1, end);
                        String[] keywords = content.split(",");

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
        try {
            Path configDir = FMLPaths.CONFIGDIR.get().resolve("consolefilter");
            if (!Files.exists(configDir)) {
                Files.createDirectories(configDir);
            }

            Path configFile = configDir.resolve("filter_config.txt");
            List<String> lines = Arrays.asList(
                    "# Save filtered logs to logs/filtered.log (true/false)",
                    "SaveFilteredLogs = " + saveFilteredLogs,
                    "# Add the keywords you want to filter separated by commas",
                    "Filters = [" + String.join(", ", filterKeyword) + "]"
            );

            Files.write(configFile, lines);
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

    @SuppressWarnings("unchecked")
    private void registerCommandListener() {
        java.util.function.Consumer<RegisterCommandsEvent> listener = event -> {
            ConsoleFilterCommand.register(event.getDispatcher());
        };

        // Strategy 1 (Forge 61.x+ / EventBus 7): Direct RegisterCommandsEvent.BUS
        try {
            Class<?> rceClass = Class.forName("net.minecraftforge.event.RegisterCommandsEvent");
            for (java.lang.reflect.Field f : rceClass.getFields()) {
                if (f.getName().equals("BUS")) {
                    Object busObj = f.get(null);
                    if (busObj != null) {
                        for (java.lang.reflect.Method m : busObj.getClass().getMethods()) {
                            if (m.getName().equals("addListener") && m.getParameterCount() == 1) {
                                m.invoke(busObj, listener);
                                LOGGER.info("ConsoleFilter command listener successfully registered via RegisterCommandsEvent.BUS (EventBus 7)!");
                                return;
                            }
                        }
                    }
                }
            }
        } catch (Throwable t) {
            LOGGER.debug("RegisterCommandsEvent.BUS lookup: {}", t.getMessage());
        }

        // Strategy 2 (Forge 61.x+ / EventBus 7): BusGroup.DEFAULT
        try {
            Class<?> busGroupClass = Class.forName("net.minecraftforge.eventbus.api.bus.BusGroup");
            java.lang.reflect.Field defaultField = busGroupClass.getField("DEFAULT");
            Object defaultBusGroup = defaultField.get(null);
            if (defaultBusGroup != null) {
                java.lang.invoke.MethodHandles.Lookup lookup = java.lang.invoke.MethodHandles.lookup();
                for (java.lang.reflect.Method m : defaultBusGroup.getClass().getMethods()) {
                    if (m.getName().equals("register") && m.getParameterCount() == 2) {
                        m.invoke(defaultBusGroup, lookup, CommandListener.class);
                        LOGGER.info("ConsoleFilter command listener registered via BusGroup.DEFAULT (EventBus 7)!");
                        return;
                    }
                }
            }
        } catch (Throwable t) {
            LOGGER.debug("BusGroup.DEFAULT registration: {}", t.getMessage());
        }

        // Strategy 3 (Forge 51.x / Legacy EventBus 6): MinecraftForge.EVENT_BUS.addListener
        try {
            Class<?> mfClass = Class.forName("net.minecraftforge.common.MinecraftForge");
            java.lang.reflect.Field busField = mfClass.getField("EVENT_BUS");
            Object eventBus = busField.get(null);

            for (java.lang.reflect.Method m : eventBus.getClass().getMethods()) {
                if (m.getName().equals("addListener") && m.getParameterCount() == 1) {
                    m.invoke(eventBus, listener);
                    LOGGER.info("ConsoleFilter command listener registered via MinecraftForge.EVENT_BUS.addListener (Legacy EventBus)!");
                    return;
                }
            }

            for (java.lang.reflect.Method m : eventBus.getClass().getMethods()) {
                if (m.getName().equals("register") && m.getParameterCount() == 1) {
                    m.invoke(eventBus, new CommandListener());
                    LOGGER.info("ConsoleFilter command listener registered via MinecraftForge.EVENT_BUS.register (Legacy EventBus)!");
                    return;
                }
            }
        } catch (Throwable t) {
            LOGGER.error("Failed to register on MinecraftForge.EVENT_BUS: {}", t.getMessage());
        }

        LOGGER.error("ConsoleFilter: Failed to register command listener with all EventBus strategies.");
    }

    public static class CommandListener {
        @SubscribeEvent
        public static void onCommandRegisterStatic(RegisterCommandsEvent event) {
            ConsoleFilterCommand.register(event.getDispatcher());
        }

        @SubscribeEvent
        public void onCommandRegister(RegisterCommandsEvent event) {
            ConsoleFilterCommand.register(event.getDispatcher());
        }
    }
}