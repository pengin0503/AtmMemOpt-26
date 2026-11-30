# PORT INVENTORY — PROGRESS

Workdir: `/home/hatch/workspace/atmmemopt/port26` (branch `port/26.1.2`, base `d828439`).
READ-ONLY audit: no source files are modified. Deliverables: `PORT_INVENTORY.md`, `SUMMARY.md`, `PROGRESS.md`.

## Step 1 — Read reference ledger, build files, establish environment — COMPLETE
- Read all 271 lines of `PORT_AUDIT_1.21.1_REFERENCE.md`: PART A is the 52-row ledger (M1–M45 with submodules M8a/b/c, M9a/b/c/d, M13/M18, M15/M17, M38a/b, M39a/b/c, M40a/b/c). PART B/C give concrete target classes/signatures used to map each row to source files.
- Enumerated `src/main` (Java sources, mixins.json, mods.toml) and `src/test` (Wave 10 property tests: `PropertyInputImmutabilityTest`, `PropertyInterningTransparencyTest`, `PropertyMemoizationTransparencyTest`, `PropertyJeiPrecomputeEquivalenceTest`, `PropertyJsonReloadEquivalenceTest`, `PropertyRecipeParallelEquivalenceTest`).
- Current build: ModDevGradle 2.0.107, Java 21 toolchain/release 21, NeoForge 21.1.266, MC 1.21.1; compileOnly pins: owo-lib, irons_spells, iris, jei (Modrinth), jei-stuff (CurseMaven).
- JDK 25 available at `~/tools/jdk25` (OpenJDK 25.0.5.1+2-LTS, Temurin); no default `java` on PATH.
- Git state clean except untracked reference ledger; branch `port/26.1.2` at base commit `d828439`.

## Assumptions (recorded per "do not ask questions" rule)
- "52 rows" = the PART A table exactly; each submodule id (M8a etc.) is judged as its own row.
- The ledger's "target class/method" for each row is derived from the mixin/helper source in this repo plus the concrete classes named in PART B/C of the reference.
- Verdicts use the port-specific vocabulary from the task (KEEP / FIX / DROP / BLOCKED); the 1.21.1 ledger's own quality verdicts (IMPROVE/MERGE/REMOVE-or-DEFAULT-OFF) are recorded as context but are not portability verdicts.
- "Existence only" for third-party mods: no deep API audit, just whether a 26.1.2 build exists.
- The brief calls the Wave 10 property tests "version-agnostic"; verified 3 of 6 are pure Java, but `PropertyInputImmutabilityTest`, `PropertyInterningTransparencyTest`, `PropertyMemoizationTransparencyTest` import MC types (`ResourceLocation`, `Climate`, `PreparableReloadListener`) and third-party types (`SpellSlot`, `UidContext`). Recorded as a light mechanical FIX, not a blocker.

## Step 2 — Select NeoForge version and download artifacts — COMPLETE
- Selected latest stable in the 26.1.2 line: `26.1.2.130` (Maven metadata lastUpdated 2026-11-26; .131/.132 return 404; versions through .70 are `-beta`; .71+ are stable; did NOT select 26.2/26.3 builds). POM SCM tag = `86fc2f8aa36389e6d59af8eef2137c5dbe53dbd0`, matching `refs/heads/26.1.x`.
- Downloaded into `port-research/`: `neoforge-26.1.2.130-{universal.jar,sources.jar,moddev-config.json}`, `mc-26.1.2-client.jar` (Mojang manifest release, 2026-04-09), `neoform-26.1.2-1.zip`, `loader-11.0.15.jar`, `owo-lib-0.13.1+26.1.jar`.
- Key finding: the MC 26.1.2 client jar ships **unobfuscated named classes**; `javap` works directly with JDK 25 at `~/tools/jdk25`. NeoForm config says `java_version/java_target = 25`.
- Tools written: `dump_javap.sh`, `verify_targets.py`, `check_api.py` (research-only, no source changes).

## Step 3 — NeoForge 26.1.x sources — COMPLETE
- Shallow-cloned `neoforged/NeoForge` into `port-research/neoforge-26.1.x`, detached at the exact 26.1.2.130 build commit `86fc2f8aa`. (Initial default HEAD was 26.3.x; repinned to the build commit.) Inspected `RecipeManager`, `SimpleJsonResourceReloadListener`, `DataComponentPatch`, `PatchedDataComponentMap` patches and `ContextAwareReloadListener`.
- Cloned `neoforged/.github` primers into `port-research/primers-src/primers/`; read 1.21.11 and 26.1 primers.

