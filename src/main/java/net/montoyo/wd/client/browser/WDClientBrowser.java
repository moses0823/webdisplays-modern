/*
 * Copyright (C) 2018 BARBOTIN Nicolas
 *
 * Fabric port: MCEF Modern based browser implementation.
 */

package net.montoyo.wd.client.browser;

import net.dimaskama.mcef.api.MCEFBrowser;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.resources.Identifier;
import net.montoyo.wd.entity.ScreenBlockEntity;
import net.montoyo.wd.utilities.browser.WDBrowser;
import net.montoyo.wd.utilities.browser.handlers.WDRouter;
import net.montoyo.wd.utilities.browser.handlers.js.JSQueryHandler;
import net.montoyo.wd.utilities.browser.handlers.js.queries.ElementCenterQuery;
import net.montoyo.wd.utilities.data.BlockSide;
import org.cef.browser.CefMessageRouter;

import java.util.HashMap;

public class WDClientBrowser implements WDBrowser {
    private static boolean routerInstalled = false;

    private final MCEFBrowser browser;
    private final Identifier textureId;

    private final ElementCenterQuery focusedEl = new ElementCenterQuery("ActiveElement", "document.activeElement");
    private final ElementCenterQuery pointerLockEl =
            new ElementCenterQuery("PointerElement", "document.pointerLockElement")
                    .addAdditional("unadjust", "document.webdisplays__unadjustPointerMotion");
    private final HashMap<String, JSQueryHandler> handlers = new HashMap<>();

    private ScreenBlockEntity be;
    private BlockSide side;

    public WDClientBrowser(MCEFBrowser browser, Identifier textureId) {
        this.browser = browser;
        this.textureId = textureId;

        handlers.put(focusedEl.getName(), focusedEl);
        handlers.put(pointerLockEl.getName(), pointerLockEl);

        if (!routerInstalled) {
            routerInstalled = true;
            CefMessageRouter router = CefMessageRouter.create(WDRouter.INSTANCE);
            browser.getCefBrowser().getClient().addMessageRouter(router);
        }
    }

    public MCEFBrowser raw() {
        return browser;
    }

    public void mouseClicked(MouseButtonEvent event, boolean doubled) {
        browser.onMouseClicked(event, doubled);
    }

    public void mouseReleased(MouseButtonEvent event) {
        browser.onMouseReleased(event);
    }

    public void mouseScrolled(int x, int y, double amount) {
        browser.onMouseScrolled(x, y, amount);
    }

    public void mouseMoved(int x, int y) {
        browser.onMouseMoved(x, y);
    }

    public void keyPressed(KeyEvent event) {
        browser.onKeyPressed(event);
    }

    public void keyReleased(KeyEvent event) {
        browser.onKeyReleased(event);
    }

    public void charTyped(CharacterEvent event) {
        browser.onCharTyped(event);
    }

    @Override
    public HashMap<String, JSQueryHandler> queryHandlers() {
        return handlers;
    }

    @Override
    public ElementCenterQuery focusedElement() {
        return focusedEl;
    }

    @Override
    public ElementCenterQuery pointerLockElement() {
        return pointerLockEl;
    }

    @Override
    public void setBe(ScreenBlockEntity blockEntity, BlockSide side) {
        this.be = blockEntity;
        this.side = side;
    }

    @Override
    public ScreenBlockEntity getBe() {
        return be;
    }

    @Override
    public BlockSide getSide() {
        return side;
    }

    @Override
    public void loadURL(String url) {
        browser.getCefBrowser().loadURL(url);
    }

    @Override
    public String getURL() {
        return browser.getCefBrowser().getURL();
    }

    @Override
    public boolean isLoading() {
        return browser.getCefBrowser().isLoading();
    }

    @Override
    public void executeJavaScript(String script) {
        browser.getCefBrowser().executeJavaScript(script, "", 0);
    }

    @Override
    public void resize(int width, int height) {
        browser.resize(width, height);
    }

    @Override
    public void setFocus(boolean focused) {
        browser.setFocus(focused);
    }

    @Override
    public void close() {
        browser.close();
    }

    @Override
    public Object getRawBrowser() {
        return browser;
    }

    @Override
    public Object getTextureView() {
        return browser.getTextureView();
    }

    @Override
    public Identifier getTextureId() {
        return textureId;
    }
}
