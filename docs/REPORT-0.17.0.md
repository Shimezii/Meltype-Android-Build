# Sumire Lab 0.17.0 完了報告

## 1. バージョン・基本方針
- **バージョン**: `0.17.0-lab`
- **ブランチ**: `sumire-lab-v01`
- **基準バージョン**: `0.16.0-lab`（`versionCode 1121` / `ba88ae0177b9fa61f8e0c75229be06292be221be`）
- **applicationId**: `com.kazumaproject.markdownhelperkeyboard.shimezii.lab`（維持）
- **署名鍵**: 既存永続鍵 `SUMIRE_SIGNING_KEY`（証明書 SHA-256 `8e80947447cd74a848fe0df98ba8c425f31546a796044268238401f59b677a98` を維持）
- **配列・保護方針**: QWERTY配列・`あa` キー維持、地球儀キー非表示維持、日本語先頭候補維持・自動置換なし、パスワード欄／制限付き欄の学習・統計・AI文脈・Lab候補・1タップ数字列の遮断を維持

## 2. 「詳細設定」廃止とスミレ本体設定への完全統合

### 2.1 統合前後の画面構成・カテゴリ配置
- **統合前（0.16.0）**: ランチャー／IME設定が独立画面 `LabActivity` を開き、末尾の「その他 ＞ 詳細設定」からスミレ本体 `MainActivity` へ飛ぶ二重構造。
- **統合後（0.17.0）**: ランチャーおよび `res/xml/method.xml` のエントリーポイントをスミレ本体の単一設定画面 `MainActivity`（`SettingHomeFragment`）へ統一。`LabActivity` は旧ショートカット互換用の薄いリダイレクトのみ残し、ホーム画面から「詳細設定」ボタンを廃止（上流 `settings_gboard_cat_advanced` は「高度な設定」へ名称整理）。
- **設定トップの維持要素**: `SettingHomeFragment` に `Sumire Lab 0.17.0` ヘッダー、`入力方法を切り替える` ボタン、`ここで入力を試す` テスト欄（`contentDescription="Lab input"`）を直接配置。
- **Lab 7 カテゴリの統合先（`lab/LabSettingsBinder.kt` / `lab/LabStatsFragment.kt`）**:
  | 旧 Lab カテゴリ | 統合先（単一 `MainActivity` 内） | 配置した Lab 項目 |
  | --- | --- | --- |
  | `AI・日英判定` | `AI変換`（`AiConversionPreferenceFragment`） | `Lab 拡張を使う`, `Meltype Core（日英自動判定）`, `日英の判定を入力欄に反映`, `Zenzの直前文脈（文字）` |
  | `変換・入力補助` | `変換・入力補正`（`CandidateConversionPreferenceFragment`） | 色分け, `SSD`等自動英字, Meltype/英語読み/タイプミス/補完, 生打鍵ローマ字, QWERTY長押し時間, `Q〜P長押しで数字を入力`, `数字入力後に1タップ数字列を表示`, 辞書ステータス |
  | `個人学習` | `変換・入力補正`（`CandidateConversionPreferenceFragment`） | 順位学習, 端末内予測学習, タップ位置補正, 学習消去ボタン |
  | `短縮入力` | `辞書`（`DictionaryPreferenceFragment`） | `短縮入力を編集`（ダイアログで `よみ=候補` 最大100組を保存） |
  | `クリップボード` | `クリップボード`（`ClipboardShortcutPreferenceFragment`） | `クリップボードを自動整理`, `グループ名を編集`（4グループ名保存） |
  | `キー配列・外観` | `テーマ`（`KeyboardDisplayPreferenceFragment`） | `下部余白を詰めてキーを拡大`, `下部余白（dp）`（0〜24dp） |
  | `入力統計` | `入力統計`（`LabStatsFragment` を `mobile_navigation.xml` に追加） | `打鍵数とキー別の回数を記録`, 52キー使用統計（上位10/全52切替）, ヒートマップ, 統計消去 |

