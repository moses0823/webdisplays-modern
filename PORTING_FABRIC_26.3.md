# WebDisplays — Fabric 26.3 port

This branch (`fabric-26.3`) ports WebDisplays from NeoForge 1.20.1 + MCEF to **Fabric on Minecraft 26.3**,
using **MCEF Modern** (`net.dimaskama.mcef`) instead of the legacy MCEF mod.

## Building

Requirements: JDK 25, Gradle wrapper, MCEF Modern jars placed in `libs/`:

- `libs/mcef-modern-0.3.3+mc26.3.jcef146.0.10.jar`
- `libs/jcef-api.jar`

```
./gradlew build
```

The jar is written to `build/libs/webdisplays-3.0.0-26.3.jar`. MCEF Modern itself is a `compileOnly`
dependency: at runtime the MCEF Modern mod (and its JCEF natives) must be installed next to WebDisplays.

## What changed compared to the Forge version

- Mod loader: `ModInitializer` (common) + `ClientModInitializer` (`net.montoyo.wd.client.ClientProxy`),
  `fabric.mod.json`, access widener instead of `mods.toml` / access transformer.
- Registries: a single `registry/WDRegistries.java` registers blocks, items, block entities, sounds and the
  creative tab; every block now requires `.setId(...)`.
- Networking: Forge `SimpleChannel` replaced by Fabric `CustomPacketPayload` packets (`net/WDPacket`,
  `net/WDPackets`, `net/client_bound/*`, `net/server_bound/*`).
- Screen controls: `NetworkEvent.Context` removed, controls take a `ServerPlayer` sender.
- Configuration: AnnoCFG annotations replaced by a small JSON-based config (`webdisplays_common.json`,
  `webdisplays_client.json`).
- Advancement criteria: custom triggers replaced by `minecraft:impossible` criteria that the mod awards
  directly through `core/WDAdvancements.java`.
- Item NBT: `ItemStack#getTag/setTag` replaced by the `minecraft:custom_data` component.
- Block entities: `loadAdditional(ValueInput)` / `saveAdditional(ValueOutput)`.
- Rendering: block entity renderers use the new `createRenderState` / `extractRenderState` / `submit`
  pipeline; the browser texture is bridged into the vanilla texture manager by
  `client/browser/BrowserTexture` (it exposes MCEF's `GpuTextureView` through `AbstractTexture`) and drawn
  with `SubmitNodeCollector#submitCustomGeometry`.
- GUIs: rewritten against `GuiGraphicsExtractor` / `MouseButtonEvent` / `KeyEvent` / `CharacterEvent`
  (`GuiSetURL2`, `GuiScreenConfig`, `GuiKeyboard`, `GuiRedstoneCtrl`, `GuiServer`, `GuiMinePad`).
- Custom `wd://` scheme handler: MCEF Modern has no scheme handler factory, so the bundled pages
  (`assets/webdisplays/html/*`) are served from a loopback HTTP server on `127.0.0.1:27183` started by the
  client proxy. `WebDisplays.translateUrl()` maps the legacy `mod://webdisplays/...` URLs to that server.
- Resource/data formats: `recipe/`, `loot_table/` and `advancement/` folders with the 26.3 JSON formats
  (`"id"` instead of `"item"`, string ingredients, `minecraft:impossible` criteria).

## Known limitations

- ComputerCraft / OpenComputers peripherals were dropped (the Forge capability layer no longer exists).
- The laser pointer and MinePad are no longer rendered in first person (the old `RenderHandEvent` model
  pipeline was removed); the MinePad GUI itself works and shows the live browser texture.
- The keyboard, redstone controller and miniserv screens use compact rebuilt GUIs rather than the original
  artwork-driven layouts.
- The asset server only serves the bundled `assets/webdisplays/html` pages.
