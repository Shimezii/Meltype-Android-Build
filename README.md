# Meltype-Android-Build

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
