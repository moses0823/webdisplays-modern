/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 *
 * Fabric client entrypoint.
 *
 * IMPORTANT: ClientProxy must exist exactly once. WebDisplays.onInitialize() already
 * builds it through ClientProxy.create() and stores it in WebDisplays.PROXY (that is the
 * instance receiving trackScreen()/createBrowser() calls). Letting Fabric instantiate
 * ClientProxy directly as the entrypoint would create a second object whose tick loop
 * would never see the screens tracked by the first one.
 */

package net.montoyo.wd.client;

import net.fabricmc.api.ClientModInitializer;

public class ClientInit implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientProxy.create().onInitializeClient();
	}
}