### 2.2 削除した重複 UI 項目
- `AI・日英判定` 内の重複 AI 方式ラジオボタン（Nazuna / Zenz）・重複 `Zenzの待ち時間（ms）`・`AI・モデルの詳細設定` 遷移ボタン → 上流 `AI変換` 配下の Nazuna / zenz / Gemma 設定を正（マスター）に一本化。
- `クリップボード` 内の `クリップボード・ショートカットの詳細設定` 遷移ボタン → 同画面内の上流設定に一本化。
- `キー配列・外観` 内の重複 `サイズを上書き` / `高さ（dp）` / `横幅（%）` / `スミレ本体の配列・外観設定` 遷移ボタン → 上流 `テーマ` 配下の縦横キーボードサイズ設定を正（マスター）に一本化。
- 設定トップ末尾の `その他 ＞ 詳細設定` 遷移カードを削除。

### 2.3 設定キー移行マッピング（`lab/LabSettingsMigration.java`）
- `MainActivity.onCreate` 時に 1 回のみ実行（`lab01` の `migrated_v17=true` で冪等保証）。
- `lab01` に `size=true` が保存されていた場合、`height`（180〜380dp クランプ）→ 上流デフォルト SharedPreferences の `keyboard_height`、`width`（75〜100% クランプ）→ 上流 `keyboard_width` へ自動コピーし、`lab01` 側の `size` を `false` に更新。
- その他の既存キー（`codes`, `clipAutoOrganize`, `clip.name.0..3`, `press.v1.*`, `heat*`, 学習データ等）は一切リセットせずそのまま保持。

## 3. 数字キー常時表示に伴う重複機能の整理
- **`NumberStrip.java` / `Lab.kt`**: `NumberStrip.DEFAULT_ENABLED = false` へ変更し、数字直後の1タップ数字列を既定 **OFF** に変更（手動 ON トグル維持）。
- **`Q`〜`P` 長押し数字トグル（`qpLongPressDigits`）**: `QWERTYKeyboardView.kt` に `qpLongPressDigits`（既定 ON）を追加。OFF 時は `Q`〜`P` の長押し候補から数字（`0-9` / `０-９`）のみを除外し、`。` 長押し `.` および `、` 長押し `,` は維持。
- **高さバランス（`BottomInsetPolicy.java` / `apply.py`）**: `minKeyboardHeightPx(numberRowVisible, density)` / `effectiveKeyboardHeightPx(...)` を追加し、数字行常時表示（5行）時に各キー行が `44dp` 未満へ潰れないよう `220dp` 下限を保護しつつ余剰下部余白を再配分。
- **パスワード欄保護**: `0.16.0` の `commitText` 直接確定ルートと `EditorPolicy.OFF` を維持。

## 4. キーボード内蔵クリップボード UI の統一
- **共通ヘルパー化（`lab/ClipboardOrganizer.kt`）**: `ClipboardClassifier.java`・`ClipboardGroups.kt`・`ClipboardOrganizer.kt` を `:core` モジュール（`core/src/main/java/lab/sumire/`）へ配置し、フローティング側（`FloatingClipboardView.kt`）と内蔵側（`CustomSymbolKeyboardView.kt` / `ClipboardAdapter.kt`）の双方でタブ生成・件数集計・自動分類・セクション構築・バッジ表示を共通化。
- **内蔵クリップボード UI（`lab/clipboard_patch.py`）**:
  - `symbol_keyboard_main_layout.xml`（縦・横）に横スクロール可能なグループタブバー（`すべて (N)` ＋ 4グループ件数表示付き）を追加。
  - `clipboard_item_view.xml` / `ClipboardAdapter.kt` を角丸 12dp・余白 8dp（各辺 4dp）・内余白 10dp×8dp・本文最大 3 行 `ellipsize=end`・画像 72dp サムネイル・右上ピン留め／種別アイコン（`📌` + `🔗`/`#`/`📝`/`🖼`/`•`）の 2 列グリッドカードへ統一。
  - 1タップ貼り付け、長押しメニュー（貼り付け／ピン留め／グループに分類サブメニュー／削除）、テーマ配色連動、重複昇格、グループ名変更、`EXTRA_IS_SENSITIVE` 除外を維持。

