/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 */

package net.montoyo.wd.net.server_bound;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.montoyo.wd.core.ScreenRights;
import net.montoyo.wd.entity.RedstoneControlBlockEntity;
import net.montoyo.wd.entity.ScreenBlockEntity;
import net.montoyo.wd.net.WDPacket;
import net.montoyo.wd.net.WDPackets;
import net.montoyo.wd.utilities.math.Vector3i;
import net.montoyo.wd.utilities.serialization.Util;

public class C2SMessageRedstoneCtrl extends WDPacket {
	public static final CustomPacketPayload.Type<C2SMessageRedstoneCtrl> TYPE = WDPackets.type("redstone_ctrl");
	public static final StreamCodec<RegistryFriendlyByteBuf, C2SMessageRedstoneCtrl> CODEC = codec(C2SMessageRedstoneCtrl::new);

	private Vector3i pos;
	private String risingEdgeURL;
	private String fallingEdgeURL;

	public C2SMessageRedstoneCtrl() {
	}

	public C2SMessageRedstoneCtrl(Vector3i p, String r, String f) {
		pos = p;
		risingEdgeURL = r;
		fallingEdgeURL = f;
	}

	public C2SMessageRedstoneCtrl(FriendlyByteBuf buf) {
		super(buf);
		pos = new Vector3i(buf);
		risingEdgeURL = buf.readUtf();
		fallingEdgeURL = buf.readUtf();
	}

	@Override
	public void write(FriendlyByteBuf buf) {
		pos.writeTo(buf);
		buf.writeUtf(risingEdgeURL);
		buf.writeUtf(fallingEdgeURL);
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	@Override
	public void handle(Player sender) {
		if (!(sender instanceof ServerPlayer player))
			return;

		Level world = player.level();
		BlockPos blockPos = pos.toBlock();
		final double maxRange = player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE);

		if (player.distanceToSqr(blockPos.getX(), blockPos.getY(), blockPos.getZ()) > maxRange * maxRange)
			return;

		BlockEntity te = world.getBlockEntity(blockPos);
		if (!(te instanceof RedstoneControlBlockEntity redCtrl))
			return;

		if (!redCtrl.isScreenChunkLoaded()) {
			Util.toast(player, "chunkUnloaded");
			return;
		}

		ScreenBlockEntity tes = redCtrl.getConnectedScreen();
		if (tes == null)
			return;

		if ((tes.getScreen(redCtrl.getScreenSide()).rightsFor(player) & ScreenRights.CHANGE_URL) == 0)
			return;

		redCtrl.setURLs(risingEdgeURL, fallingEdgeURL);
	}
}
