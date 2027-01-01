# マルチバージョン対応レシピビューワー統合ラッパMod 詳細設計書

## 0. 確定方針（ユーザー合意事項）
1. **対象バージョン・ビルド**: **Stonecutter**ベースで最初から **1.20.1**（Forge / Fabric）と **1.21.1**（NeoForge / Fabric）を同時サポート（将来の1.12.2 / 1.7.10展開を見据えCoreはJava 8互換で分離）。
2. **プラグイン取り込み方式**: **Bridgeモード（本家JEI/EMI/REIをヘッドレス共存させ吸い上げ）**から開始し、SPI分離により将来のStandalone Shim化へ段階移行できる設計。
3. **ビューワーUI**: 最初は**EMI系UI（左右パネル＋クラフトツリー）**をベースに構築しつつ、UI層を差し替え可能にして**独自のタブ管理・フローチャートUI**も後から追加できる構成。
4. **開発者向け統一API**: エンドユーザー向け統合ラッパ＋ビューワーに加え、**Mod開発者向けの統一API（本Modネイティブ動作＋JEI/EMI/REIへの自動エクスポート）**も兼ねる。

---

## 1. リポジトリ・モジュール構成

```text
repo-root/
├── core/                       # 純Java (Java 8互換, MC/Loader非依存)
│   ├── ir/                     # Unified Recipe IR (EntryKey, IngredientNode, RecipeRecord, WidgetTree)
│   ├── index/                  # 非同期転置インデックス・検索クエリパーサ・多言語/ローマ字検索
│   ├── tree/                   # 統一クラフトツリーDAG・余剰副産物計算・循環参照解決・バッチ計算
│   ├── dedup/                  # ソース横断レシピ重複排除 & 優先度解決
│   ├── spi/                    # RecipeSourceSpi / PlatformServices / RenderContext / ScreenBridge
│   └── state/                  # お気に入り・履歴・デフォルトレシピ設定・ビューワー状態管理
├── api/                        # Mod開発者向け公開API (軽量・バージョン非依存コア定義)
│   ├── UniversalRecipePlugin   # 開発者が実装する単一エントリポイント
│   ├── declarative/            # 宣言的レシピ・スロット・ウィジェット・転送定義ビルダー
│   └── export/                 # 本API定義 -> JEI / EMI / REI プラグイン自動変換ロジック
├── mc/                         # Stonecutter マルチバージョン管理 (1.20.1 & 1.21.1)
│   ├── versions/
│   │   ├── 1.20.1-forge/
│   │   ├── 1.20.1-fabric/
│   │   ├── 1.21.1-neoforge/
│   │   └── 1.21.1-fabric/
│   └── src/main/java/
│       ├── platform/           # DataComponent(1.21.1) vs NBT(1.20.1), GuiGraphics, パケット抽象
│       ├── bridge/
│       │   ├── jei/            # JEIヘッドレス共存Mixin + IJeiRuntime吸い上げ + Tier2委譲
│       │   ├── emi/            # EMIヘッドレス共存Mixin + EmiRecipeManager吸い上げ
│       │   └── rei/            # REIヘッドレス共存Mixin + DisplayRegistry吸い上げ
│       ├── exporter/           # 開発者API -> JEI / EMI / REI 自動エクスポート実装
│       └── ui/
│           ├── common/         # 仮想スクロール・共通ウィジェット・委譲キャンバス (Delegate Canvas)
│           ├── emi_like/       # 初期UI: 右インデックス / 左お気に入り / クラフトツリー
│           └── workspace/      # 将来拡張UI: フローチャート型生産ライン・タブ比較ビュー
└── legacy/                     # (Phase 6) 1.12.2 (HEI/JEI) / 1.7.10 (NEI) 独立モジュール
```

