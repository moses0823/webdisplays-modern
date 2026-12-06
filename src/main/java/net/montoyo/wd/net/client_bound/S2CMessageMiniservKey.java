/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 */

package net.montoyo.wd.net.client_bound;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.montoyo.wd.WebDisplays;
import net.montoyo.wd.miniserv.client.Client;
import net.montoyo.wd.net.BufferUtils;
import net.montoyo.wd.net.WDPacket;
import net.montoyo.wd.net.WDPackets;
import net.montoyo.wd.utilities.Log;

public class S2CMessageMiniservKey extends WDPacket {
	public static final CustomPacketPayload.Type<S2CMessageMiniservKey> TYPE = WDPackets.type("miniserv_key");
	public static final StreamCodec<RegistryFriendlyByteBuf, S2CMessageMiniservKey> CODEC = codec(S2CMessageMiniservKey::new);

	private byte[] encryptedKey;

	public S2CMessageMiniservKey(byte[] key) {
		encryptedKey = key;
	}

	public S2CMessageMiniservKey(FriendlyByteBuf buf) {
		super(buf);
		encryptedKey = BufferUtils.readBytes(buf);
	}

	@Override
	public void write(FriendlyByteBuf buf) {
		BufferUtils.writeBytes(buf, encryptedKey);
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	@Override
	public void handle(Player sender) {
		if (Client.getInstance().decryptKey(encryptedKey)) {
			Log.info("Successfully received and decrypted key, starting miniserv client...");
			WebDisplays.PROXY.startMiniservClient();
		}
	}
}
