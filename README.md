# Apex Client 0.6.7-alpha

Fabric client project for Minecraft Java 1.21.11 (Java 21).

## 0.6.7 changes

- Block ESP searches only loaded chunks and first checks each section palette for relevant block states before scanning positions. Results are published progressively, nearest-first, to reduce activation hitching.
- Block ESP range remains configurable up to 128 blocks. The client does not force-load chunks; the effective search area is limited by the chunks currently loaded by the game/server.
- Block outlines are capped to the nearest 1,400 matches; block tracers are capped to the nearest 96 targets to protect frame time.
- Block tracer lines use the current outline color (including Rainbow) and share a separate Block Lines toggle in the Block ESP tab. The main Tracers module in Visuals must also be enabled.
- The custom through-wall line pipeline is derived from Minecraft 1.21.11's vanilla line pipeline and changes only its depth-test behavior. Both endpoints still write the required line-width vertex element.
- Block ESP selection still lists all registered non-air blocks, including blocks supplied by loaded mods, with search, paging, and saved selections.
- GUI panels and controls have rounder corners and a damped spring click animation. Descriptions retain reserved space so they do not collide with module toggles.
- Freecam is retained: toggle the module or press F6; move with WASD, Space, and Shift; hold Sprint for a speed boost. The Freecam speed setting remains in Movement.
- The screen remains blur-free. The existing custom dark background and RGB GUI outlines remain.

## Installation / build

Use the GitHub patch ZIP as a root-level overlay, replacing files with matching paths and adding new files. Do not delete the rest of the repository. Run the GitHub Actions workflow and install the newly built `apex-client-0.6.7-alpha.jar`, removing any older Apex Client JAR from the mods folder first.

## Notes

- Block ESP scans loaded client chunks only. A 128-block setting cannot show targets in chunks the client has not received.
- Rendering is bounded to the nearest cached matches to avoid an uncontrolled number of outlines and lines.
- Multiplayer movement, combat, and interaction behavior remains subject to server authority and server validation.
- The project was source-checked and packaged in this workspace, but a full Gradle build and in-game test must still be run through GitHub Actions / Minecraft.
