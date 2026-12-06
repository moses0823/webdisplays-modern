package net.montoyo.wd.controls.builtin;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.montoyo.wd.controls.ScreenControl;
import net.montoyo.wd.core.MissingPermissionException;
import net.montoyo.wd.core.ScreenRights;
import net.montoyo.wd.entity.ScreenData;
import net.montoyo.wd.entity.ScreenBlockEntity;
import net.montoyo.wd.utilities.data.BlockSide;

import java.util.function.Function;

/**
 * TODO: I'm considering merging this with {@link ModifyFriendListControl} to make ManageScreenControl
 */
@Deprecated
public class ManageRightsAndUpdgradesControl extends ScreenControl {
	public static final Identifier id = Identifier.parse("webdisplays:mod_rights_upgrades");
	
	public enum ControlType {
		RIGHTS, UPGRADES
	}
	
	ControlType type;
	boolean adding;
	ItemStack toRemove;
	
	private int friendRights;
	private int otherRights;
	
	public ManageRightsAndUpdgradesControl(boolean adding, ItemStack toRemove) {
		super(id);
		this.adding = adding;
		type = ControlType.UPGRADES;
		this.toRemove = toRemove;
	}
	
	public ManageRightsAndUpdgradesControl(int friendRights, int otherRights) {
		super(id);
		type = ControlType.RIGHTS;
		this.friendRights = friendRights;
		this.otherRights = otherRights;
	}
	
	public ManageRightsAndUpdgradesControl(FriendlyByteBuf buf) {
		super(id);
		type = ControlType.values()[buf.readByte()];
		switch (type) {
			case UPGRADES -> {
				adding = buf.readBoolean();
				toRemove = net.montoyo.wd.net.BufferUtils.readItemStack(buf);
			}
			case RIGHTS -> {
				friendRights = buf.readInt();
				otherRights = buf.readInt();
			}
		}
	}
	
	@Override
	public void write(FriendlyByteBuf buf) {
		buf.writeByte(type.ordinal());
		switch (type) {
			case UPGRADES -> {
				buf.writeBoolean(adding);
				net.montoyo.wd.net.BufferUtils.writeItemStack(buf, toRemove);
			}
			case RIGHTS -> {
				buf.writeInt(friendRights);
				buf.writeInt(otherRights);
			}
		}
	}
	
	@Override
	public void handleServer(BlockPos pos, BlockSide side, ScreenBlockEntity tes, ServerPlayer sender, Function<Integer, Boolean> permissionChecker) throws MissingPermissionException {
		ServerPlayer player = sender;
		switch (type) {
			case UPGRADES -> {
				checkPerms(ScreenRights.MANAGE_UPGRADES, permissionChecker, sender);
				if (adding)
					throw new RuntimeException("Cannot add an upgrade from the client");
				else tes.removeUpgrade(side, toRemove, player);
			}
			case RIGHTS -> {
				ScreenData scr = tes.getScreen(side);
				
				int fr = scr.owner.uuid.equals(player.getGameProfile().id()) ? friendRights : scr.friendRights;
				int or = (scr.rightsFor(player) & ScreenRights.MANAGE_OTHER_RIGHTS) == 0 ? scr.otherRights : otherRights;
				
				if(scr.friendRights != fr || scr.otherRights != or)
					tes.setRights(player, side, fr, or);
			}
		}
	}
	
	@Override
	public void handleClient(BlockPos pos, BlockSide side, ScreenBlockEntity tes) {
		// Rights are only ever changed through the server, but upgrades must also be applied here:
		// the laser pointer, the redstone ports and the screen GUI all read the local upgrade list.
		// Without this the server knows about a freshly installed laser sensor while the player's own
		// client does not, so aiming the laser pointer at the screen did nothing at all.
		if (type != ControlType.UPGRADES)
			return;

		ScreenData scr = tes.getScreen(side);
		if (scr == null)
			return;

		if (adding) {
			if (!(toRemove.getItem() instanceof net.montoyo.wd.core.IUpgrade upgrade))
				return;

			for (ItemStack other : scr.upgrades) {
				if (upgrade.isSameUpgrade(toRemove, other))
					return;
			}

			ItemStack copy = toRemove.copy();
			copy.setCount(1);
			scr.upgrades.add(copy);
		} else {
			for (int i = 0; i < scr.upgrades.size(); i++) {
				ItemStack other = scr.upgrades.get(i);

				if (ItemStack.isSameItemSameComponents(other, toRemove)
						|| (toRemove.getItem() instanceof net.montoyo.wd.core.IUpgrade upgrade && upgrade.isSameUpgrade(toRemove, other))) {
					scr.upgrades.remove(i);
					break;
				}
			}
		}
	}
}
