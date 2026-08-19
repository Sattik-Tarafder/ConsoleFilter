package com.example.consolefilter;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ConsoleFilterCommand {
    public static final String MOD_ID = "consolefilter";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("consolefilter")
                .requires(source -> checkPermission(source, 2)) // OPs only
                .executes(context -> {
                    context.getSource().sendSuccess(() -> Component.literal("=== ConsoleFilter Commands ===").withStyle(ChatFormatting.GOLD), false);
                    context.getSource().sendSuccess(() -> Component.literal(" /consolefilter list ").withStyle(ChatFormatting.YELLOW).append(Component.literal("- Show active filters").withStyle(ChatFormatting.GRAY)), false);
                    context.getSource().sendSuccess(() -> Component.literal(" /consolefilter add <text> ").withStyle(ChatFormatting.YELLOW).append(Component.literal("- Add a filter").withStyle(ChatFormatting.GRAY)), false);
                    context.getSource().sendSuccess(() -> Component.literal(" /consolefilter remove <text> ").withStyle(ChatFormatting.YELLOW).append(Component.literal("- Remove a filter").withStyle(ChatFormatting.GRAY)), false);
                    context.getSource().sendSuccess(() -> Component.literal(" /consolefilter test <text> ").withStyle(ChatFormatting.YELLOW).append(Component.literal("- Test a message").withStyle(ChatFormatting.GRAY)), false);
                    context.getSource().sendSuccess(() -> Component.literal(" /consolefilter clear ").withStyle(ChatFormatting.YELLOW).append(Component.literal("- Clear all filters").withStyle(ChatFormatting.GRAY)), false);
                    context.getSource().sendSuccess(() -> Component.literal(" /consolefilter audit [on|off] ").withStyle(ChatFormatting.YELLOW).append(Component.literal("- Toggle/view audit logging").withStyle(ChatFormatting.GRAY)), false);
                    context.getSource().sendSuccess(() -> Component.literal(" /consolefilter reload ").withStyle(ChatFormatting.YELLOW).append(Component.literal("- Reload from config file").withStyle(ChatFormatting.GRAY)), false);
                    return 1;
                })
                .then(Commands.literal("audit")
                        .executes(context -> {
                            boolean enabled = ConsoleFilterMod.saveFilteredLogs;
                            context.getSource().sendSuccess(() -> Component.literal("[ConsoleFilter] Audit Logging: ")
                                    .append(Component.literal(enabled ? "ENABLED" : "DISABLED").withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED))
                                    .append(Component.literal(" (writing to ").withStyle(ChatFormatting.GRAY))
                                    .append(Component.literal("logs/filtered.log").withStyle(ChatFormatting.AQUA))
                                    .append(Component.literal(")").withStyle(ChatFormatting.GRAY)), false);
                            return 1;
                        })
                        .then(Commands.literal("on")
                                .executes(context -> {
                                    ConsoleFilterMod.setSaveFilteredLogs(true);
                                    context.getSource().sendSuccess(() -> Component.literal("[ConsoleFilter] Audit logging ENABLED (saving to logs/filtered.log)").withStyle(ChatFormatting.GREEN), true);
                                    return 1;
                                })
                        )
                        .then(Commands.literal("off")
                                .executes(context -> {
                                    ConsoleFilterMod.setSaveFilteredLogs(false);
                                    context.getSource().sendSuccess(() -> Component.literal("[ConsoleFilter] Audit logging DISABLED").withStyle(ChatFormatting.YELLOW), true);
                                    return 1;
                                })
                        )
                        .then(Commands.literal("enable")
                                .executes(context -> {
                                    ConsoleFilterMod.setSaveFilteredLogs(true);
                                    context.getSource().sendSuccess(() -> Component.literal("[ConsoleFilter] Audit logging ENABLED (saving to logs/filtered.log)").withStyle(ChatFormatting.GREEN), true);
                                    return 1;
                                })
                        )
                        .then(Commands.literal("disable")
                                .executes(context -> {
                                    ConsoleFilterMod.setSaveFilteredLogs(false);
                                    context.getSource().sendSuccess(() -> Component.literal("[ConsoleFilter] Audit logging DISABLED").withStyle(ChatFormatting.YELLOW), true);
                                    return 1;
                                })
                        )
                )
                .then(Commands.literal("list")
                        .executes(context -> {
                            int count = ConsoleFilterMod.filterKeyword.size();
                            if (count == 0) {
                                context.getSource().sendSuccess(() -> Component.literal("[ConsoleFilter] No active filters.").withStyle(ChatFormatting.GRAY), false);
                                return 1;
                            }

                            context.getSource().sendSuccess(() -> Component.literal("=== ConsoleFilter Active Filters (" + count + ") ===").withStyle(ChatFormatting.GOLD), false);

                            for (int i = 0; i < count; i++) {
                                final int index = i;
                                final String filter = ConsoleFilterMod.filterKeyword.get(i);

                                MutableComponent line = Component.literal("  " + (index + 1) + ". ").withStyle(ChatFormatting.YELLOW);
                                line.append(Component.literal("\"" + filter + "\"").withStyle(ChatFormatting.WHITE));
                                line.append(Component.literal(" "));

                                String removeArg = filter.contains(" ") ? "\"" + filter + "\"" : filter;
                                ClickEvent clickEvent = createRunCommandClickEvent("/consolefilter remove " + removeArg);
                                HoverEvent hoverEvent = createShowTextHoverEvent(Component.literal("Click to remove \"" + filter + "\"").withStyle(ChatFormatting.RED));

                                MutableComponent removeBtn = Component.literal("[❌ Remove]").withStyle(style -> {
                                    var s = style.withColor(ChatFormatting.RED);
                                    if (clickEvent != null) s = s.withClickEvent(clickEvent);
                                    if (hoverEvent != null) s = s.withHoverEvent(hoverEvent);
                                    return s;
                                });

                                line.append(removeBtn);
                                context.getSource().sendSuccess(() -> line, false);
                            }
                            return 1;
                        })
                )
                .then(Commands.literal("add")
                        .then(Commands.argument("pattern", StringArgumentType.greedyString())
                                .executes(context -> {
                                    String pattern = StringArgumentType.getString(context, "pattern").trim();
                                    if (pattern.startsWith("\"") && pattern.endsWith("\"") && pattern.length() > 1) {
                                        pattern = pattern.substring(1, pattern.length() - 1).trim();
                                    }

                                    if (pattern.isEmpty()) {
                                        context.getSource().sendFailure(Component.literal("[ConsoleFilter] Filter pattern cannot be empty.").withStyle(ChatFormatting.RED));
                                        return 0;
                                    }

                                    final String finalPattern = pattern;
                                    boolean added = ConsoleFilterMod.addFilter(finalPattern);
                                    if (added) {
                                        context.getSource().sendSuccess(() -> Component.literal("[ConsoleFilter] Added filter: \"" + finalPattern + "\"").withStyle(ChatFormatting.GREEN), true);
                                        return 1;
                                    } else {
                                        context.getSource().sendFailure(Component.literal("[ConsoleFilter] Filter already exists: \"" + finalPattern + "\"").withStyle(ChatFormatting.YELLOW));
                                        return 0;
                                    }
                                })
                        )
                )
                .then(Commands.literal("remove")
                        .then(Commands.argument("pattern", StringArgumentType.greedyString())
                                .suggests((ctx, builder) -> {
                                    String remaining = builder.getRemainingLowerCase();
                                    for (String f : ConsoleFilterMod.filterKeyword) {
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
                                    boolean removed = ConsoleFilterMod.removeFilter(finalPattern);
                                    if (removed) {
                                        context.getSource().sendSuccess(() -> Component.literal("[ConsoleFilter] Removed filter: \"" + finalPattern + "\"").withStyle(ChatFormatting.GREEN), true);
                                        return 1;
                                    } else {
                                        context.getSource().sendFailure(Component.literal("[ConsoleFilter] Filter not found: \"" + finalPattern + "\"").withStyle(ChatFormatting.RED));
                                        return 0;
                                    }
                                })
                        )
                )
                .then(Commands.literal("clear")
                        .executes(context -> {
                            int count = ConsoleFilterMod.filterKeyword.size();
                            ConsoleFilterMod.clearFilters();
                            context.getSource().sendSuccess(() -> Component.literal("[ConsoleFilter] Cleared all " + count + " filter(s).").withStyle(ChatFormatting.GREEN), true);
                            return 1;
                        })
                )
                .then(Commands.literal("test")
                        .then(Commands.argument("message", StringArgumentType.greedyString())
                                .executes(context -> {
                                    String message = StringArgumentType.getString(context, "message");
                                    String matched = ConsoleFilterMod.testFilter(message);
                                    if (matched != null) {
                                        context.getSource().sendSuccess(() -> Component.literal("[ConsoleFilter] BLOCKED: Message matches active filter: \"" + matched + "\"").withStyle(ChatFormatting.RED), false);
                                    } else {
                                        context.getSource().sendSuccess(() -> Component.literal("[ConsoleFilter] ALLOWED: Message does not match any active filter.").withStyle(ChatFormatting.GREEN), false);
                                    }
                                    return 1;
                                })
                        )
                )
                .then(Commands.literal("reload")
                        .executes(context -> {
                            ConsoleFilterMod.loadConfig();
                            LOGGER.info("ConsoleFilter config reloaded by {}", context.getSource().getTextName());
                            context.getSource().sendSuccess(() -> Component.literal("[ConsoleFilter] Configuration reloaded (" + ConsoleFilterMod.filterKeyword.size() + " filters active).").withStyle(ChatFormatting.GREEN), true);
                            return 1;
                        })
                )
        );
    }

    @SuppressWarnings("unchecked")
    public static ClickEvent createRunCommandClickEvent(String command) {
        try {
            return new ClickEvent(ClickEvent.Action.RUN_COMMAND, command);
        } catch (Throwable t) {
            try {
                for (Class<?> member : ClickEvent.class.getDeclaredClasses()) {
                    if (member.getSimpleName().equals("RunCommand")) {
                        return (ClickEvent) member.getConstructor(String.class).newInstance(command);
                    }
                }
            } catch (Throwable ignored) {}
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public static HoverEvent createShowTextHoverEvent(Component text) {
        try {
            return new HoverEvent(HoverEvent.Action.SHOW_TEXT, text);
        } catch (Throwable t) {
            try {
                for (Class<?> member : HoverEvent.class.getDeclaredClasses()) {
                    if (member.getSimpleName().equals("ShowText")) {
                        return (HoverEvent) member.getConstructor(Component.class).newInstance(text);
                    }
                }
            } catch (Throwable ignored) {}
        }
        return null;
    }

    public static boolean checkPermission(CommandSourceStack source, int level) {
        if (source == null) return false;
        try {
            for (java.lang.reflect.Method m : source.getClass().getMethods()) {
                if (m.getName().equals("hasPermission") || m.getName().equals("hasPermissionLevel")) {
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
