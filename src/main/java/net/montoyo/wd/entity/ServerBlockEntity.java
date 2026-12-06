/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 */

package net.montoyo.wd.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.montoyo.wd.WebDisplays;
import net.montoyo.wd.data.ServerData;
import net.montoyo.wd.utilities.serialization.NameUUIDPair;
import net.montoyo.wd.utilities.serialization.Util;

public class ServerBlockEntity extends BlockEntity {
    private NameUUIDPair owner;

    public ServerBlockEntity(BlockPos arg2, BlockState arg3) {
        super(net.montoyo.wd.registry.WDRegistries.SERVER_BLOCK_ENTITY, arg2, arg3);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);

        if (input.getString("OwnerName").isPresent()) {
            owner = new NameUUIDPair(
                    input.getStringOr("OwnerName", ""),
                    new java.util.UUID(input.getLongOr("OwnerMSB", 0L), input.getLongOr("OwnerLSB", 0L)));
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);

        if (owner != null) {
            output.putString("OwnerName", owner.name);
            output.putLong("OwnerMSB", owner.uuid.getMostSignificantBits());
            output.putLong("OwnerLSB", owner.uuid.getLeastSignificantBits());
        }
    }

    public void setOwner(Player ep) {
        owner = new NameUUIDPair(ep.getGameProfile());
        setChanged();
    }

    public void onPlayerRightClick(Player ply) {
        if (level.isClientSide())
            return;

        if (WebDisplays.INSTANCE.miniservPort == 0)
            Util.toast(ply, "noMiniserv");
        else if (owner != null && ply instanceof ServerPlayer)
            (new ServerData(getBlockPos(), owner)).sendTo((ServerPlayer) ply);
    }
}