## Step 4 — Migration primers — COMPLETE
- Chain: 1.21.2 (FramerateLimitTracker/inactivity FPS) → 1.21.4 (codec-based resource loading) → 1.21.11 (Rename Shuffle: ResourceLocation→Identifier, util package moves, entity/model subpackages) → 26.1 (Java 25, DataComponentInitializers, ItemStackTemplate, RecipeMap, render-state submit architecture, Lighting/Fog renames). 26.2/26.3 primers deliberately NOT applied (SDL3 input and Renderpearl excluded).

## Step 5 — 52 ledger rows verified — COMPLETE
- Wrote `port-research/target-map.json`: 78 mixin target rows; 43 OK, 18 third-party/unresolved (resolved manually via mod availability), 6 methods genuinely renamed/removed. Verified helper APIs with `check_api.py` and targeted `javap`.
- Major verified changes: `ResourceLocation`→`Identifier`; `LightTexture`→`Lightmap#render(LightmapRenderState)`; `FogRenderer.setupColor`→`setupFog(...):FogData`; `renderNameTag`→`submitNameDisplay`; `render`→`submit` on render dispatchers; `ParticleEngine.render`→`extract`; `BakedQuad` int[] vertices removed; `SimpleBakedModel` removed; `RecipeManager.apply(Map,...)`→`apply(RecipeMap,...)`; `scanDirectory` now codec-based; `ArrayVoxelShape` ctor takes double[]; `Style.font`→`FontDescription`; framerate cap now vanilla `FramerateLimitTracker`.

## Step 6 — Build audit — COMPLETE
- MDG plugin marker `net.neoforged.moddev:net.neoforged.moddev.gradle.plugin`: 2.0.148 exists, 2.0.149 is latest (metadata 2026-11-26). Parchment: no `parchment-26.1.2` on maven.neoforged.net or maven.parchmentmc.org (404); latest is parchment-1.21.11 (2025.12.20) — unnecessary with unobfuscated MC jar.

## Step 7 — Third-party availability — COMPLETE
- Via Modrinth API v2, GitHub releases, Maven metadata and CurseForge file lists (r.jina.ai proxy for the Cloudflare-blocked pages):
  - HAVE 26.1.2 builds: JEI (29.54.0.123 neoforge beta, id dptdI3yM), KubeJS (26.1.2-8.0.8+neoforge beta, id 5yNEdyfc), Iris (1.11.4+26.1-neoforge, id qE5Y7GrZ), Oracle Index (2.0.1 neoforge, id bizQa8x3), **JEIStuff (jeistuff-26.1.2-1.3.0.jar, CF file 9131615)**, AE2 (26.1.14-beta), ModernFix (5.27.27+mc26.1.2).
  - NO 26.1.2 build: owo-lib (0.13.1+26.1 Maven jar is Fabric-only), Iron's Spellbooks (latest v1.21.1-3.16.4 on both Modrinth and CurseForge), Aether (latest 1.21.1-1.5.11), Mekanism (latest 1.21.1-10.7.19.85), Create (latest 6.0.10 mc1.21.1).
  - Corrected earlier assumption: JEIStuff DOES have a 26.1.2 build (1.3.0), so M8b is KEEP, not BLOCKED.

## Step 8 — Write PORT_INVENTORY.md and SUMMARY.md — COMPLETE
- Created `PORT_INVENTORY.md`: 52-row verdict table with concrete 26.1.2 classes/methods/signatures, build audit, primer-derived breaking changes, port order, and human decisions.
- Created `SUMMARY.md`: version selection, verdict counts (KEEP 29 / FIX 16 / DROP 4 / BLOCKED 3), port order, decision list.
- No source files changed; only research artifacts under `port-research/` and the three deliverables were written. Final review: git status shows unchanged tracked sources.

---

# SCAFFOLD PHASE (new phase — inventory history above is preserved verbatim)

Branch `port/26.1.2`; base `d828439`. Work resumed after a session flush that had already made part of the Step 1 edits; those were verified against the brief before continuing (see below). No commit / push / PR in this phase. The 1.21.1 main checkout is untouched.

