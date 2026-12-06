/*
 * Copyright (C) 2019 BARBOTIN Nicolas
 *
 * Fabric port of the keyboard block (left half).
 */

package net.montoyo.wd.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.montoyo.wd.core.DefaultPeripheral;
import net.montoyo.wd.entity.KeyboardBlockEntity;
import net.montoyo.wd.item.ItemLinker;
import net.montoyo.wd.net.WDPackets;
import net.montoyo.wd.net.client_bound.S2CMessageCloseGui;
import org.jetbrains.annotations.NotNull;

public class KeyboardBlockLeft extends PeripheralBlock {
    public static final EnumProperty<DefaultPeripheral> TYPE = EnumProperty.create("type", DefaultPeripheral.class);
    public static final EnumProperty<Direction> FACING = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

    public static final VoxelShape[] KEYBOARD_AABBS = new VoxelShape[]{
            // Indexed by facing.ordinal() - 2, i.e. NORTH, SOUTH, WEST, EAST (horizontal Direction
            // enum order). Each entry is the north-authored model box rotated by the same "y" value
            // its kb_left / kb_right blockstate variant uses, so shape and model stay aligned.
            Shapes.box(0.0, 0.0, 3.0 / 16, 1.0, 1.0 / 16.0, 1.0),          // north
            Shapes.box(0.0, 0.0, 0.0, 1.0, 1.0 / 16.0, 13 / 16.0),          // south
            Shapes.box(3.0 / 16, 0.0, 0.0, 1.0, 1.0 / 16.0, 1.0),           // west
            Shapes.box(0.0, 0.0, 0.0, 13 / 16.0, 1.0 / 16.0, 1.0),          // east
    };

    private static final Property<?>[] properties = new Property<?>[]{TYPE, FACING};

    public KeyboardBlockLeft(Properties properties) {
        super(properties, DefaultPeripheral.KEYBOARD);
        this.registerDefaultState(this.defaultBlockState().setValue(TYPE, DefaultPeripheral.KEYBOARD).setValue(FACING, Direction.NORTH));
    }

    public static KeyboardBlockEntity getTileEntity(BlockState state, Level world, BlockPos pos) {
        if (state.getBlock() instanceof KeyboardBlockLeft) {
            BlockEntity te = world.getBlockEntity(pos);
            if (te instanceof KeyboardBlockEntity kbe)
                return kbe;
        }

        BlockPos relative = pos.relative(KeyboardBlockLeft.mapDirection(state.getValue(FACING).getOpposite()));
        BlockState ns = world.getBlockState(relative);

        if (ns.getBlock() instanceof PeripheralBlock) {
            BlockEntity te = world.getBlockEntity(relative);
            if (te instanceof KeyboardBlockEntity kbe)
                return kbe;
        }

        return null;
    }

    public static Direction mapDirection(Direction facing) {
        return switch (facing) {
            case NORTH -> Direction.EAST;
            case EAST -> Direction.SOUTH;
            case SOUTH -> Direction.WEST;
            case WEST -> Direction.NORTH;
            default -> facing;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(properties);
    }

    @Override
    public void entityInside(BlockState state, Level world, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean isPrecise) {
        double rpos = (entity.getY() - ((double) pos.getY())) * 16.0;
        if (!world.isClientSide() && rpos >= 1.0 && rpos <= 2.0 && Math.random() < 0.25) {
            KeyboardBlockEntity tek = KeyboardBlockLeft.getTileEntity(state, world, pos);

            if (tek != null)
                tek.simulateCat(entity);
        }
    }

    @Override
    public @NotNull InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ItemLinker)
            return InteractionResult.PASS;

        KeyboardBlockEntity tek = KeyboardBlockLeft.getTileEntity(state, level, pos);
        if (tek != null)
            return tek.onRightClick(player, hand);

        return InteractionResult.PASS;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return KEYBOARD_AABBS[Math.max(0, state.getValue(FACING).ordinal() - 2)];
    }

    @Override
    public VoxelShape getOcclusionShape(BlockState arg) {
        return Shapes.empty();
    }

    private static void removeRightPiece(BlockState state, Level world, BlockPos pos) {
        BlockPos relative = pos.relative(KeyboardBlockLeft.mapDirection(state.getValue(FACING)));

        BlockState ns = world.getBlockState(relative);
        if (ns.getBlock() instanceof KeyboardBlockRight)
            world.setBlock(relative, Blocks.AIR.defaultBlockState(), 3);
    }

    public static void remove(BlockState state, Level world, BlockPos pos, boolean setState, boolean drop) {
        removeRightPiece(state, world, pos);
        if (setState)
            world.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        WDPackets.sendToTracking(world, pos, new S2CMessageCloseGui(pos));
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        remove(state, level, pos, false, false);
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }
}
