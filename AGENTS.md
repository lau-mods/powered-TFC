# Powered TFC 開発ガイド

製品仕様と Acceptance Criteria の正本は `PROJECT.md`。
計画は `.harness-state/plan.json`、進捗は `.harness-state/progress.json` に保存する。
Mod ID は `poweredtfc`、Java package は `net.claustra01.poweredtfc`。
Create 6.0.10、TFC 4.2.12、Patchouli 1.21.1-93-NEOFORGE を必須依存とし、Powered TFC はこれらの後に読み込む。Create Low-Heated（`createlowheated`、1.21.1-6.0.10-2以上）と More Create Burners（`moreburners`、1.21.1-0.3.6以上）は独立した任意依存で、導入時のみ対応するバーナーを扱う。任意Modのクラスは必須構成の起動・専用サーバー読込で参照しない。
Blaze Burner の server tick は直上のTFC受熱設備へ Smouldering 80℃、Fading 1100℃、Kindled 1300℃、Seething 1800℃を供給する。
水平に送風する Encased Fan は20 tickごとにBellows互換位置へ `100 + |RPM|` の空気を供給し、停止中と垂直送風時は供給しない。
動力変換ブロックは持たず、各ModのGearboxと他Modの回転設備の隣接で `RPM × 2π / 1200` の双方向変換を行う。旧Converter 2 ID（`create_to_tfc_converter`、`tfc_to_create_converter`）は削除済みで、登録するのはDisplay Link情報源2種だけとする。
回転中の Create Gearbox／Vertical Gearbox は、軸に直交する面へ接続した TFC 回転設備の TFC 動力源になり、最初の接続面（`Direction` 順）へ Create が伝える回転を出力し、接続中だけ Stress Impact 32 SU を持つ。停止中・未接続時は TFC ネットワークへ参加しない。
TFC GearBox の有効面へ軸を向けた Create 単純伝達ブロック（`KineticBlockEntity` 本体または `SimpleKineticBlockEntity` 系）は、その面の TFC 回転で発電源となり Stress Capacity 32 SU を供給する。他の TFC 設備、Create の分割軸ブロック・発電機は対象外。
Create Gearbox の Create ネットワークを TFC GearBox 駆動ブロックだけが駆動している間、Gearbox は TFC へ速度0を出力して循環による持続動力を防ぐ。
Create Gearbox／Vertical Gearbox と `#tfc:gear_boxes` のアイテムtooltipへ、client 専用 `ItemTooltipEvent` で `tooltip.poweredtfc.create_gearbox`／`tooltip.poweredtfc.tfc_gear_box` の連携説明を追加する。
Sequenced Assembly のBloom加工は921.00006℃以上で開始し、3 Pressing工程を3周する。TFC温度を持つ主入力は中間品へ温度と熱容量を継承し、完成時はTFC加熱定義を持つ完成品だけへ現在温度を継承する。非加熱完成品には熱情報を付与しない。
Display Link の情報源 `poweredtfc:tfc_crucible` は温度数値とTFC温度色、`poweredtfc:tfc_blast_furnace` は温度数値、TFC温度色、投入物数、触媒数、燃料数、Compactを提供し、20 tickごとに設備状態を読み直す。
Basin の液体入力は独立した4槽（各1000 mB）とし、Basin、Mixing、Compacting レシピは最大4種類の液体入力を受け付ける。液体出力は従来どおり2槽（各1000 mB）、最大2種類とし、既存の2槽分の入力を保存した Basin は追加槽を空で読み込む。
Create 6.0.10 の699 item registry IDは、v0.4.3の値に基づき、`data/poweredtfc/tfc/item_size/create_<size>_<weight>.json` から対応する `poweredtfc:item_size/create_<size>_<weight>` tagを参照して、それぞれ厳密に1つのTFC Size／Weightへ分類する。
Create Low-HeatedのBasic Burnerは、server tickで点火中かつ `low_heated.basicBurnerHeat`（既定400℃、0..10000）が正のときだけ直上のTFC受熱設備へ熱を供給し、消火中・0では供給しない。`#createlowheated:burner_starters` へ `tfc:firestarter` と `tfc:flint_and_pyrite` を `replace:false` で追加し、既存の着火具と消耗規則を維持する。
More Create BurnersのElectric Burnerは、server tickで同じアップグレード状態の最大蓄熱量が正のとき、`蓄熱率 = 現在蓄熱量 / 最大蓄熱量`、`出力上限 = 信号なしなら1、信号強度1..15なら信号強度/16`、上限温度を通常時 `blaze_burner.kindledHeat`・アップグレード時 `blaze_burner.seethingHeat` として `上限温度 × min(蓄熱率, 出力上限)` が正なら直上へ供給する。レッドストーン信号と設定は次の計算tickから反映する。
水平・垂直のEncased Fanの気流が炎（`minecraft:fire`）、溶岩（流体の溶岩流を含む）、水（流体の水流を含む）を通過すると、気流の届く有効範囲のTFC温度対応アイテムへ毎server tick作用する。対象はDepot上、Mechanical Belt上、ドロップされたアイテムで、RPMやスタック数による倍率はなく、F-002の20 tickごとの水平送風とは独立する。炎は `encased_fan.fireHeat`（既定400℃）、溶岩は `encased_fan.lavaHeat`（既定1300℃）を上限としてTFCの熱容量に従い段階加熱し、上限を超えるアイテムを強制的に冷却しない。水は `encased_fan.waterCoolingRate`（既定8.0℃/tick）をTFCの設備温度変化倍率に掛けた速度で0℃を下限に冷却し、Createの洗浄は維持する。設定値は毎tick読み直し、0の媒体だけF-015の温度処理とTFC加熱レシピを止めてCreate本来の加工に従う。炎・溶岩では温度更新後にTFC加熱レシピを評価し、アイテムのみの出力なら入力量に比例した結果を1回生成して入力を置換する。液体を含む出力・温度不足・レシピなしでは入力の種類と個数を維持して温度だけを更新し、TFC温度対応品をCreateの燻製・精錬で失わせない。魂の炎・キャンプファイア・Blaze Burner・通常風は対象外とし、停止や気流外ではTFCの自然冷却に従う。
F-015は焼成済み鋳型などの既存の温度Capability・HeatComponentを優先し、必要な場合だけ加熱定義から補う。気流が別のCreate加工媒体を通過すると前の媒体の効果は終了する。Belt上の温度変更はインベントリを保持するコントローラーから同期する。
COMMON config の12項目は `blaze_burner.*`、`low_heated.*`、`encased_fan.*`、`mechanical_converters.*` に置き、値は動作時に読み直す。`mechanical_converters.*` は互換のため名称を維持し、Gearbox連携の Stress Impact／Capacity に使う。

