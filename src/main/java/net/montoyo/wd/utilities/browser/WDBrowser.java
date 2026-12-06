/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 *
 * Fabric port: browser abstraction that is safe to load on a dedicated server.
 * The actual implementation lives in the client package and wraps MCEF Modern.
 */

package net.montoyo.wd.utilities.browser;

import net.minecraft.resources.Identifier;
import net.montoyo.wd.entity.ScreenBlockEntity;
import net.montoyo.wd.utilities.browser.handlers.js.JSQueryHandler;
import net.montoyo.wd.utilities.browser.handlers.js.queries.ElementCenterQuery;
import net.montoyo.wd.utilities.data.BlockSide;

import java.util.HashMap;

public interface WDBrowser {
HashMap<String, JSQueryHandler> queryHandlers();

ElementCenterQuery focusedElement();

ElementCenterQuery pointerLockElement();

void setBe(ScreenBlockEntity blockEntity, BlockSide side);

ScreenBlockEntity getBe();

BlockSide getSide();

void loadURL(String url);

String getURL();

boolean isLoading();

/** Runs JS in the main frame. */
void executeJavaScript(String script);

void resize(int width, int height);

void setFocus(boolean focused);

void close();

/** Returns the MCEF Modern browser handle (client side only). */
Object getRawBrowser();

/** Returns the current frame as a GpuTextureView, or null. Client side only. */
Object getTextureView();

/** Unique texture identifier used to bind this browser in a RenderType. */
Identifier getTextureId();

/** Whether CEF already delivered at least one frame for this browser. */
default boolean hasTexture() {
	return getTextureView() != null;
}
}
