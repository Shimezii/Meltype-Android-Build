# 0.21.0 開発追記

# Sumire Lab 0.21.0-lab

## 変更点
- 日常語・助詞のひらがな表記を優先し、一般のかな入力でも原文候補を上位（通常変換と強い英語候補の直後）に保護。「などの」「こうして」「できる」「あり」など。既存のAI、アイコン、単位、日英混在候補は保持。
- Lab選択学習は読みと表記に共通する明確な末尾助詞を単純な語から分離。既存の暗号化学習は読み込み時も同じ規則で正規化。スミレ本体は完全一致する変換経路がある場合、ノード単位で学習し、全文の単語辞書登録を抑制。文脈用bigramは維持。曖昧な活用語を機械的に切らない。古いスミレ本体の学習は削除せず、識別できる助詞付き前方一致を後方へ。
- Antigravity、Ali、Claude、Codex、OpenAI、GGUF、Obsidianなどの技術・AI関連の読みを追加。曖昧な「あり」は日本語表記を優先。短縮入力の上限を100から1000へ拡大し、文字列を毎打鍵で再解析しない索引に変更。
- 既存のNazuna外部GGUF読み込みの案内を追加（Small Q8 85 MiB推奨）。大型モデルはAPKへ同梱せず、利用者が取得・選択。既存の内蔵モデルには変更なし。
- AI変換設定にオフラインのプロンプト作成を追加。4用途（質問・開発・比較・文章改善）、依頼・背景・条件を入力してコピー。LLM推論やスレッドの自動読み取りは行わない。
- パッケージID、署名フロー、キー配列、既存設定、クリップボード保持方式は変更なし。

## 検証
- Java単体テスト: 既存テストに加え、自然なかな、原文保護、英語読み、1000件目の短縮、助詞付き学習、活用語保護、プロンプト生成を検証。
- Androidビルド・エミュレータ・APK署名はActionsで実施。
- 実機未確認: Nazuna Small Q8速度、学習済み候補の表示、入力統計・クリップボード保持、プロンプト画面、上書き更新。
- 全文の形態素解析や語彙無制限化、汎用LLMによるプロンプト自動推敲は未実装。既存のユーザー辞書インポートを引き続き利用できる。


---

# Sumire Lab 開発引き継ぎ（2026-12-24）

以下は前のスレッドからの引き継ぎです。既に完了した作業は繰り返さず、現状を確認し、次の作業から再開してください。

## 0.20.0 の追加作業（2026-12-26）
- 最新成功版：0.20.0-lab / versionCode 1142、コードコミット `346f6a190d23db62faf93ab8a2559ab30c1c0fa1`。詳細レポート：[docs/REPORT-0.20.0.md](REPORT-0.20.0.md)。
- [Actions 52011212359](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/52011212359) の全5ジョブ成功。Release に 3 ファイル公開：[Sumire-Lab-0.20.0.apk](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.20.0-1142/Sumire-Lab-0.20.0.apk) / [SHA256SUMS.txt](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.20.0-1142/SHA256SUMS.txt) / [Sumire-Lab-0.20.0-REPORT.md](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.20.0-1142/Sumire-Lab-0.20.0-REPORT.md)。実機は未確認。
- クリップボード「すべて」タブをジャンル見出しなしのフラット2列・新しい順（ピン留め先頭→通常項目、内蔵・フローティング共通）へ変更。他4グループタブ・件数・バッジ・長押し・`←`戻る・`EXTRA_IS_SENSITIVE`除外は維持。
- `lab/CandidateGuard.java` を新設し、`あいこん` / `あいこんが` での上流 `AI*` 強制分割候補を末尾へ降格＋通常日本語存在時の上位 Lab 候補を最大2件へ制限（弱一致 `ReadingIndex` は後方配置）、`MixedWords.java` の `VOWEL_KANA` を `え→e` / `い→i` に限定し `Aイコン` 誤爆を解消。`あい→AI`・`eマウント`・`F値`・`v0.14` 等の回帰維持。QWERTY 誤タップ／タイプミス補正3項目の到達性も確認済み。

