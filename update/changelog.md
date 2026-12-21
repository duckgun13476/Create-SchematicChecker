## 3.30.64-release
1. Fix a Create 6 issue where the Schematicannon could print Copycats+ blocks without consuming their covering materials. This applies to both the Schematic Table and “Create and Upload Immediately”.
2. Count shared coverings only once per block and preserve material costs already included by Create.
3. Register the legacy Forge TorqueAPI locator only in packaged JARs.
4. Apply the upload check switch independently of Copycats material costs.
5. Back up the configuration before rewriting it. On upgrade, keep supported settings, add missing defaults, and move unsupported entries to the end of the file as comments.
6. Preserve the mod ID whitelist mode during configuration upgrades and synchronize whitelist notices when configuration is reloaded.
7. Clear displayed custom rules when manual configuration is disabled and reloaded.
8. Register Create 6-specific options only on compatible builds.
9. Retire online rule downloads and remove `/csc online test rules`. CSC ignores existing rule caches and leaves the files untouched. Built-in rules and local rules in `config/CSC/user_rule.json` still work.
10. Keep `online.enableAutoUpdate` as the periodic heartbeat switch, off by default. Version checks and sample reporting remain available. `online.UpdateInfo` controls version and statistics messages.
11. Stop sending queued samples after disabling `online.report` and running `/csc reload`. An upload already in progress may finish. Unsent samples remain queued.
12. Prevent simultaneous backups of schematics with the same name from overwriting each other.
13. Treat negative belt and chain conveyor count limits and negative conveyor angle limits as zero. Use Create's chain conveyor distance limit when available. Otherwise, CSC falls back to 50 blocks if its configured limit is below 3.
14. Shorten configuration help in all four languages and remove two TACZ ammo box entries from new default ban lists. Existing lists are preserved.
15. Forge 1.14.4 is no longer maintained or included in the default release builds.


## 3.30.63-release
1. Add resumable, hash-deduplicated schematic batch scanning and review.
2. Prevent unchecked or unsuccessfully cleaned schematics from being written back.
3. Harden Copycats material payment checks while preserving valid shared materials.
4. Match banned resource IDs accurately without substring collisions.
5. Filter unknown Copycats materials and repair empty or incomplete layers.
6. Restore missing Copycats material requirements for safe printing.
7. Preserve valid lectern and linked typewriter ghost frequencies.
8. Repair clipped fluid tanks as empty tanks and preserve valid tank groups.
9. Fix mechanical crafter links, input lists, and stale members.
10. Repair incomplete belts and correct chain-conveyor geometry checks.
11. Handle unused malformed palette entries and remove emptied block data.
12. Discard unidentified chest data without removing the chest block.
13. Allow Quark grates in the default block rules.
14. Notify uploaders when schematic data is truncated.
15. Correct whitelist-filter reports and queue rejection paths.
16. Fix concurrent scan log rotation.
17. Load the embedded TorqueAPI correctly on legacy Forge versions.
18. Handle truncated schematic uploads safely on Forge 1.16.5.
19. Fix corrupted schematic notifications on older Forge and Fabric versions.
20. Remove the unused Forge 1.15.2 Mixin refmap warning.



## 2.27.47-release
1. Fix Fabric 1.20.1 startup and world-entry crashes.
2. Repair malformed schematic entries, glue, and belts while accepting valid data.
3. Fix missing track shapes and use Create's chain-conveyor limit.
4. Support `*` in block and entity ID lists.
5. Identify truncated schematics as damaged files.
6. Fix Fabric jar refmaps and cross-version dependency resolution.



## 2.27.45-release
1. Disable the Quark fluidlogged-lava duplication repair by default; server operators may still enable it in CSC configuration.
2. Repair Copycats schematic layers with an air consumed-item by restoring the displayed material requirement, allowing safe printing without free materials.



## 2.27.43-release
1. Recover missing or malformed schematic statistic values instead of failing CSC startup.
2. Make the Create 6 radial-wrench packet guard runtime-configurable and disabled by default.
3. Report malformed Create super-glue entities with missing or invalid endpoints as CannotCheck instead of throwing a generic NBT error.

## 2.27.42-release
1. Fix Create 6.0.8 packet-guard Mixin descriptors across Forge, Fabric, and NeoForge; eliminate the NeoForge chain-rider shadow metadata warning.
2. Upload schematics that were modified by mod whitelist filtering, so compatible blocks can be reviewed and explicitly allowed in future rules.
3. Add chain command blocks, repeating command blocks, and structure blocks to the default schematic banblock list.
4. Prevent legacy Create targets from loading the Create 6-only filter packet Mixin and crashing at startup.

