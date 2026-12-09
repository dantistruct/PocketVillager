# Changelog

## [1.0.2] - 2026-12-09

### Changed
- **Redesigned `VillagerCrate: Handbook` (2-Page Open-Book UI)**:
  - Upgraded from a single-page vanilla written book to a custom **2-page open-book spread** built directly from authentic vanilla Minecraft `book.png` pixel art.
  - Added a dedicated **Introductory Page** featuring the Villager Crates pixel-art logo and welcome message, paired with a clickable **Table of Contents** and controls legend.
  - Replaced plain keybind text with **1:1 Minecraft pixel-art visual control indicators** (white mouse icons with orange left/right/scroll highlights and beveled pixel-art keyboard keycaps using native Minecraft font) that dynamically reflect your current keybindings.
  - Replaced text crafting instructions with a live **vanilla 3×3 Crafting Table UI** displaying 4 Glass corners, cycling dyed Beds (`#minecraft:beds`), and the Villager Crate output with interactive item hover tooltips.
  - Added **1:1 isometric Minecraft pixel-art automation diagrams** for both Villager Breeder and Iron Golem Spawner crates with live cycling input/output item overlays and Redstone Comparator tooltips.
  - Removed the truncated `"Controls below automatically match your current..."` note.

## [1.0.1] - 2026-12-07

### Added
- **In-Game Guide Book (`VillagerCrate: Handbook`)**:
  - 7-page handbook explaining crafting, capturing, trading, spawner crates, iron golem spawners, and hopper automation.
  - Uses native dynamic keybinds (`Component.keybind`) so controls automatically match each player's current keyboard remaps or controller settings.
  - Automatically given to new players on first spawn, and re-given after death **only** when `keepInventory` is disabled (`false`). Also available in the Villager Crates Creative tab.

## [1.0.0] - 2026-12-06

### Added
- **Villager Crates**: Craftable glass display crates (`4 Glass + 1 Bed`) supporting dynamic capture of adult villagers and vanilla/modded workstations.
- **In-World Trading & Bulk Shift-Click**: Full vanilla trading screen with `CrateMerchantMenu` support for Shift+Click bulk stack trading, cured-villager / Hero of the Village discounts, and twice-daily restocking (`08:00` and `14:00`).
- **Live Trade Restock Cooldown Timer**: Real-time `M:SS` + exact tick countdown banner, progress bar, and hover breakdown tooltip inside the trading screen whenever trades are out of stock.
- **Villager Spawner Crates**: Capture 2 villagers in a bed crate to breed 1 villager every 10 minutes using Bread, Carrots, Potatoes, or Beetroots.
- **Iron Golem Spawner Crates**: Reinforce an empty crate with Cobblestone to capture an Iron Golem and generate 5 Iron Ore every 3 minutes using furnace fuel, complete with in-world 3D gauges.
- **Profession-Specific Inventory Artwork**: Crisp 64×64 Minecraft pixel-art sprites for empty crates, spawners, golem crates, and all 14 vanilla villager profession outfits (both in crates and handheld).
- **Hopper & Comparator Automation**: `WorldlyContainer` support for top/side fuel input, bottom output + empty bucket extraction, and Redstone Comparator signal output.

### Fixed & Hardened
- Plugged multiplayer trading-screen extraction dupes, spawner-splitting exploits, stacked-item capture dupes, Creative empty-crate drop spam, explosion crate deletion, and profession-lock bypasses.
- Sanitized captured entity NBT (UUID, sleeping state, leads, passengers) to prevent duplicate UUID rejections and ceiling suffocation.
- Added `UseBlockCallback` handling so offhand shields/totems never block Shift+Right-Click extraction or pickup.
