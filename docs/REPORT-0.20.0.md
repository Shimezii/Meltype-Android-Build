# Sumire Lab 0.20.0-lab 完了報告

## 1. 変更ファイル一覧と差分要点
- `lab/ClipboardOrganizer.kt` / `lab/ClipboardClassifier.java` / `lab/clipboard_patch.py`:
  - **クリップボード「すべて」タブの新しい順フラット化**: `selectedTab == -1`（`すべて` タブ）選択時、ジャンル別セクション分割を廃止し、見出しなし単一セクション `Section("all", "", pinned + unpinned)` を返すよう変更。ピン留め項目を先頭（新しい順）、その後ろに通常項目（コピー日時／重複再コピー昇格日時の新しい順）をフラットな 2 列カードで表示。
  - `FloatingClipboardView`（フローティング側）および `CustomSymbolKeyboardView`（内蔵側）の双方で `section.title.isNotBlank()` の場合のみセクションヘッダー行を追加するよう統一。
  - 他 4 グループタブ（`リンク・連絡先` / `コード・数字・型番` / `文章・メモ` / `その他`）のフィルタ・件数・右上種別バッジ・画像サムネイル・1タップ貼り付け・長押しメニュー・`←` 戻るボタン・テーマ配色連動・`EXTRA_IS_SENSITIVE` 除外はすべて維持。
- `lab/CandidateGuard.java`（新規） / `lab/Lab.kt` / `lab/MixedWords.java`:
  - **日本語先頭候補維持の厳格化 & Lab 候補差し込み上限制御**: `CandidateGuard.mergeOrder()` を新設し、`Lab.kt` の `enrichInternal` / `enrichStateless` に適用。
  - `MixedWords.java` の単母音規則（Rule 3: `VOWEL_KANA`）から日本語通常語の誤爆要因となっていた `あ→A` / `う→U` / `お→O` を除外し、`え→e`（`えまうんと`→`eマウント`/`Eマウント`）・`い→i` のみに限定。
- `lab/Checks.java` / `device/smoke.py` / `lab/apply.py` / `lab/LabSettingsBinder.kt` / `.github/workflows/lab01.yml`:
  - バージョンを `0.20.0-lab`（`Sumire Lab 0.20.0` / `versionCode 1142`）へ更新。
  - 単体テスト（`lab/Checks.java`）にクリップボード `すべて` タブ順位・`あい` / `あいこん` / `あいこんが` の候補順位テストを追加。
  - エミュレーターテスト（`device/smoke.py` + `lab/apply.py`）に `あいこん`（`aikonn`）・`あいこんが`（`aikonga`）の 1 位確認（`order-aikon-ok` / `order-aikonga-ok`）を追加。

---

## 2. `あいこん` / `あいこんが` で `AI*` 分割候補・Lab候補が先頭を奪っていた原因と修正内容

### 特定された原因（3要因の複合）
1. **上流変換エンジン側の文節分割 (`base`)**: 上流の仮名漢字変換エンジン（Sumire / Mozc 辞書および学習）が `あい`→`AI` を高スコアで評価するため、`あいこん` / `あいこんが` 入力時に `AI痕が`・`AI根が`・`AIコンが`・`AI婚が`・`AIコンガ`・`AI紺が` といった `AI*` 強制分割候補が上流 `base[0..5]` に生成され、`アイコン` / `アイコンが` が 7 番目以降に埋もれていた。
2. **`Lab.kt` の無制限先頭差し込み (`base.take(1) + extra + base.drop(1)`)**: `addCandidates` が上流 `base[0]`（上記 `AI根` 等）を無条件で 1 位に固定した直後へ、最大 18 件の色付き Lab 候補（`ReadingIndex.suggestWeak` 由来の低頻度・弱一致語 `ikon` / `eichen` / `eichorn` / `icahn` 等を含む）を一括挿入していたため、1〜2 行目が色付き候補で埋まり通常日本語候補 `アイコン` が 3 行目へ押し下げられていた。
3. **`MixedWords.java` 単母音規則の誤爆**: `VOWEL_KANA` に `{"あ", "A"}` が含まれていたため、`あいこん` の先頭 `あ` を `A` と誤認して `Aイコン` 系の混在候補が生成されていた。

### 修正内容
- **`CandidateGuard.isForcedAiSplit()`**: `あい` 単体や `AI`＋助詞単体（`AIが` 等）は許可しつつ、`あいこん` / `あいこんが` のような 3 文字以上の読みで `AI`＋非助詞日本語語幹（`AI痕が`, `AI根`, `AIコン` 等）へ強制分割された候補を検出し、通常日本語変換候補（漢字・カタカナ）が存在する場合は **末尾側へ降格**（既存の保存済み学習データは一切削除しない）。
- **日本語先頭候補保護 & Lab 候補上限 (`MAX_UPPER_LAB_WITH_JP = 2`)**: かな入力かつ通常日本語変換候補が存在する場合、`base` 内の通常日本語候補（`アイコン` / `アイコンが`）を必ず 1 位に配置。上位帯に差し込む強一致 Lab 候補（`personal` / `core` / `dictWords` / `soundExact` / `mixed`）は **最大 2 件** に制限し、弱一致の `ReadingIndex.suggestWeak`（`ikon` / `eichen` / `eichorn` / `icahn` 等）や超過分は通常日本語候補の後ろ（末尾帯）へ配置。
- **回帰防止**: `あい`→`AI`（2位表示）、`えまうんと`→`eマウント`/`Eマウント`、`えふち`→`F値`/`f値`、`v0.14`/`F1.4`/`a@b` などの非ローマ字・混在語判定はすべて維持。