## 5. 変更ファイル一覧
- 新規: `lab/LabSettingsMigration.java`, `lab/LabSettingsBinder.kt`, `lab/LabStatsFragment.kt`, `lab/ClipboardOrganizer.kt`, `docs/REPORT-0.17.0.md`
- 更新: `lab/apply.py`, `lab/clipboard_patch.py`, `lab/LabActivity.kt`, `lab/NumberStrip.java`, `lab/Lab.kt`, `lab/BottomInsetPolicy.java`, `lab/Checks.java`, `device/smoke.py`, `device/settings_ui.py`, `.github/workflows/lab01.yml`, `docs/HANDOFF.md`

## 6. テスト・CI・Release 公開結果
- **単体テスト（`lab/Checks.java`）**: `LabSettingsMigration`（移行＋冪等性）、`NumberStrip.DEFAULT_ENABLED == false`、`BottomInsetPolicy` 5行下限保護、`KeyUsage` 52キー互換、`RomajiShape`、`MixedWords`、`ClipboardClassifier`、発音索引 39 語すべて PASS。
- **エミュレーター検証（API 35 x86_64）**:
  - 統合後の単一設定画面（`MainActivity`）起動・旧 `LabActivity` リダイレクト・旧設定キー移行・ホーム画面に「詳細設定」が存在しないこと・`入力方法を切り替える`／`ここで入力を試す`・全カテゴリ到達・トグル永続化・重複 `サイズを上書き` 非表示・52キー統計展開を確認。
  - 1タップ数字列の既定 OFF、`100`/`100.5` 長押し、パスワード欄（`inputType=0x81`）の数字入力と保護（流出ゼロ）、地球儀キー非表示・`あa` キー維持、既存回帰すべて PASS。
- **GitHub Actions / Release**:
  - **バージョン / versionCode / コミット**: `0.17.0-lab` / `1130` / `8053b98fed90141f2f87df235590879ad9520b3c`
  - **Actions 実行**: [Run 51884785752](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51884785752)（全ジョブ成功）
    - `signing-ready`: ✓（2s）
    - `build (arm64-v8a)`: ✓（18m2s）
    - `build (x86_64)`: ✓（39m26s、API 35 エミュレーター検証含む）
    - `publish`: ✓（20s、既存永続鍵 `SUMIRE_SIGNING_KEY` 署名・証明書 SHA-256 照合）
    - `direct-apk`: ✓（33s、APK・`SHA256SUMS.txt`・`Sumire-Lab-0.17.0-REPORT.md` の 3 ファイルを公開し、非空チェックおよび再取得バイト一致 `cmp` を確認済み）
  - **公開 Release**: [sumire-lab-0.17.0-1130](https://github.com/Shimezii/Meltype-Android-Build/releases/tag/sumire-lab-0.17.0-1130)
    1. **署名済み ARM64 APK**: [Sumire-Lab-0.17.0.apk](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.17.0-1130/Sumire-Lab-0.17.0.apk)（237,438,083 bytes）
    2. **チェックサム**: [SHA256SUMS.txt](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.17.0-1130/SHA256SUMS.txt)（88 bytes）
    3. **作業報告 Markdown**: [Sumire-Lab-0.17.0-REPORT.md](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.17.0-1130/Sumire-Lab-0.17.0-REPORT.md)（10,235 bytes）

## 7. 実機で未確認の項目
- 実機（Android 16 / POCO F9 Ultra 等）での `0.16.0` からの上書き更新と既存設定（特に `size=true` 利用時のサイズ移行）・学習データ・クリップボード履歴の引き継ぎ
- 実機で数字キー常時表示を ON にした際の 5 行キー高さバランスおよびシステムジェスチャーとの干渉有無
- 実機のキーボード内蔵クリップボード画面での横スクロールタブ切替・2列カード表示・画像サムネイル・長押しグループ分類メニュー・`EXTRA_IS_SENSITIVE` 除外の体感
- 実機の各種アプリ（WebView・銀行アプリ等）のパスワード欄での数字行／長押し入力挙動
