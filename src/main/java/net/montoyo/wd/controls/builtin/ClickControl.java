package net.montoyo.wd.controls.builtin;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.Identifier;
import net.montoyo.wd.controls.ScreenControl;
import net.montoyo.wd.core.MissingPermissionException;
import net.montoyo.wd.entity.ScreenBlockEntity;
import net.montoyo.wd.utilities.data.BlockSide;
import net.montoyo.wd.utilities.math.Vector2i;

import java.util.function.Function;

public class ClickControl extends ScreenControl {
	public static final Identifier id = Identifier.parse("webdisplays:click");
	
	public enum ControlType {
		CLICK, MOVE, DOWN, UP
	}
	
	ControlType type;
	Vector2i coord;
	int button;
	
	public ClickControl(ControlType type, Vector2i coord) {
		this(type, coord, -1);
	}
	
	public ClickControl(ControlType type, Vector2i coord, int button) {
		super(id);
		this.type = type;
		this.coord = coord;
		this.button = button;
	}
	
	public ClickControl(FriendlyByteBuf buf) {
		super(id);
		type = ControlType.values()[buf.readByte()];
		coord = buf.readBoolean() ? new Vector2i(buf) : null;
		button = buf.readInt();
	}
	
	@Override
	public void write(FriendlyByteBuf buf) {
		buf.writeByte(type.ordinal());
		buf.writeBoolean(coord != null);

		if (coord != null)
			coord.writeTo(buf);

		buf.writeInt(button);
	}
	
	@Override
	public void handleServer(BlockPos pos, BlockSide side, ScreenBlockEntity tes, ServerPlayer sender, Function<Integer, Boolean> permissionChecker) throws MissingPermissionException {
		throw new RuntimeException("Cannot call click control on server");
	}
	
	@Override
	public void handleClient(BlockPos pos, BlockSide side, ScreenBlockEntity tes) {
		if (coord != null)
			tes.handleMouseEvent(side, ClickControl.ControlType.MOVE, coord, -1);

		// -1 means "unspecified": such clicks are right clicks, like they always were.
		tes.handleMouseEvent(side, type, coord, button < 0 ? 1 : button);
	}
}
