# Nova Client 1.1.0

Client-side Fabric mod for Minecraft Java 1.21.4. Requires Fabric Loader, Fabric API, and Java 21.

## What's included
- Category tabs, scrolling, module descriptions, and active-state labels.
- Saved module states in `config/novaclient.properties`.
- Fullbright with gamma restoration.
- Inventory automation with cooldowns.
- Shared target validation for combat modules.
- ChestStealer delay reset when its container closes.

## Implemented modules
- **KillAura** — attacks the nearest visible living target within 4 blocks.
- **Triggerbot** — attacks a valid living entity under the crosshair when the attack cooldown is ready.
- **AutoTotem** — swaps a totem from the inventory into the offhand.
- **AutoArmor** — quick-moves armor from the inventory.
- **Fullbright** — temporarily raises gamma and restores its previous value when disabled.
- **ChestStealer** — quick-moves items from an open chest/container with a short delay.

ESP, Freecam, Nametags, and Xray remain placeholders marked **SOON**.

## Build
Use JDK 21 and Gradle 8.12.1. Run `gradle build` from the extracted project root. The compiled JAR is written to `build/libs/`.

Download `NovaClient-1.1.0-source.tar.gz` below and extract it to get the complete Gradle project.