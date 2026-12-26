# Sumire Lab 0.17.0-lab 更新内容

## 1. 設定画面の統合（「詳細設定」廃止）
- ランチャー・IME設定のエントリーポイントをスミレ本体の単一画面（`MainActivity`）へ統一し、旧 `LabActivity` はリダイレクトのみに変更
- ホーム画面の「その他 ＞ 詳細設定」導線を削除（上流の `詳細設定` は「高度な設定」へ名称整理）
- ホーム画面に `Sumire Lab 0.17.0` ヘッダー、`入力方法を切り替える` ボタン、`ここで入力を試す` テスト欄を配置
- Lab の 7 カテゴリをスミレ本体設定の各画面へ統合：
  - `AI変換`：`Lab 拡張を使う`、`Meltype Core（日英自動判定）`、`日英の判定を入力欄に反映`、`Zenzの直前文脈（文字）`
  - `変換・入力補正`：候補色分け、`SSD`等自動英字、Meltype/英語読み/タイプミス/補完、生打鍵ローマ字、QWERTY長押し時間、`Q〜P長押しで数字を入力`、`数字入力後に1タップ数字列を表示`、辞書ステータス、個人学習（順位学習・予測学習・タップ位置補正・学習消去）
  - `辞書`：`短縮入力を編集`（ダイアログ）
  - `クリップボード`：`クリップボードを自動整理`、`グループ名を編集`
  - `テーマ`：`下部余白を詰めてキーを拡大`、`下部余白（dp）`（0〜24dp）
  - `入力統計`：`MainActivity` 内の `LabStatsFragment` として追加（打鍵記録・全52キー使用統計・ヒートマップ・消去）
- 重複していた UI（AI方式ラジオボタン、`Zenzの待ち時間（ms）`、`サイズを上書き` / `高さ（dp）` / `横幅（%）`、各種「詳細設定」遷移ボタン）を削除
- 旧設定キーの自動移行処理（`LabSettingsMigration.java`）を追加（`size=true` の場合に `height` / `width` を上流の `keyboard_height` / `keyboard_width` へ初回1回のみコピーし、他データ・学習・統計・短縮入力・グループ名は保持）

## 2. 数字キー常時表示に伴う整理
- `NumberStrip`（数字直後の1タップ数字列）のデフォルトを **ON → OFF** に変更（手動 ON トグルは維持）
- `Q〜P長押しで数字を入力`（`qpLongPressDigits`）トグルを追加（既定 ON。`。` 長押し `.`・`、` 長押し `,` は維持）
- `BottomInsetPolicy` に 5 行表示時の下限高さ保護（1行 `44dp` / 合計 `220dp`）を追加し、数字行常時表示時にキー行が潰れないよう調整

## 3. キーボード内蔵クリップボード UI の統一
- `ClipboardClassifier.java`・`ClipboardGroups.kt`・`ClipboardOrganizer.kt` を `:core` へ共通化し、フローティング側と内蔵側でタブ生成・件数集計・分類・バッジ表示ロジックを共有
- 内蔵クリップボード（`CustomSymbolKeyboardView` / `ClipboardAdapter` / `symbol_keyboard_main_layout.xml` / `clipboard_item_view.xml`）を以下へ統一：
  - 横スクロール可能な上部タブ（`すべて (N)` ＋ 4グループ件数表示付き）
  - 2 列グリッドカード（角丸 12dp、カード間余白 8dp、本文最大 3 行 `ellipsize=end`、画像 72dp サムネイル、右上 `📌`・種別アイコン）
  - 長押しメニューへの「グループに分類」サブメニュー追加、テーマ配色連動

## 4. テスト・バージョン・Release
- バージョンを `0.17.0-lab`（`versionCode 1130`）へ更新
- `Checks.java` に `LabSettingsMigration`・`NumberStrip.DEFAULT_ENABLED`・`BottomInsetPolicy` 5行下限保護の単体テストを追加
- `device/smoke.py` / `device/settings_ui.py` を更新（1タップ数字列既定 OFF、単一設定画面・移行確認・英語/日本語カテゴリ名対応・スクロール調整）
- `docs/REPORT-0.17.0.md` を作成し、`docs/HANDOFF.md` を更新
- GitHub Release（`sumire-lab-0.17.0-1130`）に `Sumire-Lab-0.17.0.apk`・`SHA256SUMS.txt`・`Sumire-Lab-0.17.0-REPORT.md` の 3 点を公開
