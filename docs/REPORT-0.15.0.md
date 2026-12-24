# Sumire Lab 0.15.0 完了報告

## 1. バージョン・ビルド情報
- **バージョン**: `0.15.0-lab`
- **versionCode**: `1112`
- **ブランチ**: `sumire-lab-v01`
- **コードコミット**: `c33eeb022d78e333e6bff37cc24b5b4466b441a2`
- **applicationId**: `com.kazumaproject.markdownhelperkeyboard.shimezii.lab`（変更なし）
- **署名証明書 SHA-256**: `8e80947447cd74a848fe0df98ba8c425f31546a796044268238401f59b677a98`（既存永続鍵 `SUMIRE_SIGNING_KEY` を維持）
- **キー配列 / あaキー / 制限付き欄保護**: 未変更・維持

## 2. 変更ファイル・差分要点・追加設定項目

### (1) 文字・打鍵列ベース（ローマ字規則）の日英判定と生打鍵表記の制御
- **`lab/RomajiShape.java`**（新規）:
  - 単語辞書を引く前に日本語ローマ字の音節構造（DP 分割）で打鍵列を判定。
  - **ローマ字不成立 (`NON_ROMAJI`)**: 日本語ローマ字にない子音連続（`st`, `pr`, `ssd`, `cf`, `th`, `ph`, `ck` 等）、`n` 以外の子音止め、非ローマ字文字（`q`, `v`, 単独の `l`/`x` 等）、英字＋数字/記号混在列（`v0.14`, `F1.4`, `a@b`, `usb-c`, `my_var`）を辞書未登録でも上位候補へ配置。
  - **ローマ字成立 (`ROMAJI`)**: 先頭日本語候補を維持（自動置換・強制確定なし）。辞書・混在語・発音索引ヒットが既に存在する場合は `emaunnto` のような生打鍵ローマ字列を通常候補から除外。いずれにも一致しない場合（例: `manakana`）のみ、設定 ON 時に最低優先順位で表示。
- **`lab/RawKeys.java`**, **`lab/Words.java`**, **`lab/Lab.kt`**:
  - 生打鍵トレースと `literalCandidates` で英字＋数字/記号（`._-@/+:#`）の混在列に対応し、候補組み立てを `RomajiShape.assemble(...)` へ統合。

### (2) 発音索引ヒット（`amount`）と混在語（`eマウント`）の順位改善
- **`lab/ReadingIndex.java`**, **`lab/Detector.kt`**, **`lab/Lab.kt`**:
  - 発音索引検索を `suggestExact`（cost 0 の直接一致）と `suggestWeak`（cost 1〜3 の弱母音ペナルティ付き一致）へ分離。
  - 候補優先順位を `core/alternate` → `NON_ROMAJI生打鍵` → `Words.suggest` → `soundExact (cost 0)` → `MixedWords` → `soundWeak (cost >= 1)` → `englishMore` → `ROMAJI生打鍵（他ヒットなし時のみ）` とし、`えまうんと`（`emaunnto`）で `eマウント` / `Eマウント` が必ず `amount` より上位になり、かつ `emaunnto` が通常候補に出ないよう修正。

### (3) `f値` / `F値` など「英字1文字＋短い漢字・記号語」の混在変換一般化
- **`lab/MixedWords.java`**:
  - 先頭の 2 文字以上の英字読み（`えふ`, `びー`, `しー`, `てぃー`, `えっくす`, `わい`, `ぴー` 等）または直接の ASCII 子音 1 文字（`fち` 等）に対し、1〜2 文字の一般接尾辞・単位・専門漢字（`値・型・版・層・級・列・線・面・軸・角・点・帯・波・系・度・率・数・種・群・極・字`）および上流スミレ `baseCandidates` の漢字接尾辞抽出で混在候補を生成。
  - 単一母音かな（`え`/`あ`/`い`/`う`/`お`）には短い漢字接尾辞ルールを適用せず、助詞のみ（`えふの`, `しーを`）や一般日本語単語（`えいが`, `えきまえ`, `えんぴつ`, `あめりか`, `あい`）の誤爆を抑止。

### (4) クリップボード自動整理の実機反映経路の修正
- **調査で見つかった原因**:
  1. `IMEService.kt` で `insertFromClipboard` 実行直後に Room の `allHistory` Flow が発火し、`labGroups.autoAssign` 完了前に `FloatingClipboardView.updateItems` が描画される競合があった。
  2. `autoAssign` が非同期 `apply()` のみで、書き込み後に `clipboardFloat?.updateItems(...)` を再通知していなかった。
  3. 既存未分類項目が `updateItems` 時に自動分類されず、未リネーム時のデフォルトグループ見出しも自動分類 4 グループ名と一致していなかった。
- **修正内容（`lab/ClipboardGroups.kt`, `lab/clipboard_patch.py`, `lab/apply.py`）**:
  - `ClipboardGroups.autoAssign` を同期 `commit()` 化し、自動整理 ON かつ未リネーム時のデフォルト見出しを `リンク・連絡先` / `コード・数字・型番` / `文章・メモ` / `その他` に整合（ユーザー変更済みグループ名は維持）。
  - `IMEService.kt` で `autoAssign` 直後にメインスレッドから `clipboardFloat?.updateItems(currentClipboardItems)` を再描画。
  - `FloatingClipboardView.updateItems` 側でも、自動整理 ON かつ未分類・未手動・未ピン留め項目をその場でルール分類し、新規・既存項目ともに確実に 4 グループへ反映されるよう修正。

