# Design — Cobblemon Incubator

This file only contains what is recorded in the code and in my project notes. Sections marked TODO are for me to write.

## Why this mod exists (the problem it solves on my server)

TODO(Javi): explain what was missing on your server and why you wanted it.

## Key design decisions

- Incubator for Cobbreeding eggs. Accepting an egg sets Cobbreeding's timer to 0 and lets Cobbreeding hatch it.
- Tiers iron/diamond/netherite (6/12/18 slots, configurable), gender chosen when inserting, hatched Pokémon go to party, then PC.

## Permissions

No commands. TODO(Javi): describe any other permission rules (owner checks, claims, config).

## Naming and versioning

- Naming: every SkyFramework mod starts with `sf_` (project folder, mod id and jar name). Rule set on 2026-10-28.
- Versioning: every real build (`build`/`jar`/`remapJar`) bumps the patch number of `mod_version` in `gradle.properties` before compiling, so every jar has a unique version.
- Jar names follow `sf_<id>-<loader>-<minecraft>-<version>.jar` in the newer mods.

## More detailed notes

- [NOTAS.md](NOTAS.md) (working notes, in Spanish)
- [README.md](README.md)
