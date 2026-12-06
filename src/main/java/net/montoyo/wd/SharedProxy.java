/*
 * Copyright (C) 2019 BARBOTIN Nicolas
 *
 * Fabric port of the shared (server side safe) proxy.
 */

package net.montoyo.wd;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.montoyo.wd.core.HasAdvancement;
import net.montoyo.wd.core.JSServerRequest;
import net.montoyo.wd.controls.builtin.ClickControl;
import net.montoyo.wd.data.GuiData;
import net.montoyo.wd.entity.ScreenBlockEntity;
import net.montoyo.wd.entity.ScreenData;
import net.montoyo.wd.utilities.Log;
import net.montoyo.wd.utilities.browser.WDBrowser;
import net.montoyo.wd.utilities.data.BlockSide;
import net.montoyo.wd.utilities.data.Rotation;
import net.montoyo.wd.utilities.math.Vector2i;
import net.montoyo.wd.utilities.math.Vector3i;
import net.montoyo.wd.utilities.serialization.NameUUIDPair;
import org.joml.Vector3d;

import java.util.UUID;

public class SharedProxy {
	public void init() {
	}

	public void onCefInit() {
	}

	public Level getWorld() {
		return null;
	}

	public Level getWorld(net.minecraft.resources.ResourceKey<Level> dim) {
		MinecraftServer server = getServer();
		return server == null ? null : server.getLevel(dim);
	}

	public void enqueue(Runnable r) {
		MinecraftServer server = getServer();
		if (server != null)
			server.executeIfPossible(r);
		else
			r.run();
	}

	public void displayGui(GuiData data) {
		Log.error("Called SharedProxy.displayGui() on server side...");
	}

	public void trackScreen(ScreenBlockEntity tes, boolean track) {
	}

	public void onAutocompleteResult(NameUUIDPair[] pairs) {
	}

	public GameProfile[] getOnlineGameProfiles() {
		MinecraftServer server = getServer();
		if (server == null)
			return new GameProfile[0];

		return server.getPlayerList().getPlayers().stream().map(Player::getGameProfile).toArray(GameProfile[]::new);
	}

	public void screenUpdateResolutionInGui(Vector3i pos, BlockSide side, Vector2i res) {
	}

	public void screenUpdateRotationInGui(Vector3i pos, BlockSide side, Rotation rot) {
	}

	public void screenUpdateAutoVolumeInGui(Vector3i pos, BlockSide side, boolean av) {
	}

	public void displaySetPadURLGui(ItemStack is, String padURL) {
		Log.error("Called SharedProxy.displaySetPadURLGui() on server side...");
	}

	public void openMinePadGui(UUID padId) {
		Log.error("Called SharedProxy.openMinePadGui() on server side...");
	}

	public void handleJSResponseSuccess(int reqId, JSServerRequest type, byte[] data) {
		Log.error("Called SharedProxy.handleJSResponseSuccess() on server side...");
	}

	public void handleJSResponseError(int reqId, JSServerRequest type, int errCode, String err) {
		Log.error("Called SharedProxy.handleJSResponseError() on server side...");
	}

	public HasAdvancement hasClientPlayerAdvancement(net.minecraft.resources.Identifier rl) {
		return HasAdvancement.DONT_KNOW;
	}

	public MinecraftServer getServer() {
		return WebDisplays.SERVER;
	}

	public void setMiniservClientPort(int port) {
	}

	public void startMiniservClient() {
	}

	public boolean isMiniservDisabled() {
		return true;
	}

	public void closeGui(BlockPos bp, BlockSide bs) {
	}

	public void renderRecipes() {
	}

	public boolean isShiftDown() {
		return false;
	}

	/* ------------------------------- browser hooks (client only) ------------------------------- */

	public WDBrowser createBrowser(String url, int width, int height, ScreenBlockEntity be, BlockSide side) {
		return null;
	}

	public void browserMouse(WDBrowser browser, ClickControl.ControlType type, Vector2i pos, int button) {
	}

	public void browserType(WDBrowser browser, String text) {
	}

	public void browserInteract(ScreenBlockEntity tes, net.minecraft.world.phys.BlockHitResult hit, java.util.function.Consumer<Vector2i> func) {
	}

	public double distanceTo(ScreenBlockEntity tes, Vec3 position) {
		double dist = Double.POSITIVE_INFINITY;
		for (int i = 0; i < tes.screenCount(); i++) {
			ScreenData scrn = tes.getScreen(i);

			Vector3d pos = new Vector3d(
					scrn.side.right.x * scrn.size.x / 2d + scrn.size.y * scrn.side.up.x / 2d,
					scrn.side.right.y * scrn.size.x / 2d + scrn.size.y * scrn.side.up.y / 2d,
					scrn.side.right.z * scrn.size.x / 2d + scrn.size.y * scrn.side.up.z / 2d
			).add(tes.getBlockPos().getX(), tes.getBlockPos().getY(), tes.getBlockPos().getZ());

			double dist2 = position.distanceToSqr(pos.x, pos.y, pos.z);
			dist = Math.min(dist, dist2);
		}
		return dist;
	}
}
