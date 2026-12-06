/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 *
 * Fabric port of the WebDisplays main class.
 */

package net.montoyo.wd;

import com.google.gson.Gson;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.montoyo.wd.config.ClientConfig;
import net.montoyo.wd.config.CommonConfig;
import net.montoyo.wd.miniserv.server.Server;
import net.montoyo.wd.net.WDPackets;
import net.montoyo.wd.net.client_bound.S2CMessageServerInfo;
import net.montoyo.wd.registry.WDRegistries;
import net.montoyo.wd.utilities.Log;
import net.montoyo.wd.utilities.serialization.Util;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class WebDisplays implements ModInitializer {
	public static final String MODID = "webdisplays";
	public static final Gson GSON = new Gson();
	public static final double PAD_RATIO = 59.0 / 30.0;

	/** Loopback HTTP server that hosts the bundled wd:// pages. */
	public static final int ASSET_SERVER_PORT = 27183;
	public static final String ASSET_SERVER_BASE = "http://127.0.0.1:" + ASSET_SERVER_PORT + "/";
	public static final String BLACKLIST_URL = ASSET_SERVER_BASE + "blacklisted.html";
	public static final String DEFAULT_PAGE = ASSET_SERVER_BASE + "main.html";
	public static final Identifier CAPABILITY = Identifier.fromNamespaceAndPath(MODID, "customdatacap");

	public static WebDisplays INSTANCE;
	public static SharedProxy PROXY = new SharedProxy();
	public static MinecraftServer SERVER;

	public double padResX;
	public double padResY;
	public double unloadDistance2;
	public double loadDistance2;
	public int miniservPort;
	public long miniservQuota;
	public float ytVolume;
	public float avDist100;
	public float avDist0;
	public Block blockScreen;

	public SoundEvent soundTyping;
	public SoundEvent soundUpgradeAdd;
	public SoundEvent soundUpgradeDel;
	public SoundEvent soundScreenCfg;
	public SoundEvent soundServer;
	public SoundEvent soundIronic;

	public int lastPadId = 0;
	private boolean miniservStarted = false;

	private static final Set<UUID> JOINED = new HashSet<>();

	public WebDisplays() {
		INSTANCE = this;
	}

	public static boolean isClient() {
		return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
	}

	@Override
	public void onInitialize() {
		PROXY = isClient() ? createClientProxy() : new SharedProxy();

		CommonConfig.init();
		if (isClient()) {
			ClientConfig.init();
			INSTANCE.padResY = ClientConfig.padResolution;
			INSTANCE.padResX = INSTANCE.padResY * PAD_RATIO;
			INSTANCE.loadDistance2 = ClientConfig.loadDistance * ClientConfig.loadDistance;
			INSTANCE.unloadDistance2 = ClientConfig.unloadDistance * ClientConfig.unloadDistance;
		}

		WDRegistries.init();
		WDPackets.registerCommon();

		soundTyping = WDRegistries.SOUND_TYPING;
		soundUpgradeAdd = WDRegistries.SOUND_UPGRADE_ADD;
		soundUpgradeDel = WDRegistries.SOUND_UPGRADE_DEL;
		soundScreenCfg = WDRegistries.SOUND_SCREEN_CFG;
		soundServer = WDRegistries.SOUND_SERVER;
		soundIronic = WDRegistries.SOUND_IRONIC;
		blockScreen = WDRegistries.SCREEN_BLOCK;

		ytVolume = 1.0f;
		avDist100 = 10.0f;
		avDist0 = 20.0f;

		registerEvents();
		PROXY.init();
	}

	/** Kept in its own method so a dedicated server never resolves client classes. */
	private static SharedProxy createClientProxy() {
		return net.montoyo.wd.client.ClientProxy.create();
	}

	private void registerEvents() {
		ServerLifecycleEvents.SERVER_STARTING.register(this::onServerStarting);
		ServerLifecycleEvents.SERVER_STOPPED.register(this::onServerStopped);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> onLogIn(handler.player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
				Server.getInstance().getClientManager().revokeClientKey(handler.player.getGameProfile().id()));

		ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
			String msg = message.signedContent().replaceAll("\\s+", " ").toLowerCase();
			StringBuilder sb = new StringBuilder(msg.length());
			for (int i = 0; i < msg.length(); i++) {
				char chr = msg.charAt(i);
				if (chr != '.' && chr != ',' && chr != ';' && chr != '!' && chr != '?' && chr != ':' && chr != '\'' && chr != '\"' && chr != '`')
					sb.append(chr);
			}

			if (sb.toString().equals("ironic he could save others from death but not himself")) {
				Player ply = sender;
				ply.level().playSound(null, ply.getX(), ply.getY(), ply.getZ(), soundIronic, SoundSource.PLAYERS, 1.0f, 1.0f);
			}
		});
	}

	private void onServerStarting(MinecraftServer server) {
		SERVER = server;
		File worldDir = FabricLoader.getInstance().getGameDir().toFile();
		File f = new File(worldDir, "wd_next.txt");

		if (f.exists()) {
			try (BufferedReader br = new BufferedReader(new FileReader(f))) {
				String idx = br.readLine();
				if (idx == null || idx.trim().isEmpty())
					throw new RuntimeException("Seems like the file is empty");

				lastPadId = Integer.parseInt(idx.trim());
			} catch (Throwable t) {
				Log.warningEx("Could not read last minePad ID from %s. I'm afraid this might break all minePads.", t, f.getAbsolutePath());
			}
		}

		if (miniservPort != 0 && !miniservStarted) {
			Server sv = Server.getInstance();
			sv.setPort(miniservPort);
			sv.setDirectory(new File(worldDir, "wd_filehost"));
			sv.start();
			miniservStarted = true;
		}
	}

	private void onServerStopped(MinecraftServer server) {
		try {
			File f = new File(FabricLoader.getInstance().getGameDir().toFile(), "wd_next.txt");
			try (BufferedWriter bw = new BufferedWriter(new FileWriter(f))) {
				bw.write(lastPadId + "\n");
			}
		} catch (Throwable t) {
			Log.warningEx("Could not save last minePad ID (%d). I'm afraid this might break all minePads.", t, lastPadId);
		}

		try {
			Server.getInstance().stopServer();
		} catch (Throwable t) {
			Log.warningEx("Could not stop the miniserv", t);
		}
		miniservStarted = false;
		SERVER = null;
	}

	private void onLogIn(ServerPlayer player) {
		if (!CommonConfig.joinMessage)
			return;

		if (JOINED.add(player.getUUID())) {
			Util.toast(player, ChatFormatting.LIGHT_PURPLE, "welcome1");
			Util.toast(player, ChatFormatting.LIGHT_PURPLE, "welcome2");
			Util.toast(player, ChatFormatting.LIGHT_PURPLE, "welcome3");
		}

		WDPackets.sendToPlayer(player, new S2CMessageServerInfo(miniservPort));
	}

	public static int getNextAvailablePadID() {
		return INSTANCE.lastPadId++;
	}

	public static boolean isSiteBlacklisted(String url) {
		try {
			URL url2 = new URL(Util.addProtocol(url));
			for (String str : CommonConfig.Browser.blacklist)
				if (str.equalsIgnoreCase(url2.getHost())) return true;
			return false;
		} catch (MalformedURLException ex) {
			return false;
		}
	}

	public static String applyBlacklist(String url) {
		return isSiteBlacklisted(url) ? BLACKLIST_URL : url;
	}

	/** Translates the legacy wd:// scheme to the bundled loopback asset server. */
	public static String translateUrl(String url) {
		if (url == null || url.isBlank())
			return DEFAULT_PAGE;

		// Guard against values that were corrupted into a human readable description.
		for (int i = 0; i < url.length(); i++)
			if (Character.isWhitespace(url.charAt(i)))
				return DEFAULT_PAGE;

		if (url.startsWith("mod://webdisplays/"))
			return ASSET_SERVER_BASE + url.substring("mod://webdisplays/".length());

		if (url.equals("wd://home") || url.equals("mod://webdisplays/home"))
			return DEFAULT_PAGE;

		return url;
	}
}