### Stonecutterでのバージョン差分局所化ルール
- `core/` と `api/` には `//? if` を一切書かない（純Java固定）。
- `1.20.1` と `1.21.1` の主な差分は **`mc/.../platform/`** に閉じ込める：
  - **NBT vs DataComponent**: `StackIdentity`（`ResourceLocation id` + 正規化ハッシュ + `PlatformStackHandle`）で抽象化（1.20.1は`CompoundTag`、1.21.1は`DataComponentPatch`）。
  - **ネットワーク**: レシピ転送パケットを `PlatformNetwork` で抽象化（1.20.1 Forge `SimpleChannel` / Fabric `ServerPlayNetworking` vs 1.21.1 NeoForge/Fabric `CustomPacketPayload`）。
  - **描画**: 両バージョンとも `GuiGraphics` ベースのため大部分を共通化可能。

---

## 2. 統一中間表現（Unified Recipe IR）と3段階描画

### 2.1 コアIRモデル
- **`EntryKey`**: `type`（Item / Fluid / Gas / Energy / Custom）、`id`、`canonicalTagHash`、`amount`、`chance` を保持。
- **`RecipeRecord`**: `recipeId`（任意）、`categoryId`、`inputs`、`outputs`、`catalysts`、`source`（Native / EMI / JEI / REI）、`layout`（`WidgetTree`）、`transferKey`。

### 2.2 カスタムウィジェット3段階対応（Tier 1〜3）
| Tier | 対象 | 描画・入力処理 | クラフトツリー/検索 |
|---|---|---|---|
| **Tier 1: 宣言的IR** | 開発者API製レシピ、標準スロット中心のEMI/JEI/REIレシピ | `WidgetTree` を自前UIでネイティブ描画（テーマ・拡大縮小・ダークモード完全対応） | 完全対応 |
| **Tier 2: 委譲キャンバス (Delegate Canvas)** | `IRecipeCategory#draw()` (JEI), `Widget#render()` (REI/EMI) 等の命令型カスタム描画 | 仮想座標系（行列変換＋Scissorクリッピング）内で本家メソッドをそのまま実行。マウス座標・ツールチップ・クリックを相対座標変換して委譲 | **完全対応**（I/Oスロットは登録フック/`IRecipeSlotsView`からIR抽出済み） |
| **Tier 3: 遅延解決 (Lazy Resolver)** | NBT依存で無限に組み合わせがある動的レシピ（染色・花火・Tinkers等） | 静的インデックスには展開せず、検索・レシピ閲覧時にオンデマンドで `RecipeRecord` を生成 | 条件付き対応 |

---

## 3. Bridge先行の取り込み設計（＆将来のShim移行パス）

### 3.1 ヘッドレス共存の仕組み
導入済みの JEI / EMI / REI を裏で通常通り初期化させ、**最小限のMixinで本家の画面オーバーレイ・キーバインド・ツールチップ描画のみを抑止**する（設定で本家UIへの即時切替も可能にしてデバッグ性を確保）。

- **JEI Bridge**: `IJeiRuntime` から `IRecipeManager` / `IIngredientManager` / `IRecipeTransferManager` / `IScreenHelper` を取得。`IRecipeLayoutDrawable` をDelegate Canvasで描画しつつ、スロットI/Oを抽出。
- **EMI Bridge**: `EmiApi.getRecipeManager()` から `EmiRecipe` / `WidgetHolder` / 除外領域を吸い上げ。構造化度が高いため大半をTier 1化。
- **REI Bridge**: `DisplayRegistry` / `CategoryRegistry` / `ScreenRegistry` から `Display` と `Widget` を吸い上げ。
- **周辺互換の統一**: GUI除外領域（`ExclusionZone`）、`+`ボタンのレシピ転送（`RecipeTransferHandler`）、ゴーストアイテムD&D（`GhostIngredientHandler`）も各Bridgeから統一SPIへ橋渡し。

