/*
 * Copyright (C) 2019 BARBOTIN Nicolas
 *
 * Fabric port of PeripheralBlock.
 */

package net.montoyo.wd.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.montoyo.wd.core.DefaultPeripheral;
import net.montoyo.wd.entity.AbstractPeripheralBlockEntity;
import net.montoyo.wd.entity.ServerBlockEntity;
import net.montoyo.wd.item.ItemLinker;
import net.montoyo.wd.net.WDPackets;
import net.montoyo.wd.net.client_bound.S2CMessageCloseGui;
import net.montoyo.wd.utilities.Log;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class PeripheralBlock extends WDContainerBlock {
    protected final DefaultPeripheral type;

    public PeripheralBlock(Properties properties, DefaultPeripheral type) {
        super(properties);
        this.type = type;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        BlockEntityType.BlockEntitySupplier<? extends BlockEntity> cls = type.getTEClass();
        if (cls == null)
            return null;

        try {
            return cls.create(pos, state);
        } catch (Throwable t) {
            Log.errorEx("Couldn't instantiate peripheral TileEntity:", t);
        }

        return null;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @NotNull InteractionResult useItemOn(ItemStack stack, BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown())
            return InteractionResult.FAIL;

        if (stack.getItem() instanceof ItemLinker)
            return InteractionResult.FAIL;

        BlockEntity te = world.getBlockEntity(pos);

        if (te instanceof AbstractPeripheralBlockEntity apbe)
            return apbe.onRightClick(player, hand);
        else if (te instanceof ServerBlockEntity sbe) {
            sbe.onPlayerRightClick(player);
            return InteractionResult.SUCCESS;
        } else
            return InteractionResult.FAIL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    public void setPlacedBy(Level world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (world.isClientSide())
            return;

        if (placer instanceof Player player) {
            BlockEntity te = world.getBlockEntity(pos);

            if (te instanceof ServerBlockEntity sbe)
                sbe.setOwner(player);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level world, BlockPos pos, Block neighborType, Orientation orientation, boolean isMoving) {
        BlockEntity te = world.getBlockEntity(pos);
        if (te instanceof AbstractPeripheralBlockEntity apbe && orientation != null)
            apbe.onNeighborChange(neighborType, pos);
    }

    @Override
    public void playerDestroy(ServerLevel world, net.minecraft.server.level.ServerPlayer player, BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity, ItemStack tool) {
        WDPackets.sendToTracking(world, pos, new S2CMessageCloseGui(pos));
        super.playerDestroy(world, player, pos, state, blockEntity, tool);
    }

    @Override
    protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, net.minecraft.world.level.Explosion explosion, java.util.function.BiConsumer<ItemStack, BlockPos> onHit) {
        WDPackets.sendToTracking(level, pos, new S2CMessageCloseGui(pos));
        super.onExplosionHit(state, level, pos, explosion, onHit);
    }
}
