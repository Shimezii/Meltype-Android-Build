# Sumire Lab 0.16.0 完了報告

## 1. バージョン・基本方針
- **バージョン**: `0.16.0-lab`
- **ブランチ**: `sumire-lab-v01`
- **applicationId**: `com.kazumaproject.markdownhelperkeyboard.shimezii.lab`（維持）
- **署名鍵**: 既存永続鍵 `SUMIRE_SIGNING_KEY`（証明書 SHA-256 `8e80947447cd74a848fe0df98ba8c425f31546a796044268238401f59b677a98` を維持）
- **配列・保護方針**: QWERTY配列・`あa` キー維持、パスワード欄・制限付き欄の学習/統計/自動置換/AI文脈/Lab候補/1タップ数字列の無効化を維持

## 2. 変更ファイル・差分要点・追加設定項目

### (1) パスワード欄での数字入力の調査・改善
- **原因と対策（`lab/apply.py`）**:
  - 上流 `IMEService.kt` の `sendCharTap`（`in passwordTypes`）は `sendKeyChar` 経由で `KeyEvent` を合成しており、一部パスワード欄（WebView 等）や全角文字混入時に数字が落ちるケースがあった。また `あa` 切替後に日本語モードのままパスワード欄へ入ると、`123` 数字配列や長押し数字が全角変換ルートへ入る可能性があった。
  - パスワード欄では `handleQwertyKeyRelease` で常に `tap.toHankaku()` を直接 `handleTap` へ流し、`sendCharTap` の `in passwordTypes` では ASCII 可視文字（`0-9`, `a-z`, `A-Z`, 記号）を `currentInputConnection?.commitText(...)` で確実に直接確定（フォールバック `sendKeyChar`）するよう修正。
  - `QWERTYKeyInfo.kt` で英語 QWERTY の `KeyQ`〜`KeyP` 長押し先頭 `1`〜`0` を確認しつつ、`KeyComma` の先頭バリエーションも半角 `,` へ整合。
  - パスワード欄への Lab 候補・自動置換・学習・統計・1タップ数字列の流出は `EditorPolicy.OFF` / `isPassword()` ガードで引き続き完全遮断。

### (2) クリップボードの複数表示 UI 改善
- **`lab/clipboard_patch.py`（`FloatingClipboardView.kt` パッチ）**:
  - **上部タブ**: 横スクロール可能なタブバーを追加し、`すべて (N)` ＋ 4グループ（各件数表示付き）を 1 タップ切替。
  - **2列グリッドカード**: `GridLayoutManager(context, 2)`（ヘッダー行は 2 列スパン）へ変更。カード間余白 8dp（各辺 4dp）、カード内余白 10dp×8dp、角丸 12dp。
  - **カード内容**: 本文最大 3 行・`ellipsize=end`、画像は 72dp サムネイル表示、右上にピン留め（`📌`）および種別アイコン（`🔗` / `#` / `📝` / `🖼` / `•`）。
  - **操作・テーマ・互換性**: 1タップ貼り付け、長押しで既存の手動グループ分類・ピン留め・削除メニューを維持。既存のキーボードテーマ配色（`colors.candidate`, `inkColor`, `accent`, `font`）を参照し、自動分類・重複昇格・グループ名変更・`EXTRA_IS_SENSITIVE` 除外の互換性を維持。

### (3) 地球儀キー削除と下部余白の最適化
- **地球儀キー削除（`lab/apply.py`）**:
  - 縦画面・横画面の `qwerty_layout.xml` で `key_switch_default`（地球儀キー、weight `0.5`）を非表示（`visibility="gone"`）にし、`QWERTYKeyboardView.setSpecialKeyVisibility` でも常に非表示を保証。
  - 空いた横幅 weight `0.5` を `、`（`0.5→0.6`）・`変換/スペース`（`1.0→1.2`）・`。`（`0.5→0.6`）・`確定`（`1.0→1.1`）へ再配分。`あa` キーおよび `KeyUsage`（52キー統計）の保存互換は維持。
- **下部余白の最適化（`lab/BottomInsetPolicy.java` 新規、`lab/apply.py`、`lab/LabActivity.kt`）**:
  - `systemBottomInset` のうちシステムジェスチャー安全余白（デフォルト `8dp`、Lab 設定で `0〜24dp` 調整可）を超える余剰分を計算し、`mainView.root` の下端パディングから削減したピクセル数をそのままキーボード本体高さ（4つのキー行）へ配分。
  - IME 全体の占有高さ（`本体高さ + 下端パディング`）を増やさないため、アプリ表示領域を圧迫せずにキー行を拡大。

