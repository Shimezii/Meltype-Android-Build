# Sumire Lab 0.3

スミレ 1.7.199 に Meltype 1.9.0-pre.1 の単語判定と入力支援を加えた試験版です。初版・公式版と別の ID です。旧版からの移行は下記の初回だけです。

## 最初の確認

1. 初版や Gboard を有効にしたまま、GitHub Actions の ARM64 成果物をインストールします。
2. Android の「キーボードの管理」で「Sumire Lab 0.3」を有効にします。アプリを開き「入力方法を切り替える」で選びます。
3. 「スミレの設定・配列・クリップボード」からキーボードの種類に「ローマ字」を追加し、先頭に置きます。英語専用 QWERTY はかなに変換しません。
4. Lab 画面上部の入力テスト欄で「くわ」と打ち、QWERTY を選び、続けて ai と打ちます。確定・削除・アプリ切り替えも確認します。
5. 異常があれば別のキーボードに切り替え、「Lab 拡張を使う」をオフにして入力欄を開き直します。初版は消さずに残せます。

## 使い方と制約

- スミレの先頭候補を残し、最大4件を追加します。追加候補はタップで確定します。Zenz の有効化、学習辞書、分類別辞書はスミレの設定で行います。Zenz のモデルや順位付け自体は変更していません。
- Meltype の WordJudge がビルド時に英字と判定した辞書の単語に一致した場合に入力した英字を候補にします。対象は連続する英字3〜24文字です。全文の日英混在変換や自動確定は行いません。入力の途中で削除・カーソル移動などを行うと連続判定が途切れる場合があります。
- 英語読み・誤字補正は Words.java の小辞書で動作します。例は「くわ」「ぎっと」、andriod、gitjub、nihomgo。1文字の隣接ミス・挿入・脱落・隣り合う文字の入れ替えを探します。
- 短縮入力は「めあ=自分のアドレス」のように登録して普通の入力欄で「めあ」と打ちます。システムの自動入力や連絡先は読みません。パスワード・メール専用欄や学習禁止指定などでは追加候補と統計を停止します。通常の候補として確定するとスミレ本体の学習対象になる可能性があります。
- 短縮語は端末内のアプリ専用領域に平文で保存します。試験用デバッグ APK のため機密情報や本物の認証情報は登録しないでください。確認には example.invalid を使います。履歴、ピン留め、ピン留め以外の保存期間は本体のクリップボード設定で管理します。
- 高さ・幅は縦画面のローマ字配列の上書きです。個々のキーは本体の配列編集を利用してください。標準配置の英字キーでタップ学習を有効にすると、同じ向きで12回以上触れたキーの境界を最大10%補正します。特殊キーには移動しません。
- タップ学習と統計は初期オフです。統計はキー別の打鍵回数、打鍵数、削除回数、打鍵間の経過時間（1回最大3秒）です。削除率は誤字率と一致しません。色はキー別頻度を示します。座標の履歴や入力した文章を Lab 統計に保存しません。
- この版で変換速度・電池消費の実測はしていません。

## 入力テストを再実行する

