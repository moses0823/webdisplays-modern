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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.montoyo.wd.entity.ScreenBlockEntity;
import net.montoyo.wd.net.WDPacket;
import net.montoyo.wd.net.WDPackets;
import net.montoyo.wd.net.client_bound.S2CMessageAddScreen;

/**
 * Sent by the client whenever it (re)creates a screen block entity, for example after joining
 * the world or after the chunk was reloaded. The server answers with the full screen data,
 * otherwise the client would only know about screens it saw being created.
 */
public class C2SMessageScreenDataRequest extends WDPacket {
	public static final CustomPacketPayload.Type<C2SMessageScreenDataRequest> TYPE = WDPackets.type("screen_data_request");
	public static final StreamCodec<RegistryFriendlyByteBuf, C2SMessageScreenDataRequest> CODEC = codec(C2SMessageScreenDataRequest::new);

	private BlockPos pos;

	public C2SMessageScreenDataRequest(BlockPos pos) {
		this.pos = pos;
	}

	public C2SMessageScreenDataRequest(FriendlyByteBuf buf) {
		super(buf);
		pos = buf.readBlockPos();
	}

	@Override
	public void write(FriendlyByteBuf buf) {
		buf.writeBlockPos(pos);
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	@Override
	public void handle(Player sender) {
		if (!(sender instanceof ServerPlayer player))
			return;

		if (player.level().getBlockEntity(pos) instanceof ScreenBlockEntity tes)
			WDPackets.sendToPlayer(player, new S2CMessageAddScreen(tes));
	}
}