## 0.19.0 の追加作業（2026-12-26）
- 最新成功版：0.19.0-lab / versionCode 1139、コードコミット `0daf835ff14c0aa3a0232cd200388cd6c2384c7a`。詳細レポート：[docs/REPORT-0.19.0.md](REPORT-0.19.0.md)。
- [Actions 51906723433](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51906723433) の全ジョブ成功。Release に 3 ファイル公開：[Sumire-Lab-0.19.0.apk](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.19.0-1139/Sumire-Lab-0.19.0.apk) / [SHA256SUMS.txt](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.19.0-1139/SHA256SUMS.txt) / [Sumire-Lab-0.19.0-REPORT.md](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.19.0-1139/Sumire-Lab-0.19.0-REPORT.md)。実機は未確認。
- QWERTY専用モードへ安全に移行（上流コード・リソース・SharedPreferences 物理削除ゼロ）：全ビルド（ARM64 / x86_64）で `keyboardOrder` を `listOf(KeyboardType.ROMAJI)` へ固定し空時フォールバックも `ROMAJI` 化。ホーム画面の「キーボード一覧」・`基本設定` のフリック専用項目・`高度な設定` のかな／スミレ／カスタム配列項目・サイズ設定画面のテンキー切替タブを非表示化し、縦横サイズ設定の初期表示を `QWERTY_PAGE_POSITION` に固定。API 35 エミュレーターで非表示確認・高さ変更（`190dp=498px`→`320dp=840px`）・パスワード欄・既存回帰すべて PASS。

## 0.18.0 の追加作業（2026-12-26）
- 最新成功版：0.18.0-lab / versionCode 1136、コードコミット `8b3b7143d1cff9bd8cfa9027b3cd71a491dd571e`。詳細レポート：[docs/REPORT-0.18.0.md](REPORT-0.18.0.md)。
- [Actions 51899844072](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51899844072) の全ジョブ成功。Release に 3 ファイル公開：[Sumire-Lab-0.18.0.apk](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.18.0-1136/Sumire-Lab-0.18.0.apk) / [SHA256SUMS.txt](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.18.0-1136/SHA256SUMS.txt) / [Sumire-Lab-0.18.0-REPORT.md](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.18.0-1136/Sumire-Lab-0.18.0-REPORT.md)。実機は未確認。
- キーボード高さ変更不具合を修正：`IMEService.kt` の `OnSharedPreferenceChangeListener` で `qwerty_keyboard_*_preference` → `independent_keyboard_size_romaji_*` を即時同期し、`LabSettingsMigration.java` の移行先を実キーへ修正＋`0.17.0` 取りこぼし値の `migrated_v18` 回収、`BottomInsetPolicy.MIN_ROW_HEIGHT_DP` を `44→34dp` へ緩和。API 35 エミュレーターで `190dp=498px` → `320dp=840px`（`+342px`）を実測確認。
- 内蔵クリップボード UI を簡素化：上部トグル行（`category_tab_layout`）と下部アイコンバー（`bottom_bar`）を非表示化し、`36dp` の 1 行トップバー（左端 `←` 戻る＋横スクロールグループタブ）と圧縮見出し・カード余白へ変更。履歴 ON/OFF トグル（`clipboard_history_preference`）は設定画面の `クリップボード` カテゴリへ集約。

## 0.17.0 の追加作業（2026-12-26）
- 最新成功版：0.17.0-lab / versionCode 1130、コードコミット `8053b98fed90141f2f87df235590879ad9520b3c`。詳細レポート：[docs/REPORT-0.17.0.md](REPORT-0.17.0.md)。
- [Actions 51884785752](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51884785752) の全ジョブ成功。Release に 3 ファイル公開：[Sumire-Lab-0.17.0.apk](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.17.0-1130/Sumire-Lab-0.17.0.apk) / [SHA256SUMS.txt](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.17.0-1130/SHA256SUMS.txt) / [Sumire-Lab-0.17.0-REPORT.md](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.17.0-1130/Sumire-Lab-0.17.0-REPORT.md)。実機は未確認。
- 「詳細設定」廃止・スミレ本体設定（`MainActivity`）へ完全統合：`LabSettingsBinder.kt` / `LabStatsFragment.kt` / `LabSettingsMigration.java` で Lab 7 カテゴリをスミレ本体単一画面へ統合し、重複 UI（AI方式・サイズ上書き等）を削除。起動時に旧 `size`/`height`/`width` を上流 `keyboard_height`/`keyboard_width` へ自動移行。`SettingHomeFragment` に `入力方法を切り替える` と `ここで入力を試す` を配置。
- 数字キー常時表示に伴う整理：`NumberStrip.DEFAULT_ENABLED = false`（既定 OFF、手動 ON 可）、`qpLongPressDigits` トグル追加（`。`/`.`・`、`/`,` 維持）、`BottomInsetPolicy.effectiveKeyboardHeightPx` で 5 行表示時の下限高さ（`220dp`）を保護。
- キーボード内蔵クリップボード UI 統一：`:core` へ共通ヘルパー `ClipboardOrganizer.kt` を配置し、`CustomSymbolKeyboardView` / `ClipboardAdapter` と `FloatingClipboardView` を同一の上部横スクロールタブ＋2列カード＋ピン留め/種別バッジ＋グループ分類メニューへ統一。

