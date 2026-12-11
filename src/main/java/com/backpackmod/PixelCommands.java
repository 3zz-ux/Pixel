package com.backpackmod;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Registers /pixel shop, /pixel sethome, /pixel home, /pixel undo, /pixel config, /pixel set, and /pixel reload. */
public final class PixelCommands {
    private static final SuggestionProvider<CommandSourceStack> KEY_SUGGESTIONS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(ModConfig.keys(), builder);

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("pixel")
                .then(Commands.literal("shop")
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            PixelShopMenu.open(player);
                            return 1;
                        }))
                .then(Commands.literal("sethome")
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            HomeTeleport.setHome(player);
                            return 1;
                        }))
                .then(Commands.literal("home")
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            return HomeTeleport.teleportHome(player) ? 1 : 0;
                        }))
                .then(Commands.literal("undo")
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            return StructureBuilder.undoLast(player) ? 1 : 0;
                        }))
                .then(Commands.literal("config")
                        .executes(ctx -> {
                            CommandSourceStack src = ctx.getSource();
                            src.sendSuccess(() -> Component.translatable("command.backpackmod.config_header"), false);
                            for (Map.Entry<String, Object> e : ModConfig.get().asMap().entrySet()) {
                                src.sendSuccess(() -> Component.literal(" - " + e.getKey() + " = " + e.getValue()), false);
                            }
                            return 1;
                        }))
                .then(Commands.literal("set")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("key", StringArgumentType.word())
                                .suggests(KEY_SUGGESTIONS)
                                .then(Commands.argument("value", StringArgumentType.word())
                                        .executes(ctx -> {
                                            String key = StringArgumentType.getString(ctx, "key");
                                            String val = StringArgumentType.getString(ctx, "value");
                                            ModConfig cfg = ModConfig.get();
                                            if (!cfg.setSetting(key, val)) {
                                                ctx.getSource().sendFailure(Component.translatable(
                                                        "command.backpackmod.set_invalid", key, val));
                                                return 0;
                                            }
                                            ModConfig.save();
                                            ctx.getSource().sendSuccess(() -> Component.translatable(
                                                    "command.backpackmod.set_success", key, cfg.asMap().getOrDefault(findCanonicalKey(key), val)), true);
                                            return 1;
                                        }))))
                .then(Commands.literal("reload")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(ctx -> {
                            ModConfig.reload();
                            ctx.getSource().sendSuccess(() -> Component.translatable("command.backpackmod.reloaded"), true);
                            return 1;
                        }))
        );
    }

    private static String findCanonicalKey(String input) {
        for (String k : ModConfig.keys()) {
            if (k.equalsIgnoreCase(input)) return k;
        }
        return input;
    }

    private PixelCommands() {}
}
