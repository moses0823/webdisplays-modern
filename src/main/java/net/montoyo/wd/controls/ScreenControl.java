package net.montoyo.wd.controls;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.montoyo.wd.core.MissingPermissionException;
import net.montoyo.wd.entity.ScreenBlockEntity;
import net.montoyo.wd.utilities.data.BlockSide;

import java.util.Objects;
import java.util.function.Function;

public abstract class ScreenControl {
	private final Identifier id;
	
	public ScreenControl(Identifier id) {
		this.id = id;
	}
	
	public abstract void write(FriendlyByteBuf buf);
	public abstract void handleServer(BlockPos pos, BlockSide side, ScreenBlockEntity tes, ServerPlayer sender, Function<Integer, Boolean> permissionChecker) throws MissingPermissionException;
	public abstract void handleClient(BlockPos pos, BlockSide side, ScreenBlockEntity tes);
	
	public void checkPerms(int perms, Function<Integer, Boolean> checker, ServerPlayer player) throws MissingPermissionException {
		if (!checker.apply(perms)) {
			throw new MissingPermissionException(perms, Objects.requireNonNull(player));
		}
	}
	
	public final Identifier getId() {
		return id;
	}
}