## 0.16.0 の追加作業（2026-12-24）
- 最新成功版：0.16.0-lab / versionCode 1121、コードコミット `ba88ae0177b9fa61f8e0c75229be06292be221be`。詳細レポート：[docs/REPORT-0.16.0.md](REPORT-0.16.0.md)。
- [Actions 51668006622](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51668006622) の全ジョブ成功。Release に 3 ファイル公開：[Sumire-Lab-0.16.0.apk](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.16.0-1121/Sumire-Lab-0.16.0.apk) / [SHA256SUMS.txt](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.16.0-1121/SHA256SUMS.txt) / [Sumire-Lab-0.16.0-REPORT.md](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.16.0-1121/Sumire-Lab-0.16.0-REPORT.md)。実機は未確認。
- パスワード欄の数字入力（Q〜P長押し・`123` 数字キーボード）を半角 ASCII 直接確定で安定化し、Lab 候補・1タップ数字列・学習・統計の遮断を維持（API 35 エミュレーター `inputType=0x81` で検証済み）。
- フローティングクリップボードを上部横スクロールタブ（`すべて`＋4グループ件数表示）＋2列カードグリッド（余白・角丸12dp・最大3行省略・サムネイル・右上ピン/種別アイコン）へ刷新。
- 最下段の地球儀キーを削除し、横幅を `、`・スペース・`。`・確定へ再配分（`あa` キー・`KeyUsage` 52キー互換を維持）。`BottomInsetPolicy` で `tappableElement` を保護しつつジェスチャーナビの余剰下端余白をキー行高さへ配分（Lab設定「下部余白を詰めてキーを拡大」「下部余白（dp）」0〜24dp、デフォルト8dp）。

## 0.15.0 の追加作業（2026-12-24）
- 0.15.0-lab / versionCode 1112、コードコミット `c33eeb022d78e333e6bff37cc24b5b4466b441a2`。詳細レポート：[docs/REPORT-0.15.0.md](REPORT-0.15.0.md)。
- [Actions 51652661691](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51652661691) の全ジョブ成功。[署名済みARM64 APK](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.15.0-1112/Sumire-Lab-0.15.0.apk)。実機は未確認。
- `lab/RomajiShape.java` を導入し、辞書検索前にローマ字音節規則で `NON_ROMAJI`（`v0.14`, `F1.4`, `a@b`, `ssd`, `gmail` 等）と `ROMAJI`（`emaunnto`, `manakana` 等）を判定。`ReadingIndex` を cost 0（`suggestExact`）と cost 1〜3（`suggestWeak`）に分離し、`えまうんと` で `eマウント`/`Eマウント` > `amount`、`emaunnto` 非表示を実現。Lab設定「生打鍵のローマ字候補を表示」（`rawRomajiLiteral`）を追加。
- `lab/MixedWords.java` に 1〜2 文字の一般漢字接尾辞（`F値`/`f値`, `B型`, `X線`, `Y軸`, `P値` 等、上流候補抽出＋一般接尾辞表）を追加し、誤爆抑止を維持。
- クリップボード自動整理の実機反映漏れ（Room Flow との競合・再描画不足・未分類既存項目・デフォルトグループ見出し）を `ClipboardGroups.kt` / `clipboard_patch.py` / `apply.py` で修正。

## 0.14.0 の追加作業（2026-12-24）
- 0.14.0-lab / versionCode 1109、コードコミット `7bd0b1a`。
- [Actions 51615638872](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51615638872) 全ジョブ成功。[署名済みARM64 APK](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.14.0-1109/Sumire-Lab-0.14.0.apk)。
- QWERTY 日本語モードの Q〜P 長押し（半角 `1〜0`）・`。` 長押し（`.`）・`、` 長押し（`,`）、長押し時間設定（`longPressMs`、デフォルト 200ms）、半角数字直後の 1 タップ数字列（`NumberStrip`）、CMUdict 強勢保持・弱母音展開（73語ベンチマーク 52→60/73）、混在語一般化（`MixedWords`）、オフライン4グループ自動整理・重複昇格・保護（`ClipboardClassifier`）を実装。

