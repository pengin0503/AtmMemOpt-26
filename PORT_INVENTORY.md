# AtmMemOpt — Port Inventory: 1.21.1 / NeoForge 21.1.266 → 26.1.2 / NeoForge 26.1.2.130 (Java 25)

READ-ONLY audit. No source code was modified. Checklist = all 52 rows of `PORT_AUDIT_1.21.1_REFERENCE.md` PART A (M1–M45 incl. submodules). Verdict vocabulary: **KEEP** (ports as-is / trivially), **FIX** (ports with the concrete change described), **DROP** (target gone, vanilla fixed it, or mechanism obsolete), **BLOCKED** (third-party mod has no 26.1.2 build — mod named).

## Sources of truth used

- NeoForge artifact selection: [Maven metadata](https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml) (lastUpdated 2026-11-26). Highest 26.1.2.x is **26.1.2.130**; .131/.132 return 404; `.0-beta`…`.70-beta` are pre-releases, `.71`+ are stable; [changelog](https://maven.neoforged.net/releases/net/neoforged/neoforge/26.1.2.130/neoforge-26.1.2.130-changelog.txt) confirms .130 is a normal stable release. Stayed in the 26.1.2 line (no 26.2/26.3).
- MC jar: [version manifest](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json) → 26.1.2 (release 2026-04-09) → client jar. The 26.1.2 client jar ships **unobfuscated named classes**; all class/method/field checks below are `jar tf` + `javap` with JDK 25 (`~/tools/jdk25`).
- NeoForge sources: shallow clone of `neoforged/NeoForge` at commit `86fc2f8aa36389e6d59af8eef2137c5dbe53dbd0` (POM SCM tag of 26.1.2.130 = tip of `26.1.x`), plus the published `-sources.jar`.
- Migration primers: [docs.neoforged.net/primer](https://docs.neoforged.net/primer/docs/) (source: `neoforged/.github/primers`). Used 1.21.2, 1.21.4, 1.21.11 and 26.1. **26.2/26.3 primers were deliberately not applied** — SDL3 input and Renderpearl are 26.3 changes and do not apply here.
- Third-party existence: Modrinth API v2, GitHub releases, Maven metadata, and CurseForge file lists. Existence only — no deep third-party API audit.
- Research artifacts (jars, javap dumps, scripts, primer clone) are under `port-research/`.

## Verdict table (52 rows)

| id | 1.21.1 target class/method (mechanism) | 26.1.2 state — verified | verdict |
|---|---|---|---|
| M1 | `io.wispforest.owo.ext.DerivedComponentMap`, `ItemStack.owo$derivedMap` via `MethodHandle.invokeExact` | owo-lib `0.13.1+26.1` exists on `maven.wispforest.io` but the jar ships `fabric.mod.json` and **no NeoForge build**; Modrinth 26.1.2 tag is Fabric/Quilt only | **BLOCKED** — owo-lib (no NeoForge 26.1.2 build) |
| M2 | `PatchedDataComponentMap.fromPatch/applyPatch/restorePatch/copy` | All four methods exist; NeoForge patch adds `isPatchEmpty()`, `patchEquals()`, and a collision-resistant identity-based `hashCode()` (affects key assumptions, not method names) | **KEEP** |
| M3 | Iron's `ISpellContainer.create/getOrCreate`, `SpellContainer.toImmutable`, `SpellData.fromNBT`, `SpellSlot.create`, `getEmptySlotArray()`/`getEmptyContainer()` | No Iron's Spellbooks 26.1.2 build: Modrinth newest `1.21.1-3.16.4`; CurseForge latest `v1.21.1-3.16.4` (2026-11-19), no 26.1.2 file | **BLOCKED** — Iron's Spellbooks |
| M4 | `net.irisshaders.iris.pipeline.PipelineManager.preparePipeline` (`remap=false`, reflective field release) | Iris `1.11.4+26.1-neoforge` exists (release, 2026-09-13); target is `remap=false`, so no mapping churn (API re-verify at integration time) | **KEEP** |
| M5 | `NativeImage.<init>(Format,IIZ)`, `<init>(Format,IIZJ)`, `close()` | All constructors and `close()` exist unchanged; `pixels` field still present for diag | **KEEP** (default OFF; consolidation is a 1.21.1 quality note, not a port issue) |
| M6 | `ItemEnchantments.withTooltip`, `Mutable.toImmutable`, fields `enchantments`, `showInTooltip` | `withTooltip` → `addToTooltip(Item$TooltipContext, Consumer<Component>, TooltipFlag, DataComponentGetter)`; `showInTooltip` field removed; `enchantments` is now `Object2IntOpenHashMap<Holder<Enchantment>>`; `EMPTY` and `Mutable.toImmutable()` remain | **FIX** — retarget to `addToTooltip`, drop the `showInTooltip` accessor, widen accessor field type; update `emptyNoTooltip` policy to the new API |
| M7 | `BitSetDiscreteVoxelShape`, `ArrayVoxelShape.<init>(DiscreteVoxelShape, DoubleList×3)`, `Shapes.create/joinUnoptimized` | `Shapes.create/joinUnoptimized`, `BitSetDiscreteVoxelShape` and `xs/ys/zs` exist; `ArrayVoxelShape` ctor is now `(DiscreteVoxelShape, double[], double[], double[])` | **FIX** — convert each `DoubleList` to `double[]` before constructing; rest unchanged |
| M8a | JEI `IListElementInfo`, `IngredientFilter`, `ElementSearch`, `TypedItemStack` snapshots | JEI `29.54.0.123` neoforge for 26.1.2 exists (beta, 2026-11-22; Modrinth id `dptdI3yM`); no deep API audit per brief | **KEEP** (verify remap=false targets when the build is pinned) |
| M8b | JEIStuff `cy.jdkdigital.jeistuff.recipe.LootRecipes` + `LootTable` | `jeistuff-26.1.2-1.3.0.jar` exists (NeoForge, CF file 9131615, 2026-10-11); note the overall latest file is `1.21.1-1.4.0`, so pin the 26.1.2 file explicitly | **KEEP** |
| M8c | `SimpleReloadInstance.of(ResourceManager, List, Executor, Executor, CompletableFuture<Unit>)` — `WrapOperation` on NEW | `of(...)` signature unchanged; a `create(..., boolean)` overload now exists and callers (`ReloadableResourceManager`, `ReloadableServerResources`) still reference `of` | **KEEP** (verify the actual reload path in a dev run) |
| M9a | `BlockEntityRenderDispatcher.render(...)`, `EntityRenderDispatcher.renderShadow/shouldRender` | Render-state rewrite: `render` → `submit(S, PoseStack, SubmitNodeCollector, CameraRenderState)` + `tryExtractRenderState(E,float,CrumblingOverlay)`; `renderShadow` removed (shadow extraction moved to `EntityRenderer.extractShadow/getShadowRadius/getShadowStrength`); `shouldRender` unchanged | **FIX** — retarget culling to `submit`/`extract*`; re-derive the shadow-culling hook from the new render-state path |
| M9b | `Minecraft.getFramerateLimit()` + `windowActive` (cap 15 when unfocused) | Both gone. Vanilla since 1.21.2 has `FramerateLimitTracker.getFramerateLimit()` + `InactivityFpsLimit` (10 fps minimized, 30/10 fps after inactivity) with `FramerateThrottleReason` | **DROP** — vanilla fixed the idle/unfocused throttle; re-implement only if a custom 15 fps cap is still required (human decision) |
| M9c | `ParticleEngine.render(LightTexture, Camera, float, Frustum, Predicate)` | → `extract(ParticlesRenderState, Frustum, Camera, float)`; `createParticle(...)` unchanged | **FIX** — retarget the distance predicate to `extract`/render-state submission |
| M9d | `EntityRenderer.renderNameTag`, `ClientLevel.getSkyColor` | `renderNameTag` → `submitNameDisplay(S, PoseStack, SubmitNodeCollector, CameraRenderState)` (+ optional y-offset overload); `ClientLevel.getSkyColor` removed; sky/fog color now in `FogData.color`/`FogRenderer.setupFog` | **FIX** — retarget nameplate culling and sky sampling to the render-state API |
| M10 | `DataComponentPatch.map` (reflection), `builder()`, `Builder.build()` | `map` field, `builder()`, `set/remove/build`, `forget`, `split` all exist; `get` is now `get(DataComponentGetter, DataComponentType)` and NeoForge adds `getPatch(DataComponentType)` | **KEEP** (helper uses only `map`; switch to `getPatch` if a value read is added) |
| M11 | `net.minecraft.util.ThreadingDetector.checkAndLock/checkAndUnlock` | Same package, same public methods, same semaphore-based contract | **KEEP** |
| M12 | `ResourceLocation` factories (`createUntrusted`, `withDefaultNamespace`, `tryBuild`, `tryBySeparator`, `bySeparator`, constants) | 1.21.11 Rename Shuffle: class is `net.minecraft.resources.Identifier`; all listed methods and `DEFAULT_NAMESPACE`/`REALMS_NAMESPACE` still exist | **FIX** — mechanical global class/import/descriptor rename; behavior unchanged |
| M13/18 | `Climate.Parameter.point/span/min/max`, `Climate.RTree.Node.<init>`, shared `Parameter[]` cache | `Climate$Parameter` is now a record with `point(float)`, three `span(...)` overloads, `min()/max()`; `Climate$RTree$Node` constructor still present | **KEEP** (no API change; keep the 1.21.1 quality fixes around defensive copies intact) |
| M14 | `SpriteContents.increaseMipLevel`, `upload(IIII NativeImage[])`, `uploadFirstFrame`, reflective `animatedTexture`/`byMipLevel` | `increaseMipLevel` and reflection fields exist; `upload(IIII,NativeImage[])` → `uploadFirstFrame(GpuTexture,int)`; `NativeImage.pixels` unchanged | **FIX** — retarget upload hook and release path to the GpuTexture-based method |
| M15 | `FaceBakery.bakeQuad`, `BakedQuad` ctor with `int[] vertices`, `ItemOverrides`, `SimpleBakedModel` | `BakedQuad` moved to `net.minecraft.client.resources.model.geometry.BakedQuad` and **rewritten**: `int[] vertices`/`getVertices()` gone (positions are `Vector3fc`, UV packed into `long`, new `MaterialInfo`); `SimpleBakedModel`, `ItemOverrides`, `BlockElementFace/Rotation` removed; `FaceBakery` moved to `...model.cuboid.FaceBakery` | **DROP** — vertex-array interning mechanism no longer exists; a fresh interner for the new immutable `BakedQuad` objects would be a new feature (human decision) |
| M16 | `TagEntry.element/optionalElement/tag/optionalTag`, `@Accessor("id")` | Factories/fields exist unchanged, but their `ResourceLocation` params/fields are now `Identifier` | **FIX** — mechanical `Identifier` type rename in mixed signature and helper keys |
| M17 | `ModelPart.Vertex(FFFFF)` ctor; `SimpleBakedModelMixin` quad interning | `ModelPart$Vertex` ctor unchanged; the `SimpleBakedModel` extension point is gone (see M15) | **FIX** — keep vertex dedup, delete the SimpleBakedModel mixin/helper path |
| M19 | `AtmMemOptMixinPlugin` gating cleanup only | No target API; plugin uses Mixin 0.17.4 / MixinExtras 0.5.5 shipped with NeoForge 26.1.2 | **KEEP** |
| M20 | `Mob.serverAiStep` | Unchanged | **KEEP** |
| M21 | `ExperienceOrb.scanForEntities/tryMergeToExisting/merge`, `ItemEntity.mergeWithNeighbours/mergeWith`, `LivingEntity.pushEntities` | `scanForEntities` → `scanForMerges`; `tryMergeToExisting(ServerLevel, Vec3, int)` signature changed; `mergeWith` gone; `mergeWithNeighbours` and `pushEntities` unchanged | **FIX** — retarget the merge hooks to `scanForMerges`/new `tryMergeToExisting`/`tryToMerge` descriptors |
| M22 | `Style.create(...)`, `PlainTextContents.create(String)`, `Style.font` accessor | `create` and `PlainTextContents.create` exist; `Style.font` type changed from `Optional<ResourceLocation>` to the new `FontDescription` type; new `shadowColor` field | **FIX** — retarget `Style.create` descriptor and font interning to `FontDescription` |
| M23 | none (load-only gate cleanup) | No target API | **KEEP** |
| M24 | `BitmapProvider.<init>`, `close()` | Both exist (package `net.minecraft.client.gui.font.providers` unchanged) | **KEEP** |
| M25 | mixin config-side consistency (config is common.toml by design) | Config is registered programmatically via `ModConfig.Type.COMMON`; no `@ModConfig(side=…)` markers exist to change. Mixin config remains client/common lists | **KEEP** |
| M26 | `ModelBakery.<init>`, `bakeModels`, reflective staging maps | `bakeModels(MaterialBaker, Executor)` exists; none of `modelResources/loadingStack/unbakedCache/bakedCache/topLevelModels/bakedTopLevelModels/modelGroups` exist. New fields: `unbakedBlockStateModels`, `clientInfos`, `resolvedModels` | **FIX** — update `STAGING_FIELDS`; the audit degrades gracefully today (`AUDITS_UNAVAILABLE`), so this is diagnostic quality only |
| M27 | `ModelPart$Vertex` interning | Constructor and vertex storage unchanged | **KEEP** |
| M28 | JEI `IngredientFilterInternal` uid path | JEI 26.1.2 build exists (see M8a) | **KEEP** |
| M29 | KubeJS `KubeFileResourcePack.scanForInvalidFiles`, `RecipesKubeEvent.infoSkip` | KubeJS `26.1.2-8.0.8+neoforge` exists (beta, id `5yNEdyfc`); both hooks use `require=0` | **KEEP** |
| M30 | `HopperBlockEntity.getContainerAt(Level, BlockPos, BlockState, double, double, double)` | Signature unchanged | **KEEP** |
| M31 | `StartupSampler`/`StartupSampleAggregator`, `Util.getMillis()` | Version-agnostic timing code | **KEEP** |
| M32 | `RecipeManager.apply(Map<ResourceLocation,JsonElement>, ResourceManager, ProfilerFiller)` + `byType/byName/hasErrors` | Now `apply(RecipeMap, ResourceManager, ProfilerFiller)`; raw-JSON decode moved to `prepare()` via `Recipe.CODEC`/`RecipeMap`, and NeoForge patches it to `scanDirectoryWithModifier(...)` with `ConditionalOps` + `ModifyRecipeJsonsEvent`. `byType/byName/hasErrors` fields gone; `recipeMap()` added | **DROP** — the parallel-JSON-decode hook is obsolete; any replacement must be a new design around `prepare`/`RecipeMap` (human decision) |
| M33 | JEI startup observers (`JeiStarter`, `StartEventObserver`) | JEI 26.1.2 build exists (beta) | **KEEP** |
| M34 | JEI `RecipeManagerInternal.addRecipes` precompute | JEI 26.1.2 build exists (beta); module's own policy code is version-agnostic | **KEEP** |
| M35 | recipe decode memoization in `RecipeManager.apply` | Same as M32 — no raw JSON decode phase to memoize; cache invalidation inputs change with `RecipeMap`/`ConditionalOps` | **DROP** — redesign required; human decision whether to reintroduce memoization at `prepare()` level |
| M36 | KubeJS `infoSkip` log filter (Log4j `AbstractFilter`) | KubeJS 26.1.2 build exists; Log4j 2.25.2 shipped by NeoForge 26.1.2 keeps `AbstractFilter`/`LogEvent` | **KEEP** |
| M37 | `SimpleJsonResourceReloadListener.prepare(...)`, `scanDirectory(ResourceManager, String, Gson, Map)` | `prepare` still exists with `Map<Identifier,T>`; `scanDirectory` is now `(ResourceManager, FileToIdConverter, DynamicOps<JsonElement>, Codec<T>, Map<Identifier,T>)`; NeoForge adds `scanDirectoryWithModifier(...)` | **FIX** — change injector descriptor to the codec-based overload, use `FileToIdConverter`/`Identifier` keys, and preserve NeoForge's conditional-codec semantics |
| M38a | `RegionFileVersion.fromId/getId` | Unchanged | **KEEP** |
| M38b | Log4j `AbstractFilter`/`LogEvent`/`Level` (startup log spam) | Log4j 2.25.2 in NeoForge 26.1.2; API present | **KEEP** |
| M39a | `LightTexture.updateLightTexture` | Class renamed/rewritten: `net.minecraft.client.renderer.Lightmap.render(LightmapRenderState)`, `getTextureView()`, `close()`; `updateLightTexture` gone | **FIX** — retarget the light-map cache hook to `Lightmap.render(LightmapRenderState)` |
| M39b | particle skip during shadow pass via `ParticleEngine.render(...Frustum...)` | Shadow pass still exists (`ShadowFeatureRenderer`, `SubmitNodeStorage$ShadowSubmit`), but particle submission is now `ParticleEngine.extract(ParticlesRenderState, Frustum, Camera, float)` | **FIX** — retarget skip predicate to `extract`; verify the shadow-submit phase actually filters particles |
| M39c | Iris blob-shadow skip (`remap=false`) | Iris 1.11.4+26.1-neoforge exists | **KEEP** |
| M40 | `CompoundTag`, `StringTag.valueOf` interning | Classes and APIs unchanged; `StringTag#get()` is gone (helper uses `valueOf`/direct value access, so no call-site change) | **KEEP** |
| M41 | `LivingEntity.pushEntities` | Unchanged | **KEEP** |
| M42 | `FogRenderer.setupColor(...)`, `ClientLevel.getSkyColor(...)` | Moved to `net.minecraft.client.renderer.fog.FogRenderer`; `setupFog(Camera,int,DeltaTracker,float,ClientLevel)` returns `FogData`; sky color lives in `FogData.color` (Vector4f) / `skyEnd` | **FIX** — retarget the sampler to `setupFog`/`FogData`, new descriptor and package |
| M43 | Aether `RecipeReloadListener.prepare` skip (hooked via `SimpleJsonReloadMixin`) | No Aether 26.1.2 build: Modrinth newest `1.21.1-1.5.11`; CurseForge latest 1.21.1-1.5.11/NeoForge 1.21.1-1.5.10; GitHub releases stop at 1.21.1. Also the host `prepare` signature changed to `Map<Identifier,?>` | **BLOCKED** — The Aether (no 26.1.2 build) |
| M44 | Oracle Index `rearth.oracle.SemanticSearch.<init>/isReady/search` (`remap=false`) | Oracle Index `2.0.1` neoforge for 26.1.2 exists (release, id `bizQa8x3`) | **KEEP** |
| M45 | `BiomeManager.getBiome(BlockPos)` | Unchanged (`getBiome`, `getBiomeAtPosition` present) | **KEEP** |

**Counts: KEEP 29 · FIX 16 · DROP 4 · BLOCKED 3 = 52.**

## Build audit (1.21.1 → 26.1.2)

| item | 1.21.1 value | 26.1.2 value / action | evidence |
|---|---|---|---|
| ModDevGradle plugin id/version | `net.neoforged.moddev` **2.0.107** | **2.0.148** (in-house 26.x reference) — verified on Gradle plugin portal; 2.0.149 is the current latest (metadata 2026-11-26) | `plugins.gradle.org/m2/net/neoforged/moddev/net.neoforged.moddev.gradle.plugin/maven-metadata.xml` |
| `minecraft_version` | `1.21.1` | `26.1.2` | Mojang version manifest (type `release`) |
| `neo_version` | `21.1.266` | **`26.1.2.130`** | NeoForge Maven metadata + changelog (see above) |
| version ranges | `[1.21.1,1.22)`, `[21.1,)`, loader `[4,)` | `[26.1.2,26.2)`, `[26.1.2.130,)`, loader range per MDG 2.x defaults — stay strictly in the 26.1.2 line | same |
| Java toolchain | `options.release = 21` | `options.release = 25` / MDG `java.toolchain.languageVersion = 25`; use JDK 25 (`~/tools/jdk25`, Temurin 25.0.5.1+2-LTS). NeoForm `config.json` declares `java_version: 25`, `java_target: 25` | NeoForm `26.1.2-1` config zip; moddev-config run JVM args include `--sun-misc-unsafe-memory-access=allow`, `--enable-native-access=ALL-UNNAMED`, `--add-opens java.base/java.lang.invoke=ALL-UNNAMED` |
| Mixin / MixinExtras | Mixin 0.15 + ME 0.4 (implicit) | Mixin `0.17.4+mixin.0.8.7`, MixinExtras `0.5.5` (supplied by NeoForge 26.1.2.130) | `neoforge-26.1.2.130-moddev-config.json` |
| Logging libs | Log4j 2.23 | Log4j 2.25.2, SLF4J 2.0.17, Guava 33.5.0-jre, Gson 2.13.2 | same |
| Parchment | not used | **None available**: `org.parchmentmc:parchment-26.1.2` is 404 on both maven.neoforged.net and maven.parchmentmc.org; latest published is `parchment-1.21.11` (2025.12.20). Not needed: MC 26.1.2 client jar is already unobfuscated/named | Maven metadata probes |
| compileOnly: owo-lib | `io.wispforest:owo-lib:0.12.15+1.21` | `0.13.1+26.1` exists but **Fabric-only** → no NeoForge compile target; drop the dependency with M1 | maven.wispforest.io + Modrinth API |
| compileOnly: irons_spells | CurseMaven pinned 1.21.1 file | **Unavailable** (latest 1.21.1-3.16.4 both Modrinth and CurseForge) → drop with M3 | Modrinth API + CF file list |
| compileOnly: iris | Modrinth Maven 1.21.1 id | `maven.modrinth:iris:qE5Y7GrZ` (1.11.4+26.1-neoforge) | Modrinth API |
| compileOnly: JEI | Modrinth Maven 1.21.1 id | `maven.modrinth:jei:dptdI3yM` (29.54.0.123 neoforge). **26.1.2 builds are beta only** — decide whether to pin beta | Modrinth API |
| compileOnly: jei-stuff | CurseMaven `978621:9260762` | `curse.maven:jei-stuff-978621:9131615` (26.1.2-1.3.0); do not upgrade to the newer 1.21.1-1.4.0 file | CurseForge file list |
| Non-compile targets | — | KubeJS `5yNEdyfc` (beta), Oracle Index `bizQa8x3` (release), AE2 `26.1.14-beta`, ModernFix `5.27.27+mc26.1.2`. Mekanism (10.7.19.85) and Create (6.0.10) are still 1.21.1-only — relevant only to the target modpack, not to these modules | Modrinth API / GitHub releases |

### Big-ticket breaking changes that hit our targets (from the primers)

1. **1.21.2** — `FramerateLimitTracker` + `InactivityFpsLimit` (minimized 10 fps, idle 30/10 fps) replaces `Minecraft.getFramerateLimit` → M9b.
2. **1.21.4 / 1.21.9** — codec-based JSON/reload pipeline; `PreparableReloadListener` gained `SharedState`; NeoForge moved recipe JSON parsing into `prepare()` with `ConditionalOps` → M32/M35/M37.
3. **1.21.11 "Rename Shuffle"** — `ResourceLocation` → `Identifier`, utility packages moved, entity/model subpackages reorganized → M12, M16, M22, M37 and all mixed descriptors.
4. **26.1** — Java 25 + deobfuscation; `DataComponentInitializers`/`ItemStackTemplate`; `RecipeMap`/recipe codecs; render-state architecture (`render` → `submit`/`extract`, `renderNameTag` → `submitNameDisplay`, `LightTexture` → `Lightmap`, `FogRenderer` moved) → M6, M9a/c/d, M15, M32/M35, M39a/b, M42.
5. **Explicitly not applied**: 26.2/26.3 primer items (SDL3 input, Renderpearl, later reload-listener removals). These are out of scope for 26.1.2.

### Port order (recommended)

1. **Pure helpers and Wave 10 property tests first** (version-agnostic core): `EarlyConfigValueHelper`, `StartupSampleAggregator`, `StartupLogSpamFilter`, `RecipeParallelDecodePolicy`, `JeiParallelCategoryPolicy`, `PropertyJeiPrecomputeEquivalenceTest`, `PropertyJsonReloadEquivalenceTest`, `PropertyRecipeParallelEquivalenceTest`. Note: 3 of the 6 property tests are *not* strictly version-agnostic — `PropertyInputImmutabilityTest`, `PropertyInterningTransparencyTest`, `PropertyMemoizationTransparencyTest` import MC/3P types and need the mechanical renames (`Identifier`, `FontDescription`, removal of `SpellSlot`/`UidContext` where blocked).
2. **Mechanical renames** (compile sweep): M12, M16, M22, M37, M6 — `ResourceLocation`→`Identifier`, accessor/descriptor updates.
3. **Version-independent KEEP modules** with existing 3rd-party builds: M2, M4, M8a/b/c, M10, M11, M13/18, M19, M20, M23–M25, M27–M31, M33, M34, M36, M38a/b, M39c, M40–M41, M44–M45.
4. **Render-state rewrites** (compile together, verify visually): M9a, M9c, M9d, M39a, M39b, M42, M14, M26.
5. **Redesign/drop decisions**: M15 (+M17 extension), M32, M35, M9b — implement only the options selected by the human decisions below.
6. **Leave disabled until upstream moves**: M1 (owo-lib), M3 (Iron's), M43 (Aether); keep their config flags/gates so the 1.21.1 behavior does not silently change.

### Decisions a human must make (DROP vs FIX judgement calls)

- **M15/M17** — DROP the `int[]`-vertex interning entirely, or fund a rewrite that interns the new immutable `BakedQuad` objects/`BlockStateModel`s?
- **M32** — DROP parallel recipe decode (replaced by codec/RecipeMap architecture) or reimplement it in `prepare()` around `scanDirectoryWithModifier`/`ConditionalOps`?
- **M35** — DROP recipe memoization or move the cache to the new `RecipeMap`/`DataComponentInitializers` world with new invalidation keys?
- **M9b** — DROP the custom unfocused FPS cap because vanilla 1.21.2 added `InactivityFpsLimit`, or port a 15-fps override onto `FramerateLimitTracker`?
- **M9c/M39b** — after retargeting to `ParticleEngine.extract`, verify whether the shadow-pass particle skip still buys anything in the submit/render-state pipeline; drop if it is a no-op.
- **JEI / KubeJS / AE2** — accept beta-only 26.1.2 builds for compile-only/runtime targets, or wait for stable releases?
- **M3/M1/M43** — keep the modules dormant with gates until Iron's Spellbooks / owo-lib NeoForge / Aether publish 26.1.2 builds, or remove the config entries now?