### 3.2 レシピ重複排除（Deduplication）とプラグインサンドボックス
- **重複排除**: 同一Modが複数ビューワー向けプラグインを持つ場合、まず `RecipeId`（ResourceLocation）で名寄せし、ID無しレシピは `(CategoryHint + 正規化Inputs + 正規化Outputs)` で統合。デフォルト優先度は `Native API > EMI > JEI > REI`（ユーザー設定可）。
- **サンドボックス**: 個別の他Modプラグインが例外を投げた場合、クラッシュさせず該当カテゴリ/レシピのみ隔離し、警告ログ＋フォールバック表示を行う。
- **将来のShim移行**: Bridge層とCoreの間を `RecipeSourceSpi` で完全分離しているため、後からJEI/EMI/REIのAPIシムを同一SPIの裏に差し替えるだけで本家不要（Standalone Shim）へ段階移行できる。

---

## 4. 双方向・統一開発者API（`api/`）

「本Mod専用APIだと対応Modが増えない」問題を解決するため、**Write Once, View Everywhere** を実現する：
1. **ネイティブ動作**: Mod開発者が `UniversalRecipePlugin` にカテゴリ・レシピ・宣言的ウィジェット・転送ハンドラを記述すると、本Mod上では **Tier 1（最速・クラフトツリー完全対応・独自UI対応）** で動作。
2. **自動エクスポート（`exporter/`）**: 本Modのビューワーを使わないユーザー向けに、同じ定義を **JEI / EMI / REI のプラグインとして自動変換・登録**するアダプタを提供（TLA Apiの設計を発展させた形）。
3. **高度なメタデータ**: 加工時間・消費エネルギー（FE/EU等）・確率・副産物・触媒を第一級フィールドとして持たせることで、クラフトツリーや将来的なフローチャートUIでの生産レート計算を可能にする。

---

## 5. 拡張可能なUIアーキテクチャ（EMI系スタート → 独自UI拡張）

Core側の状態管理（検索結果・お気に入り・クラフトツリーDAG・履歴）と、UIプレゼンテーション層（`ViewerMode`）を分離する。

- **初期UI（`emi_like` モード）**:
  - 右：非同期検索インデックス付きアイテム一覧（仮想スクロール、日本語＋英語同時検索、`@mod`/`#tag`/`$tooltip`）
  - 左：お気に入り＆クラフトツリー進捗パネル
  - 中央：カテゴリタブ付きレシピ画面（Tier 1 + Tier 2委譲キャンバス）＋EMI式クラフトツリー（再帰展開・余剰副産物・バッチ計算・デフォルトレシピ固定）
- **将来拡張UI（`workspace` モード等）**:
  - CoreのクラフトツリーDAGをそのままノードグラフ化する**生産ライン・フローチャートビュー**（複数出力・副産物循環・秒間スループット計算）
  - 複数レシピを並べて見比べられる**タブ／ピン留め比較ビュー**

---

## 6. 段階的開発ロードマップ（PoC → MVP → 拡張）

| Step | ゴール | 主な成果物 |
|---|---|---|
| **Step 1: プロジェクト骨格** | Stonecutter + 4ターゲット同時ビルド通し | `core/`, `api/`, `mc/` (`1.20.1` Forge/Fabric + `1.21.1` NeoForge/Fabric) |
| **Step 2: Core + EMI系基本UI** | バニラレシピで高速検索＆EMI系UI動作 | `Unified Recipe IR`, 非同期インデックス, 左右パネル＋基本レシピ画面 |
| **Step 3: JEI Bridge + 委譲キャンバス** | 大型Mod環境での実用検証 | JEIヘッドレス共存, Tier 2委譲キャンバス, GUI除外領域, `+`レシピ転送 |
| **Step 4: EMI/REI Bridge + クラフトツリー** | 複数ソース統合MVP完成 | EMI/REI Bridge, 重複排除エンジン, ソース横断クラフトツリー |
| **Step 5: 統一開発者API + エクスポート** | 開発者向けエコシステム公開 | `UniversalRecipePlugin` 確定, JEI/EMI/REI自動エクスポート |
| **Step 6: 独自UI & Legacy展開** | 差別化・全世代統合 | フローチャート/タブUI追加, `legacy/` 1.12.2 (HEI/JEI) & 1.7.10 (NEI) |
