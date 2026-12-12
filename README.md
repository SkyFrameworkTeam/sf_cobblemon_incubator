# Cobblemon Incubator

Incubadora para los huevos de Cobbreeding: los incuba sin llevarlos encima y te deja aceptar o descartar cada Pokémon antes de que nazca.

## Supported versions

- Minecraft: 1.21.1
- Loaders: Fabric, NeoForge
- Mod id: `sf_cobblemon_incubator`; current version(s): 1.0.4, 1.0.7

## Installation

1. Install the loader (and Fabric API on Fabric) for your Minecraft version.
2. Put the mod jar in the `mods` folder of the client and/or server.
3. Install the dependencies (read from the mod metadata: `fabric.mod.json` / `neoforge.mods.toml` / `mods.toml`):
   - Fabric: required: Cobblemon (`cobblemon` >=1.7.0), Cobbreeding (`cobbreeding` >=2.2.0), Fabric API (`fabric-api` *)
   - NeoForge: required: Cobblemon (`cobblemon` [1.7.0,)), Cobbreeding (`cobbreeding` [2.2.0,))

## Commands and permissions

No commands were found in the source.

## Building

Each loader folder is a Gradle project: run `./gradlew build` inside it. The jar is written to `build/libs/`.

Some of these projects compile against third-party jars kept outside the repository in `../../_libs/<loader>/`
(see the `files('../../_libs/...')` lines in `build.gradle`). They are not redistributed here: download the versions
named in `build.gradle` from Modrinth/CurseForge and put them in that folder before building.

## Links

- Issues and suggestions: https://github.com/SkyFrameworkTeam/SkyFrameworkMods-Issues/issues
- Discord: TODO(Javi): add the SkyFramework Discord invite.
- How this mod was made (AI assistance): [AI_DISCLOSURE.md](AI_DISCLOSURE.md)
- Design notes: [DESIGN.md](DESIGN.md)