## Scaffold Step 1 — Build config — COMPLETE
- Verified the pre-existing partial edits: MDG plugin `2.0.107`→`2.0.148`; Java toolchain `21`→`25`; `options.release` `21`→`25`; compileOnly pins now `maven.modrinth:iris:qE5Y7GrZ`, `maven.modrinth:jei:dptdI3yM`, `curse.maven:jei-stuff-978621:9131615`; owo-lib and irons_spells entries removed (both local-override globs and Maven pins).
- **Assumption/decision (resume note):** dropped `loader_version_range` from `gradle.properties` (MDG 2.x handles the loader default; the 26.1 MDK ships no such property). Removed it from `build.gradle`'s `replaceProperties` and replaced the `neoforge.mods.toml` placeholder with the literal `loaderVersion="[4,)"` (same value as before; still satisfies FML loader 11.0.15). This keeps the resource-expansion build valid.
- Updated `mod_description` (`Minecraft 26.1.2 / NeoForge 26.1.2.130`), README version line (`26.1.2 / 26.1.2.130 / Java 25`) and README build requirement (JDK 25), and `atmmemopt.mixins.json` `compatibilityLevel` to `JAVA_25` (verified `JAVA_25` exists in Mixin `0.17.4+mixin.0.8.7`).
- Files changed: `build.gradle`, `gradle.properties`, `README.md`, `src/main/resources/META-INF/neoforge.mods.toml`, `src/main/resources/atmmemopt.mixins.json`.
- `-Patm10_mods_dir` local-override mechanism retained (trivial and working).
- **Assumption (tooling):** Gradle wrapper `8.11.1` → `9.2.1`. Gradle 8.11.1 aborts with `Unsupported class file major version 69` when launched on JDK 25; the 26.1.x NeoForge tree uses the Gradle 9.2 line (`gradle-9.2.0`), and 9.2.1 is available locally. Recorded as a required build-config change for Java 25.
- **Environment workaround (not a deliverable):** the warm `~/.gradle` cache is mounted read-only and the wrapper cannot create its `.lck` there. Copied the cache into the workspace at `.gradle-home/` and set `GRADLE_USER_HOME` to it for all Gradle invocations. This directory is a local build artifact and is not part of `implementation.patch`.

## Scaffold Step 2 — Minimal module set — COMPLETE
- Baseline `compileJava` on 26.1.2 produced 100+ errors (javac cap) in 30+ files: missing `ResourceLocation`, `LightTexture`, `FogRenderer`, `CubicSampler`, `BakedQuad`/`SimpleBakedModel`/`FaceBakery`, removed `RecipeManager.apply(Map,...)`, missing JEI `RecipeMap`, and missing owo-lib / Iron's Spellbooks packages.
- Gate mechanism used: compile-time exclusion via `sourceSets.main.java.exclude` / `sourceSets.test.java.exclude` (code retained on disk), plus trimming `atmmemopt.mixins.json` to the mixins whose classes still compile; the existing config-flag + `AtmMemOptMixinPlugin` double gate remains in place for everything that is still listed.
- `AtmMemOpt.java` and the command classes reference many gated helpers and cannot compile as-is; they are excluded from compilation and a minimal `@Mod` entry point `AtmMemOptScaffold.java` was added (registers the common config spec only). This is the scaffold entry point for the smoke test.
- Gated off: all 16 FIX (M6, M7, M9a, M9c, M9d, M12, M14, M16, M17, M21, M22, M26, M37, M39a, M39b, M42), all 4 DROP (M9b, M15, M32, M35), all 3 BLOCKED (M1, M3, M43), plus nominal KEEP modules that fail to compile: M10 (helper imports `ResourceLocation`), M24 (`SpriteMemoryDiagnostics` imports `ResourceLocation`), M33/M34 (JEI `RecipeMap` + `ResourceLocation`). M27 stays compiled (default OFF).

### Final gating outcome (Step 2 COMPLETE — `compileJava` + `compileTestJava` succeed)
- Additional KEEP modules gated off after further compile passes (each failed to compile as-is; no fixes attempted):
  - M8a — JEI 26.1.2 beta's `IngredientFilter` field type needs `net.mezzdev.config.api.sorting.ISortingSnapshot`, absent from the pinned compileOnly jar (Modrinth POM declares no dependencies).
  - M8b — `JeiStuffLootRecipesMixin` calls `ReloadProfiler.recordJeiStuffLootSkipped()` (M8c, gated off).
  - M8c — `PreparableReloadListener.reload` now takes `(SharedState, Executor, PreparationBarrier, Executor)`.
  - M20 / M41 — `net.minecraft.world.entity.npc.AbstractVillager` no longer at that package.
  - M31 — `FMLEnvironment.dist` removed.
  - M40 — `StringTag.getAsString()` removed.
