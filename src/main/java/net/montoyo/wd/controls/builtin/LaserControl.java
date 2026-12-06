package net.montoyo.wd.controls.builtin;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.montoyo.wd.controls.ScreenControl;
import net.montoyo.wd.core.MissingPermissionException;
import net.montoyo.wd.entity.ScreenBlockEntity;
import net.montoyo.wd.utilities.data.BlockSide;
import net.montoyo.wd.utilities.math.Vector2i;

import java.util.function.Function;

public class LaserControl extends ScreenControl {
	public static final Identifier id = Identifier.parse("webdisplays:laser");
	
	public enum ControlType {
		MOVE, DOWN, UP
	}
	
	ControlType type;
	Vector2i coord;
	int button;
	
	public LaserControl(ControlType type, Vector2i coord) {
		this(type, coord, -1);
	}
	
	public LaserControl(ControlType type, Vector2i coord, int button) {
		super(id);
		this.type = type;
		this.coord = coord;
		this.button = button;
	}
	
	public LaserControl(FriendlyByteBuf buf) {
		super(id);
		type = ControlType.values()[buf.readByte()];

		// -1 means "cursor move only"; without this default a MOVE packet would come back with
		// button 0 and the server would treat every cursor move as a mouse-up.
		button = -1;

		if (buf.readBoolean())
			coord = new Vector2i(buf);

		if (!type.equals(ControlType.MOVE))
			button = buf.readInt();
	}
	
	@Override
	public void write(FriendlyByteBuf buf) {
		buf.writeByte(type.ordinal());

		boolean hasCoord = type != ControlType.UP && coord != null;
		buf.writeBoolean(hasCoord);
		if (hasCoord) coord.writeTo(buf);

		if (type != ControlType.MOVE) buf.writeInt(button);
	}
	
	@Override
	public void handleServer(BlockPos pos, BlockSide side, ScreenBlockEntity tes, ServerPlayer sender, Function<Integer, Boolean> permissionChecker) throws MissingPermissionException {
		// feel like this makes sense, but I wanna get opinions first
//		checkPerms(ScreenRights.INTERACT, permissionChecker, sender);
		switch (type) {
			case UP -> tes.laserUp(side, sender, button);
			case DOWN -> tes.laserDownMove(side, sender, coord, true, button);
			case MOVE -> tes.laserDownMove(side, sender, coord, false, button);
		}
	}
	
	@Override
	public void handleClient(BlockPos pos, BlockSide side, ScreenBlockEntity tes) {
		if (coord != null)
			tes.handleMouseEvent(side, ClickControl.ControlType.MOVE, coord, -1);
		
		switch (type) {
			case UP -> tes.handleMouseEvent(side, ClickControl.ControlType.UP, coord, button);
			case DOWN -> tes.handleMouseEvent(side, ClickControl.ControlType.DOWN, coord, button);
		}
	}
}
