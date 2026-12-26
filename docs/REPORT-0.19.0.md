# Sumire Lab 0.19.0-lab 完了報告（QWERTY専用モード）

## 1. 変更ファイル一覧と差分要点
- `lab/apply.py`:
  - バージョンを `0.19.0-lab`（`Sumire Lab 0.19.0`）へ更新。
  - **QWERTY 固定（全 ABI 適用）**: `IMEService.kt` の `keyboardOrder` を全ビルド（ARM64 / x86_64）で `listOf(KeyboardType.ROMAJI)` に固定し、空時フォールバックも `KeyboardType.TENKEY → KeyboardType.ROMAJI` へ変更（保存済み `SharedPreferences` は一切削除・初期化しない）。
  - **配列切替・テンキー導線の非表示化**: `SettingDestination.kt`（`homeCategories` から `settings_home_keyboard_list` を除外）、`SettingHomeFragment.kt`（プレビューカードの `settingHomeKeyboardList` ボタンを `View.GONE`）、`KeyboardSizeSettingFragment.kt` / `KeyboardSizeLandscapeFragment.kt`（初期表示を `QWERTY_PAGE_POSITION` に固定し `tenkeyTooltipButton` を常に `View.GONE`）。
- `lab/LabSettingsBinder.kt`:
  - ホーム表記を `Sumire Lab 0.19.0` へ更新。
  - `hideNonQwertyPreferences()` を追加し、`InputFlickPreferenceFragment` と `AdvancedPreferenceFragment` からテンキー・フリック専用項目のみ `isVisible = false` で非表示化（子項目がすべて非表示になったカテゴリも自動で非表示）。
- `device/settings_ui.py` / `.github/workflows/lab01.yml`:
  - ホーム画面に「キーボード / Keyboards」導線がないこと、`基本設定 / Preferences` でフリック専用項目が非表示であることを検証に追加。ワークフロー名を `Sumire Lab 0.19.0` へ更新。

## 2. 設定・導線の棚卸し結果

### ① 非表示にした項目（物理削除ゼロ・`isVisible = false` / `View.GONE` / リスト除外のみ）
| 画面 | 対象キー / View | 理由 |
| --- | --- | --- |
| 設定ホーム (`SettingHomeFragment`) | `settings_home_keyboard_list`（キーボード一覧）, `settingHomeKeyboardList` ボタン | テンキー・フリック・五十音・スミレ・モールス等の追加／切替画面への導線であり、QWERTY専用運用では誤切替の原因になるため |
| 基本設定 (`InputFlickPreferenceFragment`) | `flick_sensitivity_preference`, `flick_input_only_preference`, `flick_threshold_shape_preference`, `setting_route_sumire_preferences`, `setting_route_custom_keyboard_preferences` | フリック感度・トグル無効・フリック判定形状・スミレ／カスタム配列専用設定であり、QWERTY 入力に影響しないため |
| 高度な設定 (`AdvancedPreferenceFragment`) | `setting_route_kana_preferences`, `setting_route_sumire_preferences`, `setting_route_custom_keyboard_preferences` | かな（テンキー）・スミレ・カスタム配列専用ルートであるため |
| キーボードサイズ設定（縦・横） | `tenkeyTooltipButton`（テンキー側切替タブ）＋初期ページを `QWERTY_PAGE_POSITION` 固定 | テンキー側を誤編集して QWERTY 高さが変わらない事故を防ぐため |

