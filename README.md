# Tower Conquest: Minecraft Edition

Fabric mod for Minecraft Java 1.20.1. Java 17 is used by GitHub Actions; players only need Fabric Loader and Fabric API in their Minecraft installation.

## Current prototype features
- Duel and co-op match modes.
- Mana economy (150 starting mana, +2 mana per second, cap 500).
- Eight summonable unit classes with different health, damage, movement and summon costs.
- Unit abilities activated by command.
- Co-op enemy waves every 45 seconds.
- Russian and English language resources.

## Commands
- `/tc help`
- `/tc start duel`
- `/tc start coop`
- `/tc stop`
- `/tc status`
- `/tc mana`
- `/tc team red` or `/tc team blue`
- `/tc summon hrun|ronin|golem|storm_mage|burrower|rune_knight|chicken_knight|goblin_accountant`
- `/tc ability <unit>`

## Build
GitHub Actions builds the mod on every push to the default branch. Open **Actions**, select **Build Tower Conquest**, then download the `tower-conquest-fabric-1.20.1` artifact from a successful run.

This is an early gameplay prototype. Units currently use vanilla zombie models; custom models, tower placement/health and a full UI are not yet implemented.
