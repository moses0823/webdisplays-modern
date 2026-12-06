/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 *
 * Fabric port: every message is a CustomPacketPayload that keeps the original
 * ByteBuf serialization format.
 */

package net.montoyo.wd.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Player;

public abstract class WDPacket implements CustomPacketPayload {
	public WDPacket() {
	}

	public WDPacket(FriendlyByteBuf buf) {
	}

	public void write(FriendlyByteBuf buf) {
	}

	/**
	 * Called on the main thread. {@code sender} is the sending player for server-bound
	 * packets, and null for client-bound packets.
	 */
	public void handle(Player sender) {
	}

	public static <T extends WDPacket> StreamCodec<RegistryFriendlyByteBuf, T> codec(java.util.function.Function<FriendlyByteBuf, T> factory) {
		return CustomPacketPayload.codec((packet, buf) -> packet.write(buf), factory::apply);
	}
}