1. [ブランチ](https://github.com/Shimezii/Meltype-Android-Build/tree/sumire-lab-v01)で build-request.txt に前回と異なる文字を入れ、同じブランチへコミットします。画面のブランチ名を確認してください。
2. [Actions](https://github.com/Shimezii/Meltype-Android-Build/actions/workflows/lab01.yml) でビルドと publishが緑になったことを確認します。端末に入れるのは GitHub Releases の Sumire-Lab-バージョン番号.apk だけです。emulator-only はテスト専用です。
3. 同じテスト APK を再検証する場合だけ、実行ページの URL 末尾の数字を device/retest.txt に1行で入れて保存します。emulator-only の期限は1日です。
4. 実機ではパスワードを入力せず、まずメモアプリで「くわ」から QWERTY を選択し、ai → 削除 → i の順に入力します。テスト後に日本語と英字の切り替え、横画面、アプリ間の移動も確かめます。

テスト用の環境では Pixel 6 の画面サイズを使います。エミュレーターが物理キーボードを認識すると「あ」の横にキーボードボタンが出るため、最初にそれをタップしてから文字キーを操作します。キーの座標はテスト専用ビルドから取得します。実機用の APK に座標ログは含みません。

## 更新署名

初回のみ。既に鍵がある場合は作り直さないでください。

1. [key.html](https://github.com/Shimezii/Meltype-Android-Build/raw/refs/heads/sumire-lab-v01/sign/key.html) をダウンロードし、Chrome または PC のブラウザで開きます。ネット接続は不要です。「初回の鍵を作る」→「コピー」。鍵はパスワード管理アプリに保管してください。
2. [Actions の Secret 登録](https://github.com/Shimezii/Meltype-Android-Build/settings/secrets/actions/new)で Name に SUMIRE_SIGNING_KEY、Secret にコピーした内容を入れて Add secret を押します。チャット、リポジトリのファイル、Variables には貼らないでください。クリップボード履歴も消してください。リポジトリの書き込み権限とワークフローの変更には注意してください。
3. [ビルド開始](https://github.com/Shimezii/Meltype-Android-Build/edit/sumire-lab-v01/build-request.txt) で数字を変えて同じブランチにコミットします。direct-apk 成功後に GitHub Releases の Sumire-Lab-バージョン番号.apk のみをインストール。internal-only と emulator-only はインストール禁止です。
4. 0.1 / 0.2 の設定を移す場合、初回のインストール直後は「完了」を選び、まだ新アプリを開かずに次の手順を実行します。旧版を削除しないでください。

### 初回の設定コピー

Android のメインユーザー用です。先に Gboard などへ切り替えます。[migrate.sh](https://github.com/Shimezii/Meltype-Android-Build/raw/refs/heads/sumire-lab-v01/device/migrate.sh) を保存します。下記のいずれか一方を使います。

- 端末だけで行う場合は Download に保存し、root が使える端末の Termux で `su -c 'sh /sdcard/Download/migrate.sh'` を実行します。内容を確認したスクリプトだけに使ってください。キーボードに root 権限は不要です。
- PC なら USB デバッグを有効にし、adb が使える状態でダウンロード先から `adb push migrate.sh /data/local/tmp/migrate.sh`、続けて `adb shell sh /data/local/tmp/migrate.sh` を実行します。完了後に USB デバッグをオフにします。

Preferences copied が出たら新しいキーボードを有効にし、配列と入力を確認します。旧版は 0.2 優先で、なければ 0.1 を参照します。shared_prefs のみが対象で、別のデータベースにある辞書や履歴、Android 側の有効化状態などは移しません。移行先に設定があれば上書きせず停止します。

### 以降の更新

同じ鍵を保持し、同じブランチの新しい Sumire-Lab-バージョン番号.apk を開き「更新」を選びます。削除やデータ消去は不要です。「インストール」や署名エラーが出たら旧版を削除せず、実行概要の証明書 SHA-256 とアプリ ID を確認してください。固定 ID は com.kazumaproject.markdownhelperkeyboard.shimezii.lab です。内部設定名 lab01、証明書の生成条件、ワークフローの連番を維持します。試験版のデバッグ属性は残ります。

## 開発メモ

- 作業ブランチは sumire-lab-v01。main の初版は独立しています。lab/ 内のファイルまたは build-request.txt の変更を push すると、.github/workflows/lab01.yml が実行されます。通常は ARM64 と x86_64 の両方でビルドし、テスト端末で動作確認します。
- apply.py は固定したソース上の変更位置が一意のときだけ適用します。更新時にはアンカー、候補の長さ、入力欄判定を再確認してください。
- Words.java は辞書、Mel.cs / Export.cs / Detector.kt は判定、Lab.kt はセッション、LabActivity.kt は設定です。入力文字の確定は上流の IMEService に任せます。
- テストは javac -d /tmp/lab lab/*.java と java -ea -cp /tmp/lab lab.sumire.Checks。device/smoke.py と device/test.sh は使い捨てエミュレーター専用です。x86_64 にだけテスト用の配列指定とキー位置のログを追加します。
- [スミレのソース](https://github.com/KazumaProject/JapaneseKeyboard/tree/cc691ca1e986e9be62674e8b87abe3be626df447) は MIT、[Meltype のソース](https://github.com/meltype/Meltype/tree/9ea8fd153f58577b640185d7281a11a988f687ce) は GPL-3.0-or-later です。統合用コードは GPL-3.0-or-later。上流の辞書・モデル等の個別の表示と条件も維持してください。ビルドに使用したリビジョン、モデル取得、SDK の指定はワークフローと各上流の Gradle にあります。