## 0.13.0 の追加作業（2026-12-24）
- 0.13.0-lab / versionCode 1103、コードコミット f7ab22fa3faf9fd7a87942fc7eec1c37d1df3db5。
- [Actions 51474185571](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51474185571) の全ジョブ成功。[署名済みARM64 APK](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.13.0-1103/Sumire-Lab-0.13.0.apk)。実機は未確認。
- CMUdict固定コミット 74790861f652b15e4ac49015a90074ad62a27690 から `lab/build_readings.py` で発音読み索引を生成。111,530英字綴り、441,845読みキー、548,454行。ライセンス同梱。 `ReadingIndex.java`、`Detector.kt` が端末上で検索。未確定かなの候補のみ、既存日本語先頭候補を維持。
- 単体23例およびオフラインの実キー検証で通常欄・Bare Browser相当欄の Microsoft、Photoshop、streaming、Microsoftの を確認。既存の日英候補・削除・設定画面・学習なども合格。
- 別途試した73の一般・技術用語の読みでは発音索引単体の上位4候補に45語が現れた。アプリ全体の正解率とは異なる。メッセージ、ストレージ、モニター、ライセンスなどの慣用読みには弱い。実際の外来語対訳データを別索引として追加するのが次の優先事項。JMdict/EDRDGとWiktionary由来のデータはライセンスの帰属・継承条件を確認する。未導入。
- キー配列は未変更。既存署名を維持。利用量や環境制約があっても成功版を基準に続ける。

## 目的・優先順位
日本語QWERTYを使ったまま、日英切替キー（あa）がなくても困らないAndroid IMEを作る。英字の生打鍵・日本語の読みの両方から自然に候補を出し、製品名・略語・単位・混在文・誤打鍵を扱う。Gboardのような予測変換の使い勝手、Meltypeの日英判定、スミレのカスタマイズ性を重視。完全オフライン・端末内処理。入力不能・クラッシュ・誤確定を避ける。**キー削除・母音リマップ・配列変更は最後。** 今の段階では行わない。

## 環境・リポジトリ
- 開発リポジトリ：https://github.com/Shimezii/Meltype-Android-Build
- 開発ブランチ：`sumire-lab-v01`（デフォルトブランチと混同しない）
- 動作検証済みコードのコミット：`39dfc1e8493acc7e87f6133792d442badeef2785`
- 上流スミレ：KazumaProject/JapaneseKeyboard、固定コミット `cc691ca1e986e9be62674e8b87abe3be626df447`（1.7.199）
- 上流Meltype：meltype/Meltype、固定コミット `9ea8fd153f58577b640185d7281a11a988f687ce`。
- GitHub Actionsが上流を取得し、`lab/apply.py` で統合パッチを適用する構成。上流リポジトリ自体への直接変更は不要。Java 17、.NET 11、Android SDK/NDKはワークフローで管理。
- 実機：Android 16のPOCO F9 Ultra、RAM 16GB/512GB、root可。ARM64が配布用、x86_64はエミュレーター検証用。

## 最新状態
- 0.12.5-lab（versionCode 1100）：ARM64/x86_64ビルド、エミュレーター、署名、公開ファイル再取得と照合がすべて成功。
- [Actions実行 51456397542](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51456397542)
- [Sumire-Lab-0.12.5.apk](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-0.12.5-1100/Sumire-Lab-0.12.5.apk)
- ユーザーの実機では0.12.4（1094）への更新を確認済み。0.12.5のインストール・実機動作は未確認。
- 0.12.4で設定のステータスバー重なり・戻るジェスチャー・起動クラッシュ（DecorView未準備時のWindowInsetsController取得）を修正。
- 0.12.5では日本語モード中の生英字列を候補として提示し、小書きかな・促音を含む混在未確定文字の復元を改善。Google検索とBare Browser等の制限付き欄も対応。Coreのみ有効・辞書無効の条件も修正済み。
- 通常欄、Google検索相当（inputType=0xac001, imeOptions=0x40000006）、Bare Browser相当（0x80011, 0x12000002）の全てで gmail/outlook/netflix/manakana の通常・展開候補を確認。通常欄で Outlook の自動表示も確認。日本語入力・削除・SSDの混在文・個人学習復元・設定操作等の既存回帰テストも成功。
- 設定はLab拡張ON、Meltype Core ON、日英判定の入力欄反映ON、ローカルAIはNazuna推奨（Zenzは選択式）。Zenzの待機0ms・直前文脈32文字は試験設定。AI推論自体の実時間は残る。実機の速度・変換精度は未測定。

