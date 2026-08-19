package com.example.consolefilter;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public class ConsoleFilterCommand {
    public static final String MOD_ID = "consolefilter";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("consolefilter")
                .requires(source -> checkPermission(source, 2))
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
                            String status = enabled ? "ENABLED" : "DISABLED";
                            ChatFormatting color = enabled ? ChatFormatting.GREEN : ChatFormatting.RED;
                            context.getSource().sendSuccess(() -> Component.literal("[ConsoleFilter] Audit logging (logs/filtered.log) is currently: ").withStyle(ChatFormatting.AQUA)
                                    .append(Component.literal(status).withStyle(color, ChatFormatting.BOLD)), false);
                            return 1;
                        })
                        .then(Commands.literal("on")
                                .executes(context -> {
                                    ConsoleFilterMod.saveFilteredLogs = true;
                                    ConsoleFilterMod.saveConfig();
                                    Component msg = Component.literal("[ConsoleFilter] Audit logging (logs/filtered.log) is now ").withStyle(ChatFormatting.AQUA)
                                            .append(Component.literal("ENABLED").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
                                    context.getSource().sendSuccess(() -> msg, false);
                                    notifyOtherOps(context.getSource(), msg);
                                    return 1;
                                })
                        )
                        .then(Commands.literal("off")
                                .executes(context -> {
                                    ConsoleFilterMod.saveFilteredLogs = false;
                                    ConsoleFilterMod.saveConfig();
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
                            List<String> filters = ConsoleFilterMod.filterKeyword;
                            if (filters.isEmpty()) {
                                context.getSource().sendSuccess(() -> Component.literal("[ConsoleFilter] No active filters.").withStyle(ChatFormatting.GRAY), false);
                                return 1;
                            }

                            context.getSource().sendSuccess(() -> Component.literal("=== Active Filters (" + filters.size() + ") ===").withStyle(ChatFormatting.GOLD), false);
                            for (int i = 0; i < filters.size(); i++) {
                                String keyword = filters.get(i);
                                int index = i + 1;

                                Component removeBtn = Component.literal(" [Remove]")
                                        .withStyle(style -> {
                                            Style s = style.withColor(ChatFormatting.RED);
                                            ClickEvent click = createRunCommandClickEvent("/consolefilter remove " + keyword);
                                            if (click != null) s = s.withClickEvent(click);
                                            HoverEvent hover = createShowTextHoverEvent(Component.literal("Click to remove: \"" + keyword + "\"").withStyle(ChatFormatting.RED));
                                            if (hover != null) s = s.withHoverEvent(hover);
                                            return s;
                                        });

                                Component line = Component.literal(index + ". ").withStyle(ChatFormatting.GRAY)
                                        .append(Component.literal("\"" + keyword + "\"").withStyle(ChatFormatting.WHITE))
                                        .append(removeBtn);

                                context.getSource().sendSuccess(() -> line, false);
                            }
                            return 1;
                        })
                )
                .then(Commands.literal("add")
                        .then(Commands.argument("filter", StringArgumentType.greedyString())
                                .executes(context -> {
                                    String filter = StringArgumentType.getString(context, "filter").trim();
                                    if (filter.isEmpty()) {
                                        context.getSource().sendFailure(Component.literal("[ConsoleFilter] Cannot add empty filter.").withStyle(ChatFormatting.RED));
                                        return 0;
                                    }

                                    if (ConsoleFilterMod.filterKeyword.contains(filter)) {
                                        context.getSource().sendFailure(Component.literal("[ConsoleFilter] Filter \"" + filter + "\" is already active.").withStyle(ChatFormatting.RED));
                                        return 0;
                                    }

                                    ConsoleFilterMod.filterKeyword.add(filter);
                                    ConsoleFilterMod.saveConfig();

                                    Component msg = Component.literal("[ConsoleFilter] Added filter: ").withStyle(ChatFormatting.GREEN)
                                            .append(Component.literal("\"" + filter + "\"").withStyle(ChatFormatting.WHITE));

                                    context.getSource().sendSuccess(() -> msg, false);
                                    notifyOtherOps(context.getSource(), msg);
                                    LOGGER.info("Filter added by {}: \"{}\"", context.getSource().getTextName(), filter);
                                    return 1;
                                })
                        )
                )
                .then(Commands.literal("remove")
                        .then(Commands.argument("filter", StringArgumentType.greedyString())
                                .suggests((context, builder) -> {
                                    String remaining = builder.getRemaining().toLowerCase();
                                    for (String f : ConsoleFilterMod.filterKeyword) {
                                        if (f.toLowerCase().startsWith(remaining)) {
                                            builder.suggest(f);
                                        }
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(context -> {
                                    String filter = StringArgumentType.getString(context, "filter").trim();
                                    if (!ConsoleFilterMod.filterKeyword.contains(filter)) {
                                        context.getSource().sendFailure(Component.literal("[ConsoleFilter] Filter \"" + filter + "\" not found in active filters.").withStyle(ChatFormatting.RED));
                                        return 0;
                                    }

                                    ConsoleFilterMod.filterKeyword.remove(filter);
                                    ConsoleFilterMod.saveConfig();

                                    Component msg = Component.literal("[ConsoleFilter] Removed filter: ").withStyle(ChatFormatting.YELLOW)
                                            .append(Component.literal("\"" + filter + "\"").withStyle(ChatFormatting.WHITE));

                                    context.getSource().sendSuccess(() -> msg, false);
                                    notifyOtherOps(context.getSource(), msg);
                                    LOGGER.info("Filter removed by {}: \"{}\"", context.getSource().getTextName(), filter);
                                    return 1;
                                })
                        )
                )
                .then(Commands.literal("test")
                        .then(Commands.argument("message", StringArgumentType.greedyString())
                                .executes(context -> {
                                    String message = StringArgumentType.getString(context, "message");
                                    String matchedKeyword = null;

                                    for (String keyword : ConsoleFilterMod.filterKeyword) {
                                        if (message.contains(keyword)) {
                                            matchedKeyword = keyword;
                                            break;
                                        }
                                    }

                                    if (matchedKeyword != null) {
                                        final String match = matchedKeyword;
                                        context.getSource().sendSuccess(() -> Component.literal("[ConsoleFilter] ")
                                                .withStyle(ChatFormatting.RED)
                                                .append(Component.literal("WOULD BE FILTERED").withStyle(ChatFormatting.RED, ChatFormatting.BOLD))
                                                .append(Component.literal(" (Matched keyword: \"" + match + "\")").withStyle(ChatFormatting.GRAY)), false);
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
                .then(Commands.literal("clear")
                        .executes(context -> {
                            int count = ConsoleFilterMod.filterKeyword.size();
                            ConsoleFilterMod.filterKeyword.clear();
                            ConsoleFilterMod.saveConfig();

                            Component msg = Component.literal("[ConsoleFilter] Cleared all (" + count + ") filters.").withStyle(ChatFormatting.YELLOW);
                            context.getSource().sendSuccess(() -> msg, false);
                            notifyOtherOps(context.getSource(), msg);
                            LOGGER.info("All filters cleared by {}", context.getSource().getTextName());
                            return 1;
                        })
                )
                .then(Commands.literal("reload")
                        .executes(context -> {
                            ConsoleFilterMod.loadConfig();
                            Component msg = Component.literal("[ConsoleFilter] Configuration reloaded (" + ConsoleFilterMod.filterKeyword.size() + " active filters).").withStyle(ChatFormatting.GREEN);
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
            if (player != senderEntity && server.getPlayerList().isOp(player.getGameProfile())) {
                player.sendSystemMessage(message);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static ClickEvent createRunCommandClickEvent(String command) {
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
    private static HoverEvent createShowTextHoverEvent(Component text) {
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
