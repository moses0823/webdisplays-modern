/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 */

package net.montoyo.wd.net;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.montoyo.wd.WebDisplays;
import net.montoyo.wd.net.client_bound.*;
import net.montoyo.wd.net.server_bound.*;

public final class WDPackets {
	private WDPackets() {
	}

	public static <T extends WDPacket> CustomPacketPayload.Type<T> type(String path) {
		return new CustomPacketPayload.Type<>(net.minecraft.resources.Identifier.fromNamespaceAndPath(WebDisplays.MODID, path));
	}

	/** Registers payload types and the server side receivers. */
	public static void registerCommon() {
		registerC2S(C2SMessageACQuery.TYPE, C2SMessageACQuery.CODEC);
		registerC2S(C2SMessageMiniservConnect.TYPE, C2SMessageMiniservConnect.CODEC);
		registerC2S(C2SMessageMinepadUrl.TYPE, C2SMessageMinepadUrl.CODEC);
		registerC2S(C2SMessageRedstoneCtrl.TYPE, C2SMessageRedstoneCtrl.CODEC);
		registerC2S(C2SMessageScreenCtrl.TYPE, C2SMessageScreenCtrl.CODEC);
		registerC2S(C2SMessageScreenDataRequest.TYPE, C2SMessageScreenDataRequest.CODEC);

		registerS2CType(S2CMessageACResult.TYPE, S2CMessageACResult.CODEC);
		registerS2CType(S2CMessageAddScreen.TYPE, S2CMessageAddScreen.CODEC);
		registerS2CType(S2CMessageCloseGui.TYPE, S2CMessageCloseGui.CODEC);
		registerS2CType(S2CMessageJSResponse.TYPE, S2CMessageJSResponse.CODEC);
		registerS2CType(S2CMessageMiniservKey.TYPE, S2CMessageMiniservKey.CODEC);
		registerS2CType(S2CMessageOpenGui.TYPE, S2CMessageOpenGui.CODEC);
		registerS2CType(S2CMessageScreenUpdate.TYPE, S2CMessageScreenUpdate.CODEC);
		registerS2CType(S2CMessageServerInfo.TYPE, S2CMessageServerInfo.CODEC);
	}

	/** Registers the client side receivers; must only be called on the client. */
	public static void registerClient() {
		registerS2CReceiver(S2CMessageACResult.TYPE);
		registerS2CReceiver(S2CMessageAddScreen.TYPE);
		registerS2CReceiver(S2CMessageCloseGui.TYPE);
		registerS2CReceiver(S2CMessageJSResponse.TYPE);
		registerS2CReceiver(S2CMessageMiniservKey.TYPE);
		registerS2CReceiver(S2CMessageOpenGui.TYPE);
		registerS2CReceiver(S2CMessageScreenUpdate.TYPE);
		registerS2CReceiver(S2CMessageServerInfo.TYPE);
	}

	private static <T extends WDPacket> void registerS2CType(CustomPacketPayload.Type<T> type, StreamCodec<RegistryFriendlyByteBuf, T> codec) {
		PayloadTypeRegistry.clientboundPlay().register(type, codec);
	}

	private static <T extends WDPacket> void registerS2CReceiver(CustomPacketPayload.Type<T> type) {
		ClientPlayNetworking.registerGlobalReceiver(type, (payload, context) ->
				context.client().execute(() -> payload.handle(null)));
	}

	private static <T extends WDPacket> void registerC2S(CustomPacketPayload.Type<T> type, StreamCodec<RegistryFriendlyByteBuf, T> codec) {
		PayloadTypeRegistry.serverboundPlay().register(type, codec);
		ServerPlayNetworking.registerGlobalReceiver(type, (payload, context) ->
				context.server().execute(() -> payload.handle(context.player())));
	}

	public static void sendToServer(WDPacket packet) {
		ClientPlayNetworking.send(packet);
	}

	public static void sendToPlayer(ServerPlayer player, WDPacket packet) {
		ServerPlayNetworking.send(player, packet);
	}

	public static void sendToAll(WDPacket packet) {
		for (ServerPlayer player : PlayerLookup.all(WebDisplays.PROXY.getServer()))
			ServerPlayNetworking.send(player, packet);
	}

	public static void sendToTracking(Level level, BlockPos pos, WDPacket packet) {
		if (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel))
			return;

		for (ServerPlayer player : PlayerLookup.tracking(serverLevel, pos))
			ServerPlayNetworking.send(player, packet);
	}

	/**
	 * Same as {@link #sendToTracking(Level, BlockPos, WDPacket)}, but leaves one player out. Used for
	 * laser pointer events: the player holding the pointer already injects the mouse event into their
	 * own browser, so sending it back would deliver every click twice.
	 */
	public static void sendToTrackingExcept(Level level, BlockPos pos, WDPacket packet, net.minecraft.world.entity.player.Player except) {
		if (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel))
			return;

		for (ServerPlayer player : PlayerLookup.tracking(serverLevel, pos)) {
			if (player != except)
				ServerPlayNetworking.send(player, packet);
		}
	}
}