## 実装の読み方
- `lab/apply.py`：上流のIME、候補表示、キー入力、統計、設定等の統合。固定コミットのアンカーを厳密に照合する。
- `lab/Lab.kt`、`RawKeys.java`、`Live.java`、`EditorPolicy.java`：現在の未確定文字、元の打鍵、Meltypeの応答、入力種別の保護・候補追加。元の日本語先頭候補を維持。制限付き欄では一時的な打鍵のみ保持し、学習・統計・文脈・自動置換は行わない。パスワード等は対象外。
- `lab/Words.java`、`EnglishIndex.java`、`Detector.kt`、`Units.java`：読み・英字候補・限定的な辞書・略語・単位・補完・訂正。ビルド時にMeltypeから英語辞書を生成。
- `lab/CoreWorker.kt`、`core/`：Meltype Coreの隔離プロセス。以前のネイティブ直接組み込みはクラッシュした。応答の世代管理、時間制限、失敗時の通常入力継続を維持。
- `lab/LocalPrediction.kt`、`AdaptiveLexicon.java`、`PreferenceMemory.kt`、`Ranker.java`：端末内学習、予測順位・暗号化保存。個人学習とキー位置学習は独立。
- `lab/ClipboardGroups.kt`、`clipboard_patch.py`、`LabActivity.kt`、`KeyUsage.java`：クリップボード分類、設定、全52キーの使用統計。設定の移行やリセットを勝手に行わない。
- `lab/Checks.java`、`device/test.sh`、`device/smoke.py`、`device/settings_ui.py`：単体・実キー操作・設定の回帰検証。
- `.github/workflows/lab01.yml`：正式ビルド→エミュレーター→既存鍵で署名→バージョン付きAPKをReleaseへ公開→再取得してバイト一致確認。README.mdが変更履歴、docs/README.mdは一部古い（0.3中心）ので最新コードを優先。

## 署名・更新・配布
- applicationId：`com.kazumaproject.markdownhelperkeyboard.shimezii.lab`。変更禁止。バージョンコードを確実に増加させる（現行CIで自動計算）。
- GitHub Actionsの既存Secret `SUMIRE_SIGNING_KEY` を継続使用。鍵本体の表示・取得・再生成・コミットは不要。署名証明書SHA-256は現行workflowの固定値を維持。新しいリポジトリへのforkは既存Secretを引き継がない。
- Releaseの正式なARM64 APKを直接配布（ZIP不要）。ファイル名にバージョンを含める。内部候補APKやemulator-onlyをユーザーへ渡さない。
- 以前、端末側でINSTALL_PARSE_FAILED_NO_CERTIFICATES / APK Signature Scheme v3: SHA-256 digest of contents did not verifyが発生した。公開APKはGitHub上の照合に合格。Termuxで直接取得＋SHA256SUMS.txt照合＋`pm install -r` により0.12.4の上書き更新成功。署名検証の無効化やアンインストールはしない。
- 署名・APKの公開は全テスト成功後のみ。テストをスキップして成功扱いしない。失敗時はジョブのログを確認、原因を直して再検証する。

## 次に進めること
1. 現在のブランチと最新の成功ビルドを確認し、0.12.5を基準にする。
2. 生打鍵から英字を出す既存の処理を維持し、削除・再入力・連続入力・途中確定を含む回帰テストを拡充。
3. 日本語読みから英語の綴りへの一般化（発音辞書・読み索引・文字列照合・ランキング。例：あうとるっく→Outlook、まいくろそふと→Microsoft、ふぉとしょっぷ→Photoshop）。個々の単語の手登録だけで終わらせない。利用可能な辞書のライセンス、サイズ、速度、誤変換率を評価する。辞書の導入元は未決定。
4. 日本語と英字が混在する文章の文脈順位補正・予測・QWERTYの誤打鍵補正を改善。例：あい→AI/ai/愛、35みり→35mm、ssdのかかく→SSDの価格、keybaord→keyboard。既存の日本語候補・確定操作は維持し、曖昧な読みを強制置換しない。
5. 端末内推論の速度と安定性を確認し、遅延・誤訂正を減らす。ネット接続なしで入力できることを確認する。
6. 設定/クリップボード/学習データ/統計と上書き更新の互換性を維持。キー使用頻度のデータ収集を継続し、配列変更・あa削除は最後に検討。
7. 実装ごとに単体テスト→両ABI→エミュレーター→署名/直接APK公開の順で確認。Android実機の未検証項目は正直に区別する。
