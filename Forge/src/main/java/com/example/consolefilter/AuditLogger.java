package com.example.consolefilter;

import org.apache.logging.log4j.core.LogEvent;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AuditLogger {
    private static final Path AUDIT_LOG_PATH = Path.of("logs", "filtered.log");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final ExecutorService WRITER_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "ConsoleFilter-AuditWriter");
        thread.setDaemon(true);
        return thread;
    });

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            WRITER_EXECUTOR.shutdown();
        }, "ConsoleFilter-ShutdownHook"));
    }

    public static void record(LogEvent event, String matchingKeyword) {
        if (!ConsoleFilterMod.saveFilteredLogs) {
            return;
        }

        final String timestamp = LocalDateTime.now().format(DATE_FORMATTER);
        final String threadName = event.getThreadName() != null ? event.getThreadName() : Thread.currentThread().getName();
        final String level = event.getLevel() != null ? event.getLevel().name() : "INFO";
        final String loggerName = event.getLoggerName() != null ? event.getLoggerName() : "root";
        final String formattedMessage = event.getMessage() != null ? event.getMessage().getFormattedMessage() : "";
        final Throwable thrown = event.getThrown();

        WRITER_EXECUTOR.submit(() -> {
            try {
                if (AUDIT_LOG_PATH.getParent() != null && !Files.exists(AUDIT_LOG_PATH.getParent())) {
                    Files.createDirectories(AUDIT_LOG_PATH.getParent());
                }

                try (BufferedWriter writer = Files.newBufferedWriter(
                        AUDIT_LOG_PATH,
                        StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE,
                        StandardOpenOption.APPEND)) {

                    String line = String.format("[%s] [%s/%s] [%s] [FILTERED: \"%s\"]: %s",
                            timestamp, threadName, level, loggerName, matchingKeyword, formattedMessage);
                    writer.write(line);
                    writer.newLine();

                    if (thrown != null) {
                        StringWriter sw = new StringWriter();
                        thrown.printStackTrace(new PrintWriter(sw));
                        writer.write(sw.toString());
                    }
                }
            } catch (IOException e) {
                // Silently ignore or fallback without looping loggers
            }
        });
    }

    public static Path getLogPath() {
        return AUDIT_LOG_PATH;
    }
}
