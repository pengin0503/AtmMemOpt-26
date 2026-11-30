# AtmMemOpt port inventory — SUMMARY

Main deliverable: `PORT_INVENTORY.md` (52-row ledger + build audit + recommendations). This audit is READ-ONLY; no source files were changed. Research artifacts are in `port-research/`.

## Selected versions

- **NeoForge 26.1.2.130** — newest stable in the 26.1.2 line (Maven metadata 2026-11-26; .131/.132 = 404; `.0-beta`–`.70-beta` pre-releases). Nothing from 26.2/26.3 was used.
- **MC 26.1.2** (Mojang release, 2026-04-09). Its client jar is unobfuscated, so all checks used `jar tf`/`javap` with JDK 25.
- **MDG 2.0.148** (2.0.149 is latest on the plugin portal); Java 25 toolchain/release; no Parchment for 26.1.2 exists or is needed.

## Verdict counts (52 rows)

| verdict | count | rows |
|---|---:|---|
| **KEEP** | 29 | M2, M4, M5, M8a, M8b, M8c, M10, M11, M13/18, M19, M20, M23, M24, M25, M27, M28, M29, M30, M31, M33, M34, M36, M38a, M38b, M39c, M40, M41, M44, M45 |
| **FIX** | 16 | M6, M7, M9a, M9c, M9d, M12, M14, M16, M17, M21, M22, M26, M37, M39a, M39b, M42 |
| **DROP** | 4 | M9b, M15, M32, M35 |
| **BLOCKED** | 3 | M1 (owo-lib, no NeoForge 26.1.2 build), M3 (Iron's Spellbooks, no 26.1.2 build), M43 (The Aether, no 26.1.2 build) |

Correction worth noting: JEIStuff **does** have a 26.1.2 build (`jeistuff-26.1.2-1.3.0.jar`, CurseForge file 9131615), so M8b is KEEP, not BLOCKED. JEI/KubeJS/Iris/Oracle Index/AE2 also have 26.1.2 builds (JEI/KubeJS/AE2 beta-only). Mekanism and Create remain 1.21.1-only (modpack-level concern, not a module target).

## Recommended port order

1. Pure helpers and Wave 10 property tests (the 3 pure-Java property tests compile unchanged; 3 others need `Identifier`/`FontDescription` renames and removal of blocked 3P imports).
2. Mechanical rename sweep: M12, M16, M22, M37, M6.
3. Version-independent KEEP modules with available third-party builds.
4. Render-state rewrites as one batch: M9a, M9c, M9d, M39a, M39b, M42, M14, M26.
5. Redesign/drop decisions (M15+M17, M32, M35, M9b) after human sign-off.
6. Keep M1/M3/M43 gated off until their mods ship a NeoForge 26.1.2 build.

## Human decisions required

- M15/M17: drop old `BakedQuad` vertex interning vs. rewrite for the new immutable quad/model API.
- M32/M35: drop parallel recipe decode/memoization vs. reimplement around `prepare()`/`RecipeMap`/`scanDirectoryWithModifier`.
- M9b: accept vanilla `FramerateLimitTracker` inactivity throttling vs. retain a custom 15-fps unfocused cap.
- M9c/M39b: confirm the shadow-pass particle skip still has an effect after the `ParticleEngine.extract` rewrite.
- Accept beta-only JEI/KubeJS/AE2 builds for compile-only/runtime, or wait for stable.
- Remove vs. keep dormant config entries for M1/M3/M43.

---

# Scaffold phase — 26.1.2 / NeoForge 26.1.2.130 / Java 25

The inventory above was the source of truth; this section records the scaffold implemented on top of it. No FIX-module porting was attempted and no commit / push / PR was made.

## Build config changes
- `build.gradle`: MDG `2.0.148`, Java toolchain + `options.release` `25`, compileOnly pins `iris:qE5Y7GrZ`, `jei:dptdI3yM`, `jei-stuff-978621:9131615`; owo-lib and Iron's Spellbooks pins removed; `-Patm10_mods_dir` override retained. Added compile-time source exclusions (the gate for this scaffold) and test-source exclusions.
- `gradle.properties`: `minecraft_version=26.1.2`, `minecraft_version_range=[26.1.2,26.2)`, `neo_version=26.1.2.130`, `neo_version_range=[26.1.2.130,)`; `mod_version` unchanged at 0.1.0; `mod_description` updated. `loader_version_range` dropped (MDG 2.x default; literal `loaderVersion="[4,)"` in mods.toml).
- `gradle/wrapper/gradle-wrapper.properties`: Gradle `8.11.1` → `9.2.1` (8.11.1 cannot run on JDK 25; 26.1.x uses the 9.2 line).
- `README.md` version line + build requirement updated; `atmmemopt.mixins.json` `compatibilityLevel` → `JAVA_25`. No Parchment dependency added (none exists / is needed for 26.1.2).

## What is gated off and why
- **All 16 FIX modules** (M6, M7, M9a, M9c, M9d, M12, M14, M16, M17, M21, M22, M26, M37, M39a, M39b, M42) — need API rewrites; not attempted in this step.
- **All 4 DROP modules** (M9b, M15, M32, M35) — pending the human decisions below.
- **All 3 BLOCKED modules** (M1 owo-lib, M3 Iron's Spellbooks, M43 Aether) — no NeoForge 26.1.2 build.
- KEEP modules that do not compile as-is, also gated off with reasons in PROGRESS.md: M8a/M8b/M8c, M10, M20, M24, M31, M33/M34, M40, M41.
- Mixin entries for every gated-off mixin were removed from `atmmemopt.mixins.json` (a missing mixin class cannot be rescued by the plugin gate); all other gating uses the existing config flag + `AtmMemOptMixinPlugin` double gate.
- `AtmMemOpt.java` was reduced to a minimal scaffold `@Mod` (config registration + logger); the original body is preserved in git history at `d828439`. Commands were excluded with it.
- Tests for gated helpers were excluded; the 3 MC/3P-importing Wave 10 property tests and the 3 nominally pure property tests (which import gated helpers) were gated off rather than patched.

## Verification results
- `./gradlew --no-daemon build` with JDK 25: **BUILD SUCCESSFUL**; **43 tests, 0 skipped, 0 failures, 0 errors** (11 suites). The 1.21.1 baseline had 147 tests; the rest are gated off with their modules.
- `./gradlew --no-daemon runServer` smoke test: **PASSED**. Mod list AtmMemOpt 0.1.0 / MC 26.1.2 / NeoForge 26.1.2.130; `AtmMemOptMixinPlugin loaded`; **Loaded 1515 recipes** and 1617 advancements; cold boot **Done (15.448s)**, warm re-run **Done (1.596s)**; **0 mixin-apply failures**. Server was stopped cleanly with the console `stop` command (`Stopping server`, all chunks saved, Gradle `BUILD SUCCESSFUL`). Exact log lines and the local-only stdin helper used for the clean stop are documented in PROGRESS.md.

## Human decisions — OPEN (not decided in this scaffold)
- M15/M17: drop old `BakedQuad` vertex interning vs. rewrite for the new immutable quad/model API.
- M32/M35: drop parallel recipe decode/memoization vs. reimplement around `prepare()`/`RecipeMap`/`scanDirectoryWithModifier`.
- M9b: accept vanilla `FramerateLimitTracker` inactivity throttling vs. retain a custom 15-fps unfocused cap.
- M9c/M39b: confirm the shadow-pass particle skip still has an effect after the `ParticleEngine.extract` rewrite.
- JEI / KubeJS / AE2: accept beta-only 26.1.2 builds for compile/runtime, or wait for stable.
- M1/M3/M43: keep dormant config/gates until upstream ships 26.1.2 builds, or remove the config entries now.

Final chat message ends with `TASK_DONE`.

---

# Port-start step 1 — pure helpers + Wave 10 property tests

Implemented on the scaffold seed (`b4bfce0`); no commit / push / PR, no FIX modules ported, no open human decision taken. Full rationale and per-helper compile evidence are in `PROGRESS.md`.

## What changed
- `build.gradle`: un-excluded `JeiParallelAddRecipesHelper` (M34, KEEP) and four Wave 10 property test classes; kept M32/M37 helpers and their two test classes gated, with reasons in comments. `.gitignore` ignores the local `.gradle-home/` cache copy.
- `JeiParallelAddRecipesHelper` (KEEP): mechanical `ResourceLocation`→`Identifier`; JEI 26.1.2 beta's `IngredientSupplierHelper` now takes `IIngredientManagerInternal` + `ContextMap`, so the helper's JEI-facing methods were signature-updated. Its mixins remain gated for the later JEI integration step. `precomputeChunks`/`Precomputed`/`Batch` (the property-tested path) are unchanged.
- The 3 MC/3P-importing property tests were ported conservatively: Iron's `SpellSlot` import and `ResourceLocation` case removed, and every case backed by a BLOCKED/DROP/FIX-gated helper dropped (documented per method in `PROGRESS.md`). 11 cases remain across those classes plus `PropertyJeiPrecomputeEquivalenceTest` (3).
- Helpers that proved **not** version-agnostic were left gated and recorded: `ParallelJsonReloadHelper` (M37, old `ResourceLocation` reload pipeline), `RecipeParallelDecodeHelper`/`RecipeMemoizationHelper` (M32/M35 DROP), `DataComponentPatchOptHelper` (M10, removed MC APIs), `NbtInternOptHelper` (M40, `StringTag.getAsString()` gone), and the previously gated KEEP-nominal helpers with removed APIs.
- Scaffold baseline of 43 tests was re-verified before edits.

## Verification
- `./gradlew --no-daemon cleanTest test` (JDK 25): **BUILD SUCCESSFUL**, **15 suites / 54 tests / 0 failures / 0 errors / 0 skipped** — 43 baseline + 11 property cases. Four of the six Wave 10 classes are in the build; `PropertyJsonReloadEquivalenceTest` (M37) and `PropertyRecipeParallelEquivalenceTest` (M32) stay out with their helpers.
- `./gradlew --no-daemon build`: **BUILD SUCCESSFUL**.
- `runServer` smoke: **PASSED** — AtmMemOpt 0.1.0 loaded, 1515 recipes, `Done (16.245s)`, 0 mixin-apply failures, clean console `stop` and normal shutdown (`BUILD SUCCESSFUL`).
- Environment: `/home/hatch/.gradle` is read-only in this sandbox; a git-ignored workspace-local COW copy `.gradle-home/` was used as `GRADLE_USER_HOME`, with `JAVA_HOME=/home/hatch/tools/jdk25` and `JAVA_TOOL_OPTIONS=-Djava.net.preferIPv4Stack=true`.

Final chat message ends with `TASK_DONE`.
