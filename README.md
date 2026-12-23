# Meltype-Android-Build

## Sumire Lab 0.9 — ローカルAI選択・学習復元・計測

- Full版に既に含まれるNazunaとZenzをLab設定から排他的に切り替えられます。従来の設定を初期表示し、選択しない限り変更しません。
- Zenzにはビルド時に明示的に同梱する日本語用GGUFを使用し、モデルの読み込み元や推論条件は本体設定で管理します。任意の一般LLMがZenz互換という意味ではありません。より大きなモデルの選定と実機比較は別工程です。
- 0.7/0.8の学習復元テストの問題に対して、予測候補の学習条件と元候補が空の場合の生成を修正。保存/復元の状態表示とテスト診断を追加しました。
- 統計を有効にするとLab候補処理の平均・最大時間と回数がプロセス内で計測されます。端末全体の入力遅延ではありません。入力内容は計測に保存しません。
- 母音リマップは入力テストで失敗したため、0.9の配布対象から外し、標準QWERTYに固定します。通常配列の入力テストと「こんにちは」の回帰確認を行います。
- 次の段階では実機で英日判定、予測精度、入力遅延、発熱、電池消費をベースラインと比較し、互換モデルを選びます。パスワード・学習禁止入力欄、アプリ更新時の設定維持、オフライン動作を継続検証します。

## Sumire Lab 0.8 — 日本語ローマ字配列と候補色（未配布の試作）

設定から標準・母音右上段・母音右中段の3つを選べます。標準を初期値とし、英語モード、数字と記号、Meltypeの論理入力は変えません。右中段では母音を a i u e o の順に並べています。物理キーボードは対象外です。

```
q w h r t y j g l p
 k s d f a i u e o ー
  z x c v b n m
```

候補の文字色は英字を青、日英混在を紫、読み訂正をオレンジにします。日本語のみと選択中の候補は従来色のままです。候補色は個別にオフにできます。フローティング候補は対象外です。母音リマップ使用中は通常配列のタップ位置学習を停止し、元の学習値を温存します。配列による実測速度の改善は未検証です。

## Sumire Lab 0.7 — 端末内の適応予測

