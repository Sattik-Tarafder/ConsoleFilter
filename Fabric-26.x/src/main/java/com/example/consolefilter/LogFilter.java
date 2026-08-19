package com.example.consolefilter;

import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.filter.AbstractFilter;

public class LogFilter extends AbstractFilter {

    @Override
    public Result filter(LogEvent event) {
        if (event == null || event.getMessage() == null) {
            return Result.NEUTRAL;
        }

        String message = event.getMessage().getFormattedMessage();

        for (String keyword : ConsoleFilter.filterKeyword) {
            if (message.contains(keyword)) {
                if (ConsoleFilter.saveFilteredLogs) {
                    AuditLogger.log("[" + event.getThreadName() + "/" + event.getLevel() + "] (" + event.getLoggerName() + ") " + message);
                }
                return Result.DENY;
            }
        }

        return Result.NEUTRAL;
    }
}
