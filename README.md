# Villager Crates (PocketVillager)

![Villager Crates Hero Banner](docs/media/01_hero_banner.png)

<p align="center">
  <a href="https://ko-fi.com/psychomantys">
    <img src="docs/media/kofi_button.png" alt="You can buy me a ko-fi!" width="460" />
  </a>
</p>

**Villager Crates** is a Minecraft **26.3 (Fabric)** mod that lets you capture villagers, workstations, and iron golems into compact, decorative glass display crates — complete with full in-world trading, live restock cooldown timers, villager breeding, iron ore spawners, hopper automation, and profession-specific inventory sprites.

---

## Gallery & In-Game Showcase

### Compact In-World Trading Hall
![In-World Trading Hall Showcase](docs/media/02_trading_hall_showcase.png)

### Automated Villager Breeder & Iron Golem Spawner GUIs
![Villager and Iron Golem Spawners](docs/media/03_spawner_guis_showcase.png)

### Villager Job Blocks
![Villager Job Blocks](docs/media/04_profession_sprites_showcase.png)

---

## Features

### Villager Trading Crates
- **Easy Crafting**: Craft a `Villager Crate` using **4 Glass** (corners) + **1 Bed** (center).
- **Dynamic Workstation & Villager Capture**:
  - **Shift + Right-Click** any vanilla or modded villager workstation (Lectern, Fletching Table, Blast Furnace, Composter, etc.) to capture it into the crate.
  - **Shift + Right-Click** (or Right-Click) any adult villager to capture them into the crate.
  - Unlocked novice villagers automatically adopt the workstation's profession, while leveled/traded villagers keep their locked profession, XP, level badge, and trades intact.
- **In-World Trading**:
  - Right-click any face of a placed Villager Crate (with any item in hand or empty hand) to open the vanilla trading UI.
- **In-Game Guide (`VillagerCrate: Handbook`)**:
  - Custom 2-page open-book Minecraft UI with an introductory logo page, clickable Table of Contents, visual mouse & keycap control icons, live 3×3 crafting recipe grid, and isometric hopper/comparator automation diagrams. Automatically given to new players on first spawn (and after death only when `keepInventory` is disabled).
- **Live Trade Restock Cooldown Timer**:
  - Whenever any trade is out of stock, a sleek countdown banner appears on the trading screen showing both **real-time (`M:SS`)** and **exact ticks remaining**, locked trade count, and a live progress bar. Trades unlock live when the timer hits `0:00`.
- **Villager Job Blocks**:
  - Empty crates display as clean transparent oak-and-glass crates.
  - Populated crates display custom 64×64 Minecraft-styled pixel art showing each villager's exact job outfit (all 14 vanilla professions + unemployed).
- **Handheld Villager Extraction**:
  - **Shift + Right-Click** a placed single-villager crate with an empty main hand to extract the villager into your hand while leaving the workstation crate in place. Right-click the ground to release the villager back into the world, or right-click an empty crate to deposit them.

### Villager Spawner Crates (Breeder)
- Capture **2 villagers** into a bed crate (no workstation) to create a **Villager Spawner Crate**.
- Place it in the world and supply **Bread** (3 per villager) or **Carrots / Potatoes / Beetroots** (12 per villager) in the food slot to breed **1 Villager every 10 minutes** into the 8-slot storage grid.
- Features a 10-bar fuel gauge, countdown timer, and an in-world `FULL` warning badge when storage is full.

### Iron Golem Spawner Crates
- **Shift + Right-Click** Cobblestone or Mossy Cobblestone with an empty Villager Crate to reinforce it into a **Cobblestone Crate (Golem Mode)**.
- Right-click an **Iron Golem** to capture it into the crate.
- Place it in the world and supply furnace fuel (Wood, Coal, Charcoal, Coal Blocks, Lava Buckets, etc.) to produce **5 Iron Ore every 3 minutes** into its 8-slot output storage.
- Features in-world 3D front-face gauges (animated flame, 3-minute countdown timer, 10-bar fuel meter, 3D miniature Iron Ore, cumulative ore counter, and vertical fill bar).

### Automation & Lossless Safety
- **Hopper & Comparator Support**: Hoppers insert fuel/food from the top/sides into Slot 0 and extract outputs (and empty Lava Buckets) from the bottom without draining fuel. Comparators read spawner fill levels.
- **Lossless Breaking & Explosions**: Breaking or exploding crates preserves villagers, golems, workstations, trade offers, XP, fuel burn time, and iron ore counters.
- **Multiplayer Safe**: Protects against trading-screen extraction dupes, spawner-splitting, stack-mutation dupes, and griefing outside build permissions.

---

## Crafting Recipe

```text
[ Glass ] [       ] [ Glass ]
[       ] [  Bed  ] [       ]
[ Glass ] [       ] [ Glass ]
```

---

## Controls Quick Reference

| Action | Control |
| :--- | :--- |
| Capture Workstation / Cobblestone | `Shift + Right-Click` block while holding empty crate |
| Capture Villager / 2nd Villager / Iron Golem | `Shift + Right-Click` or `Right-Click` mob while holding crate |
| Open Villager Trade Screen / Spawner GUI | `Right-Click` any face of placed crate |
| Extract Villager into Hand | `Shift + Right-Click` placed villager crate (empty main hand) |
| Pick Up Placed Crate | `Shift + Right-Click` empty/spawner/golem crate (empty main hand) |
| Release Handheld Villager into World | `Right-Click` ground while holding `Villager` item |
| Deposit Handheld Villager into Crate | `Right-Click` empty crate while holding `Villager` item |
| Place Adjacent Crate / Block | `Shift + Right-Click` placed crate while holding a block/populated crate |

---

## Requirements

- **Minecraft**: `26.3`
- **Mod Loader**: Fabric Loader `>= 0.19.5`
- **Dependencies**: [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api)

---

## Building from Source

Requires **Java 25** (JDK 25).

```bash
./gradlew build
```

The compiled mod JAR will be output to `build/libs/villagercrates-<version>.jar`.

---

## Support

If you enjoy **Villager Crates** and want to support future updates:

[![You can buy me a ko-fi!](docs/media/kofi_button.png)](https://ko-fi.com/psychomantys)

---

## License

This project is licensed under the [MIT License](LICENSE).
