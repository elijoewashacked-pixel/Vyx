# Apex Client 0.4.0-alpha — Implemented Modules

This list includes only modules with code in this release. It does not claim to cover every client modification that exists.

## Movement

- Fly — local no-gravity and vertical key control.
- Speed — horizontal movement acceleration.
- High Jump — increased upward jump impulse.
- Spider — upward impulse while colliding horizontally and moving/jumping.
- NoFall — resets the local fall-distance value; server-side fall validation can still apply.
- BoatFly — local no-gravity and vertical/horizontal movement for a ridden boat.

## Combat

- Reach — changes the client-side entity-interaction-range attribute to 6.0. The server's own range checks remain authoritative.
- TriggerBot — attacks a living entity when it is already the current crosshair target.

## Visuals

- ESP — applies local glowing outlines to entities currently loaded/tracked by the client.

## Player

- AutoSprint — enables sprint while a forward/back movement key is held.

## Not implemented in this release

KillAura, MultiAura, AimAssist, Aimbot, Hitbox, Criticals, NoSlow, Blink, Timer, NoClip/Phase, ElytraFly, AutoTotem, AutoPotion, spear automation, and advanced vehicle modes are not present. No placeholder toggles are included for them.
