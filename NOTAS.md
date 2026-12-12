# sf_cobblemon_incubator — "Cobblemon Incubator"

## ¿Tiene Cobblemon huevos nativos?
**No.** Cobblemon 1.7.3 no trae huevos ni crianza (en su jar solo hay modelos/partículas de movimientos como
Egg Bomb). En tu modpack los huevos vienen de **Cobbreeding 2.2.2** (Fabric; existe también para NeoForge, misma
versión). La incubadora se integra con Cobbreeding y **lo necesita** (dependencia obligatoria en los metadatos).

## Cómo funcionan los huevos de Cobbreeding (leído de su código)
- Son ítems `cobbreeding:*_pokemon_egg` con data components: `cobbreeding:timer` (ticks que faltan,
  `eggCycles × 600 × eggHatchMultiplier`), `cobbreeding:second`, `cobbreeding:name` (especie),
  `cobbreeding:egg_info` (propiedades cifradas con AES) y `cobbreeding:pokemon_properties` (si no hay cifrado).
- Solo avanzan en el inventario de un jugador (`PokemonEgg#inventoryTick`) y eclosionan al llegar a 0 directamente
  al equipo (eventos HATCH_EGG, Pokédex, formas regionales, Size Variations...).

## Diseño
- Bloque **Incubadora** con 3 huecos (solo huevos de Cobbreeding, 1 por hueco). Cada segundo resta al `timer` lo
  mismo que en el inventario × `speedMultiplier`. Los huevos se pueden sacar en cualquier momento (siguen como
  huevos normales).
- Cuando un huevo llega a 0 se queda **esperando tu decisión** y la pantalla muestra el Pokémon que nacerá
  (especie, variocolor, naturaleza, habilidad e IVs si el huevo los trae; Cobbreeding descifra con su propia función).
- **✔ Aceptar**: te da el huevo con el temporizador a 0 y es **Cobbreeding** quien lo eclosiona en el siguiente tick
  (su camino oficial, nada reimplementado). Si tu inventario está lleno no hace nada y te avisa.
- **✖ Rechazar**: descarta el huevo (irreversible, lo dice el tooltip). Ambos botones solo se activan con el huevo listo.
- No hay dependencia de compilación con Cobbreeding: se usan sus ids de componentes y una llamada por reflexión a
  `EggUtilities.extractProperties` (si fallara, simplemente no se muestran los detalles).
- Sin red propia: los botones usan el paquete vanilla de botón de menú y los datos viajan en el propio ítem.
- Receta: ` G ` / `IMI` / `III` (G cristal, I lingote de hierro, M bloque de magma). Se rompe con pico y suelta los huevos.

## Config `config/sf_cobblemon_incubator.json`
`speedMultiplier` (1.0), `incubationEnabled` (true).

## Pruebas
- NeoForge, servidor dev con Cobbreeding real: huevo cifrado reconocido, cuenta atrás, resumen (shiny + naturaleza
  leídos del huevo cifrado), Aceptar → Cobbreeding eclosiona un Pikachu variocolor en el equipo, Rechazar, no se
  puede aceptar un huevo no listo. Todo OK (prueba retirada del mod).
- Fabric: compila. Sin prueba en ejecución (Cobblemon no arranca en el dev de Fabric con mappings Mojang).
- La pantalla no se ha visto con un cliente real (layout calculado a mano: puede necesitar retoques de píxeles).

## Decisiones / pendiente
- Las habilidades de incubación de Cobbreeding (Cuerpo Llama, etc.) solo cuentan en el inventario; en la incubadora
  se usa `speedMultiplier`. Textura y receta son mías: cámbialas si quieres.

## Prueba de cliente (2026-11-08)
Cliente NeoForge automatizado (`sf_mods/_neoforge_clienttest`): abre la pantalla/pestaña, mueve el ratón y saca capturas. Revisado a ojo: se dibuja bien. Corregido tras verlo: el texto de hueco vacío se metía bajo los botones y la estrella de variocolor salía negra.

## v2026-11-17: niveles, sexo del huevo, descartes y recibir sin inventario (NF 1.0.7 / Fabric 1.0.4)
- **Niveles**: `incubator` (básica, 3 huecos, sin cambios), `iron_incubator` (6), `diamond_incubator` (12),
  `netherite_incubator` (18). Huecos de los mejorados en `config.tierSlots` (1-54). Mismo block entity para todos; el
  nivel sale del bloque. Recetas directas y de mejora (hierro y diamante en la mesa de crafteo con la anterior en el
  centro; netherita en la mesa de herrería con la plantilla de mejora). Texturas: `art/TierTextures.java` (recolorea la básica).
- **Compatibilidad**: la básica guarda igual que antes (lista "Items" con Slot). Si se bajan los huecos en la config, los
  huevos de huecos que ya no existen se guardan aparte y se sueltan al suelo en el siguiente tick (nunca se pierden).
- **Sexo**: Cobbreeding NO lo guarda (lo decide Cobblemon al nacer). Se decide al entrar el huevo en una incubadora con
  la proporción de la especie/forma y se escribe en sus propiedades (`pokemon_properties` o `egg_info` cifrado con
  `EggUtilities.encrypt`), así nace con ese sexo. Copia visible en custom_data `sf_incubator_gender` para el tooltip
  (en cualquier inventario) y la pantalla: ♂ azul / ♀ rosa / ⚲ gris. Config `revealEggGender` (true). Solo el sexo.
- **Recibir**: ya no da el huevo al inventario: eclosiona con `PokemonEgg#resolveForm` + `#hatchEgg` (camino oficial
  de Cobbreeding) -> equipo; si está lleno, PC; si el PC también, mensaje y el huevo se queda.
- **Descartar**: cualquier huevo (doble clic), y "Descartar ♂/♀ (N)" para todos los de ese sexo en todas las páginas
  (doble clic, "Confirmar (N)").
- **Páginas**: 6 filas de 18 px por página (el panel mide 238: cabe en ventanas de 240 de alto).
- **Pruebas**:
  - NeoForge, servidor dev con Cobblemon + Cobbreeding reales, autoprueba `selftest/` (`./gradlew runServer
    -Pselftest=true`, nunca en el jar): 10/10 (huecos por nivel, NBT antiguo, sobrantes, sexo al entrar y respetado,
    magnemite/tauros/chansey, reparto 341/400 machos en eevee, recibir al equipo con su sexo, equipo lleno -> PC,
    PC lleno -> se queda, descartes y contadores, páginas). Huevos cifrados (egg_info).
  - NeoForge, cliente real (`_neoforge_clienttest`, SFTEST_MODE=incubator): capturas de la pantalla de netherita, tooltips
    con el sexo, confirmación de descarte masivo, página 2 y tooltip del huevo en el inventario.
  - Fabric: compila; no probado en ejecución (Cobblemon no arranca en el dev de Fabric).
