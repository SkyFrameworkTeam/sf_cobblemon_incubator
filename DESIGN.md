# Design — Cobblemon Incubator

This file only contains what is recorded in the code and in my project notes. Sections marked TODO are for me to write.

## Why this mod exists (the problem it solves on my server)

I made this mod to cover incubating Cobbreeding eggs without carrying them, and accepting or discarding each Pokémon before it hatches.

## Key design decisions

I decided everything. Claude only wrote and reviewed the code following my instructions to carry out the whole process. Everything has been reviewed and supervised by me, in every mod I create.

Technical details recorded in the project notes:

- Incubator for Cobbreeding eggs. Accepting an egg sets Cobbreeding's timer to 0 and lets Cobbreeding hatch it.
- Tiers iron/diamond/netherite (6/12/18 slots, configurable), gender chosen when inserting, hatched Pokémon go to party, then PC.

## Problems found while using it

The incubator screen's text and star had layout problems that were fixed after a visual test.

## Permissions

No commands.

## Naming and versioning

- Naming: every SkyFramework mod starts with `sf_` (project folder, mod id and jar name). Rule set on 2026-10-28.
- Versioning: every real build (`build`/`jar`/`remapJar`) bumps the patch number of `mod_version` in `gradle.properties` before compiling, so every jar has a unique version.
- Jar names follow `sf_<id>-<loader>-<minecraft>-<version>.jar` in the newer mods.

## More detailed notes

- [NOTAS.md](NOTAS.md) (working notes, in Spanish)
- [README.md](README.md)
