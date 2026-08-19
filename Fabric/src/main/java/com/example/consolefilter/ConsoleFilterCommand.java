package com.example.consolefilter;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ConsoleFilterCommand {
    public static final String MOD_ID = "consolefilter";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("consolefilter")
                .requires(source -> checkPermission(source, 2))
                .executes(context -> {
                    context.getSource().sendFeedback(() -> Text.literal("=== ConsoleFilter Commands ===").formatted(Formatting.GOLD), false);
                    context.getSource().sendFeedback(() -> Text.literal(" /consolefilter list ").formatted(Formatting.YELLOW).append(Text.literal("- Show active filters").formatted(Formatting.GRAY)), false);
                    context.getSource().sendFeedback(() -> Text.literal(" /consolefilter add <text> ").formatted(Formatting.YELLOW).append(Text.literal("- Add a filter").formatted(Formatting.GRAY)), false);
                    context.getSource().sendFeedback(() -> Text.literal(" /consolefilter remove <text> ").formatted(Formatting.YELLOW).append(Text.literal("- Remove a filter").formatted(Formatting.GRAY)), false);
                    context.getSource().sendFeedback(() -> Text.literal(" /consolefilter test <text> ").formatted(Formatting.YELLOW).append(Text.literal("- Test a message").formatted(Formatting.GRAY)), false);
                    context.getSource().sendFeedback(() -> Text.literal(" /consolefilter clear ").formatted(Formatting.YELLOW).append(Text.literal("- Clear all filters").formatted(Formatting.GRAY)), false);
                    context.getSource().sendFeedback(() -> Text.literal(" /consolefilter audit [on|off] ").formatted(Formatting.YELLOW).append(Text.literal("- Toggle/view audit logging").formatted(Formatting.GRAY)), false);
                    context.getSource().sendFeedback(() -> Text.literal(" /consolefilter reload ").formatted(Formatting.YELLOW).append(Text.literal("- Reload from config file").formatted(Formatting.GRAY)), false);
                    return 1;
                })
                .then(CommandManager.literal("audit")
                        .executes(context -> {
                            boolean enabled = ConsoleFilter.saveFilteredLogs;
                            context.getSource().sendFeedback(() -> Text.literal("[ConsoleFilter] Audit Logging: ")
                                    .append(Text.literal(enabled ? "ENABLED" : "DISABLED").formatted(enabled ? Formatting.GREEN : Formatting.RED))
                                    .append(Text.literal(" (writing to ").formatted(Formatting.GRAY))
                                    .append(Text.literal("logs/filtered.log").formatted(Formatting.AQUA))
                                    .append(Text.literal(")").formatted(Formatting.GRAY)), false);
                            return 1;
                        })
                        .then(CommandManager.literal("on")
                                .executes(context -> {
                                    ConsoleFilter.setSaveFilteredLogs(true);
                                    context.getSource().sendFeedback(() -> Text.literal("[ConsoleFilter] Audit logging ENABLED (saving to logs/filtered.log)").formatted(Formatting.GREEN), true);
                                    return 1;
                                })
                        )
                        .then(CommandManager.literal("off")
                                .executes(context -> {
                                    ConsoleFilter.setSaveFilteredLogs(false);
                                    context.getSource().sendFeedback(() -> Text.literal("[ConsoleFilter] Audit logging DISABLED").formatted(Formatting.YELLOW), true);
                                    return 1;
                                })
                        )
                        .then(CommandManager.literal("enable")
                                .executes(context -> {
                                    ConsoleFilter.setSaveFilteredLogs(true);
                                    context.getSource().sendFeedback(() -> Text.literal("[ConsoleFilter] Audit logging ENABLED (saving to logs/filtered.log)").formatted(Formatting.GREEN), true);
                                    return 1;
                                })
                        )
                        .then(CommandManager.literal("disable")
                                .executes(context -> {
                                    ConsoleFilter.setSaveFilteredLogs(false);
                                    context.getSource().sendFeedback(() -> Text.literal("[ConsoleFilter] Audit logging DISABLED").formatted(Formatting.YELLOW), true);
                                    return 1;
                                })
                        )
                )
                .then(CommandManager.literal("list")
                        .executes(context -> {
                            int count = ConsoleFilter.filterKeyword.size();
                            if (count == 0) {
                                context.getSource().sendFeedback(() -> Text.literal("[ConsoleFilter] No active filters.").formatted(Formatting.GRAY), false);
                                return 1;
                            }

                            context.getSource().sendFeedback(() -> Text.literal("=== ConsoleFilter Active Filters (" + count + ") ===").formatted(Formatting.GOLD), false);

                            for (int i = 0; i < count; i++) {
                                final int index = i;
                                final String filter = ConsoleFilter.filterKeyword.get(i);

                                MutableText line = Text.literal("  " + (index + 1) + ". ").formatted(Formatting.YELLOW);
                                line.append(Text.literal("\"" + filter + "\"").formatted(Formatting.WHITE));
                                line.append(Text.literal(" "));

                                String removeArg = filter.contains(" ") ? "\"" + filter + "\"" : filter;
                                ClickEvent clickEvent = createRunCommandClickEvent("/consolefilter remove " + removeArg);
                                HoverEvent hoverEvent = createShowTextHoverEvent(Text.literal("Click to remove \"" + filter + "\"").formatted(Formatting.RED));

                                MutableText removeBtn = Text.literal("[❌ Remove]").styled(style -> {
                                    var s = style.withColor(Formatting.RED);
                                    if (clickEvent != null) s = s.withClickEvent(clickEvent);
                                    if (hoverEvent != null) s = s.withHoverEvent(hoverEvent);
                                    return s;
                                });

                                line.append(removeBtn);
                                context.getSource().sendFeedback(() -> line, false);
                            }
                            return 1;
                        })
                )
                .then(CommandManager.literal("add")
                        .then(CommandManager.argument("pattern", StringArgumentType.greedyString())
                                .executes(context -> {
                                    String pattern = StringArgumentType.getString(context, "pattern").trim();
                                    if (pattern.startsWith("\"") && pattern.endsWith("\"") && pattern.length() > 1) {
                                        pattern = pattern.substring(1, pattern.length() - 1).trim();
                                    }

                                    if (pattern.isEmpty()) {
                                        context.getSource().sendError(Text.literal("[ConsoleFilter] Filter pattern cannot be empty.").formatted(Formatting.RED));
                                        return 0;
                                    }

                                    final String finalPattern = pattern;
                                    boolean added = ConsoleFilter.addFilter(finalPattern);
                                    if (added) {
                                        context.getSource().sendFeedback(() -> Text.literal("[ConsoleFilter] Added filter: \"" + finalPattern + "\"").formatted(Formatting.GREEN), true);
                                        return 1;
                                    } else {
                                        context.getSource().sendError(Text.literal("[ConsoleFilter] Filter already exists: \"" + finalPattern + "\"").formatted(Formatting.YELLOW));
                                        return 0;
                                    }
                                })
                        )
                )
                .then(CommandManager.literal("remove")
                        .then(CommandManager.argument("pattern", StringArgumentType.greedyString())
                                .suggests((ctx, builder) -> {
                                    String remaining = builder.getRemainingLowerCase();
                                    for (String f : ConsoleFilter.filterKeyword) {
                                        if (f.toLowerCase().contains(remaining)) {
                                            builder.suggest(f.contains(" ") ? "\"" + f + "\"" : f);
                                        }
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(context -> {
                                    String pattern = StringArgumentType.getString(context, "pattern").trim();
                                    if (pattern.startsWith("\"") && pattern.endsWith("\"") && pattern.length() > 1) {
                                        pattern = pattern.substring(1, pattern.length() - 1).trim();
                                    }

                                    final String finalPattern = pattern;
                                    boolean removed = ConsoleFilter.removeFilter(finalPattern);
                                    if (removed) {
                                        context.getSource().sendFeedback(() -> Text.literal("[ConsoleFilter] Removed filter: \"" + finalPattern + "\"").formatted(Formatting.GREEN), true);
                                        return 1;
                                    } else {
                                        context.getSource().sendError(Text.literal("[ConsoleFilter] Filter not found: \"" + finalPattern + "\"").formatted(Formatting.RED));
                                        return 0;
                                    }
                                })
                        )
                )
                .then(CommandManager.literal("clear")
                        .executes(context -> {
                            int count = ConsoleFilter.filterKeyword.size();
                            ConsoleFilter.clearFilters();
                            context.getSource().sendFeedback(() -> Text.literal("[ConsoleFilter] Cleared all " + count + " filter(s).").formatted(Formatting.GREEN), true);
                            return 1;
                        })
                )
                .then(CommandManager.literal("test")
                        .then(CommandManager.argument("message", StringArgumentType.greedyString())
                                .executes(context -> {
                                    String message = StringArgumentType.getString(context, "message");
                                    String matched = ConsoleFilter.testFilter(message);
                                    if (matched != null) {
                                        context.getSource().sendFeedback(() -> Text.literal("[ConsoleFilter] BLOCKED: Message matches active filter: \"" + matched + "\"").formatted(Formatting.RED), false);
                                    } else {
                                        context.getSource().sendFeedback(() -> Text.literal("[ConsoleFilter] ALLOWED: Message does not match any active filter.").formatted(Formatting.GREEN), false);
                                    }
                                    return 1;
                                })
                        )
                )
                .then(CommandManager.literal("reload")
                        .executes(context -> {
                            ConsoleFilter.loadConfig();
                            LOGGER.info("ConsoleFilter config reloaded by {}", context.getSource().getName());
                            context.getSource().sendFeedback(() -> Text.literal("[ConsoleFilter] Configuration reloaded (" + ConsoleFilter.filterKeyword.size() + " filters active).").formatted(Formatting.GREEN), true);
                            return 1;
                        })
                )
        );
    }

    public static ClickEvent createRunCommandClickEvent(String command) {
        try {
            return new ClickEvent.RunCommand(command);
        } catch (Throwable t) {
            return null;
        }
    }

    public static HoverEvent createShowTextHoverEvent(Text text) {
        try {
            return new HoverEvent.ShowText(text);
        } catch (Throwable t) {
            return null;
        }
    }

    public static boolean checkPermission(ServerCommandSource source, int level) {
        if (source == null) return false;
        try {
            for (java.lang.reflect.Method m : source.getClass().getMethods()) {
                if (m.getName().equals("hasPermissionLevel") || m.getName().equals("hasPermission")) {
                    Class<?>[] pTypes = m.getParameterTypes();
                    if (pTypes.length == 1 && (pTypes[0] == int.class || pTypes[0] == Integer.class)) {
                        return (Boolean) m.invoke(source, level);
                    }
                }
            }
            for (java.lang.reflect.Method m : source.getClass().getMethods()) {
                if (m.getName().equals("hasPermission") && m.getParameterCount() == 1 && m.getParameterTypes()[0].isEnum()) {
                    Object[] enumConstants = m.getParameterTypes()[0].getEnumConstants();
                    if (enumConstants != null && enumConstants.length > level) {
                        return (Boolean) m.invoke(source, enumConstants[level]);
                    }
                }
            }
            return true;
        } catch (Throwable t) {
            return true;
        }
    }
}
