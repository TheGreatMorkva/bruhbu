# MTweaker → GokiStats addon 1.2.0

Minecraft 1.12.2 · Forge 14.23.5.2860 · Java 8 · GokiStats 1.2.9

This is an addon port, not a second stat framework. Install it **with GokiStats** and remove the standalone `MTweaker-1.2.9-1.12.2.jar`.

## Implemented configuration

- Global GokiStats settings: key binding, sync interval, global cost/limit/bonus multipliers, death loss, revert cap/factor and Reaper health threshold.
- Per-stat modifiers, supported tool lists (including `modid:item@metadata`) and damage-source lists.
- Treasure Finder loot-table mapping through GokiStats' own `LootConfigDeserializer`.
- Mining Magician loot-table mapping: the addon's harvest handler rolls the configured table for eligible drops; a narrow coremod hook disables only GokiStats' fixed-pool predicate so rewards are not duplicated.
- Feather Fall `heightPerLevel`, used by the actual fall event and its displayed secondary bonus.
- Furnace Finesse block allow-list and radius, applied through a narrow coremod hook that routes GokiStats' furnace tick through an addon implementation. Vanilla furnaces and configured modded tile entities implementing `ITickable` are supported; vanilla furnaces are only accelerated while burning.
- Stealth `reaperModifier`, applied to the actual secondary Reaper chance and its displayed value.

## Configuration file

`config/gokistats_extended.cfg` is generated on first launch. It contains the original MTweaker-style sections. Edit it and restart the game/server. Install the addon on both client and server; the server's configuration controls gameplay.

Loot table entries use `block|namespace:loot_table`. Block entries may use `ore:oreDictionaryName`. Tool entries use `namespace:item` or `namespace:item@metadata`.

## Build

The project uses ForgeGradle 5.1 and the supplied GokiStats JAR in `libs/`. Forge 1.12.2 publishes the `userdev3` artifact; ForgeGradle 2.3 requests the obsolete `userdev` artifact and therefore cannot resolve Forge 14.23.5.2860. The workflow uses Gradle 7.3.3 with Java 8:

```sh
gradle build
```

The generated JAR is in `build/libs/`.

## Validation status and limitations

The project was source-reviewed against the supplied GokiStats 1.2.9 JAR. This environment does not contain a working ForgeGradle build runtime or Minecraft/Forge development runtime, so the full Forge build and in-game client/server tests have **not** been run. The bytecode hooks are narrow and fail open (if a target method does not match, the original GokiStats bytecode is retained). Check startup output for `[MTweaker-GokiStats] Applied runtime hooks` for each target class; a `WARNING: no hook applied` means that feature will remain unpatched. Test on a backup world before production use.
