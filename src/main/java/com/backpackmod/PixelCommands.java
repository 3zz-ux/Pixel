package com.backpackmod;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Registers /pixel commands with strict separation between:
 * - Public commands (all players): shop, waystones, waystone (add/tp/list/remove), home, undo, help
 * - Creative / Admin-only commands (hidden & blocked for Survival players): config, set, reload, admin
 */
public final class PixelCommands {
    private static final SuggestionProvider<CommandSourceStack> KEY_SUGGESTIONS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(ModConfig.keys(), builder);

    public static boolean isCreativeOrAdmin(ServerPlayer player) {
        return player != null && (player.isCreative() || Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(player.createCommandSourceStack()));
    }

    public static boolean canUseAdminCommands(CommandSourceStack src) {
        if (src.getEntity() instanceof ServerPlayer sp) {
            return isCreativeOrAdmin(sp);
        }
        return Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(src);
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("pixel")
                // ===== PUBLIC COMMANDS (Survival & Creative) =====
                .then(Commands.literal("help")
                        .executes(ctx -> {
                            CommandSourceStack src = ctx.getSource();
                            src.sendSuccess(() -> Component.translatable("command.backpackmod.help_public_header")
                                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), false);
                            src.sendSuccess(() -> Component.translatable("command.backpackmod.help_public_lines")
                                    .withStyle(ChatFormatting.GRAY), false);
                            if (canUseAdminCommands(src)) {
                                src.sendSuccess(() -> Component.translatable("command.backpackmod.help_admin_header")
                                        .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), false);
                                src.sendSuccess(() -> Component.translatable("command.backpackmod.help_admin_lines")
                                        .withStyle(ChatFormatting.GRAY), false);
                            }
                            return 1;
                        }))
                .then(Commands.literal("shop")
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            PixelShopManager.openShop(player, 0, false);
                            return 1;
                        }))
                .then(Commands.literal("claim")
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            ClaimManager.openGui(player);
                            return 1;
                        }))
                .then(buildTeleportBranch("teleport"))
                .then(Commands.literal("waystones")
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            WaystoneManager.openGui(player);
                            return 1;
                        }))
                .then(Commands.literal("home")
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            WaystoneManager.openGui(player);
                            return 1;
                        }))
                .then(buildTeleportBranch("waystone"))
                .then(Commands.literal("undo")
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            return StructureBuilder.undoLast(player) ? 1 : 0;
                        }))
                .then(Commands.literal("menu")
                        .executes(ctx -> {
                            PixelSocialManager.openHub(ctx.getSource().getPlayerOrException(), PixelSocialPayloads.TAB_SETTINGS);
                            return 1;
                        }))
                .then(Commands.literal("settings")
                        .executes(ctx -> {
                            PixelSocialManager.openHub(ctx.getSource().getPlayerOrException(), PixelSocialPayloads.TAB_SETTINGS);
                            return 1;
                        }))
                .then(Commands.literal("guide")
                        .executes(ctx -> {
                            PixelSocialManager.openHub(ctx.getSource().getPlayerOrException(), PixelSocialPayloads.TAB_GUIDE);
                            return 1;
                        }))
                .then(Commands.literal("title")
                        .executes(ctx -> {
                            PixelSocialManager.openHub(ctx.getSource().getPlayerOrException(), PixelSocialPayloads.TAB_TITLE);
                            return 1;
                        }))
                .then(Commands.literal("clan")
                        .executes(ctx -> {
                            PixelSocialManager.openHub(ctx.getSource().getPlayerOrException(), PixelSocialPayloads.TAB_CLANS);
                            return 1;
                        })
                        .then(Commands.literal("chat")
                                .then(Commands.argument("message", StringArgumentType.greedyString())
                                        .executes(ctx -> {
                                            ClanManager.sendClanChat(ctx.getSource().getPlayerOrException(),
                                                    StringArgumentType.getString(ctx, "message"));
                                            return 1;
                                        })))
                        .then(Commands.literal("accept")
                                .executes(ctx -> {
                                    ClanManager.acceptInvite(ctx.getSource().getPlayerOrException());
                                    return 1;
                                }))
                        .then(Commands.literal("decline")
                                .executes(ctx -> {
                                    ClanManager.declineInvite(ctx.getSource().getPlayerOrException());
                                    return 1;
                                })))
                .then(Commands.literal("tpa")
                        .executes(ctx -> {
                            PixelSocialManager.openHub(ctx.getSource().getPlayerOrException(), PixelSocialPayloads.TAB_SOCIAL);
                            return 1;
                        })
                        .then(Commands.argument("player", StringArgumentType.word())
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    String name = StringArgumentType.getString(ctx, "player");
                                    ServerPlayer target = sp.level().getServer().getPlayerList().getPlayerByName(name);
                                    if (target == null) {
                                        ctx.getSource().sendFailure(Component.translatable("message.backpackmod.player_offline"));
                                        return 0;
                                    }
                                    PixelSocialManager.sendTpa(sp, target);
                                    return 1;
                                })))
                .then(Commands.literal("tpaccept")
                        .executes(ctx -> {
                            PixelSocialManager.acceptTpa(ctx.getSource().getPlayerOrException());
                            return 1;
                        }))
                .then(Commands.literal("tpdeny")
                        .executes(ctx -> {
                            PixelSocialManager.declineTpa(ctx.getSource().getPlayerOrException());
                            return 1;
                        }))
                .then(Commands.literal("duel")
                        .executes(ctx -> {
                            PixelSocialManager.openHub(ctx.getSource().getPlayerOrException(), PixelSocialPayloads.TAB_SOCIAL);
                            return 1;
                        })
                        .then(Commands.literal("accept")
                                .executes(ctx -> {
                                    PixelSocialManager.acceptDuel(ctx.getSource().getPlayerOrException());
                                    return 1;
                                }))
                        .then(Commands.literal("decline")
                                .executes(ctx -> {
                                    PixelSocialManager.declineDuel(ctx.getSource().getPlayerOrException());
                                    return 1;
                                })))

                // ===== CREATIVE / ADMIN-ONLY COMMANDS (Anti-Cheat Separation) =====
                .then(Commands.literal("config")
                        .requires(PixelCommands::canUseAdminCommands)
                        .executes(ctx -> {
                            CommandSourceStack src = ctx.getSource();
                            src.sendSuccess(() -> Component.translatable("command.backpackmod.config_header"), false);
                            for (Map.Entry<String, Object> e : ModConfig.get().asMap().entrySet()) {
                                src.sendSuccess(() -> Component.literal(" - " + e.getKey() + " = " + e.getValue()), false);
                            }
                            return 1;
                        }))
                .then(Commands.literal("set")
                        .requires(PixelCommands::canUseAdminCommands)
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
                        .requires(PixelCommands::canUseAdminCommands)
                        .executes(ctx -> {
                            ModConfig.reload();
                            ctx.getSource().sendSuccess(() -> Component.translatable("command.backpackmod.reloaded"), true);
                            return 1;
                        }))
                .then(Commands.literal("admin")
                        .requires(PixelCommands::canUseAdminCommands)
                        .then(Commands.literal("editor")
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    ItemStack tool = new ItemStack(ModRegistry.PIXEL_SHOP_EDITOR);
                                    if (!player.getInventory().add(tool)) player.drop(tool, false);
                                    ctx.getSource().sendSuccess(() -> Component.translatable("command.backpackmod.admin_gave_editor"), false);
                                    return 1;
                                }))
                        .then(Commands.literal("shop")
                                .then(Commands.literal("edit")
                                        .executes(ctx -> {
                                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                                            PixelShopManager.openShop(player, 0, true);
                                            return 1;
                                        }))
                                .then(Commands.literal("reset")
                                        .executes(ctx -> {
                                            PixelShopManager.resetServerOffersToDefaults();
                                            ctx.getSource().sendSuccess(() -> Component.translatable("command.backpackmod.admin_shop_reset"), true);
                                            return 1;
                                        }))
                                .then(Commands.literal("clearmarket")
                                        .executes(ctx -> {
                                            int n = PixelShopManager.clearPlayerMarket();
                                            ctx.getSource().sendSuccess(() -> Component.translatable("command.backpackmod.admin_market_cleared", n), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("spawnmerchant")
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    StoreSpawnerItem.spawnMerchantNpc(
                                            player.level(),
                                            player.getX(), player.getY(), player.getZ(),
                                            player.getYRot());
                                    ctx.getSource().sendSuccess(() -> Component.translatable("command.backpackmod.admin_spawned_merchant"), true);
                                    return 1;
                                })))
        );
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> buildTeleportBranch(String literal) {
        return Commands.literal(literal)
                .executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    WaystoneManager.openGui(player);
                    return 1;
                })
                .then(Commands.literal("list")
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            List<WaystoneEntry> list = WaystoneManager.getVisibleFor(
                                    player.getStringUUID(), isCreativeOrAdmin(player));
                            if (list.isEmpty()) {
                                player.sendSystemMessage(Component.translatable("gui.backpackmod.waystone_empty"));
                                return 1;
                            }
                            player.sendSystemMessage(Component.translatable("command.backpackmod.waystone_list_header", list.size())
                                    .withStyle(ChatFormatting.AQUA));
                            for (WaystoneEntry e : list) {
                                player.sendSystemMessage(Component.literal(" - " + e.name() + " (" + Math.round(e.x()) + ", " + Math.round(e.y()) + ", " + Math.round(e.z()) + ")"));
                            }
                            return 1;
                        }))
                .then(Commands.literal("add")
                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String name = StringArgumentType.getString(ctx, "name");
                                    return WaystoneManager.addAtPlayer(player, name, false, false, null) != null ? 1 : 0;
                                })))
                .then(Commands.literal("tp")
                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String name = StringArgumentType.getString(ctx, "name");
                                    var found = WaystoneManager.findByNameForPlayer(name, player.getStringUUID(), isCreativeOrAdmin(player));
                                    if (found.isEmpty()) {
                                        ctx.getSource().sendFailure(Component.translatable("command.backpackmod.waystone_not_found", name));
                                        return 0;
                                    }
                                    return WaystoneManager.teleportTo(player, found.get()) ? 1 : 0;
                                })))
                .then(Commands.literal("remove")
                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String name = StringArgumentType.getString(ctx, "name");
                                    boolean admin = isCreativeOrAdmin(player);
                                    var found = WaystoneManager.findByNameForPlayer(name, player.getStringUUID(), admin);
                                    if (found.isEmpty() || !WaystoneManager.removeEntry(found.get().id(), player.getStringUUID(), admin)) {
                                        ctx.getSource().sendFailure(Component.translatable("command.backpackmod.waystone_not_found", name));
                                        return 0;
                                    }
                                    ctx.getSource().sendSuccess(() -> Component.translatable("command.backpackmod.waystone_removed", found.get().name()), false);
                                    return 1;
                                })));
    }

    private static String findCanonicalKey(String input) {
        for (String k : ModConfig.keys()) {
            if (k.equalsIgnoreCase(input)) return k;
        }
        return input;
    }

    private PixelCommands() {}
}