### (5) 追加・更新した設定項目（`lab/LabActivity.kt`）
- **変換・入力補助**: `生打鍵のローマ字候補を表示`（トグル、キー `rawRomajiLiteral`、デフォルト ON。辞書・混在語・発音一致がない場合のみ末尾表示。OFF でローマ字成立列の生打鍵を常時非表示）

## 3. 単体テスト結果（`lab/Checks.java` + 73語ベンチマーク）
- **ローマ字不成立／成立の文字構造判定（`RomajiShape`）**:
  - 不成立 15 例（`ssd`, `gmail`, `outlook`, `netflix`, `streaming`, `cfexpress`, `github`, `script`, `check`, `phone`, `v0.14`, `F1.4`, `a@b`, `usb-c`, `my_var`）すべて `NON_ROMAJI` 判定 PASS
  - 成立 10 例（`emaunnto`, `manakana`, `kyouha`, `konnichiha`, `efuchi`, `kuwa`, `ai`, `kitte`, `massugu`, `su-pa-`）すべて `ROMAJI` 判定 PASS
- **候補順位（`えまうんと` / `emaunnto` / `amount`, `v0.14`, `manakana`）**:
  - `えまうんと`（実発音索引 873,217 行使用）: `eマウント` / `Eマウント` が `amount` より上位、かつ `emaunnto` 非含有 PASS
  - `v0.14` / `F1.4` / `a@b`: 辞書未登録かつ `rawRomajiLiteral=false` でも上位表示 PASS
  - `manakana`: 他ヒットなしのため `rawRomajiLiteral=true` で表示、`false` で非表示 PASS
- **短い漢字混在変換・既存混在語・誤爆抑止（`MixedWords`）**:
  - 新規陽性: `えふち` / `ｆち` → `F値` / `f値`、`びーがた` → `B型`、`えっくすせん` → `X線`、`わいじく` → `Y軸` / `y軸`、`ぴーち` → `P値` / `p値`、`えーかん`（上流候補 `エー館`）→ `A館` すべて PASS
  - 既存陽性: `eマウント`, `Cドライブ`, `Tシャツ`, `eスポーツ` すべて PASS
  - 誤爆抑止: `えいが`, `えいがかん`, `えきまえ`, `えんぴつ`, `あめりか`, `あい`, `えふの`, `しーを` すべて空リスト PASS
- **発音索引（39語単体＋73語ベンチマーク）**:
  - 39 語（助詞付き `まいくろそふとの`, `らいせんすの` 含む）全件 PASS（873,217 行・合計 8.88ms）
  - 73 語ベンチマーク（0.14.0 と同一索引）: 上位 4 候補ヒット **60 / 73**（2文字折り畳み仕様除外 7 語・CMUdict 未収録 `config` を除く 65 語中 **60 / 65 = 92.3%**）
- **数字・小数点・カンマ（`NumberStrip`）およびクリップボード分類・重複排除・保護（`ClipboardClassifier`）**: 全件 PASS

## 4. GitHub Actions・エミュレーター検証・署名/APK 公開結果
- **Actions 実行**: [Run 51652661691](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51652661691)（全ジョブ成功）
  - `signing-ready`: ✓（3s）
  - `build (arm64-v8a)`: ✓（19m37s、単体テスト・パッチ検証・フルビルド・APK 検証）
  - `build (x86_64)`: ✓（36m36s、API 35 エミュレーター検証含む）
    - `emaunnto` 入力で `eマウント` が `amount` より上位かつ `emaunnto` 非表示（`order-emaunto-ok`）PASS
    - `efuchi` 入力で `F値`・`f値` 両候補表示 PASS
    - 既存回帰（`gmail`/`outlook`/`netflix`/`manakana` 通常・制限付き欄、長押し `100`/`100.5`・1タップ数字列、暗号化個人学習復元、52キー統計、新設トグル `生打鍵のローマ字候補を表示` を含む設定画面遷移）すべて PASS
  - `publish`: ✓（39s、永続鍵 `SUMIRE_SIGNING_KEY` で署名・証明書フィンガープリント照合）
  - `direct-apk`: ✓（40s、Release 作成後の再ダウンロード・バイト一致 `cmp` 確認済み）
- **公開 Release**: [sumire-lab-0.15.0-1112](https://github.com/Shimezii/Meltype-Android-Build/releases/tag/sumire-lab-0.15.0-1112)
- **署名済み ARM64 APK**: [Sumire-Lab-0.15.0.apk](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.15.0-1112/Sumire-Lab-0.15.0.apk)
- **SHA256SUMS**: [SHA256SUMS.txt](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.15.0-1112/SHA256SUMS.txt)

## 5. 実機で未確認の項目
- 実機（Android 16 / POCO F9 Ultra 等）での 0.14.0 からの上書き更新と既存設定・学習データ・クリップボード履歴の引き継ぎ確認
- 実機での新規コピー直後のフローティングクリップボード自動グループ表示・重複昇格・`EXTRA_IS_SENSITIVE` 除外・画像コピーの挙動確認
- 実機での `v0.14` / `F1.4` / `a@b` / `えまうんと` / `えふち` の実入力感と候補表示バランス確認
- 実機環境での発音索引初回ロード時間・変換レスポンス計測