---

## 3. クリップボード「すべて」タブ新しい順表示の仕様確認
- `すべて` タブ選択時：ジャンル見出し非表示、ピン留め項目を先頭（ピン留め内も新しい順）、その後ろに通常項目を新しい順でフラット 2 列表示（内蔵・フローティング共通）。
- 他 4 タブ（`リンク・連絡先` / `コード・数字・型番` / `文章・メモ` / `その他`）：絞り込み・件数・種別アイコン・画像サムネイル・1タップ貼り付け・長押しメニュー・`←` 戻るボタン・テーマ配色連動・`EXTRA_IS_SENSITIVE` 除外を維持。

---

## 4. QWERTY 誤タップ／タイプミス補正の到達性確認（0.19.0 副作用点検）
- `LabSettingsBinder.kt` の `hideNonQwertyPreferences()` はフリック／テンキー専用 6 キーのみ非表示化しており、QWERTY の補正項目は隠れていない。
- `変換・入力補正` から `タップ位置を学習して境界を補正`（`learn`: 既定 OFF、ON 時は各キー 12 打鍵〜で最大 ±10% 補正）、`登録語のタイプミス補正`（`typo`: 既定 ON）、`英単語辞書で打ち間違い候補を出す`（`englishTypos`: 既定 ON）のすべてに到達可能であることを確認済み。

---

## 5. 単体テスト・エミュレーター検証結果（PASS / FAIL 要約）
- **単体テスト（`lab/Checks.java` + CMUdict 全件）**: **PASS**
  - 新規追加：`ClipboardClassifier.orderAllTab`（ピン先頭・新しい順・見出しなし）、`あい`→`AI` 上位維持、`あいこん`→`アイコン` 1 位、`あいこんが`→`アイコンが` 1 位、`MixedWords` 誤爆防止
  - 既存回帰：発音索引 39 語、`emaunnto`、`efuchi`、`Cドライブ`、`Tシャツ`、`v0.14` / `F1.4` / `a@b`、`BottomInsetPolicy`、`LabSettingsMigration`、52 キー統計、クリップボード自動分類 すべて **PASS**
- **GitHub Actions CI 全 5 ジョブ（Run `52011212359`）**: **ALL PASS**
  - `signing-ready`: **PASS**（3s）
  - `build (arm64-v8a)`: **PASS**（14m27s）
  - `build (x86_64)`（API 35 エミュレーター検証含む）: **PASS**（39m27s）
    - `あいこん`（`order-aikon-ok`）・`あいこんが`（`order-aikonga-ok`）・`あい`（`ai-candidates`）の実入力順位確認 **PASS**
    - 既存回帰（QWERTY 専用モード・高さ変更 `190dp`→`320dp` 反映・パスワード欄 `inputType=0x81` 保護・地球儀キー非表示・`あa` / `123`・長押し・52 キー統計・内蔵クリップボード）すべて **PASS**
  - `publish`: **PASS**（25s / 署名証明書 SHA-256 一致検証済み）
  - `direct-apk`: **PASS**（59s / Release 3 ファイル再取得バイト一致検証済み）

---

## 6. 実機未確認項目
- 実機（POCO F9 Ultra / Android 16）での `0.19.0-lab` からの上書き更新および学習履歴・クリップボード履歴引き継ぎ確認
- 実機で 170 件超のクリップボード項目（ピン留め＋通常項目＋画像）を保持した状態での `すべて` タブ新しい順表示・他 4 タブ切替・`←` 戻る動作の体感確認
- 実機で既に `あい→AI` が学習済みの状態での `あいこん` / `あいこんが` / `あい` 変換順位の実測確認
- 実機でのパスワード欄入力・システムジェスチャー干渉有無

---

## 7. CI ビルド・公開メタデータ
- **versionName / versionCode**: `0.20.0-lab` / `1142`
- **applicationId**: `com.kazumaproject.markdownhelperkeyboard.shimezii.lab`
- **署名証明書 SHA-256**: `8e80947447cd74a848fe0df98ba8c425f31546a796044268238401f59b677a98`
- **コードコミット**: `346f6a190d23db62faf93ab8a2559ab30c1c0fa1`
- **Actions Run**: https://github.com/Shimezii/Meltype-Android-Build/actions/runs/52011212359
- **Release Tag**: `sumire-lab-0.20.0-1142`
- **APK SHA-256**: `42291c0ce52f1256d4de9bddd87d00db8c684261d28cabf61cb70db2dc251483`
- **APK**: https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.20.0-1142/Sumire-Lab-0.20.0.apk
- **SHA256SUMS**: https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.20.0-1142/SHA256SUMS.txt
- **REPORT**: https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.20.0-1142/Sumire-Lab-0.20.0-REPORT.md