## Harness runtime

- Minecraft 1.21.1、NeoForge 21.1.264、Java 21 を使用する。
  `PROJECT.md` と `gradle.properties` の NeoForge バージョンを揃える。
- runtime は Git 管理外の `.harness-state/runtime/` に置く。
  MC Pilot CLI 0.20.2 は `pilot/node_modules/.bin/mct`、専用サーバーは `server/`。
  CLI の `data/variants.json` の `1.21.1-neoforge` は 21.1.264 に合わせる。
- MC Pilot の環境変数は `MCT_HOME=$PWD/.harness-state/runtime/mct-home`、
  `MCT_CACHE_DIR=$PWD/.harness-state/runtime/mct-cache`、`MCT_SKILL_TARGETS=none`。
  クライアント名は `poweredtfc-a`、offline account は `poweredtfc_a`。
- サーバーの接続先は `127.0.0.1:25581`。`server-ip=127.0.0.1` でローカル接続に限定する。
  検証ワールドは `harness-world`。Harness は E2E ごとにこのワールドを再作成する。
- Create 6.0.10、TFC 4.2.12、Patchouli 1.21.1-93-NEOFORGE を
  サーバーとクライアントの `mods/` に配置する。
  Create は Flywheel と Ponder を内包した配布 JAR を使用する。
- macOS のクライアントには CPU architecture に合う Java 21 を使用する。
  クライアント生成時の `mct client create` に `--java` で指定する。
- TFC の初回接続に備え、サーバーの `user_jvm_args.txt` と
  クライアントの `instance.json` の `env.JAVA_TOOL_OPTIONS` に
  `-Dneoforge.readTimeout=120` を指定する。両者の最大 heap は 3 GiB。
- `npm --prefix .harness run build` で Harness をビルドする。
  `node .harness/dist/cli/main.js doctor` と `validate` で構成を確認する。
  CLI 認証を確認できる環境で `plan` を実行し、計画と初期進捗を commit する。
- runtime の確認は専用サーバーとクライアントを起動し、ワールド参加まで確認して停止する。
  製品機能の GameTest / E2E 成功とは区別する。

## 実装と検証

- 依存 Mod の仕様は対象バージョンのソースまたは JAR/data で確認する。
- 解析物や補助スクリプトは Git 管理外の `.tmp/` に置く。
  依存 JAR、runtime、ビルド生成物を commit しない。
- 製品コードの途中確認は `./gradlew compileJava`、完了確認は `./gradlew build`。
- HarnessのGameTestは基本構成の `./gradlew runGameTestServer` を実行し、`tests/acceptance.json` で `run/gametest-results.xml` を照合する。最大heapは各サーバー3 GiB。
  F-013は `./gradlew runCreateLowHeatedGameTestServer`、F-014は `./gradlew runMoreBurnersGameTestServer` を個別に実行し、それぞれ `run-lowheated/`、`run-moreburners/` の `gametest-results.xml` を確認する。基本構成の成功だけでは任意Mod導入時の検証は完了しない。
  COMMON configを変更するテストは専用バッチに分ける。供給温度を下げた直後の測定には残熱のないCrucibleを使う。
  JSON を変更した場合は構文と参照先の整合性も確認する。
- ユーザーに見える挙動、依存関係、ID、検証手順を変更した場合は本書も更新する。

## 依存バージョンの許容範囲

- NeoForge と依存 Mod の実行時制約は最低対応版以上の `[最低版,)` とする。完全一致指定や上限によって更新版の起動を拒否しない。
- Gradle・Harness・製品仕様に記載した固定版はビルドと再現試験の基準版。実行時の許容範囲とは分けて扱い、依存バージョンのテストも最低版以上で判定する。
