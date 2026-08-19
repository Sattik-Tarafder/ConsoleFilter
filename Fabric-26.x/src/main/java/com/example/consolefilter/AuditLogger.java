package com.example.consolefilter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class AuditLogger {
    private static final Logger LOGGER = LoggerFactory.getLogger(ConsoleFilter.MOD_ID);
    private static final Path LOG_FILE = Path.of("logs", "filtered.log");
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static BufferedWriter writer;

    public static synchronized void init() {
        try {
            if (!Files.exists(LOG_FILE.getParent())) {
                Files.createDirectories(LOG_FILE.getParent());
            }
            writer = Files.newBufferedWriter(LOG_FILE,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND,
                    StandardOpenOption.WRITE);
        } catch (IOException e) {
            LOGGER.error("Failed to initialize audit logger", e);
        }
    }

    public static synchronized void log(String message) {
        if (writer == null) {
            init();
        }
        if (writer != null) {
            try {
                String timestamp = LocalDateTime.now().format(FORMATTER);
                writer.write("[" + timestamp + "] [FILTERED] " + message);
                writer.newLine();
                writer.flush();
            } catch (IOException e) {
                LOGGER.error("Failed to write to audit log", e);
            }
        }
    }

    public static synchronized void close() {
        if (writer != null) {
            try {
                writer.flush();
                writer.close();
            } catch (IOException e) {
                LOGGER.error("Failed to close audit logger", e);
            }
            writer = null;
        }
    }
}
