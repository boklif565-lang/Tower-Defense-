# Tower Conquest: Minecraft Edition

Fabric mod for Minecraft Java 1.20.1.

## Gameplay update 0.3.0

- Mana starts at 250, regenerates at 4 per second, and can be improved up to level 5. Each level adds 2 mana per second; enemy defeats grant +25 mana.
- Four quick-summon slots are always visible: Z (Ronin), X (Rune Knight), C (Storm Mage), V (Hrun IV).
- Press G near a friendly unit to take control of it; WASD moves the fighter and G exits control.
- Press U to open the army menu, summon a unit, activate its ability, or upgrade the mana generator.
- Press M to reopen the game-mode menu.
- Four difficulty levels are available: Easy, Normal, Hard and Nightmare.
- Co-op waves use custom mod entities with mod textures and scale enemy count, health, damage and wave interval by difficulty. They are not sun-sensitive vanilla zombies.
- Each of the eight unit types is a registered mod entity with its own 64x64 texture, separate entity type, different dimensions, attributes, and an active ability.
- Hrun IV has 1000 normal health plus 1500 absorption, for about 2500 effective durability.
- Red and blue towers have 1000 health. Units select enemy troops first and attack the enemy tower when no nearer enemy is present.

## Controls

- Z / X / C / V — quick summon
- G — possess the nearest allied unit, or exit it
- WASD — steer while possessing a unit
- U — army menu
- M — mode and difficulty menu

## Requirements

- Minecraft Java Edition 1.20.1
- Fabric Loader
- Fabric API for Minecraft 1.20.1
- Java 17

The menu, HUD and entity textures are bundled inside the mod JAR; no separate resource pack is required.

## Important testing notes

The arena generator clears a 37 x 59 block region around world spawn. Back up an existing world or test in a new world before joining.
The eight custom unit types use a shared biped rig with individual texture skins and separate entity types. Fully unique geometry, class-specific animations, and in-game multiplayer balance testing remain future tasks.

## Build

Open GitHub Actions, select the latest successful Build Tower Conquest run, and download the tower-conquest-fabric-1.20.1 artifact.