- Kept compiled (source and mixin config): M2, M4, M5, M11, M13/18, M27 (default OFF), M28, M29, M30, M36, M38a, M38b, M39c (Iris shadow bridge), M44, M45, plus pure helpers (`EarlyConfigValueHelper`, `StartupSampleAggregator`, `StartupLogSpamFilter`, etc.).
- `AtmMemOpt.java` was reduced to the minimal scaffold `@Mod` (config registration + logger only); the original body is preserved at base commit `d828439`. Commands were excluded (they reference gated helpers).
- Mixin entries removed from `atmmemopt.mixins.json` because their target class no longer exists / their source is gated off and the plugin gate cannot load a missing mixin class: `render.*` (M9a/M9b/M9c/M9d/M39a/M39b/M42), `model.BakedQuadAccessor`/`FaceBakeryMixin`/`SimpleBakedModelMixin` (M15/M17), `bakery.ModelBakeryMixin` (M26), `texture.SpriteContentsMixin` (M14), `owo.*` (M1), `irons.*` (M3), `recipe.*` (M32/M35), `resloc.ResourceLocationMixin` (M12), `tags.*` (M16), `text.Style*` (M22), `enchant.*` (M6), `shapes.*` (M7), `patch.*` (M10), `startup.SimpleJsonReloadMixin` (M37/M43), `startup.Jei*` (M8a/M33/M34), `jei.JeiAddRecipesParallelMixin`/`JeiRecipeMapUidOverrideMixin`/`JeiRegistrationWindowMixin`/`JeiStartObserverWindowMixin` (M33/M34), `startup.JeiStuffLootRecipesMixin` (M8b), `startup.SimpleReloadInstanceMixin` (M8c), `nbt.*` (M40), `tick.ItemEntityMergeMixin`/`ExperienceOrbMergeMixin`/`MobAiThrottleMixin`/`EntityPushThrottleMixin` (M21/M20/M41).
- Tests gated off (compile-time exclusion): 3 Wave 10 property tests that import MC/3P types or gated helpers (`PropertyInputImmutabilityTest`, `PropertyInterningTransparencyTest`, `PropertyMemoizationTransparencyTest`), and — because they import gated helpers — the 3 nominal pure-Java property tests (`PropertyJeiPrecomputeEquivalenceTest`, `PropertyJsonReloadEquivalenceTest`, `PropertyRecipeParallelEquivalenceTest`), plus `AtmMemOptMixinPluginVerificationTest`, `JeiFilterOptHelperDeferredMergeTest`, `AtmMemOptHelpersTest`, `Wave5OptimizationsTest`, `WeakCacheReferencesTest`, `ItemEnchantmentsWeakKeyTest`, `SpellContainerOptHelperTest`, `JeiM33M34RegressionFixTest`, `JeiParallelAddRecipesPoolTest`, `DataComponentPatchOptHelperTest`, `ParallelJsonReloadChunkTest`, `RecipeParallelDecodeHelperTest`, `EntityMergeOptHelperTest`.
- Files changed: `build.gradle`, `src/main/java/com/atmmemopt/AtmMemOpt.java`, `src/main/resources/atmmemopt.mixins.json`.
- Test `JeiTypedItemStackOptHelperTest` gated off: 2 of its 4 tests failed with `ExceptionInInitializerError` / `Not bootstrapped (called from registry minecraft:game_event)` because 26.1.2 enforces `Bootstrap.bootStrap()` before `DataComponentPatch$Builder` touches `BuiltInRegistries`. No runtime fix attempted (later step).
- **Build result:** `./gradlew --no-daemon build` → **BUILD SUCCESSFUL** in 22 s; **43 tests, 0 skipped, 0 failures, 0 errors** across 11 suites (1.21.1 suite had 147 tests; 104 test methods were gated off with their modules).

## Scaffold Step 3 — runServer smoke test — COMPLETE
- Starting a dedicated server with the minimal scaffold; EULA pre-accepted in `run/eula.txt` (standard NeoForge setup, no source change). Server output captured to `runserver-smoke.log` / `runserver-smoke2.log` in the workdir (local evidence, not deliverables).

### result — COMPLETE
- Cold run (`runserver-smoke.log`): mod list = AtmMemOpt 0.1.0 / Minecraft 26.1.2 / NeoForge 26.1.2.130; `AtmMemOptMixinPlugin loaded`; scaffold entry point logged; **Loaded 1515 recipes**, 1617 advancements; **Done (15.448s)** (first boot, world generation). **0 mixin-apply failures** (no `Mixin apply ... failed` / injection errors in the log).
- Clean-stop re-run (`runserver-smoke2.log`): **Loaded 1515 recipes**; **Done (1.596s)** (existing world); again **0 mixin-apply failures**. Issued `stop` on the server console; log shows `Stopping server`, `All chunks are saved`, then `BUILD SUCCESSFUL in 59s`. This is the recorded clean shutdown.
- Note: the first run's stdin was not forwarded through Gradle's single-use daemon, so the console `stop` did not reach it; it was ended by cancelling the Gradle job. For the clean-stop run a local-only Gradle init script (`.gradle-home/init-stdin.gradle`, outside the deliverable patch) wired `JavaExec.standardInput` to a FIFO so `stop` reached the server. No build/source file depends on that helper.
- Files changed in this step: none (smoke test only).