## 2.27.37-release
1. Rework abnormal-schematic reporting around the authenticated v2 API, with retry retention after upload failures.
2. Add a runtime-configurable, cross-version switch for the Quark fluidlogged-lava duplication repair. (#11)
3. Restore Sable/Create Aeronautics cross-sublevel fluid pumping on NeoForge 1.21.1. (#12)
4. Fix Create radial-wrench, chain-conveyor rider, and filter-item packet exploits.
5. Prevent CSC scan/report tasks from being submitted while the server is stopping; fix the NeoForge chain-rider startup crash.
6. Harden malformed schematic palette handling and preserve valid air/Copycats data.
7. Add modern Create Big Cannons fuze-component compatibility, including valid empty components.
8. Refresh migrated runtime configuration, complete translations, and make Create packet guards configurable.
9. Improve legacy dependency caching and idempotent/streaming release uploads.

## 1.21.27-release
1. Fix Quark fluidlogged grate lava duplication on Create 6 / NeoForge 1.21.1.
2. Fail closed when a schematic cannot be read or checked, and validate uploaded schematic paths before accessing files.
3. Close schematic NBT input and output streams reliably.

## 1.21.26-release
1. Add detection for tripwire string duper schematics.
2. Sanitize tripwire and tripwire hook powered states after schematic checks.
3. Refactor independent NBT check modules into separate checker classes.
4. Stop packaging and publishing the unmaintained Forge 1.14.4 build.

## 1.21.25-release
1. Fix data structure can't be read in the new version.(>1.20.1)
2. Full fix for all version clipboards.

## 1.21.24-release
1. Fix config overwrite mistake when launch game. (#10)

## 1.21.23-release
1. Fix unknown entity crash when schematic entities have no id.
2. Remove invalid entities without id and output a warning.
3. Add missing entity id warning translations.

## 1.21.22-release
1. Add config migration after version updates.
2. Regenerate config files after version updates and notify operators about the migration.
3. Add missing Create: Aeronautics compatibility entries.

## 1.21.21-release
1. Add whitelist mode scan-complete notice and config/command switch.
2. Fix the console format mistake.
3. Fix the reload delay problem.
4. Fix low version refmap problem.
5. Fix some block can't print in Create:Aeronautics. All blocks can be printed now.

## 1.21.20-release-hotfix
1. Fix fabric map mistake (crash).
2. Add support mark for Quilt (need fabric api and choose ignore java versions).
3. Fix script problem (1.15.2)

## 1.21.19-release-hotfix
1. Fix layer not in the release version.

## 1.21.18-release
1. Reworked the project structure for multi-version support.
2. Added support for Forge 1.14.4, 1.15.2, 1.16.5, 1.17.1, 1.18.2, 1.19.2, and 1.20.1.
3. Added support for Fabric 1.18.2, 1.19.2, 1.20.1, and 1.21.1.
4. Added support for NeoForge 1.21.1.
5. Fixed an issue in the Create filter removal logic.
6. Added an experimental checker for Create: Aeronautics


## 0.21.18-release
1. Fix the wrong remove in Create filter.

## 0.21.17-release
1. Fix Mekanism structure destroyed in upload.

## 0.21.16-release
1. Modify translate.
2. Add support for fluid tank.
3. Fix config register method.
4. Add Japanese language support.

## 0.21.15-release
1. Fix 1.21.1 neoforge clipboard problem.
2. Fix config crush problem.

## 0.21.14-release
1. Add compat for pattern schematic.
2. Fix check logic to maintain thread robust.

## 0.21.13-release
1.Add supportive to Axiom copycats place.

## 0.21.12-release
1. Add a degree config para to allow some blueprint.
2. Fix neoforge blueprint can't check in forge.
3. Add a degree show when conveyor more than 45°.

## 0.21.11-release
1. Fix a check problem in CopyCats.

## 0.21.10-release
1. Fixes ban entity do not work.

## 0.21.9-release
1. Fix a wrong check on copycats.
2. Add a broken schematic fix.
3. Add problem schematic upload.

## 0.21.8-beta
1. Fix a crush problem.
2. Add problem uploaded hook.

## 0.21.7-beta
1. Add a new method; now you can choose a whitelist of which mod should save nbt. All other mods will not print with nbt, which can prevent all unknown mod bugs like palette data.
2. Fix a bug about block output.
3. Supply missing translating.

## 0.21.6-beta
1. Remove junk Output.
2. Add a new function. Now you can use /csc help to know what's new.
3. Fix a bug when checking copycats.

## 0.21.5-beta
1. Fix Neoforge clipboard check problem and also strength another version.

## 0.21.4-beta
1. Fix a copyCats error print problem.

## 0.21.3-beta
1. Change Default language for a problem.
2. Fix when change track shape causes a render problem and crash potential risk in 0.5.1j and before.

## 0.21.2-alpha
1. Fix copycats check bug in the first rule.
2. Fix many problems at base\core.

## 0.21.1-alpha
1. Fix some bugs in the online method.
2. Add more check method from twilight forest.
3. Add more capability when using 6.0.+ versions schematic upload checking in low Create versin.

## 0.21.0-alpha
1. Add a stable version.
2. Fix many bugs.

## 0.20-demo
1. Plant core.