### ② 影響懸念のため残した項目と理由
| 画面・要素 | 残した項目 | 残した理由 |
| --- | --- | --- |
| 基本設定 (`pref_input_flick.xml`) | `long_press_timeout_preference`, `common_size`, `common_feedback`（音・バイブ）, `common_touch`, `common_editing`, `settings_input_trial` | 音・バイブ・編集・サイズ・長押し共通設定であり QWERTY でも使用するため |
| テーマ (`pref_keyboard_display.xml`) | 全項目（縦横サイズ設定、テーマ、Lab 下部余白 `compactBottom`/`bottomGapDp`） | QWERTY の高さ・幅・余白・外観を直接制御するため |
| 高度な設定 (`pref_advanced.xml`) | `setting_route_qwerty_preferences` / `qwerty_english` / `qwerty_romaji`, `zenz`, `gemma`, `common`, `legacy`, `tablet`, `hardware_keyboard` | 数字行常時表示・QWERTY 詳細・AI・共通設定を保持するため |
| 変換・AI・辞書・クリップボード・入力統計 | 全項目、`入力方法を切り替える`、`ここで入力を試す` | 必須機能・52キー統計・内蔵クリップボード履歴トグルを維持するため |
| キーボード操作 | `あa`、`123` / 記号、Q〜P長押し数字、`。`/`.`・`、`/`,` 長押し、内蔵クリップボードの `←` 戻るボタン | QWERTY 日本語／英字・数字／記号・クリップボード操作の必須導線のため |

## 3. 物理削除ゼロ・既存データ保持の確認
- 上流のテンキー／フリック関連 Kotlin/Java クラス・レイアウト XML・`strings.xml`・`SharedPreferences` キーの物理削除は **0 件**。
- 既存 `lab01`・上流 `SharedPreferences`・学習データ・52キー統計（`KeyUsage`）・クリップボード履歴・0.18.0 高さ同期ロジックをすべて保持。

## 4. 単体テスト／エミュレーター検証結果
- **単体テスト（`lab/Checks.java`）**: PASS（`LabSettingsMigration`, `BottomInsetPolicy`, `NumberStrip`, `KeyUsage` 52キー互換, `RomajiShape`, `MixedWords`, `ClipboardClassifier`, 発音索引39語）。
- **エミュレーター（API 35 x86_64）**: PASS
  - ホームに「詳細設定」および「キーボード / Keyboards（テンキー切替）」が存在しないこと、`基本設定 / Preferences` でフリック専用項目が非表示であることを確認。
  - **キーボード高さ変更の実測**: `190dp=498px` → `320dp=840px`（差分 `+342px`、リグレッションなし）。
  - パスワード欄（`inputType=0x81`）数字入力と保護（流出ゼロ）、QWERTY 維持、`あa`・`123`・長押し・地球儀キー非表示・52キー統計・既存回帰すべて PASS。

## 5. 実機で未確認の項目
- 実機（POCO F9 Ultra / Android 16）での `0.18.0` からの上書き更新およびテンキー履歴が残る端末での QWERTY 固定起動
- 実機でのサイズ設定（初期表示 QWERTY 固定・高さ変更反映）および内蔵クリップボード（`←` 戻る＋1行タブ＋2列カード）の体感
- 実機の各種アプリ（WebView・銀行アプリ等）のパスワード欄での数字行／長押し入力挙動

## 6. CI ビルド・公開メタデータ
- **versionName / versionCode**: `0.19.0-lab` / `1139`
- **コードコミット**: `0daf835ff14c0aa3a0232cd200388cd6c2384c7a`
- **Actions URL**: [Run 51906723433](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51906723433)（`signing-ready` 4s / `build (arm64-v8a)` 18m10s / `build (x86_64)` 32m36s / `publish` 24s / `direct-apk` 25s、全ジョブ成功）
- **APK SHA-256**: `12a8c0ef497d1c655ed548ec85a1799982b4a4417627aff19c135c0cdae74fe6`
- **Release**: [sumire-lab-0.19.0-1139](https://github.com/Shimezii/Meltype-Android-Build/releases/tag/sumire-lab-0.19.0-1139)
  1. [Sumire-Lab-0.19.0.apk](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.19.0-1139/Sumire-Lab-0.19.0.apk)（237,442,179 bytes）
  2. [SHA256SUMS.txt](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.19.0-1139/SHA256SUMS.txt)（88 bytes）
  3. [Sumire-Lab-0.19.0-REPORT.md](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.19.0-1139/Sumire-Lab-0.19.0-REPORT.md)（6,670 bytes、上限 100KB 以下・再取得バイト一致確認済み）
