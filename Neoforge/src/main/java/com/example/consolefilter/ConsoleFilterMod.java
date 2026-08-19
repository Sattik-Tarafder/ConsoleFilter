package com.example.consolefilter;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LoggerContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

@Mod("consolefilter")
@EventBusSubscriber(modid = "consolefilter", bus = EventBusSubscriber.Bus.GAME)
public class ConsoleFilterMod {
    public static final String MOD_ID = "consolefilter";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final List<String> filterKeyword = new CopyOnWriteArrayList<>();
    public static volatile boolean saveFilteredLogs = true;

    private static PrintWriter auditWriter = null;
    private static final Object auditLock = new Object();
    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public ConsoleFilterMod() {
        LOGGER.info("ConsoleFilter Mod initialized (NeoForge)");
        loadConfig();
        initAuditLogger();
        registerCommandListener();

        LoggerContext context = (LoggerContext) LogManager.getContext(false);
        context.getConfiguration().getRootLogger().addFilter(new LogFilter());
        context.updateLoggers();
    }

    private static void initAuditLogger() {
        try {
            Path gameDir = FMLPaths.GAMEDIR.get();
            Path logsDir = gameDir.resolve("logs");
            Files.createDirectories(logsDir);
            Path auditFile = logsDir.resolve("filtered.log");

            synchronized (auditLock) {
                if (auditWriter != null) {
                    try { auditWriter.close(); } catch (Throwable ignored) {}
                }
                BufferedWriter bw = Files.newBufferedWriter(auditFile, StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND, StandardOpenOption.WRITE);
                auditWriter = new PrintWriter(bw, true);
            }

            Runtime.getRuntime().addShutdownHook(new Thread(ConsoleFilterMod::closeAuditLogger, "ConsoleFilter-AuditLog-Closer"));
            LOGGER.info("ConsoleFilter audit logger initialized at: {}", auditFile);
        } catch (Throwable t) {
            LOGGER.error("Failed to initialize audit logger", t);
        }
    }

    public static void writeFilteredLog(String logMessage) {
        if (!saveFilteredLogs) return;
        synchronized (auditLock) {
            if (auditWriter != null) {
                String timestamp = LocalDateTime.now().format(TIMESTAMP_FORMAT);
                auditWriter.println("[" + timestamp + "] [FILTERED] " + logMessage);
            }
        }
    }

    public static void closeAuditLogger() {
        synchronized (auditLock) {
            if (auditWriter != null) {
                try {
                    auditWriter.flush();
                    auditWriter.close();
                } catch (Throwable ignored) {}
                auditWriter = null;
            }
        }
    }

    public static void loadConfig() {
        try {
            Path configDir = FMLPaths.CONFIGDIR.get().resolve("consolefilter");
            Files.createDirectories(configDir);
            Path configFile = configDir.resolve("filter_config.txt");

            List<String> defaultFilters = Arrays.asList("fell from a high place", "drowned");

            if (!Files.exists(configFile)) {
                saveConfigFile(configFile, defaultFilters, true);
                filterKeyword.clear();
                filterKeyword.addAll(defaultFilters);
                saveFilteredLogs = true;
                LOGGER.info("Default config created with filters: {}", filterKeyword);
                return;
            }

            List<String> lines = Files.readAllLines(configFile, StandardCharsets.UTF_8);
            boolean filterLoaded = false;
            boolean auditLoaded = false;

            for (String line : lines) {
                line = line.trim();

                if (line.startsWith("SaveFilteredLogs")) {
                    int eqIndex = line.indexOf('=');
                    if (eqIndex != -1) {
                        String val = line.substring(eqIndex + 1).trim();
                        saveFilteredLogs = Boolean.parseBoolean(val);
                        auditLoaded = true;
                    }
                } else if (line.startsWith("Filters")) {
                    int start = line.indexOf('[');
                    int end = line.lastIndexOf(']');

                    if (start != -1 && end != -1 && end > start) {
                        String content = line.substring(start + 1, end).trim();
                        filterKeyword.clear();
                        if (!content.isEmpty()) {
                            String[] keywords = content.split(",");
                            for (String keyword : keywords) {
                                String trimmed = keyword.trim();
                                if (!trimmed.isEmpty()) {
                                    filterKeyword.add(trimmed);
                                }
                            }
                        }
                        filterLoaded = true;
                        LOGGER.info("Filters loaded from config: {}", filterKeyword);
                    }
                }
            }

            if (!filterLoaded) {
                filterKeyword.clear();
                filterKeyword.addAll(defaultFilters);
                saveFilteredLogs = true;
                saveConfigFile(configFile, filterKeyword, saveFilteredLogs);
                LOGGER.info("Config reset to defaults: {}", filterKeyword);
            }
        } catch (IOException e) {
            LOGGER.error("Failed to load config file", e);
        }
    }

    public static void saveConfig() {
        try {
            Path configDir = FMLPaths.CONFIGDIR.get().resolve("consolefilter");
            Files.createDirectories(configDir);
            Path configFile = configDir.resolve("filter_config.txt");
            saveConfigFile(configFile, filterKeyword, saveFilteredLogs);
        } catch (IOException e) {
            LOGGER.error("Failed to save config file", e);
        }
    }

    private static void saveConfigFile(Path configFile, List<String> filters, boolean audit) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("# ConsoleFilter Configuration File\n");
        sb.append("# Add the keywords you want to filter separated by commas\n");
        sb.append("Filters = [");
        for (int i = 0; i < filters.size(); i++) {
            sb.append(filters.get(i));
            if (i < filters.size() - 1) {
                sb.append(", ");
            }
        }
        sb.append("]\n\n");
        sb.append("# Whether to save filtered logs to logs/filtered.log for auditing\n");
        sb.append("SaveFilteredLogs = ").append(audit).append("\n");

        Files.writeString(configFile, sb.toString(), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
    }

    @SubscribeEvent
    public static void onCommandRegister(RegisterCommandsEvent event) {
        ConsoleFilterCommand.register(event.getDispatcher());
    }

    @SuppressWarnings("unchecked")
    private void registerCommandListener() {
        try {
            java.util.function.Consumer<RegisterCommandsEvent> listener = event -> {
                ConsoleFilterCommand.register(event.getDispatcher());
            };
            try {
                Class<?> nfClass = Class.forName("net.neoforged.neoforge.common.NeoForge");
                java.lang.reflect.Field busField = nfClass.getField("EVENT_BUS");
                Object eventBus = busField.get(null);
                if (eventBus != null) {
                    for (java.lang.reflect.Method m : eventBus.getClass().getMethods()) {
                        if (m.getName().equals("addListener") && m.getParameterCount() == 1) {
                            m.invoke(eventBus, listener);
                            LOGGER.info("ConsoleFilter command listener registered via NeoForge.EVENT_BUS.addListener");
                            return;
                        }
                    }
                }
            } catch (Throwable ignored) {}

            LOGGER.debug("ConsoleFilter command listener using @EventBusSubscriber annotation");
        } catch (Throwable t) {
            LOGGER.error("Failed to register NeoForge command listener dynamically", t);
        }
    }
}

