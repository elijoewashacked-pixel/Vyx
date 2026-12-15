# Apex Client 0.5.0-alpha

Reconstructed editable Fabric client project based on the supplied `apex-0.4.0-alpha.jar`.

## Target
- Minecraft Java 1.21.11
- Fabric Loader 0.18.1+
- Fabric API 0.141.1+1.21.11
- Java 21

## Build

Run `gradle build` or push the project to GitHub and use the included Actions workflow. The workflow uploads the JAR from `build/libs/`.

## Current implementation status

- Reconstructed category-based Apex GUI and persistent module toggles.
- Added JSON config persistence at `.minecraft/config/apex-client.json`.
- Implemented initial movement modules: Fly, Speed, High Jump, Spider, NoFall, AutoSprint, BoatFly.
- Implemented Reach attribute adjustment and TriggerBot with attack cooldown gating and configurable randomized tick delay.
- Implemented entity glow ESP and active-module HUD.
- Added module registry entries and saved settings for Block ESP, selected block IDs, colors, outline width, render distance, and trigger delay.

## Work still required before calling this release complete

- Implement actual world-render Block ESP geometry and the in-GUI block picker/color/outline/range controls.
- Implement the remaining registry-only modules (Step, Jesus, AutoClicker, Aim Assist, Velocity, KillAura, Fullbright, Tracers, FastPlace, FastBreak, NoSlow, AntiHunger, Xray, Container ESP).
- Compile and test against a live 1.21.11 Fabric client. This environment does not have Gradle installed, so compilation has not been run here.

The supplied 0.4.0 JAR is retained in `reference/` for baseline comparison; it is not treated as source code.