### (4) 追加した Lab 設定項目（`lab/LabActivity.kt`）
- **キー配列・外観**:
  - `下部余白を詰めてキーを拡大`（トグル、キー `compactBottom`、デフォルト ON）
  - `下部余白（dp）`（スライダー `0〜24dp`、キー `bottomGapDp`、デフォルト `8dp`。実機でジェスチャー暴発時に増やして調整可能）

### (5) GitHub Release への REPORT.md 同梱公開（`.github/workflows/lab01.yml`）
- `direct-apk` ジョブで `Sumire-Lab-0.16.0.apk`・`SHA256SUMS.txt` に加え、`Sumire-Lab-0.16.0-REPORT.md` を Release へ公開し、非空チェックおよび再ダウンロード後のバイト一致（`cmp`）を検証。

## 3. 単体テスト・エミュレーター検証項目
- **単体テスト（`lab/Checks.java`）**:
  - `BottomInsetPolicy`: 余白削減＋キー高さ配分の総和保存（`effectivePadding + reclaimed == systemBottomInset`）、`0〜24dp` クランプ、OFF 時の無変更を確認。
  - `KeyUsage` 52キー互換、`RomajiShape`・`MixedWords`（`eマウント`, `Cドライブ`, `Tシャツ`, `F値`/`f値`, 誤爆抑止）・`NumberStrip`・`ClipboardClassifier`・発音索引 39 語（873,217 行）すべて PASS。
- **エミュレーター検証（API 35 x86_64、`device/test.sh` / `device/smoke.py` / `device/settings_ui.py`）**:
  - パスワード欄（`inputType=0x81`）で `EditorPolicy.OFF`、Q〜P 長押し（`1`, `0`）および `123` 数字キーボード（`1`, `2`）による 4 文字入力を確認し、生打鍵トレース・1タップ数字列の流出ゼロを確認。
  - 地球儀キー（`QWERTYKeySwitchDefaultLayout`）非表示、`あa`・`123` 維持、既存回帰（日英候補・制限付き欄・`emaunnto` 順位・`efuchi` `F値`/`f値`・長押し `100`/`100.5`・個人学習復元・52キー統計・設定画面の新設 2 項目）すべて PASS。

## 4. GitHub Actions・エミュレーター検証・Release 公開結果
- **バージョン / versionCode / コミット**: `0.16.0-lab` / `1121` / `ba88ae0177b9fa61f8e0c75229be06292be221be`
- **Actions 実行**: [Run 51668006622](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51668006622)（全ジョブ成功）
  - `signing-ready`: ✓（4s）
  - `build (arm64-v8a)`: ✓（14m38s）
  - `build (x86_64)`: ✓（37m42s、API 35 エミュレーター検証含む。3ボタンナビ環境での `tappableElement` 保護・パスワード欄数字入力・地球儀キー非表示・既存回帰すべて PASS）
  - `publish`: ✓（25s、既存永続鍵 `SUMIRE_SIGNING_KEY` 署名・証明書 SHA-256 照合）
  - `direct-apk`: ✓（42s、APK・`SHA256SUMS.txt`・`Sumire-Lab-0.16.0-REPORT.md` の 3 ファイルを公開し、APK と REPORT.md の再取得バイト一致 `cmp` を確認済み）
- **公開 Release**: [sumire-lab-0.16.0-1121](https://github.com/Shimezii/Meltype-Android-Build/releases/tag/sumire-lab-0.16.0-1121)
  1. **署名済み ARM64 APK**: [Sumire-Lab-0.16.0.apk](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.16.0-1121/Sumire-Lab-0.16.0.apk)
  2. **チェックサム**: [SHA256SUMS.txt](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.16.0-1121/SHA256SUMS.txt)
  3. **作業報告 Markdown**: [Sumire-Lab-0.16.0-REPORT.md](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.16.0-1121/Sumire-Lab-0.16.0-REPORT.md)

## 5. 実機で未確認の項目
- **Android 16 実機（POCO F9 Ultra 等）での下端余白（デフォルト `8dp`）とシステムジェスチャー（ホームスワイプ・アプリ切替スワイプ）の干渉有無**
- 実機での 0.15.0 からの上書き更新および既存設定・学習データ・クリップボード履歴の引き継ぎ
- 実機でのフローティングクリップボード 2 列グリッド＋上部タブのスクロール・長押しメニュー・画像サムネイル・`EXTRA_IS_SENSITIVE` 除外の体感
- 実機の各種アプリ（WebView・銀行アプリ等）のパスワード欄での数字入力挙動
