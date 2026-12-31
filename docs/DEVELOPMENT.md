# 開発者向けガイド

Android SDK 37、JDK 27、Gradle wrapperを使います。Kotlinで実装しています。

```sh
./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleRelease :app:writeRuntimeDependencyList
python3 tools/legal_catalog.py --check
```

依存ライブラリを変更したときは、解決済みのruntime dependency一覧を更新し、`python3 tools/legal_catalog.py`でライセンスと埋込NOTICEを再生成して確認します。

## 読み取りの境界

`ReadCommands`が固定した2種類のシェルスクリプトだけを持ちます。ユーザー入力や読取値をコマンドへ渡すAPIはありません。`RootReader`は15秒のタイムアウト、出力の上限、画面離脱時の終了処理を持ちます。常駐Rootデーモン、書込用インターフェース、Xposedフック、インターネット通信はありません。

sysfsの電流と電圧、ドライバーの投票、デバイスツリーの設定は別々に保持します。負の制御結果や欠落を実測0と扱いません。生のu32と存在フラグを区別し、文字列を推測してビットマスクを壊さないようにします。

### 機種による違い

- `/sys/class/power_supply` では本体の `battery` を優先します。別名の電池は `type=Battery` で、状態と残量または投票が読める候補が一つだけの場合に使います。周辺機器用や未装着の電池は除外し、複数の電源から測定値を合成しません。sysfs が空でも Android の基本情報と Root による設定表の取得は独立して扱います。
- 瞬時電流は `batt_current_ua_now`、Android の `BATTERY_PROPERTY_CURRENT_NOW`、標準の `current_now` の順で参照します。`current_now` には [mA を要求する実装](https://github.com/samsung-sm8650/android_kernel_samsung_sm8650/blob/809f7edaad95be2f60ce09f577fe5104d8940214/drivers/battery/common/sec_battery.c#L6471-L6476) と [µA を要求する実装](https://github.com/AhmetTheDev0725/android_kernel_samsung_s5e9945/blob/46da7d8bd06f162b3fb8deadfa999c39bdef769b/drivers/battery/common/sec_battery.c#L6844-L6849) があります。最後の経路では [Linux の標準単位](https://github.com/torvalds/linux/blob/master/Documentation/ABI/testing/sysfs-class-power) を使います。値の大きさによる倍率変更は行いません。Root 取得時に Android で補った値は `android_` を付けて生の値と区別します。
- 設定表は電池の `of_node` を優先し、見つからない場合は `/sys/firmware/devicetree/base` と `/proc/device-tree` の決められた候補を調べます。`battery,` で始まるプロパティを持つ有効なノードを一つだけ使います。
- 温度区分の注記は [有線・無線の電池温度境界](https://github.com/AhmetTheDev0725/android_kernel_samsung_s5e9945/blob/46da7d8bd06f162b3fb8deadfa999c39bdef769b/drivers/battery/common/sec_battery_thermal.c#L1128-L1176) を読み取れた場合だけ表示します。補正量や現在適用中の境界は推定しません。LRP は独立して扱い、12要素と15要素の形式だけを比較表示します。未対応の表は設定一覧で元の値を確認できます。

設定表はファームウェアのfingerprintとアプリ版をキーに、このアプリのfilesDirへ保存します。初回取得後はキャッシュを使い、必要なときに利用者が再取得します。失敗した初回探索を毎回のサンプルで繰り返しません。同梱するのは項目の説明だけで、採取済みの実機値ではありません。

設定表のフレーム `GCM_CATALOG/2` は各プロパティの末尾に `@ok:バイト数`、`@error`、`@overflow` のいずれかを付けます。読み取りに成功し、宣言長と実際のバイト数がともに0のときだけ存在フラグです。1項目でも読み取りに失敗した場合、長さが一致しない場合、16 KiBを超えた場合は表全体を破棄し、直前のキャッシュを残します。画面離脱や一時停止による中断は未取得に戻します。

## 履歴と書き出し

履歴には取得時の判定を保存します。後から設定表を更新しても過去の判定は変わりません。中断や取得失敗の後、時刻が逆行した場合、90秒を超える空白がある場合は、次の点を新しい区間の始点にします。JSONの `startsSegment` にもこの情報を記録します。

書き出し開始時点のデータをワーカーでアプリ専用キャッシュに保存してから、保存先を選ぶ画面を開きます。保存先選択中は一時ファイルのIDとSHA-256を画面状態に保持します。復元時は転送前に内容を照合し、欠落や破損があれば保存先への書き込みを開始せず失敗を通知します。

## 検証範囲

JVMテストはフレーム切断・Root拒否・符号・バイト順・数値0と存在フラグ・LRP表の復帰温度・投票結果・固定読取コマンドを対象にします。`ReadCommandsTest` はホストの `/bin/sh` と一時ディレクトリで電池や設定表の選択を検証します。エミュレーターの基本表示と、物理Galaxyの保護された値の取得は別に記録します。実機の充電器入力W数を測定したとは表記しません。生ログや署名鍵をGitへ追加しないでください。

配布は[署名・リリース手順](releasing.md)に従います。READMEには利用者向けの導入・制限を書き、内部の検証経緯はこのディレクトリへ分けます。

## 充電理由の評価

`ChargeAssessment`は同一サンプルの状態・有効投票・採用結果と、端末から取得した段階表を照合します。同じグループの結果が一意で、採用元と非負の値が一致した有効投票だけを採用報告として扱います。温度の高さだけで制限中とは判断しません。未接続・満充電・Root失敗時に以前の制御を原因として使いません。

直接充電が有効で段階番号と表のサイズが整合し、採用FCCがその段階の電流設定と一致する場合だけ、段階に基づく説明を出します。採用元が接続種別の場合は因果関係が直接報告されていないため「推定」です。最終段階でも最大設定より電流が低くなければ「後半の電流制限」とは表示しません。温度・電池保護などの採用報告があれば優先し、同時に存在する段階情報は根拠として残します。

未対応の制御名・欠落・矛盾した表は原因未確定のままです。投票の不在は全ハードウェア制限の解除を意味しません。45W／60Wの有効方式やUSB入力W数は推定しません。JSONには表示理由と、採用／要求・段階の照合根拠も含めます。

## CPU・メモリ効率

[変更内容と検証範囲](efficiency.md)を参照してください。

[Build environment / ビルド環境](build-environment.md)
