/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 */

package net.montoyo.wd.net.server_bound;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.montoyo.wd.miniserv.server.ClientManager;
import net.montoyo.wd.miniserv.server.Server;
import net.montoyo.wd.net.BufferUtils;
import net.montoyo.wd.net.WDPacket;
import net.montoyo.wd.net.WDPackets;
import net.montoyo.wd.net.client_bound.S2CMessageMiniservKey;

import java.util.Objects;

public class C2SMessageMiniservConnect extends WDPacket {
	public static final CustomPacketPayload.Type<C2SMessageMiniservConnect> TYPE = WDPackets.type("miniserv_connect");
	public static final StreamCodec<RegistryFriendlyByteBuf, C2SMessageMiniservConnect> CODEC = codec(C2SMessageMiniservConnect::new);

	private byte[] modulus;
	private byte[] exponent;

	public C2SMessageMiniservConnect(byte[] mod, byte[] exp) {
		modulus = mod;
		exponent = exp;
	}

	public C2SMessageMiniservConnect(FriendlyByteBuf buf) {
		super(buf);

		modulus = BufferUtils.readBytes(buf);
		exponent = BufferUtils.readBytes(buf);
	}

	@Override
	public void write(FriendlyByteBuf buf) {
		BufferUtils.writeBytes(buf, modulus);
		BufferUtils.writeBytes(buf, exponent);
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	@Override
	public void handle(Player sender) {
		if (!(sender instanceof ServerPlayer player))
			return;

		try {
			ClientManager cliMgr = Server.getInstance().getClientManager();
			byte[] encKey = cliMgr.encryptClientKey(Objects.requireNonNull(player.getGameProfile().id()), modulus, exponent);

			if (encKey != null)
				WDPackets.sendToPlayer(player, new S2CMessageMiniservKey(encKey));
		} catch (Throwable err) {
			err.printStackTrace();
			throw new RuntimeException(err);
		}
	}
}
