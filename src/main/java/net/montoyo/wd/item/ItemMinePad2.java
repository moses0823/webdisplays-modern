/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 */

package net.montoyo.wd.item;

import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.montoyo.wd.WebDisplays;
import net.montoyo.wd.config.CommonConfig;
import net.montoyo.wd.core.CraftComponent;
import net.montoyo.wd.core.WDAdvancements;
import net.montoyo.wd.net.WDPackets;
import net.montoyo.wd.net.server_bound.C2SMessageMinepadUrl;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.util.UUID;

public class ItemMinePad2 extends Item implements WDItem {
    public ItemMinePad2(Properties properties) {
        super(properties.stacksTo(1));
    }

    private static CompoundTag tagOf(ItemStack is) {
        return is.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    private static void setTag(ItemStack is, CompoundTag tag) {
        is.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    private static String getURL(ItemStack is) {
        CompoundTag tag = tagOf(is);
        return tag.contains("PadURL") ? tag.getStringOr("PadURL", CommonConfig.Browser.homepage) : CommonConfig.Browser.homepage;
    }

    @Override
    @NotNull
    public InteractionResult use(Level world, Player ply, @NotNull InteractionHand hand) {
        ItemStack is = ply.getItemInHand(hand);
        CompoundTag tag = tagOf(is);

        if (ply.isShiftKeyDown()) {
            if (world.isClientSide())
                WebDisplays.PROXY.displaySetPadURLGui(is, getURL(is));

            return InteractionResult.SUCCESS;
        } else if (tag.contains("PadID")) {
            if (world.isClientSide())
                tag.read("PadID", UUIDUtil.CODEC).ifPresent(WebDisplays.PROXY::openMinePadGui);

            return InteractionResult.SUCCESS;
        } else {
            UUID uuid = UUID.randomUUID();
            String url = getURL(is);

            WDPackets.sendToServer(new C2SMessageMinepadUrl(uuid, url));

            tag.store("PadID", UUIDUtil.CODEC, uuid);
            setTag(is, tag);

            return InteractionResult.SUCCESS;
        }
    }

    @Nullable
    @Override
    public String getWikiName(@NotNull ItemStack is) {
        return is.getItem().getName(is).getString();
    }
}