- 0.6のハッシュによる順位学習に加え、明示的に選択・確定した読みと候補の組を最大256件記憶し、短い読みから補完候補を生成します。
- 同じ候補を2回以上選択すると、4文字以上のローマ字に対して近接キー・転置など1編集の訂正候補も出します。通常の先頭候補と自動確定の挙動は変更しません。
- 直前に選んだ候補との組み合わせも限定的に記憶します。新規の予測モデルはネット不要で、Android KeystoreのAES-GCM鍵を用いてバックアップ対象外のアプリ専用ファイルに保存します。キーボード全体のデータ通信や既存辞書のストレージ方式を変更するものではありません。
- スミレ本体の学習設定とLabの順位学習が有効な場合のみ動作します。Lab設定の「端末内の学習から候補を生成」で停止、「候補の順位・予測学習を消去」で消去できます。従来の設定、アプリID、署名を維持します。
- 初回は個人予測モデルが空なので、使うほど候補が増えます。紛らわしい候補は選ばず通常変換を使用できます。
- [GitHub Releases](https://github.com/Shimezii/Meltype-Android-Build/releases) に検証完了後のバージョン付きAPKを掲載します。

## Sumire Lab 0.6

[Sumire-Lab-0.6.0.apk](https://github.com/Shimezii/Meltype-Android-Build/releases/download/sumire-lab-v0.6/Sumire-Lab-0.6.0.apk) して既存アプリへ上書きします。旧版の削除は不要です。[ZIP 版](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51321588157/artifacts/17658219733) も取得できます。今後のビルドは署名済み APK をバージョン番号付きのファイル名で GitHub Releases に掲載します。

- 既存の英語判定辞書から英単語の途中補完と1編集の訂正候補を生成。
- 明示的に選択し確定した候補の回数と、直前の選択に基づき候補を再順位付け。スミレの学習設定に連動し、各機能は個別にオフ可能。
- 24-70みり のような明示的な数値範囲も単位候補に対応。
- [設計・第三者レビューガイド](docs/REVIEW-06.md) と [入力検証](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51321588157)。

## 旧版 Sumire Lab 0.5.1

[上書き更新用 ZIP](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51309534507/artifacts/17653778052) を解凍し、Sumire-Lab-Update.apk を開きます。設定変更は不要です。

「英語読み・単位・短縮候補」をオンにすると、みり → mm、みりめーとる → mm、３５みり → 35mm、ぎがばいと → GB などの候補を出します。数字と読みが同じ未確定文字列に入っている場合にまとめて変換できます。自動確定や自動置換は行いません。短縮入力の既存登録は優先します。

[単位辞書](lab/Units.java) に完全一致の読みと単位を定義しています。数値範囲、カメラの型番、文中の単位の置換は今回の対象外です。[入力テスト](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51309534507)

## 旧版 Sumire Lab 0.5

[更新用 ZIP](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51301810841/artifacts/17651705234) を解凍して Sumire-Lab-Update.apk を開き、0.4 に上書きします。署名設定と移行のやり直しは不要です。

「Lab 拡張を使う」と「Meltype Core（日英自動判定）」がオンの場合、「日英の判定を入力欄に反映」が初期状態で有効です。ここだけオフにすると 0.4 の候補方式に戻ります。変更後はキーボードを開き直してください。

日本語の標準ローマ字 QWERTY で小文字を続けて入力すると、確定前の表示が切り替わります。例として githubno → GitHubの、cfexpresswo → CFexpressを、ssdnokakaku → SSDのかかく を確認しました。漢字変換は手動です。短い読みやかなのみで書ける単語では日本語を優先します。パスワード欄などでは無効です。

- [入力テスト](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51301810841) では 0.4 同様の基本入力に加え、英単語、日英混在、削除と再入力を確認します。
- [Live.java](lab/Live.java) は入力途中の読みと表示を保持します。削除後の文字列が記録と一致しない場合は追跡を中止します。遅れて返った判定は現在の未確定文字が一致する場合だけ反映します。
- [Lab.kt](lab/Lab.kt) は Core の結果と設定を照合し、[apply.py](lab/apply.py) で組み込んだ IME 側の処理が未確定文字を変更します。確定済みのテキストは書き換えません。

## 旧版 Sumire Lab 0.4

[署名済みの更新用 ZIP](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51288395816/artifacts/17644081080) を解凍し、Sumire-Lab-Update.apk を開いて 0.3 を更新します。設定の再移行は不要です。

「Lab 拡張を使う」を有効にし「Meltype Core（日英自動判定）」をオンにしてキーボードを開き直します。初期値はオフです。既存の辞書と SSD などの自動表示は独立したスイッチです。

- 日本語 QWERTY で連続してタップした 3〜48 英字を、端末内の別プロセスで Meltype.Core の CompositionDetector に渡します。結果はスミレの先頭候補の次に追加します。直前・直後の確定文や個人学習は参照しません。カーソル移動や削除後の再解析、漢字変換、文章全体の自動置換は対象外です。
- パスワード欄などでは送信せず、判定中に入力が変わった場合は古い応答を捨てます。起動失敗やタイムアウトでは通常の入力処理を続行します。再試行には IME のプロセス再起動が必要です。
- [判定本体](core/Program.cs)・[プロセス管理](lab/CoreWorker.kt)・[候補統合](lab/Lab.kt)・[入力検証](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51288395816)

## Sumire Lab 0.3 以降

[初回の署名登録と設定の引き継ぎ](docs/README.md#更新署名) を先に確認してください。実機用は publish ジョブの Sumire-Lab-Update.apk だけです。以降の更新では旧アプリを削除しません。

## 旧版 Sumire Lab 0.2

[ARM64 APK](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51263936472/artifacts/17635221084) は日本時間 2026年12月30日15時37分頃まで取得できます。[端末テストとビルド](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/51263936472) は両方成功しています。

0.1 と別のアプリです。ローマ字配列を選択し、Lab の「SSD などを入力中に英字で表示」を有効にすると、ssd は未確定の SSD に変わります。Words.java の display が自動表示、suggest が追加候補を担当します。英語判定辞書の全単語が自動表示対象になるわけではありません。テストでは日本語の入力欄に s、s、d と打って SSD が出ることを確認しました。固定署名は未設定で、0.1 用署名スクリプトの対象外です。

## 旧版 Sumire Lab 0.1

このブランチはスミレを使った入力支援の試験版です。初版と Meltype は main ブランチに残しています。

- [設定、再ビルド、更新署名](docs/README.md)
- [ビルドと Android 15 エミュレーターの入力テスト](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/50860451411)
- [ARM64 用 APK](https://github.com/Shimezii/Meltype-Android-Build/actions/runs/50860451411/artifacts/17463714193) は日本時間の2026年12月29日午前3時1分頃まで。ログインが必要です。過去の試作 APK と emulator-only はスマートフォンに入れないでください。

### 0.1 の検証結果

ビルド元は 3a2902d7caf7c110eb581c7709931807b6423528。実機用は versionCode 1019、ID は com.kazumaproject.markdownhelperkeyboard.shimezii.lab01 です。
APK の SHA-256 は `118b6198746634b4e961474a5b2c010dc71e4c4d768ac7f38021144abdac1ae8` です。

別アプリのテキスト欄で「くわ」→ 候補選択 →「QWERTY」→「QWERTYあい」→ 削除 →「QWERTYあ」→「QWERTYあい」を確認しました。学習と統計をオンにして、打鍵7回、削除1回、キー別回数と位置学習のサンプル数も照合しました。実機の操作感、長時間利用、閾値到達後の補正精度は未検証です。

### 構成

| 場所 | 役割 |
|---|---|
| [lab](lab) | スミレへの組み込み、辞書生成、設定・統計・候補処理 |
| [device](device) | 使い捨て仮想端末のテスト専用エディタと画面操作 |
| [ワークフロー](.github/workflows/lab01.yml) | 上流取得、テスト、ビルド、署名検証、成果物の保存 |

エミュレーターでネイティブ版 Meltype の初期化に失敗したため、この版はビルド時に Meltype の WordJudge で作った204,920語の英字判定辞書を使います。全文の日英自動切り替えはありません。かな読みと誤字補正の対象は別の小辞書です。
