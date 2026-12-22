# Tower Conquest: Minecraft Edition

Fabric mod for Minecraft Java 1.20.1.

## Current redesign

- On first player join, the mod creates a symmetric arena around world spawn with two visible team towers. It clears a 37 × 59 block area there, so test in a new world or back up an existing world first.
- The mode-selection screen opens automatically after connecting.
- PvP duel and co-op wave modes are started from clickable menu buttons.
- A compact HUD shows mana, selected mode and wave.
- Press **U** to open the army menu, summon a unit or activate its ability.
- Press **G** to reopen the game-mode menu.
- Units now use different Minecraft creature types instead of every unit being a renamed zombie. Their stats, equipment, summon costs and abilities differ.
- Co-op waves mix zombies, skeletons, spiders and pillagers.
- The arena, menus and unit management are controlled by the server, so players on LAN/Radmin VPN use the same match state.

## Controls

- **G** — game modes
- **U** — army and abilities
- Click the buttons in the screens to start a mode, summon a unit or activate its skill.

## Requirements

- Minecraft Java Edition 1.20.1
- Fabric Loader
- Fabric API for Minecraft 1.20.1
- Java 17 (used by Minecraft 1.20.1)

The UI and arena are included in the mod JAR; no separate resource-pack download is required for these assets.

## Build and download

GitHub Actions builds the mod on pushes to the main branch. Open **Actions**, select the latest **Build Tower Conquest** run with a green check, and download the tower-conquest-fabric-1.20.1 artifact.

## Remaining development

This is a substantial redesign, but it is not yet a finished commercial-quality Tower Defense game. The units currently use distinct vanilla creature models with custom stats/equipment; fully custom animated entity models and dedicated skins are still a separate task. Tower health, damage, victory conditions, balancing and in-game testing still need further work.
