package com.backpackmod;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

/**
 * Pixel Villager Orb:
 * Captures and transports VILLAGERS ONLY — preserving their exact profession, level, XP, trades,
 * biome variant, and custom name. Respects Pixel Land Claim protection.
 */
public class PixelVillagerOrbItem extends Item {
    private static final String TAG_DATA = "pixel_villager_nbt";
    private static final String TAG_PROF = "pixel_villager_prof";
    private static final String TAG_LEVEL = "pixel_villager_lvl";
    private static final String TAG_NAME = "pixel_villager_name";

    public PixelVillagerOrbItem(Properties properties) {
        super(properties);
    }

    public static boolean hasVillager(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null && cd.copyTag().contains(TAG_DATA);
    }

    /** Called from UseEntityCallback when right-clicking a Villager with this orb. */
    public static InteractionResult tryCaptureVillager(ServerPlayer player, InteractionHand hand, Villager villager) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(ModRegistry.PIXEL_VILLAGER_ORB)) return InteractionResult.PASS;

        // Do not allow capturing Pixel Merchant NPCs
        if (villager.entityTags().contains(StoreSpawnerItem.MERCHANT_TAG)) {
            player.sendOverlayMessage(Component.translatable("message.backpackmod.villager_orb_merchant")
                    .withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        // Respect Pixel Land Claims so nobody steals another player's villagers
        if (!ClaimManager.canAttackEntity(player, villager)) {
            return InteractionResult.FAIL;
        }
        if (hasVillager(stack)) {
            player.sendOverlayMessage(Component.translatable("message.backpackmod.villager_orb_full")
                    .withStyle(ChatFormatting.YELLOW));
            return InteractionResult.FAIL;
        }

        ServerLevel level = player.level();
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        villager.saveWithoutId(out);
        CompoundTag entityTag = out.buildResult();
        entityTag.remove("Pos");
        entityTag.remove("Motion");
        entityTag.remove("UUID");

        CompoundTag wrapper = new CompoundTag();
        wrapper.put(TAG_DATA, entityTag);
        String prof = villager.getVillagerData().profession().unwrapKey()
                .map(k -> k.identifier().getPath()).orElse("none");
        wrapper.putString(TAG_PROF, prof);
        wrapper.putInt(TAG_LEVEL, villager.getVillagerData().level());
        if (villager.hasCustomName() && villager.getCustomName() != null) {
            wrapper.putString(TAG_NAME, villager.getCustomName().getString());
        }

        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(wrapper));
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);

        level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                villager.getX(), villager.getY() + 1.0, villager.getZ(), 18, 0.4, 0.5, 0.4, 0.05);
        level.playSound(null, villager.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7f, 1.35f);
        villager.discard();

        player.sendOverlayMessage(Component.translatable("message.backpackmod.villager_orb_captured",
                capitalize(prof), wrapper.getIntOr(TAG_LEVEL, 1)).withStyle(ChatFormatting.GREEN));
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        ItemStack stack = ctx.getItemInHand();
        if (!hasVillager(stack)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;

        BlockPos placePos = ctx.getClickedPos().relative(ctx.getClickedFace());
        if (!ClaimManager.canModify(sp, sl, placePos)) {
            return InteractionResult.FAIL;
        }

        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return InteractionResult.PASS;
        CompoundTag wrapper = cd.copyTag();
        OptionalTag: {
            var opt = wrapper.getCompound(TAG_DATA);
            if (opt.isEmpty()) return InteractionResult.FAIL;
            CompoundTag entityTag = opt.get();

            Villager v = EntityTypes.VILLAGER.create(sl, EntitySpawnReason.SPAWN_ITEM_USE);
            if (v == null) return InteractionResult.FAIL;

            var input = TagValueInput.create(ProblemReporter.DISCARDING, sl.registryAccess(), entityTag);
            v.load(input);
            v.setPos(placePos.getX() + 0.5, placePos.getY() + 0.05, placePos.getZ() + 0.5);
            v.setYRot(sp.getYRot() + 180.0f);
            v.setDeltaMovement(0, 0, 0);
            sl.addFreshEntity(v);

            stack.remove(DataComponents.CUSTOM_DATA);
            stack.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);

            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    placePos.getX() + 0.5, placePos.getY() + 1.0, placePos.getZ() + 0.5, 20, 0.4, 0.5, 0.4, 0.05);
            sl.playSound(null, placePos, SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 0.8f, 1.1f);
            sp.sendOverlayMessage(Component.translatable("message.backpackmod.villager_orb_released")
                    .withStyle(ChatFormatting.AQUA));
            break OptionalTag;
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        if (hasVillager(stack)) {
            CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
            CompoundTag tag = cd != null ? cd.copyTag() : new CompoundTag();
            String prof = capitalize(tag.getStringOr(TAG_PROF, "villager"));
            int lvl = tag.getIntOr(TAG_LEVEL, 1);
            String name = tag.getStringOr(TAG_NAME, "");
            if (!name.isEmpty()) {
                tooltip.accept(Component.translatable("tooltip.backpackmod.villager_orb_stored_named", name, prof, lvl)
                        .withStyle(ChatFormatting.GREEN));
            } else {
                tooltip.accept(Component.translatable("tooltip.backpackmod.villager_orb_stored", prof, lvl)
                        .withStyle(ChatFormatting.GREEN));
            }
            tooltip.accept(Component.translatable("tooltip.backpackmod.villager_orb_release_hint")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.accept(Component.translatable("tooltip.backpackmod.villager_orb_empty")
                    .withStyle(ChatFormatting.AQUA));
            tooltip.accept(Component.translatable("tooltip.backpackmod.villager_orb_only")
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return "Villager";
        return Character.toUpperCase(s.charAt(0)) + s.substring(1).replace('_', ' ');
    }
}
