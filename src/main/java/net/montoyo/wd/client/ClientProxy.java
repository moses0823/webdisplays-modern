/*
 * Copyright (C) 2019 BARBOTIN Nicolas
 *
 * Fabric port of the client proxy: MCEF Modern browser management, GUI opening,
 * input forwarding and the local asset web server used instead of the custom
 * wd:// scheme handler.
 */

package net.montoyo.wd.client;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import net.dimaskama.mcef.api.MCEFApi;
import net.dimaskama.mcef.api.MCEFBrowser;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.montoyo.wd.SharedProxy;
import net.montoyo.wd.WebDisplays;
import net.montoyo.wd.block.ScreenBlock;
import net.montoyo.wd.client.browser.BrowserTexture;
import net.montoyo.wd.client.browser.WDClientBrowser;
import net.montoyo.wd.client.gui.GuiKeyboard;
import net.montoyo.wd.client.gui.GuiMinePad;
import net.montoyo.wd.client.gui.GuiRedstoneCtrl;
import net.montoyo.wd.client.gui.GuiScreenConfig;
import net.montoyo.wd.client.gui.GuiServer;
import net.montoyo.wd.client.gui.GuiSetURL2;
import net.montoyo.wd.client.gui.WDScreen;
import net.montoyo.wd.client.renderers.ScreenRenderer;
import net.montoyo.wd.config.ClientConfig;
import net.montoyo.wd.core.DefaultUpgrade;
import net.montoyo.wd.controls.builtin.ClickControl;
import net.montoyo.wd.entity.ScreenBlockEntity;
import net.montoyo.wd.item.ItemLaserPointer;
import net.montoyo.wd.utilities.Multiblock;
import net.montoyo.wd.utilities.data.BlockSide;
import net.montoyo.wd.utilities.math.Vector3i;
import net.montoyo.wd.data.GuiData;
import net.montoyo.wd.data.KeyboardData;
import net.montoyo.wd.data.RedstoneCtrlData;
import net.montoyo.wd.data.ScreenConfigData;
import net.montoyo.wd.data.ServerData;
import net.montoyo.wd.data.SetURLData;
import net.montoyo.wd.entity.ScreenBlockEntity;
import net.montoyo.wd.entity.ScreenData;
import net.montoyo.wd.item.ItemMinePad2;
import net.montoyo.wd.miniserv.client.Client;
import net.montoyo.wd.net.WDPackets;
import net.montoyo.wd.registry.WDRegistries;
import net.montoyo.wd.utilities.Log;
import net.montoyo.wd.utilities.Multiblock;
import net.montoyo.wd.utilities.browser.WDBrowser;
import net.montoyo.wd.utilities.data.BlockSide;
import net.montoyo.wd.utilities.data.Rotation;
import net.montoyo.wd.utilities.math.Vector2i;
import net.montoyo.wd.utilities.math.Vector3i;
import net.montoyo.wd.utilities.serialization.NameUUIDPair;
import net.minecraft.world.item.component.CustomData;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public class ClientProxy extends SharedProxy {
	private static ClientProxy INSTANCE;

	public static ClientProxy create() {
		if (INSTANCE == null)
			INSTANCE = new ClientProxy();
		return INSTANCE;
	}

	public static ClientProxy get() {
		return INSTANCE;
	}

	public static final KeyMapping KEY_MOUSE = new KeyMapping("webdisplays.key.toggle_mouse", 82, KeyMapping.Category.MISC);
	private static boolean rDown = false;
	public static boolean mouseOn = false;

	private final Minecraft mc = Minecraft.getInstance();

	private final ArrayList<ScreenBlockEntity> screenTracking = new ArrayList<>();
	private int lastTracked = 0;
	private Screen nextScreen;

	private int miniservPort;
	private boolean msClientStarted;

	private int browserCounter = 0;
	private long lastCefWarn = 0L;
	private HttpServer assetServer;

	/** Placeholder texture drawn on screens whose browser does not exist (yet). */
	public static final Identifier FALLBACK_SCREEN_TEX = Identifier.fromNamespaceAndPath(WebDisplays.MODID, "fallback_screen");
	private static boolean fallbackRegistered;

	/**
	 * The placeholder uses a DynamicTexture, which needs the GPU device, so it must not be
	 * created during client init. Register it on first use (i.e. while rendering).
	 */
	public static Identifier fallbackTexture() {
		if (!fallbackRegistered) {
			fallbackRegistered = true;
			Minecraft.getInstance().getTextureManager().register(FALLBACK_SCREEN_TEX, BrowserTexture.fallback());
		}

		return FALLBACK_SCREEN_TEX;
	}

	/* ---------------------------------- MinePads ---------------------------------- */

	public class PadData {
		public final MCEFBrowser view;
		public final Identifier textureId;
		public final UUID id;
		public int activeCursor;
		private boolean isInHotbar;
		private long lastURLSent;

		private PadData(String url, UUID id) {
			String webUrl = WebDisplays.translateUrl(WebDisplays.applyBlacklist(url));
			MCEFBrowser browser = createRawBrowser(webUrl, (int) WebDisplays.INSTANCE.padResX, (int) WebDisplays.INSTANCE.padResY);
			Identifier texId = Identifier.fromNamespaceAndPath(WebDisplays.MODID, "pad/" + (browserCounter++));
			mc.getTextureManager().register(texId, new BrowserTexture(browser::getTextureView));

			this.view = browser;
			this.textureId = texId;
			this.id = id;
			isInHotbar = true;
		}

		public void updateTime() {
			lastURLSent = System.currentTimeMillis();
		}

		public long lastSent() {
			return lastURLSent;
		}
	}

	private final HashMap<UUID, PadData> padMap = new HashMap<>();
	private final ArrayList<PadData> padList = new ArrayList<>();
	private int minePadTickCounter = 0;

	/* ---------------------------------- Lifecycle ---------------------------------- */

	public void onInitializeClient() {
		WDPackets.registerClient();
		KeyMappingHelper.registerKeyMapping(KEY_MOUSE);
		BlockEntityRendererRegistry.register(WDRegistries.SCREEN_BLOCK_ENTITY, ScreenRenderer::new);

		MCEFApi.Initialization init = MCEFApi.initialize();
		init.getFuture().whenComplete((api, err) -> {
			if (err != null)
				Log.error("MCEF Modern initialization failed: %s", err.toString());
			else
				onCefInit();
		});

		startAssetServer();

		ClientTickEvents.END_CLIENT_TICK.register(client -> onTick());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> onDisconnect());

		// Laser pointer: when it is aimed at a screen that has the laser sensor upgrade, the click
		// belongs to the web page instead of the world (no block breaking, no item use).
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (hand != InteractionHand.MAIN_HAND || !(player.getItemInHand(hand).getItem() instanceof ItemLaserPointer))
				return InteractionResult.PASS;

			if (laserTarget(level, hit.getBlockPos(), hit.getDirection()) == null)
				return InteractionResult.PASS;

			// The tick poll below may already have seen this button and pressed it; only press when
			// it has not, otherwise the page receives two mouse-down events for a single click.
			if (level.isClientSide() && !laserButtons[1]) {
				laserButtons[1] = true;
				ItemLaserPointer.press(true, 1);
			}

			return InteractionResult.SUCCESS;
		});

		AttackBlockCallback.EVENT.register((player, level, hand, pos, dir) -> {
			if (hand != InteractionHand.MAIN_HAND || !(player.getItemInHand(hand).getItem() instanceof ItemLaserPointer))
				return InteractionResult.PASS;

			if (laserTarget(level, pos, dir) == null)
				return InteractionResult.PASS;

			if (level.isClientSide() && !laserButtons[0]) {
				laserButtons[0] = true;
				ItemLaserPointer.press(true, 0);
			}

			return InteractionResult.SUCCESS;
		});
	}

	/**
	 * @return the screen block entity the laser pointer is aiming at, or null if that side of the
	 * block has no screen or the screen has no laser sensor upgrade installed.
	 */
	private static ScreenBlockEntity laserTarget(Level level, BlockPos pos, Direction dir) {
		if (!(level.getBlockState(pos).getBlock() instanceof ScreenBlock))
			return null;

		Vector3i bpos = new Vector3i(pos);
		BlockSide side = BlockSide.values()[dir.ordinal()];
		Multiblock.findOrigin(level, bpos, side, null);

		if (level.getBlockEntity(bpos.toBlock()) instanceof ScreenBlockEntity be && be.hasUpgrade(side, DefaultUpgrade.LASERMOUSE))
			return be;

		return null;
	}

	@Override
	public void onCefInit() {
		Log.info("MCEF Modern is ready; browsers can be created");
	}

	private void onDisconnect() {
		for (ScreenBlockEntity tes : new ArrayList<>(screenTracking))
			tes.unload();

		screenTracking.clear();

		for (PadData pd : padList)
			pd.view.close();

		padList.clear();
		padMap.clear();

		if (msClientStarted) {
			msClientStarted = false;
			Client.getInstance().stop();
		}
	}

	/* ---------------------------------- Browser management ---------------------------------- */

	private boolean cefReady() {
		return MCEFApi.initialize().isDone();
	}

	private MCEFBrowser createRawBrowser(String url, int width, int height) {
		MCEFBrowser browser = MCEFApi.getInstance().createBrowser(url, false);
		browser.resize(Math.max(1, width), Math.max(1, height));
		browser.setFocus(false);
		return browser;
	}

	@Override
	public WDBrowser createBrowser(String url, int width, int height, ScreenBlockEntity be, BlockSide side) {
		if (!cefReady()) {
			long now = System.currentTimeMillis();
			if (now - lastCefWarn >= 5000L) {
				lastCefWarn = now;
				Log.warning("Cannot create browser for screen at %s: MCEF is not initialized yet", be.getBlockPos().toString());
			}

			return null;
		}

		MCEFBrowser browser;
		try {
			browser = createRawBrowser(url, width, height);
		} catch (Throwable t) {
			Log.warningEx("Could not create browser", t);
			return null;
		}

		Identifier texId = Identifier.fromNamespaceAndPath(WebDisplays.MODID, "browser/" + (browserCounter++));
		mc.getTextureManager().register(texId, new BrowserTexture(browser::getTextureView));
		Log.info("Created browser %s for screen at %s (%dx%d), url=%s", texId.toString(), be.getBlockPos().toString(), width, height, url);

		WDClientBrowser wd = new WDClientBrowser(browser, texId);
		wd.setBe(be, side);
		return wd;
	}

	@Override
	public void browserMouse(WDBrowser browser, ClickControl.ControlType type, Vector2i pos, int button) {
		if (!(browser instanceof WDClientBrowser wd))
			return;

		if (type == ClickControl.ControlType.MOVE) {
			wd.mouseMoved(pos.x, pos.y);
			return;
		}

		MouseButtonEvent ev = new MouseButtonEvent(pos.x, pos.y, new MouseButtonInfo(button, 0));

		switch (type) {
			case DOWN -> wd.mouseClicked(ev, false);
			case UP -> wd.mouseReleased(ev);
			case CLICK -> {
				wd.mouseClicked(ev, false);
				wd.mouseReleased(ev);
			}
			default -> {
			}
		}
	}

	@Override
	public void browserType(WDBrowser browser, String text) {
		if (!(browser instanceof WDClientBrowser wd))
			return;

		// Send a real key sequence (key down -> character -> key up) instead of bare characters:
		// Chromium only reports "keydown" for raw key events, and editing keys such as backspace,
		// delete and the arrow keys are handled on keydown only. Bare characters alone still insert
		// text but leave the page's key handlers and text editing completely dead.
		int i = 0;
		while (i < text.length()) {
			int cp = text.codePointAt(i);
			i += Character.charCount(cp);

			// Arrow / home / end / page keys arrive as ANSI escape sequences from the keyboard GUI
			if (cp == 0x1B && i + 1 < text.length() && text.charAt(i) == '[') {
				int key = escapeKey(text, i + 1);
				if (key > 0) {
					// i points at '['; single letter keys consume one more char, page keys "5~"/"6~" two
					int len = (key == InputConstants.KEY_PAGEUP || key == InputConstants.KEY_PAGEDOWN) ? 2 : 1;
					i += 1 + len;
					sendKey(wd, key, 0);
					continue;
				}
			}

			switch (cp) {
				case '\b' -> sendKey(wd, InputConstants.KEY_BACKSPACE, 0);
				case '\n', '\r' -> sendKey(wd, InputConstants.KEY_RETURN, 0);
				case '\t' -> sendKey(wd, InputConstants.KEY_TAB, 0);
				case 0x7F -> sendKey(wd, InputConstants.KEY_DELETE, 0);
				default -> {
					int scancode = scancodeFor(cp);
					int mods = Character.isUpperCase(cp) || isShiftedSymbol(cp) ? 1 : 0;
					if (scancode > 0)
						wd.keyPressed(new net.minecraft.client.input.KeyEvent(scancode, 0, mods));

					wd.charTyped(new CharacterEvent(cp));

					if (scancode > 0)
						wd.keyReleased(new net.minecraft.client.input.KeyEvent(scancode, 0, mods));
				}
			}
		}
	}

	private static void sendKey(WDClientBrowser wd, int key, int mods) {
		wd.keyPressed(new net.minecraft.client.input.KeyEvent(key, 0, mods));
		wd.keyReleased(new net.minecraft.client.input.KeyEvent(key, 0, mods));
	}

	private static int escapeKey(String text, int idx) {
		char c = text.charAt(idx);

		if ((c == '5' || c == '6') && idx + 1 < text.length() && text.charAt(idx + 1) == '~')
			return c == '5' ? InputConstants.KEY_PAGEUP : InputConstants.KEY_PAGEDOWN;

		return switch (c) {
			case 'A' -> InputConstants.KEY_UP;
			case 'B' -> InputConstants.KEY_DOWN;
			case 'C' -> InputConstants.KEY_RIGHT;
			case 'D' -> InputConstants.KEY_LEFT;
			case 'H' -> InputConstants.KEY_HOME;
			case 'F' -> InputConstants.KEY_END;
			default -> -1;
		};
	}

	/**
	 * Maps a printable code point to its SDL scancode (which is what Minecraft 26.3 uses as key
	 * value), or -1 when there is no key for it (e.g. CJK characters).
	 */
	private static int scancodeFor(int cp) {
		if (cp >= 'a' && cp <= 'z')
			return InputConstants.KEY_A + (cp - 'a');

		if (cp >= 'A' && cp <= 'Z')
			return InputConstants.KEY_A + (cp - 'A');

		if (cp >= '1' && cp <= '9')
			return InputConstants.KEY_1 + (cp - '1');

		return switch (cp) {
			case '0' -> InputConstants.KEY_0;
			case ' ' -> InputConstants.KEY_SPACE;
			case '-' -> InputConstants.KEY_MINUS;
			case '=' -> InputConstants.KEY_EQUALS;
			case '[' -> InputConstants.KEY_LBRACKET;
			case ']' -> InputConstants.KEY_RBRACKET;
			case '\\' -> InputConstants.KEY_BACKSLASH;
			case ';' -> InputConstants.KEY_SEMICOLON;
			case '\'' -> InputConstants.KEY_APOSTROPHE;
			case '`' -> InputConstants.KEY_GRAVE;
			case ',' -> InputConstants.KEY_COMMA;
			case '.' -> InputConstants.KEY_PERIOD;
			case '/' -> InputConstants.KEY_SLASH;
			default -> -1;
		};
	}

	private static boolean isShiftedSymbol(int cp) {
		return "!@#$%^&*()_+{}|:\"<>?~".indexOf(cp) >= 0;
	}

	@Override
	public void browserInteract(ScreenBlockEntity tes, BlockHitResult result, Consumer<Vector2i> func) {
		BlockSide side = BlockSide.values()[result.getDirection().ordinal()];
		ScreenData scr = tes.getScreen(side);

		if (scr == null || scr.browser == null)
			return;

		Vector3i pos = new Vector3i(tes.getBlockPos());
		float hitX = ((float) result.getLocation().x) - (float) pos.x;
		float hitY = ((float) result.getLocation().y) - (float) pos.y;
		float hitZ = ((float) result.getLocation().z) - (float) pos.z;
		Vector2i tmp = new Vector2i();

		if (ScreenBlock.hit2pixels(side, result.getBlockPos(), pos, scr, hitX, hitY, hitZ, tmp))
			func.accept(tmp);
	}

	/* ---------------------------------- Proxy overrides ---------------------------------- */

	@Override
	public void enqueue(Runnable r) {
		mc.execute(r);
	}

	@Override
	public Level getWorld() {
		return mc.level;
	}

	@Override
	public Level getWorld(ResourceKey<Level> dim) {
		Level ret = mc.level;
		if (ret != null && ret.dimension().equals(dim))
			return ret;
		return null;
	}

	@Override
	public MinecraftServer getServer() {
		return mc.getSingleplayerServer();
	}

	@Override
	public void displayGui(GuiData data) {
		Screen gui = null;

		if (data instanceof SetURLData d)
			gui = new GuiSetURL2(d);
		else if (data instanceof ScreenConfigData d)
			gui = new GuiScreenConfig(d);
		else if (data instanceof KeyboardData d)
			gui = new GuiKeyboard(d);
		else if (data instanceof RedstoneCtrlData d)
			gui = new GuiRedstoneCtrl(d);
		else if (data instanceof ServerData d)
			gui = new GuiServer(d);

		if (gui != null)
			mc.gui.setScreen(gui);
	}

	@Override
	public void trackScreen(ScreenBlockEntity tes, boolean track) {
		int idx = screenTracking.indexOf(tes);

		if (track) {
			if (idx < 0)
				screenTracking.add(tes);
		} else if (idx >= 0)
			screenTracking.remove(idx);
	}

	@Override
	public void onAutocompleteResult(NameUUIDPair[] pairs) {
		if (mc.gui.screen() instanceof WDScreen screen) {
			if (pairs.length == 0)
				screen.onAutocompleteFailure();
			else
				screen.onAutocompleteResult(pairs);
		}
	}

	@Override
	public GameProfile[] getOnlineGameProfiles() {
		return mc.player == null ? new GameProfile[0] : new GameProfile[]{mc.player.getGameProfile()};
	}

	@Override
	public void screenUpdateResolutionInGui(Vector3i pos, BlockSide side, Vector2i res) {
		if (mc.gui.screen() instanceof GuiScreenConfig gsc && gsc.isForBlock(pos.toBlock(), side))
			gsc.updateResolution(res);
	}

	@Override
	public void screenUpdateRotationInGui(Vector3i pos, BlockSide side, Rotation rot) {
		if (mc.gui.screen() instanceof GuiScreenConfig gsc && gsc.isForBlock(pos.toBlock(), side))
			gsc.updateRotation(rot);
	}

	@Override
	public void screenUpdateAutoVolumeInGui(Vector3i pos, BlockSide side, boolean av) {
		if (mc.gui.screen() instanceof GuiScreenConfig gsc && gsc.isForBlock(pos.toBlock(), side))
			gsc.updateAutoVolume(av);
	}

	@Override
	public void displaySetPadURLGui(ItemStack is, String padURL) {
		mc.gui.setScreen(new GuiSetURL2(is, padURL));
	}

	@Override
	public void openMinePadGui(UUID padId) {
		PadData pd = padMap.get(padId);
		if (pd != null && pd.view != null)
			mc.gui.setScreen(new GuiMinePad(pd));
	}

	@Override
	public void setMiniservClientPort(int port) {
		miniservPort = port;
	}

	@Override
	public void startMiniservClient() {
		if (miniservPort <= 0) {
			Log.warning("Can't start miniserv client: miniserv is disabled");
			return;
		}

		if (mc.player == null) {
			Log.warning("Can't start miniserv client: player is null");
			return;
		}

		SocketAddress saddr = mc.player.connection.getConnection().getRemoteAddress();
		InetSocketAddress inet;

		if (saddr instanceof InetSocketAddress isa)
			inet = isa;
		else
			inet = new InetSocketAddress("127.0.0.1", 1234);

		Client.getInstance().start(new InetSocketAddress(inet.getAddress(), miniservPort));
		msClientStarted = true;
	}

	@Override
	public boolean isMiniservDisabled() {
		return miniservPort <= 0;
	}

	@Override
	public void closeGui(BlockPos bp, BlockSide bs) {
		if (mc.gui.screen() instanceof WDScreen scr && scr.isForBlock(bp, bs))
			mc.gui.setScreen(null);
	}

	@Override
	public boolean isShiftDown() {
		return mc.options.keyShift.isDown();
	}

	/* ---------------------------------- Ticking ---------------------------------- */

	private static final boolean[] laserButtons = new boolean[3];
	private static boolean laserHeld = false;

	/**
	 * Aims the laser pointer (raycast + cursor move) and turns the real mouse buttons into web
	 * page clicks. The button press itself is usually delivered by the use/attack callbacks, this
	 * poll only makes sure a release is never missed.
	 */
	private void updateLaserPointer() {
		boolean held = mc.player != null && mc.gui.screen() == null
				&& mc.player.getItemInHand(InteractionHand.MAIN_HAND).getItem() instanceof ItemLaserPointer;

		if (!held) {
			if (laserHeld)
				releaseLaserButtons();

			laserHeld = false;
			return;
		}

		laserHeld = true;
		ItemLaserPointer.tick(mc);

		for (int i = 0; i < 3; i++) {
			boolean down = switch (i) {
				case 0 -> mc.mouseHandler.isLeftPressed();
				case 1 -> mc.mouseHandler.isRightPressed();
				default -> mc.mouseHandler.isMiddlePressed();
			};

			if (down == laserButtons[i])
				continue;

			laserButtons[i] = down;
			ItemLaserPointer.press(down, i);
		}
	}

	private static void releaseLaserButtons() {
		for (int i = 0; i < laserButtons.length; i++) {
			if (laserButtons[i]) {
				laserButtons[i] = false;
				ItemLaserPointer.press(false, i);
			}
		}
	}

	private void onTick() {
		// Help screen / pending screens
		if (nextScreen != null && mc.gui.screen() == null) {
			mc.gui.setScreen(nextScreen);
			nextScreen = null;
		}

		// Laser pointer mouse toggle
		if (KEY_MOUSE.isDown()) {
			if (!rDown) {
				rDown = true;
				mouseOn = !mouseOn;
			}
		} else
			rDown = false;

		if (mc.player == null || !(mc.player.getItemInHand(InteractionHand.MAIN_HAND).getItem() instanceof net.montoyo.wd.item.ItemLaserPointer))
			mouseOn = false;

		updateLaserPointer();

		if (mc.level != null && mc.player != null && !screenTracking.isEmpty()) {
			int id = lastTracked % screenTracking.size();
			ScreenBlockEntity tes = screenTracking.get(id);
			lastTracked++;

			if (tes.getLevel() == mc.level) {
				Entity entity = mc.getCameraEntity();
				if (entity == null)
					entity = mc.player;

				double dist = distanceTo(tes, entity.position());

				// activate() only creates browsers that are still missing, so calling it while
				// the screen is in range is what brings a freshly placed screen to life.
				if (dist > WebDisplays.INSTANCE.unloadDistance2 * 16)
					tes.deactivate();
				else if (dist <= WebDisplays.INSTANCE.loadDistance2 * 16)
					tes.activate();
			}
		}

		// MinePads
		if (++minePadTickCounter >= 10) {
			minePadTickCounter = 0;
			Player ep = mc.player;

			for (PadData pd : padList)
				pd.isInHotbar = false;

			if (ep != null) {
				updateInventory(ep.getInventory().getNonEquipmentItems(), ep.getItemInHand(InteractionHand.MAIN_HAND), 9);
				updateInventory(ep.getInventory().getNonEquipmentItems(), ep.getItemInHand(InteractionHand.OFF_HAND), 1);
			}

			for (int i = padList.size() - 1; i >= 0; i--) {
				PadData pd = padList.get(i);

				if (!pd.isInHotbar) {
					pd.view.close();
					padList.remove(i);
					padMap.remove(pd.id);
				}
			}
		}

		// Miniserv
		if (msClientStarted && mc.player == null) {
			msClientStarted = false;
			Client.getInstance().stop();
		}
	}

	private void updateInventory(NonNullList<ItemStack> inv, ItemStack heldStack, int cnt) {
		for (int i = 0; i < cnt && i < inv.size(); i++) {
			ItemStack item = inv.get(i);

			if (item.getItem() instanceof ItemMinePad2) {
				CompoundTag tag = item.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();

				if (tag.contains("PadID"))
					updatePad(tag.read("PadID", net.minecraft.core.UUIDUtil.CODEC).orElse(null), tag, item == heldStack);
			}
		}
	}

	private void updatePad(UUID id, CompoundTag tag, boolean isSelected) {
		if (id == null)
			return;

		PadData pd = padMap.get(id);

		if (pd != null)
			pd.isInHotbar = true;
		else if (isSelected && tag.contains("PadURL")) {
			pd = new PadData(tag.getStringOr("PadURL", WebDisplays.DEFAULT_PAGE), id);
			padMap.put(id, pd);
			padList.add(pd);
		}
	}

	public PadData getPadByID(UUID id) {
		return padMap.get(id);
	}

	public static BlockHitResult raycast(double dist) {
		Minecraft mc = Minecraft.getInstance();

		if (mc.player == null || mc.level == null)
			return null;

		Vec3 start = mc.player.getEyePosition(1.0f);
		Vec3 lookVec = mc.player.getLookAngle();
		Vec3 end = start.add(lookVec.x * dist, lookVec.y * dist, lookVec.z * dist);

		return mc.level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, net.minecraft.world.phys.shapes.CollisionContext.empty()));
	}

	/* ---------------------------------- Asset server ---------------------------------- */

	private void startAssetServer() {
		try {
			assetServer = HttpServer.create(new InetSocketAddress("127.0.0.1", WebDisplays.ASSET_SERVER_PORT), 0);
			assetServer.createContext("/", this::serveAsset);
			assetServer.setExecutor(Executors.newCachedThreadPool(r -> {
				Thread t = new Thread(r, "WebDisplays-assets");
				t.setDaemon(true);
				return t;
			}));
			assetServer.start();
			Log.info("WebDisplays asset server listening on %s", WebDisplays.ASSET_SERVER_BASE);
		} catch (Throwable t) {
			Log.warningEx("Could not start the WebDisplays asset server", t);
		}
	}

	private void serveAsset(HttpExchange exchange) {
		String path = exchange.getRequestURI().getPath();
		if (path == null || path.isEmpty() || path.equals("/"))
			path = "/main.html";

		byte[] data = readAsset("assets/webdisplays/html" + path);

		if (data == null)
			data = readAsset("assets/webdisplays" + path);

		try {
			if (data == null) {
				byte[] msg = "404 not found".getBytes();
				exchange.sendResponseHeaders(404, msg.length);
				try (OutputStream os = exchange.getResponseBody()) {
					os.write(msg);
				}
				return;
			}

			exchange.getResponseHeaders().set("Content-Type", contentType(path));
			exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
			exchange.sendResponseHeaders(200, data.length);
			try (OutputStream os = exchange.getResponseBody()) {
				os.write(data);
			}
		} catch (Throwable t) {
			Log.warningEx("Asset server error", t);
		} finally {
			exchange.close();
		}
	}

	private static byte[] readAsset(String name) {
		try (InputStream is = ClientProxy.class.getClassLoader().getResourceAsStream(name)) {
			return is == null ? null : is.readAllBytes();
		} catch (Throwable t) {
			return null;
		}
	}

	private static String contentType(String path) {
		String p = path.toLowerCase();

		if (p.endsWith(".html") || p.endsWith(".htm"))
			return "text/html; charset=utf-8";
		if (p.endsWith(".js"))
			return "application/javascript; charset=utf-8";
		if (p.endsWith(".css"))
			return "text/css; charset=utf-8";
		if (p.endsWith(".json"))
			return "application/json; charset=utf-8";
		if (p.endsWith(".png"))
			return "image/png";
		if (p.endsWith(".jpg") || p.endsWith(".jpeg"))
			return "image/jpeg";
		if (p.endsWith(".svg"))
			return "image/svg+xml";

		return "application/octet-stream";
	}
}
