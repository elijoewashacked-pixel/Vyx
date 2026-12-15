# Apex Client 0.6.5-alpha

A modular client-side Fabric project for Minecraft Java 1.21.11. The project is structured for editing through GitHub and building with the included GitHub Actions workflow.

## Target versions

- Minecraft Java 1.21.11
- Java 21
- Fabric Loader 0.20.1 or newer compatible 1.21.11 loader
- Fabric API 0.141.7+1.21.11

## Implemented modules

### Movement

- **Fly:** sets the local player's flight ability and configurable fly speed.
- **Speed:** increases the local movement-speed attribute.
- **High Jump:** raises jump velocity on a grounded jump press.
- **Spider:** applies upward movement while pushing into a wall.
- **NoFall:** clears local fall distance and changes the local fall-damage multiplier.
- **BoatFly:** disables boat gravity and adds vertical movement with jump/sneak.
- **Step:** raises the local step-height attribute.
- **Jesus:** adds upward movement at the water surface.
- **AutoSprint:** starts sprinting while moving and fed enough.

### Combat

- **Reach:** changes the local entity and block interaction-range attributes.
- **TriggerBot:** attacks a visible living entity under the crosshair when the normal attack cooldown is ready. The Combat tab exposes repeatable test-delay presets; the configured interval uses its midpoint for deterministic runs.
- **AutoClicker:** repeats attacks on the crosshair target while the attack key is held.
- **Aim Assist:** uses a reduced gain with per-tick yaw/pitch caps to ease the camera toward a nearby living target inside the configured angle/range.
- **Velocity:** scales all axes of the local player motion after a server knockback/velocity packet.
- **KillAura:** selects the nearest living entity in range and sends normal client attack actions.

### Visuals

- **ESP:** applies the entity glowing flag and draws colored wireframe boxes.
- **Fullbright:** applies extended client gamma up to 1500% by updating the gamma option value directly (beyond the vanilla slider's normal 100% ceiling), then restores the prior value when disabled. Shader packs may override gamma-based lighting.
- **Tracers:** draws lines from the camera to living entities and cached Block ESP, Xray, and Container ESP targets.

### Block ESP tab

- **Block ESP:** scans loaded blocks from the selected block ID list and draws outlines through walls. Its separate tab lists every registered non-air block from vanilla and installed mods, with search, paging, selection toggles, color, outline width, and range controls.

### Player / world

- **FastPlace:** clears the local item-use cooldown.
- **FastBreak:** increases the local block-break-speed attribute and clears the local break cooldown.
- **NoSlow:** removes the local item-use movement multiplier and item-use sprint restriction through a mixin.
- **AntiHunger:** clears the local exhaustion value.
- **Xray:** draws outlines around loaded ore blocks through walls. It does not make stone or other blocks transparent.
- **Container ESP:** outlines nearby loaded chests, barrels, shulker boxes, hoppers, furnaces, smokers, blast furnaces, droppers, dispensers, brewing stands and beehives.

World overlays are rendered using Fabric's 1.21.11 world-render event API and a dedicated no-depth-test line pipeline for actual through-wall overlays. Block scanning is incremental (one X slice per render call), restricted to already-loaded chunks, and capped to the nearest 550 matches to reduce frame spikes.

## Important multiplayer limitations

Apex Client is a client mod. It can change local prediction, visuals, input, and packets the normal client already sends, but it cannot change a remote server's rules or authoritative game state. A server can reject or correct movement, flight, reach, combat, mining, hunger, and interaction changes. Fly, Speed, High Jump, Spider, NoFall, BoatFly, Step, Jesus, Reach, FastBreak, FastPlace, and AntiHunger may therefore be limited or ineffective on servers with authoritative validation or anti-cheat. Velocity reduces the local response to received player-velocity packets; a server can send later corrections.

The modules are implemented as client-side behaviors, not guaranteed server-side advantages. Test in a single-player world or a server where you have permission to use client modifications.

## Build

Push the project to GitHub or use **Actions → Build Apex Client → Run workflow**. The workflow runs `gradle build --no-daemon --stacktrace` with Java 21 and uploads the remapped installable `apex-client-0.6.5-alpha.jar` as the `ApexClient-0.6.5-alpha` artifact (not the sources JAR).

This working environment does not have Gradle or the Minecraft/Fabric build cache installed, so I could not run a local compile or launch test. A successful GitHub Actions build and an in-game test are still required before treating this as a stable release.

## Block ESP selection

The Block ESP tab reads block IDs from the live block registry instead of using a hard-coded shortlist. It includes vanilla blocks and blocks registered by loaded mods, alphabetically sorted, with a text filter and up to 15 items per page (the page size adapts to shorter screens). Selected block IDs are saved in the existing `selectedBlocks` config array. The Block ESP toggle itself is in this tab, keeping the Visuals tab uncluttered.

## GUI appearance

The Apex GUI uses animated RGB edge lighting around the main window, header, category tabs, module cards, and module switches. The rainbow gradient moves continuously and includes translucent outer glow passes; the custom no-blur GUI background and existing controls are preserved.

## Configuration

Module states and settings are saved to `.minecraft/config/apex-client.json`. The dedicated Block ESP tab includes a searchable, paginated catalog of every registered non-air block, plus block color, outline width, render range and selected block IDs. Additional tuning values are persisted in the same JSON file.


## HUD customization (0.6.5-alpha)

The new Customize tab controls the active-module HUD. Four styles are available (Sleek, Minimal, Neon, Compact), along with eight accent colors and an animation toggle. Module rows slide/fade into view and fade out when disabled. The selected style, accent color, and animation preference are saved in `config/apex-client.json`. The same tab also lets you cycle extended Fullbright gamma (8×, 10×, 12.5×, 15×) and tune the smoothed Aim Assist gain.

## Anti-cheat testing notes

TriggerBot now checks that the crosshair target is alive, valid, and visible, uses a bounded 1–20 tick delay range, chooses a deterministic midpoint delay for repeatable runs, and avoids duplicate same-tick attacks when multiple combat modules are enabled. Delay presets are available in the Combat tab. It intentionally does not add anti-cheat bypass or detection-evasion behavior; use a private test server or environment where the test is authorized.
