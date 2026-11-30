# AtmMemOpt モジュール棚卸し + 品質監査 (INVENTORY_AUDIT.md)

- 対象: `pengin0503/AtmMemOpt@main` `f17bb6a` (PR #32 マージ済み) / MC 1.21.1 / NeoForge 21.1.266
- 規模: `src/main` 142 Java ファイル / 18,238 LOC、`src/test` 15 ファイル、`atmmemopt.mixins.json` 78 エントリ (client 30 + common 48)
- 計測はオーナーの ATM10 実機セッション (2026-11-29、全モジュール ON) を**ground truth** として扱い、再導出しない。個別モジュールに割り当てられないカウンタは「カテゴリ合算」と明記する。
- 監査は **READ-ONLY**。コード変更・コミット・push は行っていない。

## 計測サマリ (ground truth)

| 項目 | Before | After |
|---|---:|---:|
| 起動時間 | 171.0 s | 119.5 s |
| データパック読込 | 35.8 s | 16.35 s |
| AuxRecipeManager apply | 17.2 s | 1.8 s |
| KubeJS skip-log | 11,037 行 | 0 行 |
| spark heap (Phase 4 ref) | 8,476 MB | 7,250 MB |

カウンタ: `dedupHits 233.6M` / `GPU culled 1.97M` / `CPU opsSaved 1.38M` / `jsonFilesParallel 218,683` / `M3 containerHits 635,663` / `M8a JEI filter last=706 ms (stock 15.9 s)`。

---

# PART A — モジュール台帳 (M1〜M45)

凡例:
- **hot-path cost**: `per-call` = 生成/検索のたび、`per-tick` = 毎tick、`per-render` = 描画/フレームごと、`load-only` = ロード/リロード時のみ、`none-when-off` = 既定OFFのため通常コストなし。
- `dedupHits 233.6M` / `GPU culled 1.97M` / `CPU opsSaved 1.38M` はカテゴリ合算であり個別モジュールの寄与は分離できない。その旨を各行に記す。
- ドキュメント (`docs/handoff.md`) にだけある旧計測値は ground truth に無いため「unmeasured」とする。

| id | config flag | default | 目的 (1行) | measured evidence | hot-path cost | risk notes | verdict |
|---|---|---|---|---|---|---|---|
| M1 | `enableOwoDerivedMapOpt` | true | owo-lib `DerivedComponentMap` の遅延化・外側ラッパ除去 | unmeasured | per-call (ItemStack 生成) | `MethodHandle.invokeExact` で `owo$derivedMap` を null 化 (`DerivedComponentMapMixin`) — owo 側実装変更で NoSuchMethod 化しうる; `isModPresent("owo")` ゲートあり | **KEEP** (旧 -228MB は非 ground truth; ゲート維持) |
| M2 | `enablePatchedComponentMapOpt` | true | `PatchedDataComponentMap` の空パッチ正規化 | unmeasured | per-call | ferritecore / invasiveopts との順序依存; `SharedPatchCache`, `PatchLookupKey` の identity 比較は意図的 | **KEEP** |
| M3 | `enableIronsSpellContainerOpt` | true | Iron's `SpellData/Slot/Container` を (spell, level, locked) で共有 | `containerHits 635,663` | per-call (デコード時) | `getEmptySlotArray()` / `getEmptyContainer()` が **共有 `SpellSlot[]`/Container をそのまま返す** (`SpellContainerOptHelper.java:216-218,262-264`); 呼び出し側が書き込むと全共有先が汚染 (F-18 系) | **IMPROVE** — 空スロット配列を防御コピーまたは読取専用ラッパで返し、`internContainer` の非防御パスは呼び出し側不変を明示/検証 |
| M4 | `enableIrisShaderCachePurge` | true | Iris/glsl_transformer パイプライン後のデバウンス付きキャッシュパージ | unmeasured | load-only + per-command | `synchronized` はパージ時のみ (`IrisCachePurger`); 手動パージは `tokenStream/input` も解放 | **KEEP** |
| M5 | `enableNativeImageDiagnostics` | false | `NativeImage` 生成/close のコールサイト追跡 | unmeasured | none-when-off | DIAGNOSTICS のみ、`alltheleaks` と共存可; 有効時は ctor/close 全フック | **REMOVE-or-DEFAULT-OFF** — 既に OFF 維持、単一 diag モジュールへ統合候補 |
| M6 | `enableItemEnchantmentsOpt` | true | `ItemEnchantments` を WeakReference<Holder> + identity で intern | `dedupHits 233.6M` (RAM 合算) | per-call | `emptyNoTooltip` (`ItemEnchantmentsOptHelper.java:26,91`) は `clearCache()` でクリアされず残存; Multi キーの WeakReference に ReferenceQueue が無く stale key が残る (`同 362-419`) | **IMPROVE** — `clearCache()` で `emptyNoTooltip=null`、Holder 参照にも queue/epoch を導入 |
| M7 | `enableVoxelShapeOpt` | true | `DoubleArrayList` / `BitSetDiscreteVoxelShape` / shape を intern | `dedupHits 233.6M` (RAM 合算) | per-call (shape 生成) | `DOUBLE_LIST_CACHE` は強参照で返り値 `DoubleArrayList` は可変 (`VoxelShapeOptHelper.java:47,160,186`); probe が衝突するとエントリが1つしか持てず full-path に退化 (`同 251,325`) | **IMPROVE** — 共有リストを immutable ラップで返す/probe を multi-entry に |
| M8a | `enableJeiParallelFilter` (+`jeiLazyTooltipIndex`, `jeiSkipTooltipIndex`, `jeiDeferredSnapshotTtlSeconds`) | true | JEI 検索インデックスを並列構築し TOOLTIPS を遅延 | `last=706 ms (was 15.9 s)` | load-only + 初回検索 | ワーカが `IListElementInfo` スナップショットを触る (`JeiFilterOptHelper.java:104-170`); 例外時メインスレッドフォールバック; スレッドプールは毎回生成 | **KEEP** |
| M8b | `enableJeiStuffSkipLootScan` | true | JEIStuff の 2,595 ルートテーブル走査をスキップ | unmeasured | load-only | スキップは副作用なし; counter は `reloadProfiles` 内にのみ表示 | **KEEP** |
| M8c | `enableReloadProfiler` | true | リロードリスナー別 timing Top10 を計測出力 | unmeasured | load-only (diagnostic) | 診断専用で最適化効果なし; 既定ONでリスナー数分のラッパを生成 | **MERGE** — M25 と単一 diag モジュールに統合し既定OFF化 |
| M9a | `enableBerDistanceCulling` (+`berCullingDistance` 等) | true | BlockEntityRenderer を距離/オclusion でスキップ | `GPU culled 1.97M` (GPU 合算) | per-render | クライアント GUI 管理の internally な set を参照; ホワイトリスト評価は ArtStatus の `cacheEvals` を参照 | **KEEP** |
| M9b | `enableUnfocusedFpsLimit` | true | 非フォーカス時に FPS を 15 へ制限 | unmeasured | per-tick | ウィンドウフォーカス判定依存; コストは極小 | **KEEP** |
| M9c | `enableParticleDistanceCulling` | true | パーティクル生成を距離でスキップ | `GPU culled 1.97M` (GPU 合算) | per-tick | 判定は単純距离比較 | **KEEP** |
| M9d | `enableEntityDistanceCulling` (+`enableNameplateCulling`) | true | EntityRenderer/名札の距離カリング | `GPU culled 1.97M` (GPU 合算) | per-render | 名札条件に文字列長/チーム色が絡む; 判定は small | **KEEP** |
| M10 | `enableDataComponentPatchOpt` | true | `DataComponentPatch` を intern + backing map を共有 | `dedupHits 233.6M` (RAM 合算) | per-call | `MultiPatchKey.equals` の identity 比較 (`DataComponentPatchOptHelper.java:649-668`) は weak キーに queue 無し; 重い NBT は `SKIPPED_HEAVY_KEYS` で回避済み | **KEEP** |
| M11 | `enablePalettedContainerOpt` | true | 並行アクセス検出用 `ThreadingDetector` を no-op に置換 | unmeasured | load-only (検出は per-call を無効化) | **バニラの並行アクセス検出を無効化する安全トレードオフ**; 元の検出は非常に重いが ground truth に効果の計測なし | **REMOVE-or-DEFAULT-OFF** — 検出無効化のリスクに見合う実測が無い; 至少サーバでの既定OFFを検討 |
| M12 | `enableResourceLocationOpt` (+conservative, namespace cap) | true | `ResourceLocation` namespace 文字列/instance を intern | `dedupHits 233.6M` (RAM 合算) | per-call (非常にホット) | ThreadLocal ルックアップは `finally` で clear (`ResourceLocationOptHelper.java:99-115`) 良好; `clearWeakCache()` が既定 namespace を消す (`同 39-42,263`) | **KEEP** |
| M13 / M18 | `enableClimateParameterOpt` (+array/grid caps 等) | true | `Climate.Parameter` と `Climate.Parameter[]` (RTree) を intern | unmeasured | per-call (BIOME 生成) | `internArray()` が**呼び出し側の配列を in-place 書き換え** (`ClimateParameterOptHelper.java:129-141`) し、その配列を共有 — M27 と同種の可変共有リスク | **IMPROVE** — defensive copy して canonical 配列を返す/配列キャッシュをやめ要素 intern のみに限定 |
| M14 | `enableSpriteMipmapRelease` | true | `SpriteContents` の未使用 mipmap NativeImage を F3+T で解放 | unmeasured | per-reload | 二重 close 注意; `SpriteContentsMixin` が対象 | **KEEP** |
| M15 / M17 | `enableBakedQuadVertexDedup` (+`bakedQuadMaxQuadEntries`) | true | `BakedQuad` の vertex `int[32]` と quad 自体を intern | `dedupHits 233.6M` (RAM 合算) | per-call (モデルのベイク時) | 共有 `int[]` を返す (`BakedQuadOptHelper.java:107-157`) — ベイク後に QuadTransformer/他 Mod が `getVertices()` へ書くと全共有先が汚染 (コメントで M27 と同種の懸念を自認) | **IMPROVE** — 共有配列の不変契約を明示、QuadTransformer 適用後にのみ intern する現状をテストで固定、書込検知カウンタを追加 |
| M16 | `enableTagEntryOpt` | true | `TagEntry` を intern | `dedupHits 233.6M` (RAM 合算) | load-only (datapack) | ロジックは self-keyed weak + ThreadLocal、`finally` clear で健全 | **KEEP** |
| M19 | (存在せず) | — | コード/設定/status/ドキュメントの**全てに M19 は不在** (`grep 'M19'` = 0 件) | unmeasured | none | 欠番。台帳完全性のため行を置くのみ | **REMOVE-or-DEFAULT-OFF** — 削除済み/未実装として扱い、OPCODE の欠番をドキュメント化 |
| M20 | `enableMobAiThrottling` | true | Mob AI を感知/緊急時以外スロットル | `CPU opsSaved 1.38M` (CPU 合算) | per-tick | リード接続・レイド中モブが間引かれないことの実機確認項目が残る (`docs/handoff.md:150`) | **KEEP** — 実機チェックリストを完了させること |
| M21 | `enableEntityMergeOpt` | true | ItemEntity/ExperienceOrb のマージ半径を 0.5→1.5 | `CPU opsSaved 1.38M` (CPU 合算) | per-tick | 半径拡大で**壁/ハーフスラブ越しにマージ**する危険 (`docs/handoff.md:150` が未検証) | **IMPROVE** — マージ前に同一区画/視線チェックを入れ、貫通マージを防止 |
| M22 | `enablePlainStyleInterning` | true | 装飾なし immutable `Style` を intern | `dedupHits 233.6M` (RAM 合算) | per-call | 正確に `Style.class` のみを intern、サブクラスは除外 (`StyleOptHelper.java:73-83`) で堅牢 | **KEEP** |
| M23 | (削除済み) | — | 旧モジュール、クラッシュにより先行削除 | unmeasured | none | 復活させない | **REMOVE-or-DEFAULT-OFF** — 削除済みを維持 |
| M24 | `enableFontNativeImageRelease` | false | BitmapProvider の `NativeImage` 保有量を診断 (close はしない) | unmeasured | none-when-off | DIAGNOSTICS/AUDIT-ONLY; 設定名は "Release" だが実装は測定のみ | **REMOVE-or-DEFAULT-OFF** — 既定OFF維持、M25/M8c と diag 統合時に名称を `...Audit` へ改称 |
| M25 | `enableReloadArtifactAudit` | false | リスナー別 heap-used 差分を計測 | unmeasured | none-when-off | AUDIT-ONLY、GC を強制しないため `heapDelta` は概算 (`ReloadProfiler.java:277-281`) | **MERGE** — M8c/M26 と単一 diag モジュールへ |
| M26 | `enableModelBakeryCleanup` | false | ModelBakery staging map 数を監査 | unmeasured | none-when-off | AUDIT-ONLY、クリーンアップ未実装 | **MERGE** — 単一 diag モジュールへ (クリーンアップ実装は別案件) |
| M27 | `enableModelVertexDedup` | false | `ModelPart.Vertex` の `Vector3f` を intern | unmeasured | none-when-off | 可変 `Vector3f` の共有 (F-18) のため既定OFFが正解 | **REMOVE-or-DEFAULT-OFF** — 現状維持 (OFF)。有効化しない |
| M28 | `enableJeiTypedItemStackDedup` | true | JEI `NormalizedTypedItem(Stack)` を intern | `dedupHits 233.6M` (RAM 合算) | per-call (JEI 登録) | identity キー + weak patch 参照 (`JeiTypedItemStackOptHelper.java:20-24`) で cross-registry 衝突回避済み | **KEEP** |
| M29 | `enableKubeJsSkipLogOpt` | true | KubeJS の recipe skip ログをフィルタ | `11,037 行 → 0 行` | per-log-call | `require=0` の `@Inject` が潜る (`KubeJsRecipeLogMixin.java:15`) — バージョン変更で無警告に復活しうる | **IMPROVE** — postApply で成立以来を検査し警告を出す |
| M30 | `enableHopperOpt` | true | ホッパーが満タン/固体ブロック上で走査しないようスキップ | `CPU opsSaved 1.38M` (CPU 合算) | per-tick | 判定は単純 (`HopperOptHelper` は 598 B); 副作用なし | **KEEP** |
| M31 | `enableStartupSampler` | false | 起動フェーズ別サンプル (M31 診断) | unmeasured | none-when-off | 既定OFF; 有効時は `StartupSampleAggregator` が全フェーズを保持 | **REMOVE-or-DEFAULT-OFF** — 既定OFF維持、単一 diag へ統合候補 |
| M32 | `enableParallelRecipeDecode` (+blocklist, threshold) | true | レシピ JSON の DFU decode を並列化 | `AuxRecipeManager apply 17.2s→1.8s` (M35/M37 との複合) / `datapack 35.8s→16.35s` | load-only | PR#30 warm-up, PR#31 retry-success blocklist 済み — **セマンティクス再設計はしない**; `RecipeManagerMixin.java:64-69` の `require=0` は無警告 no-op リスク | **KEEP** (修正済み維持、require=0 の検証は改善可) |
| M33 | `enableJeiUidMemoization` | true | JEI 登録ウィンドウ内で UID を weak memoize | unmeasured (PR#32 修正後 timings なし; `M8a` の 706ms は別) | load-only | PR#32 で subtype-less を O(1) bypass + `trackUid` O(1) 化済み; 残リスクは distinct set 上限 1M の strong UID 保持 (`JeiUidMemoizationHelper.java:296-312`) | **KEEP** (修正済み維持) |
| M34 | `enableJeiParallelAddRecipes` (+allowlist, categories, explain) | true | JEI `addRecipes` の読み取り専用処理を 256 件チャンクで並列化 | unmeasured (PR#32 修正後 timings なし) | load-only | PR#32 の 25 件 blocklist + チャンク化は監査対象外; 残リスクは**例外を投げずに状態を壊すカテゴリ**が blocklist に入らずすり抜けることと、`JeiRecipeMapUidOverrideMixin.java:25,35` の `require=0` が無警告 no-op 化して並列効果 only になること | **KEEP** (修正済み維持、残リスクは監視) |
| M35 | `enableRecipeMemoization` | true | decode 済みレシピを in-JVM memoize | `AuxRecipeManager apply 17.2s→1.8s` (複合) | load-only | `synchronized(CACHE)` は 1 レシピごと (`RecipeMemoizationHelper.java:207,246`) だがロード期のみ; `kubeScriptDigest()` が apply ごとに `Files.walk` — disk I/O を戻しうる | **KEEP** (セマンティクス維持) |
| M36 | `enableKubeJsSkipAssetValidation` | true | KubeJS の `scanForInvalidFiles` をスキップ | unmeasured (起動 171.0→119.5s の一部) | load-only | `require=0` (`KubeJsAssetValidationMixin.java:19`); 有効Assets の誤検出リスクは元々 KubeJS 側の警告レベル | **KEEP** |
| M37 | `enableParallelJsonReload` (+minFiles) | true | JSON ファイル読込+Gson parse を並列化 | `jsonFilesParallel 218,683` | load-only | **1 ファイル = 1 Future/Callable** (`ParallelJsonReloadHelper.java:86-95`) で 218k タスクを生成 — PR#32 の M34 と同じチャンク化余地; worker スレッドで `Resource.openAsReader()` を呼ぶため PackResources 実装の thread-safety に依存 | **IMPROVE** — 64〜256 件/タスクへチャンク化し Future を ~64x 削減、非零終了時にストリームを必ず close |
| M38a | `enableRegionCompressionOpt` (+threshold, ratio) | true | Region ファイルを lz4 で圧縮保存 | unmeasured | load-only (保存時) | `RegionCompressionOptHelper` は小規模; ファイル破損時の検証は NeoForge 依存 | **KEEP** |
| M38b | `enableStartupLogSpamFilter` (+max repeats) | true | 起動期ログの連続重複を抑制 | unmeasured (KubeJS 11,037→0 は M29) | per-log-call | フィルタは起動期のみ装着 (`StartupLogSpamFilter`); 重複判定 window の off-by-one 注意 | **KEEP** |
| M39a | `enableLightTextureCache` | true | 光源テクスチャ更新を 1 回だけ行い再利用 | unmeasured | per-render (初回のみ) | `require=0` (`LightTextureOptMixin.java:44`) で無警告 no-op 化; ライト更新の正当性は vanilla 依存 | **KEEP** |
| M39b | `enableShadowPassParticleSkip` | true | 影パス中にパーティクル枝条をスキップ | unmeasured | per-render | 条件判定は 1 比較 | **KEEP** |
| M39c | `enableIrisBlobShadowSkip` | true | Iris の blob shadow を無効化 | unmeasured | per-render | Iris 内部状態への依存; `require=0` で no-op 化しうる | **KEEP** |
| M40a/b | `enableNbtInternOpt` (+key/string caps) | true | `CompoundTag` key と短い `StringTag` を intern | unmeasured | per-call (NBT デコード、非常にホット) | `KEY_CACHE` は strong String→String (cap 32768)、`STRING_TAG_CACHE` は weak value + queue (`NbtInternOptHelper.java:25-28,48-127`); 双方 cap で保護 | **KEEP** |
| M40c | `enableLiteralContentsInternOpt` | true | `LiteralContents` (<=64文字) を weak intern | unmeasured | per-call | weak value + queue、`finally` なしだが ThreadLocal 不使用 (`LiteralContentsOptHelper.java:24-97`) | **KEEP** |
| M41 | `enableEntityPushThrottling` | true | Entity 同士の push を間引く | `CPU opsSaved 1.38M` (CPU 合算) | per-tick | `require=0` (`EntityPushThrottleMixin.java:16`); エンティティ密集時に挙動差が出る可能性 | **KEEP** |
| M42 | `enableSkyFogSamplerCache` (+cacheMs) | true | sky/fog のサンプル結果を 1 フレーム再利用 | unmeasured | per-render | キーを座標 0.25 ブロック刻みに量子化 (`SkyFogSamplerOptHelper`); 視点移動で微妙なバンディングの可能性 | **IMPROVE** — 量子化誤差を可視化する diag を追加、必要なら 0.125 へ |
| M43 | `enableAetherRecipeReloadSkip` | true | Aether の `RecipeReloadListener` をスキップ | unmeasured | load-only | レシピ重複登録を止めるだけ; 副作用なし | **KEEP** |
| M44 | `enableOracleIndexLazyEmbeddings` | true | Oracle semantic index の embeddings を遅延初期化 | unmeasured | load-only | `require=0` が 3 箇所 (`OracleSemanticSearchMixin.java:27,36,41`) で無警告 no-op 化; ONNX 実行を先送りするだけ | **KEEP** |
| M45 | `enableBiomeLookupCache` (+size, ttl) | true | `BiomeManager.getBiome` を ThreadLocal 16 エントリでキャッシュ | `CPU opsSaved 1.38M` (CPU 合算) | per-tick (exploration 時) | `@Inject` が HEAD/RETURN ともに `require=0` (`BiomeManagerCacheMixin.java:26,43`) — 片方だけ効くと不整合; `ServerStoppedEvent` で clear は実装済み | **IMPROVE** — postApply で 2 inject の成立を確認し、片方のみなら警告/`isApplied` を false に |

### PART A の判定要約

- **KEEP** が多数派。計測に直結するのは M3, M8a, M29, M32/35/37, および各カテゴリ合算カウンタを持つ intern/cull 系。
- **IMPROVE** のうち実害リスクが高いもの: M13/18 (呼び出し配列の in-place 書換), M15/17 (共有 `int[]`), M3 (共有 `SpellSlot[]`), M21 (壁越しマージ), M37 (Future 218k 個)。
- **REMOVE-or-DEFAULT-OFF**: M19 (欠番), M23 (削除済み), M27 (既定OFF維持), M11 (安全トレードオフ > 未計測利益), M5/M24 (診断のみ・既定OFF)。
- **MERGE**: M8c + M25 + M26 (+ M5/M31 を任意) → 単一 `DIAG` モジュール。現状 5 つの flag が DIAG カテゴリに散在し、`/atmmemopt status` にも別行で出る (`OptCategory.java:49`)。

---

# PART B — コードベース品質監査

監査範囲: `src/main` 142 ファイル全般 (intern 系 helper、mixin、status 出力、設定、起動イベント) + `src/test` 15 ファイルのカバレッジ照合。以下は全て静的解析によるもので、実機再計測は行っていない。

| severity | 件数 | 概要 |
|---|---:|---|
| CRITICAL | 0 | 即時のクラッシュ/データ消失を確証するものは検出せず (ただし MAJOR の M-04/M-05 は条件付きで_data loss_に近い) |
| MAJOR | 12 | 共有可変状態、identity トークン衝突、JEI 登録のサイレント劣化、設定の実効性、require=0 の無警告 no-op |
| MINOR | 11 | ホットパスの `CHM.size()`、ThreadLocal 残置、未使用カウンタ、status 不整合 |
| NOTE | 5 | 確認して問題なしだったパターン、テストギャップ、スコープ外事項 |

## CRITICAL

**該当なし。** 起動不能になる明示的バグ、無条件のデータ破壊、スレッド競合による即クラッシュは確認できなかった。ただし下記 M-04 / M-05 は「条件が揃うとサイレントに結果が欠ける」点で CRITICAL に準じて扱うべきである。

## MAJOR

### M-01 — M13/18: 呼び出し側の配列を in-place 書き換え、さらにその配列を共有
`ClimateParameterOptHelper.java:129-141` の `internArray()` は受け取った `Climate.Parameter[] space` の各要素を `space[i] = intern(space[i])` で**直接上書き**し、そのまま `compute` で `existing.array()` としてキャッシュする (`:166`, `:184`)。`KeyedParamRef`/`WeakParamArrayRef` は self-keyed で `Arrays.equals` による等値比較 (`:408-415`) を行うため、キャッシュされた配列は事実上の canonical 共有物体になる。呼び出し側 (RTree ノード) またはサードパーティがこの配列へ書くと、等しい別の RTree ノード全てが汚染される。M27 が既定OFFになっている「可変 object の共有」リスクが、**既定ONの M13/18 にそのまま存在**する。
修正: 受け取り配列を書き換えず、`intern()` した要素で新規配列を作って返す。`ARRAY_CACHE` の value はその new 配列に限定し、呼び出し側へ返す前に defensive copy するか、不変リストへ変更する。

### M-02 — 既定ONの intern キャッシュが可変配列/物体をそのまま外出し (M3 / M7 / M15/17)
- `SpellContainerOptHelper.java:167-185`: `EMPTY_SLOT_ARRAYS.computeIfAbsent(length, SpellSlot[]::new)` が作る `SpellSlot[]` を `getEmptyContainer()` の `sharedEmptySlots` (`:195`) として使い回し、Container ごと strong cache から返す (`:205-225`)。配列自体は可変であり、書き込む側がいれば全共有先に波及する。
- `VoxelShapeOptHelper.java:142-186`: `DOUBLE_LIST_CACHE` は strong `DoubleArrayList` を value とし、`UNIT_0_1` 等 (`:38-41`) を含む共有 list を外部へ返す。fastutil `DoubleArrayList` は可変 (`setDouble`/`add`) なので M-01 と同種。
- `BakedQuadOptHelper.java:104-157`: `internVertices()` が `int[]` の canonical を返し `BakedQuadAccessor#setVertices()` で設定する (`:81-83`)。ベイク後は `QuadTransformers.processInPlace` が完了している前提だが、mod が `getVertices()` へ書けば全 quad が汚染される (コードコメント :20-23 も同種リスクを自認)。
修正: 共有対象を不変ラッパ (`DoubleList` の unmodifiable view / `List.copyOf`) にするか、外出し時に defensive copy。M15 は `getVertices()` への書込を検出する diagカウンタを追加して実機確認する。

### M-03 — M42/M39a: `System.identityHashCode(level)` を識別子として使用 (32bit 衝突)
`FogRendererOptMixin.java:42`、`ClientLevelSkyColorMixin.java:32`、`LightTextureOptMixin.java:72` が `ClientLevel` の識別に `System.identityHashCode` を使う。`SkyFogSamplerOptHelper.java:92-99` はこの int と量子化座標だけでヒット判定するので、異なる Level 間で identityHashCode が衝突し座標も一致した場合、**前のディメンションの空/霧色を返す**。64bit の参照そのもの (`==`) を使えば衝突しない。
修正: entry に `ClientLevel` 参照を持たせ `==` 比較、またはレベル生成ごとの単調 generation id を WeakHashMap<Level,Integer> で割り当てる。`LightTextureOptHelper` も同様に level 参照をキーにする。

### M-04 — M8a: 遅延 TOOLTIPS スナップショットが後続 `add()` を取りこぼす (コード内で自認)
`JeiElementSearchMixin.java:218-227` に「non-TTL deferred build uses the construction-time snapshot … entries added later via `ElementSearch.add()` are written into the empty placeholder storage and are lost when it is replaced here」と明記。`:232-246` は `deferred.add(info)` でスナップショットを伸長するが、`:200-206` で TOOLTIPS を構築した瞬間にそのスナップショットを捨てており、構築後の `add()` は失われる。`$` ツールチップ検索の結果がサイレントに欠ける。**706 ms の効果は大きいが、機能欠損とトレードオフになっている点をユーザーに開示していない。**
修正: TTL と同じ live source 経由 (`JeiFilterOptHelper.getLiveElementInfos()`) で再構築するか、構築後に `add()` された要素を tracked buffer へ退避してマージする。少なくとも初回構築時に警告を出すこと。

### M-05 — M34 (PR#32 修正後も残る): マージ時のサイレントレシピドロップ + 受動的 blocklist + require=0
- `JeiAddRecipesParallelMixin.java:100-107`: `recipeMap.addRecipe()` が `RuntimeException | LinkageError` を投げると `catch` して**ログなしでスキップ**。コメントは「Stock JEI logs and skips」と述べるが当該コードに log 呼び出しは無く、JEI 側ログに依存する状態。レシピが JEI に現れない原因を追えない。
- `JeiParallelAddRecipesHelper.java:31-35,59-70`: worker が例外を投げたカテゴリだけを blocklist に入れるため、**例外を投げずに shared state を壊すカテゴリ**は検出されない (25 件の builtin blocklist は既知事例のみ)。
- `JeiRecipeMapUidOverrideMixin.java:22-40` の 2 つの `@Redirect` は共に `require = 0`。JEI 側シグネチャ変更で両方 no-op になっても警告が出ず、M34 は「UID 再利用なし」のまま並列だけ走る (結果は正しいが利益が消える)。
修正: ドロップ時に `LOGGER.warn` + カウンタを必須化、`postApply` で redirect 成立を検証し未成立なら警告、blocklist の内容を `/atmmemopt status` に常時表示 (現在は `explainCategories` のみ)。**PR#32 のアルゴリズム自体は再設計しない。**

### M-06 — `require = 0` の injector が無警告で no-op 化するクラスタ
`RecipeManagerMixin.java:64-69` (M32+M35 の唯一の HEAD injector)、`JeiRegistrationWindowMixin.java:21-36` (M33/M34 の window 開始/終了)、`KubeJsRecipeLogMixin.java:15` (M29)、`KubeJsAssetValidationMixin.java:19` (M36)、`BiomeManagerCacheMixin.java:26,43` (M45 の HEAD/RETURN ペア)、`OracleSemanticSearchMixin.java:27,36,41` (M44) など計 39 箇所。特に `JeiRegistrationWindowMixin` が no-op になると `JeiParallelAddRecipesHelper.endRegistration()` が呼ばれず **M34 の 8 スレッド daemon pool が JVM 生存中残存**し、UID cache も閉じられない。M45 は HEAD/RETURN が片方だけ効くと戻り値差し替えが不整合になる。
修正: `IMixinConfigPlugin#postApply` で代表メソッドの成立を検査し、未成立モジュールは `isModuleApplied(id)` を false に落として status に `DEGRADED` と表示する (SpellContainerMixin の lambda 警告 `:362-379` と同じ方式を全モジュールへ)。

### M-07 — 設定 spec 値が定義のみで一切読まれない 3 フラグ (リロード不可)
`AtmMemOptConfig.java:41` `ENABLE_NATIVE_IMAGE_DIAGNOSTICS`、`:68` `ENABLE_NAMEPLATE_CULLING`、`:139` `ENABLE_BIOME_LOOKUP_CACHE` は `ModConfigSpec` に定義されるが、実際は `AtmMemOptMixinPlugin.java:98,152,221` が `getEarlyBoolean(...)` でファイルを直接読むため、**spec の値は初期化後ずっと未使用**。GUI/API から値を変えても再起動まで効かず、status の `formatModuleState()` が「early 値 != spec 値」を pending-restart と表示するだけになる。
修正: spec 値を `refreshCachedConfig()` でも読むか、早期読み込み専用フラグであることを `.comment()` と status に明記する。

### M-08 — weak key に ReferenceQueue が無く、stale key がキャッシュに残る (M6 / M10)
`ItemEnchantmentsOptHelper.java:362-419` の `MultiEnchantKey` は `WeakReference<Holder<Enchantment>>` をキーに持つが queue を持たない。Holder が回収されると `equals()` は false を返すためエントリは検索不能になり、value の `KeyedEnchantRef` が回収されるまで CHM に残る。`DataComponentPatchOptHelper.java:649-668` の `MultiPatchKey` も identity モードで同じ構造。`VoxelShapeOptHelper.java:50,54` の `*_PROBE_CACHE` は self-keyed weak ref を strong 保持し、`key` (long[] / DoubleList を含む) を強参照で残す (`:325,508` の置換条件は referent 生存中は置換不可)。いずれも cap で上限はあるが、cap 到達まで無駄な保持が続く。
修正: Holder/パッチ側の weak key にも `ReferenceQueue` を付けて能動的に `remove(key,ref)`、probe cache は 2-way 程度の small map にして衝突時も置換可能にする。

### M-09 — M38b が Log4j **ルート**フィルタとして全ログイベントに常駐
`StartupLogSpamFilter.java:42-47` は `context.getConfiguration().addFilter(INSTANCE)` で全体設定へ_filter_を追加する。`:128-132` の fast path は logger 名 4 回の `String.equals` を**全ログ行に対して実行**し、`:102-105` は `mezz.jei...AdvancedRegistration` の **INFO 全件**を DENY する (M29 は対象 logger のみに限定しているのと対照的)。`:55-68` の `uninstall()` は再取得した `Configuration` に対して `removeFilter` するため、他 mod が Log4j を再構成した間に追加済み filter が取り残される可能性がある。
修正: M29 と同じく対象 LoggerConfig 限定の filter に変更、uninstall 時に追加先 Configuration の参照を保持して同一性を確認、AdvancedRegistration はメッセージ prefix で絞る。

### M-10 — M21: マージ半径拡大に遮蔽チェックが無い
`ItemEntityMergeMixin.java:23-35` は `AABB.inflate(r, y, r)` を差し替えるだけで、`EntityMergeOptHelper.java:15-45` も半径 1.5 を返すのみ。バニラの 0.5 → 1.5 により、薄い壁/ハーフスラブを隔てたアイテム/Orb がマージされうる (`docs/handoff.md:150` に実機確認項目として未解決のまま残っている)。
修正: マージ候補に対して `level.clip(...)` またはブロック碰撞チェックを入れ、同一空間に無いエンティティを除外する。

### M-11 — M35: apply ごとの `Files.walk` + `synchronized(CACHE)` がロードクリティカルパスに残る
`RecipeMemoizationHelper.java:137,180-195` は `kubeScriptDigest()` で apply のたびに KubeJS `server_scripts` を再 walk + SHA-256 する。`:206,218,241,252,270` の `synchronized(CACHE)` はレシピ 1 件ごとの lookup/store で取得される (ロード期だが 342k 回規模)。M36 が削った同期 disk I/O を一部戻す構造になっている。
修正: script ディレクトリの `mtime` スナップショットを 1 回だけ取り、変化が無ければ digest を再利用。CACHE は `ConcurrentHashMap` + LRU もしくは `computeIfAbsent` へ移行 (セマンティクス変更は行わずロック粒度のみ)。

### M-12 — M37: 218,683 ファイル分の Future/Callable と worker 側 `Resource.openAsReader()`
`ParallelJsonReloadHelper.java:86-95` は入力 1 件ごとに `Callable` ラムダ + `pool.submit()` (FutureTask) を生成し、218,683 件で同等のオブジェクトを投げる。M34 が PR#32 で 256 件チャンク化して ~220x 削減したのと同じ最適化余地がある。`:164-196` は worker スレッドで `Resource.openAsReader()` を呼ぶが、`PackResources` の実装によってはスレッドセーフ保証がない (ATM10 では実測済みだが一般化不可)。
修正: 64〜256 件/タスクにチャンク化、例外時に Reader を確実 close、スレッド非対応パックは `ResourceManager` 経由で detect して sequential fallback。

## MINOR

- **m-01 ホットパスの `ConcurrentHashMap.size()`**: intern 系ほぼ全てが miss 判定で `size()` を呼ぶ (`ResourceLocationOptHelper.java:147,165`、`VoxelShapeOptHelper.java:202,263,316,378,395,461,497`、`ItemEnchantmentsOptHelper.java:131,147,164`、`DataComponentPatchOptHelper.java:308,357,382`、`SpellContainerOptHelper.java:126,150,182,197,259`、`TagEntryOptHelper.java:88,105`、`StyleOptHelper.java:124,141` 等)。CHM `size()` は counter-cell の合算で O(1) に近いがゼロではない。ヒットパスは probe で回避できているため、miss のみ 1 回に集約するのが望ましい。
- **m-02 ThreadLocal の残置**: `VERTEX_LOOKUP`, `QUAD_LOOKUP` (`BakedQuadOptHelper.java:27,31`) / `SINGLE_LOOKUP` (`ItemEnchantmentsOptHelper.java:30`) / `LOOKUP_KEY` (`ResourceLocationOptHelper.java:32`, `TagEntryOptHelper.java:21`, `ModelVertexOptHelper.java:24`, `JeiTypedItemStackOptHelper.java:32`) は `clear()` で参照は切るが `ThreadLocal.remove()` していない。プールされた worker スレッドでは空の key オブジェクトが生存し続ける。サイズは小さく実害は限定的。`StyleOptHelper.LookupStyleKey` はプリミティブのみなので問題なし。
- **m-03 `emptyNoTooltip` がクリアされない**: `ItemEnchantmentsOptHelper.java:26,91` の static が `clearCache()` (`:174-181`) で null に戻されない。空で tooltip なしの `ItemEnchantments` 1 個がワールド終了後も残る。
- **m-04 `INTERNED_POST_BAKE` の意味**: `BakedQuadOptHelper.java:81-106` は cap で intern を断ったケースでも `INTERNED_POST_BAKE.increment()` する (status の `internedPostBake` が「intern 成功数」ではなく「呼び出し数」になっている)。
- **m-05 未使用の診断 getter**: `JeiUidMemoizationHelper.isActive/getEpoch/getLastHits/getLastMisses/getLastComputations` (`:222-250`)、`DataComponentPatchOptHelper.getCachedMaxKeyPayloadBytes` (`:467`)、`VoxelShapeOptHelper.getCachedCoordListMaxLength` (`:687`)、`JeiFilterOptHelper.getBuildCount` (`:238`)、`ParallelJsonReloadHelper.getMinFiles` (`:67`)、`RecipeParallelDecodeHelper.getTotalFallbackRetries` (`:299`)、`MemoryPressureGuard.getThresholdPercent` (`:137`) は本番/test の双方から無参照 (一部は test のみ)。status に出すか削除する。
- **m-06 status の category active 数が実態より少ない**: `AtmMemOptMixinPlugin.recordAndReturn()` は mixin 経由のモジュールしか記録しない (`:46-54`) ため、`M38a/M38b` (helper/constructor 直適用) は `getAppliedCount(IO)` (`:37-40`) に数えられない。`AtmMemOptServerCommands.java:456-462` の `[IO] (N active)` は常に 2 少ない。
- **m-07  diagnostics カテゴリの表示ゆれ**: `OptCategory.ofModule()` は `M8c` を DIAG に分類 (`OptCategory.java:49`) するが、`AtmMemOptServerCommands.java:161-162` は M8c を単独行で表示し、`:465-469` の `[DIAG] (N active)` にも含める。既定OFFの M5/M24/M25/M26/M31 と既定ONの M8c が混在し「active」の意味が曖昧。
- **m-08 `DISTINCT_OTHER.computeIfAbsent` のラムダ**: `JeiUidMemoizationHelper.java:165` は Ingredient/Recipe 以外の `UidContext` ごとに `ignored -> new DistinctTracker()` ラムダを生成して CHM へ渡す。登録期の UID 呼び出しごとに 1 アロケーション。静的 `Supplier` に切り出せる。
- **m-09 `JeiRegistrationWindowMixin` の開始側が `endRegistration()` を先に呼ぶ**: `:24-25` は「前回の中断窗口の後始末」だが、`endRegistration()` が pool を閉じるため、JEI が `start()` を再入した場合に並列 precompute の pool が再利用される前に破棄される。再入は通常起きないが、M34 の status (pool生成数) と食い違う可能性がある。
- **m-10 M39a は入力計算をスキップしていない**: `LightTextureOptMixin.java:45-82` は `shouldSkipUpdate()` の引数を作るために毎フレーム `calculateDarknessScale()`, `GameRenderer.getNightVisionScale()`, `getDarkenWorldAmount()` 等を呼んでから判定する。効果は 16x16 の `glTexSubImage2D` のみで、CPU 側の計算は残る。
- **m-11 キャッシュクリールートの不整合**: `AtmMemOpt.java:127-152` の `clearWorldScopedCaches()` は `VoxelShapeOptHelper` / `BakedQuadOptHelper` / `JeiTypedItemStackOptHelper` / `JeiFuelRecipeCacheHelper` をクリアせず、後三者は `TagsUpdatedEvent` (`:100-117`) のみ、VoxelShape はメモリ圧迫時 (`:154-163`) のみ。ログアウト→再入で stale canonical が残る経路がある。

## NOTE

- **n-01 確認済みで問題なし**: `EntityCullingHelper.java:50-60` / `BerCullingHelper.java:71-77` の `computeIfAbsent` は `ClassValue.computeValue` 内にあり、実際はクラスごとに 1 回だけ呼ばれる (per-render ではない)。ThreadLocal lookup key は概して `finally` で clear されている (例外: m-02)。
- **n-02 PR#32 / PR#30 / PR#31 の修正は再監査していない**: M33 の subtype-less bypass、M34 の 256 チャンク + 25 blocklist、`trackUid` O(1)、M32 の warm-up / retry-success blocklist は指示通り「修正済み」として扱い、M-05 では残留リスクのみを指摘した。
- **n-03 共有ワーカープール**: `AtmMemOptWorkers.java:28-54` は daemon + `allowCoreThreadTimeOut(10s)` で、M32/M35/M37 が使い回す。アイドル時のスレッド残留は M-06 の JEI pool を除き見当たらない。
- **n-04 mixin 登録の整合性**: `atmmemopt.mixins.json` の実エントリ数は 78 (client 30 + common 48)。全エントリに対応するファイルが存在し、未登録 mixin は `AtmMemOptMixinPlugin` のみ (プラグインは JSON に載せないのが正しい)。欠落/重複はなし。
- **n-05 テストカバレッジのギャップ**: 15 テストファイルは M27/M28/M32/M33/M34 と policy 系に厚いが、以下に直接テストが無い。
  - `SpellContainerOptHelper` (M3, `containerHits 635,663` の実績があるのに weakest-link の共有配列を未テスト)
  - `ItemEnchantmentsOptHelper` (M6, Holder identity / weak key semantics)
  - `JeiFilterOptHelper` (M8a, deferred snapshot の `add()` マージ = M-04 の再現テストが無い)
  - `ReloadProfiler` (M8c/M25 の timing/heap delta ラッパ)
  - `BerCullingHelper#shouldCull` / `EntityCullingHelper#shouldCull` の実判定 (reset と diag のみ)
  - `MobAiThrottleHelper` / `HopperOptHelper` の per-tick 判定 (既定値テストのみ)
  - `RecipeMemoizationHelper.globalKey()` の無効化シナリオ (policy のみ)
  - mixin `require=0` の no-op 検証 (M-06)
  - 推奨: まず M-01/M-02/M-03 を再現する unit test を追加し、その後に該当 mixin を require=1 化する段階的移行が安全。

---

# PART C — 未実装の新規最適化候補

既存モジュールの再設計 (PR#30/31/32 の M32/M33/M34 修正含む) は行わない前提で、**新規**の候補を 7 件挙げる。効果値は予測であり、実装前に spark / `/atmmemopt status` で検証すること。参照クローンは `~/workspace/reference` 配下の `ModernFix`, `FerriteCore`, `FastSuite`, `JustEnoughItems`, `KubeJS`, `spark`。

## C-01 Mod コンストラクタ stalled time のボトルネック特定と遅延初期化

- **target**: `net.neoforged.neoforge.client.loading.ClientModLoader` / 各 mod の `@Mod` コンストラクタ + `FMLConstructModEvent`。**JPMS `ModuleLayer` 構築の約 30s は対象外** (指示通り)。
- **evidence**: `docs/load_profile.md:34` の `ClientModLoader$$Lambda` = 18,176 ms (prepare 10,168 / apply 8,007)。起動全体 171.0→119.5 s 後もこの区分は残る。計測手段はspark の launch profiler `~/workspace/reference/spark/spark-common/src/main/java/me/lucko/spark/common/heapdump/...` ではなく `SparkLaunchProfiler` 系 (参照: `ModernFix/src/main/java/org/embeddedt/modernfix/spark/SparkLaunchProfiler.java`) を参考に、コンストラクタ単位の自己時間を 1 回だけ記録する。
- **expected gain / measurement**: 上位 3 mod のコンストラクタが遅延可能なら 3〜8 s。M8c の `ClientModLoader` 行 (prepare/apply) と spark timeline の当該区間を Before/After で比較。
- **risk**: 登録順序を遅延するとレジストリ ID が変わる可能性。対象を「登録を伴わない静的マップ構築」に限定し、初回アクセス時のスレッドセーフな one-shot 初期化 (`ClassValue` 等) にする。mod 固有なので横断的な一般用モジュールにはなりにくい。
- **effort**: **L**

## C-02 ModelManager / ModelBakery の遅延ベイク (動的モデルロード)

- **target**: `net.minecraft.client.resources.model.ModelManager#loadBlockModels/loadModels` と `ModelBakery#loadModel/bake`。
- **evidence**: `docs/load_profile.md:35` の `ModelManager` = 13,802 ms (prepare 11,828 / apply 1,973)。ModernFix は `dynamic_resources` で `CacheUtil.simpleCacheForLambda(..., 100L)` + `LambdaMap` により必要になった model/blockstate JSON だけを解析し、`StateDefinition.getPossibleStates()` の全状態実体化をスキップしている (参照: `~/workspace/reference/ModernFix/src/main/java/org/embeddedt/modernfix/common/mixin/perf/dynamic_resources/ModelManagerMixin.java:44-70`, `ModelBakeryMixin.java:66-90`)。
- **expected gain / measurement**: prepare 11.8 s のうち 6〜10 s を初回描画以降へ先送り可能。M8c の `ModelManager` prepare 値 + 初回ワールド描画までのフレーム時間 + spark heap (ベイク済み model の保持量) を比較。
- **risk**: CTM / ConnectedTextures / 独自 `BlockState` 依存 mod が全状態の事前ベイクを前提とするケース。ATM10 に ModernFix が同梱されているなら**二重適用で競合**するため、まず存在確認と exclusive ゲート (M8b のような `isModPresent`) が必須。M26 の staging map 監査を ON にして定义了で比較する。
- **effort**: **L**

## C-03 ログイン後 sync stall のクライアント側後処理を遅延

- **target**: `net.minecraft.client.multiplayer.ClientPacketListener#handleLogin` → `ClientRecipeBook` / `RecipeManager` のクライアントコピー、および JEI のログイン後 `IngredientFilter` 再構築。
- **evidence**: オーナープロファイルの post-login sync stall ~13.1 s (Part C 指定)。M8a は登録時の JEI 15.9 s を 706 ms に削ったが、**ログイン後の再構築は別経路**で残る。ModernFix の `perf/lazy_search_tree_registry/SearchRegistryMixin` は検索ツリーを初回クエリまで遅延させる同種の手法 (参照: `~/workspace/reference/ModernFix/src/main/java/org/embeddedt/modernfix/common/mixin/perf/lazy_search_tree_registry/SearchRegistryMixin.java`)。
- **expected gain / measurement**: ログインパケット受信→最初の操作可能フレームを 4〜8 s 短縮。spark の `--starting` プロファイルで `handleLogin` 配下の自己時間を比較、M8c のリロード timing は変更されないことを確認。
- **risk**: レシピブック/JEI を開いた瞬間に 13 s が顕在化する (体感の先送り)。「初回オープン時に 1 回だけ構築 + 進捗表示」を必須化し、マルチプレイヤーでサーバー送信レシピが後から届くケースの再構築トリガを残す。
- **effort**: **M〜L**

## C-04 残データパック時間の削減: レシピを pivot 項目で索引化

- **target**: `AuxRecipeManager` (FastSuite) / `RecipeManager#getRecipesFor` のマッチング経路。
- **evidence**: データパック読込 35.8→16.35 s のうち AuxRecipeManager apply は 1.8 s に縮小済みだが、残 14.5 s に他リスナーとレシピ探索が残る。FastSuite 自身が `CachedRecipeList` で各レシピの最も選択的な材料 (pivot) を Item 単位で索引化し、`alwaysCheck` のみ全走査している (参照: `~/workspace/reference/FastSuite/src/main/java/dev/shadowsoffire/fastsuite/CachedRecipeList.java:34-70`)。
- **expected gain / measurement**: ロード 1〜3 s + クラフト/JEI 検索の CPU 低減。spark プロファイルの `RecipeManager#getRecipesFor` 自己時間、および `/atmmemopt status` の reload timing を比較。
- **risk**: カスタム `Ingredient` (NBT 依存 / 動的タグ) は索引不能なので `alwaysCheck` へ確実に落とすこと。レシピ優先度順 (`effectivePriorities`) を保持しないとクラフト結果が変わる。既存 FastSuite が同じ索引を持つ場合は重複を避ける。
- **effort**: **M**

## C-05 JEI 登録時の distinct UID Tracker を確率的カーディナリティへ

- **target**: `JeiUidMemoizationHelper.DistinctTracker` (`/atmmemopt status jei` の Ingredient/Recipe 件数)。
- **evidence**: `JeiUidMemoizationHelper.java:40` の `MAX_DISTINCT_UIDS = 1_000_000`、`:296-312` の `ConcurrentHashMap.newKeySet()` が UID Object を**強参照**で最大 100 万件保持。PR#32 で `trackUid` は O(1) になったが、保持量は未削減。spark heap 7,250 MB の registration 期スパイクと整合。
- **expected gain / measurement**: 登録直後の一時ヒープ 50〜150 MB 削減。`/atmmemopt diag jei` の件数を ON/OFF で比較 (現状は厳密一致が保証だが、HLL では ±2% の誤差を明記する必要がある)、spark heap timeline の JEI registration 区間を比較。
- **risk**: 厳密性が落ちるため「M33 ON/OFF で distinct 数が一致する」という既存の検証手順 (`JeiUidMemoizationHelper.java:30-32`) が使えなくなる。まずは exact set を残したまま cap を 200k に下げる段階的適用を推奨。
- **effort**: **S〜M**

## C-06 レシピメモのメモリ圧迫時クリアと soft value 化

- **target**: `RecipeMemoizationHelper.CACHE` と `AtmMemOpt.purgeBoundedCachesOnMemoryPressure()`。
- **evidence**: `RecipeMemoizationHelper.java:57` の `LinkedHashMap<String,Cached>` は最大 131,072 件 (`:65`) のデコード済み `Recipe` を強参照保持。`AtmMemOpt.java:154-176` の memory-pressure purge は M1/6/7/10/12/13/15/16/22/27/28/40 等をクリアするが **`RecipeMemoizationHelper` が抜けている** (`clearWorldScopedCaches()` の `:136` ではクリアされる)。F3+T 後のヒープ残留経路。
- **expected gain / measurement**: 高ヒープ時の 100〜300 MB 即時解放。M35 status の `entries` が pressure 後に 0 になること + spark heap (`spark heapsummary`) の before/after を比較。
- **risk**: purge 後に同じレシピの再 decode が発生し 1.8 s の apply が一時的に戻る。正当性は `globalKey` の無効化ロジック (`:97-195`) が既に担保するので、コストのみのトレードオフ。
- **effort**: **S**

## C-07 M37 のタスクをチャンク化し Future 生成を 64 分の 1 に

- **target**: `ParallelJsonReloadHelper.parseAllParallel()` / `scanDirectory()`。
- **evidence**: `ParallelJsonReloadHelper.java:86-95` が 1 ファイルにつき 1 つの `Callable` ラムダ + `FutureTask` を生成。`jsonFilesParallel 218,683` 件分のタスクが作成される。M34 は PR#32 で 256 件チャンク化により ~220x 削減している (参考: `JeiParallelAddRecipesHelper.java:48-56`) ので同種の未適用改善。
- **expected gain / measurement**: タスクオブジェクト ~218k → ~3.4k、割り当て/キュー競合の低減で 0.5〜2 s。M37 status (`jsonFilesParallel`, `fallbacks`) が不変であること + spark allocation profiler の `FutureTask` 割り当て量を比較。
- **risk**: チャンク内で 1 ファイルが失敗した際のエラー順序・ログが vanilla と同じになること (現状の `ParseOutcome` を 1 ファイル単位で返す契約を維持すれば安全)。worker 側 `Resource.openAsReader()` の thread-safety は PART B M-12 の通り別途対策。
- **effort**: **S**

## 優先順位と実装順序の提案

1. **低リスク・高確実**: C-07 (S) → C-06 (S) → C-05 (S, exact cap 縮小のみ)
2. **中リスク・中効果**: C-04 (M) → C-03 (M〜L)
3. **高リスク・大効果**: C-02 (L, ModernFix との排他が前提) → C-01 (L, 計測ファースト)

いずれも実装前に spark の Heap/Load profiler と M8c の timing を 1 回取得し、After で同じ数値が出ることを確認する。PR#32 の M33/M34 は `JEI filter last=706 ms` の現状維持を回帰条件として扱う。

---

## 監査完了メモ

- 変更: **なし** (INVENTORY_AUDIT.md のみ新規作成)。commit / push は行っていない。
- 未解決の最重要事項: PART B M-01 (配列 in-place 書換), M-02 (共有可変 state), M-03 (identityHashCode 衝突), M-04 (M8a スナップショット欠落), M-05 (M34 サイレントドロップ), M-06 (require=0 の無警告 no-op)。
- 計測ground truthとの照合: 全ての数値は指定された 2026-11-29 セッションのもののみを使用し、再導出していない。

AUDIT_DONE
