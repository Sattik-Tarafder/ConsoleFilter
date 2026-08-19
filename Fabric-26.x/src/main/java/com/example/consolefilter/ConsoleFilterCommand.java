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
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ConsoleFilterCommand {
    public static final String MOD_ID = "consolefilter";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("consolefilter")
                .requires(source -> checkPermission(source, 2))
                .executes(context -> {
                    context.getSource().sendSuccess(() -> Component.literal("=== ConsoleFilter Commands ===").withStyle(ChatFormatting.GOLD), false);
                    context.getSource().sendSuccess(() -> Component.literal(" /consolefilter list ").withStyle(ChatFormatting.YELLOW).append(Component.literal("- Show active filters").withStyle(ChatFormatting.GRAY)), false);
                    context.getSource().sendSuccess(() -> Component.literal(" /consolefilter add <pattern> ").withStyle(ChatFormatting.YELLOW).append(Component.literal("- Add a filter").withStyle(ChatFormatting.GRAY)), false);
                    context.getSource().sendSuccess(() -> Component.literal(" /consolefilter remove <pattern> ").withStyle(ChatFormatting.YELLOW).append(Component.literal("- Remove a filter").withStyle(ChatFormatting.GRAY)), false);
                    context.getSource().sendSuccess(() -> Component.literal(" /consolefilter test <message> ").withStyle(ChatFormatting.YELLOW).append(Component.literal("- Test a message").withStyle(ChatFormatting.GRAY)), false);
                    context.getSource().sendSuccess(() -> Component.literal(" /consolefilter clear ").withStyle(ChatFormatting.YELLOW).append(Component.literal("- Clear all filters").withStyle(ChatFormatting.GRAY)), false);
                    context.getSource().sendSuccess(() -> Component.literal(" /consolefilter audit [on|off] ").withStyle(ChatFormatting.YELLOW).append(Component.literal("- Toggle/view audit logging").withStyle(ChatFormatting.GRAY)), false);
                    context.getSource().sendSuccess(() -> Component.literal(" /consolefilter reload ").withStyle(ChatFormatting.YELLOW).append(Component.literal("- Reload from config file").withStyle(ChatFormatting.GRAY)), false);
                    return 1;
                })
                .then(Commands.literal("audit")
                        .executes(context -> {
                            boolean enabled = ConsoleFilter.saveFilteredLogs;
                            String status = enabled ? "ENABLED" : "DISABLED";
                            ChatFormatting color = enabled ? ChatFormatting.GREEN : ChatFormatting.RED;
                            context.getSource().sendSuccess(() -> Component.literal("[ConsoleFilter] Audit logging (logs/filtered.log) is currently: ").withStyle(ChatFormatting.AQUA)
                                    .append(Component.literal(status).withStyle(color, ChatFormatting.BOLD)), false);
                            return 1;
                        })
                        .then(Commands.literal("on")
                                .executes(context -> {
                                    ConsoleFilter.setSaveFilteredLogs(true);
                                    Component msg = Component.literal("[ConsoleFilter] Audit logging (logs/filtered.log) is now ").withStyle(ChatFormatting.AQUA)
                                            .append(Component.literal("ENABLED").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
                                    context.getSource().sendSuccess(() -> msg, false);
                                    notifyOtherOps(context.getSource(), msg);
                                    return 1;
                                })
                        )
                        .then(Commands.literal("off")
                                .executes(context -> {
                                    ConsoleFilter.setSaveFilteredLogs(false);
                                    Component msg = Component.literal("[ConsoleFilter] Audit logging (logs/filtered.log) is now ").withStyle(ChatFormatting.AQUA)
                                            .append(Component.literal("DISABLED").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                                    context.getSource().sendSuccess(() -> msg, false);
                                    notifyOtherOps(context.getSource(), msg);
                                    return 1;
                                })
                        )
                )
                .then(Commands.literal("list")
                        .executes(context -> {
                            int count = ConsoleFilter.filterKeyword.size();
                            if (count == 0) {
                                context.getSource().sendSuccess(() -> Component.literal("[ConsoleFilter] No active filters.").withStyle(ChatFormatting.GRAY), false);
                                return 1;
                            }

                            context.getSource().sendSuccess(() -> Component.literal("=== ConsoleFilter Active Filters (" + count + ") ===").withStyle(ChatFormatting.GOLD), false);

                            for (int i = 0; i < count; i++) {
                                final int index = i;
                                final String filter = ConsoleFilter.filterKeyword.get(i);

                                MutableComponent line = Component.literal("  " + (index + 1) + ". ").withStyle(ChatFormatting.YELLOW);
                                line.append(Component.literal("\"" + filter + "\"").withStyle(ChatFormatting.WHITE));
                                line.append(Component.literal(" "));

                                String removeArg = filter.contains(" ") ? "\"" + filter + "\"" : filter;
                                ClickEvent clickEvent = createRunCommandClickEvent("/consolefilter remove " + removeArg);
                                HoverEvent hoverEvent = createShowTextHoverEvent(Component.literal("Click to remove \"" + filter + "\"").withStyle(ChatFormatting.RED));

                                MutableComponent removeBtn = Component.literal("[❌ Remove]").withStyle(style -> {
                                    Style s = style.withColor(ChatFormatting.RED);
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
                                    boolean added = ConsoleFilter.addFilter(finalPattern);
                                    if (added) {
                                        Component msg = Component.literal("[ConsoleFilter] Added filter: \"" + finalPattern + "\"").withStyle(ChatFormatting.GREEN);
                                        context.getSource().sendSuccess(() -> msg, false);
                                        notifyOtherOps(context.getSource(), msg);
                                        LOGGER.info("Filter added by {}: \"{}\"", context.getSource().getTextName(), finalPattern);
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
                                    String remaining = builder.getRemaining().toLowerCase();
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
                                        Component msg = Component.literal("[ConsoleFilter] Removed filter: \"" + finalPattern + "\"").withStyle(ChatFormatting.GREEN);
                                        context.getSource().sendSuccess(() -> msg, false);
                                        notifyOtherOps(context.getSource(), msg);
                                        LOGGER.info("Filter removed by {}: \"{}\"", context.getSource().getTextName(), finalPattern);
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
                            int count = ConsoleFilter.filterKeyword.size();
                            ConsoleFilter.clearFilters();
                            Component msg = Component.literal("[ConsoleFilter] Cleared all (" + count + ") filter(s).").withStyle(ChatFormatting.GREEN);
                            context.getSource().sendSuccess(() -> msg, false);
                            notifyOtherOps(context.getSource(), msg);
                            LOGGER.info("All filters cleared by {}", context.getSource().getTextName());
                            return 1;
                        })
                )
                .then(Commands.literal("test")
                        .then(Commands.argument("message", StringArgumentType.greedyString())
                                .executes(context -> {
                                    String message = StringArgumentType.getString(context, "message");
                                    String matched = ConsoleFilter.testFilter(message);
                                    if (matched != null) {
                                        context.getSource().sendSuccess(() -> Component.literal("[ConsoleFilter] ")
                                                .withStyle(ChatFormatting.RED)
                                                .append(Component.literal("WOULD BE FILTERED").withStyle(ChatFormatting.RED, ChatFormatting.BOLD))
                                                .append(Component.literal(" (Matched keyword: \"" + matched + "\")").withStyle(ChatFormatting.GRAY)), false);
                                    } else {
                                        context.getSource().sendSuccess(() -> Component.literal("[ConsoleFilter] ")
                                                .withStyle(ChatFormatting.GREEN)
                                                .append(Component.literal("WOULD BE ALLOWED").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD))
                                                .append(Component.literal(" (No keywords matched)").withStyle(ChatFormatting.GRAY)), false);
                                    }
                                    return 1;
                                })
                        )
                )
                .then(Commands.literal("reload")
                        .executes(context -> {
                            ConsoleFilter.loadConfig();
                            Component msg = Component.literal("[ConsoleFilter] Configuration reloaded (" + ConsoleFilter.filterKeyword.size() + " filters active).").withStyle(ChatFormatting.GREEN);
                            context.getSource().sendSuccess(() -> msg, false);
                            notifyOtherOps(context.getSource(), msg);
                            LOGGER.info("ConsoleFilter configuration reloaded by {}", context.getSource().getTextName());
                            return 1;
                        })
                )
        );
    }

    private static void notifyOtherOps(CommandSourceStack source, Component message) {
        if (source == null) return;
        MinecraftServer server = source.getServer();
        if (server == null) return;
        net.minecraft.world.entity.Entity senderEntity = source.getEntity();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player != senderEntity && checkPermission(player.createCommandSourceStack(), 2)) {
                player.sendSystemMessage(message);
            }
        }
    }

    public static ClickEvent createRunCommandClickEvent(String command) {
        try {
            return new ClickEvent.RunCommand(command);
        } catch (Throwable t) {
            return null;
        }
    }

    public static HoverEvent createShowTextHoverEvent(Component text) {
        try {
            return new HoverEvent.ShowText(text);
        } catch (Throwable t) {
            return null;
        }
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
