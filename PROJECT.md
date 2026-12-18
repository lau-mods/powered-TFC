# Project

Status: active  
Project ID: poweredtfc
Mod ID: poweredtfc

## Platform

Minecraft: 1.21.1  
NeoForge: 21.1.264  
Java: 21

## Purpose

Minecraft 1.21.1において、TerraFirmaCraft（TFC）の熱・送風・回転動力・アイテムのサイズ／重量の仕組みと、Createの設備・加工・表示の仕組みを接続する互換Modを構築する。

外観およびデータ資産にはPowered TFC v0.4.3の既存アセットを使用する。一方、既存Modの内部実装は不明とし、既存のクラス構造、実装方法、処理順序を再現要件にしない。本書はプレイヤーから観察できる振る舞い、入出力、データ上の互換性および受入基準を定義する。

対象は、熱源、送風、Gearboxを介した双方向の機械動力連携、温度を保持するSequenced Assembly、製鉄加工、Display Link、Basinの液体入力拡張、およびTFCのアイテムサイズ・重量への対応とする。

## Features

### F-001: Blaze BurnerによるTFC設備の加熱

#### Description

CreateのBlaze BurnerをTFCの加熱源として使用する。Blaze Burnerの直上にある受熱可能なTFC設備に対し、現在の加熱段階に応じた熱を供給する。標準設定の供給温度はSmoulderingが80℃、Fadingが1100℃、Kindledが1300℃、Seethingが1800℃とする。加熱段階が無効である場合は熱を供給しない。

#### Acceptance Criteria

##### AC-F001-001: 加熱段階に応じた温度
Preconditions: 受熱可能なTFC設備がBlaze Burnerの直上にあり、加熱段階の変更および設備の温度確認が行える。  
Action: Blaze BurnerをSmouldering、Fading、Kindled、Seethingに順次設定し、各状態で十分な時間動作させる。  
Expected Result: 各段階で標準設定値80℃、1100℃、1300℃、1800℃に対応する熱供給が行われ、TFC設備の加熱挙動に反映される。実際の設備温度はTFC側の加熱・冷却条件に従う。

##### AC-F001-002: 受熱対象と停止状態
Preconditions: Blaze Burnerの上方および上方以外にTFC設備を配置でき、熱源を停止できる。  
Action: 加熱中と停止中の挙動を比較する。  
Expected Result: 熱供給対象は直上の受熱設備であり、停止中は追加の熱供給が行われない。無関係な位置にある設備は加熱されない。

### F-002: Encased FanによるTFC設備への送風

#### Description

回転中のCreate Encased Fanから、TFCで送風を受け付ける設備へ空気を供給する。対象となるのは水平方向に送風しているFanだけとし、TFCのBellowsに対応する配置関係で設備へ送風する。標準送風量は `100 + |回転速度（RPM）| × 1.0` とし、最終値は整数値で扱う。

#### Acceptance Criteria

##### AC-F002-001: 水平送風と回転速度
Preconditions: Fanを水平方向へ向け、TFCの送風受入設備を適切な位置へ設置している。  
Action: Fanを回転速度64 RPMおよび128 RPMで作動させる。  
Expected Result: 設備は送風を受け、標準設定ではそれぞれ164および228に相当する送風量が適用される。回転速度が大きいほど送風量も増える。

##### AC-F002-002: 送風対象外の状態
Preconditions: 同じ設備とFanを使用し、Fanの停止および向きの変更が行える。  
Action: 回転を停止し、続いて上下方向へ送風するようFanを配置する。  
Expected Result: 停止中および上下方向への送風中はTFC設備への送風効果が発生しない。

### F-003: Create GearboxからTFCへの機械動力出力

#### Description

CreateのGearboxおよびVertical Gearbox（`create:gearbox`）が回転しているとき、回転軸に直交する4面のうち、その面へ接続を持つTFCの回転動力設備（Axle、GearBox等）が隣接する面をTFC回転ネットワークへの出力面とし、GearboxをTFCの動力源として駆動する。Create側の回転速度とTFC側の角速度は同じ物理的な回転速度に対応し、 `rad/tick = RPM × 2π / 1200` の関係を満たす。TFC側の速度と回転方向は、TFC設備が接続された最初の面（`Direction` 順）へCreateが伝える回転速度と方向に一致させる。TFC設備が接続されている間、Gearboxは標準設定で32 SUのStress Impactを持つ。停止中またはTFC設備が接続されていないGearboxはTFCネットワークに参加せず、追加のStress Impactも持たない。GearboxとVertical Gearboxのアイテムtooltipには、TFC設備を駆動できることを表示する（翻訳キー `tooltip.poweredtfc.create_gearbox`）。

#### Acceptance Criteria

##### AC-F003-001: 速度と方向
Preconditions: GearboxへCreateの回転動力を入力し、シャフト面にTFC Axleを接続している。Vertical Gearboxの上面にもTFC Axleを接続している。  
Action: 入力を120 RPMとして稼働させ、続いて入力の回転方向を反転する。  
Expected Result: 各TFC Axleへ毎tick `π/5` radに相当する角速度が供給され、回転方向はCreateが同じ面へ伝える回転方向と整合し、入力の反転に追従して反転する。

##### AC-F003-002: 動力負荷と切断
Preconditions: GearboxのCreate側Stressを確認できる回転ネットワークがある。  
Action: TFC設備を接続した状態と取り外した状態を比較する。  
Expected Result: 接続中は標準設定で32 SUのStress Impactを持ち、取り外すとGearboxはTFCネットワークから離脱し、追加のStress Impactは0になる。

### F-004: TFC GearBoxからCreateへの機械動力出力

#### Description

TFCのGearBox（`tfc:wood/gear_box/*`）の有効な面に、その面へ回転軸を向けたCreateの単純伝達ブロック（Shaft、Cogwheel、Large Cogwheel、Encased Shaft、Encased Cogwheel等、`KineticBlockEntity` 本体または `SimpleKineticBlockEntity` 系のblock entityを持つもの）が隣接しているとき、そのブロックをCreateの動力源として駆動する。変換式は `RPM = (rad/tick) × 1200 / 2π` とし、回転方向はGearBoxがその面へ出力するTFCの回転方向と整合させる。駆動中のブロックは標準設定で32 SUのStress Capacityを提供する。`#tfc:gear_boxes` のアイテムtooltipには、Createの伝達ブロックを駆動できることを表示する（翻訳キー `tooltip.poweredtfc.tfc_gear_box`）。

GearBox以外のTFC設備、Create Gearbox・Clutch・Gearshift等の分割軸ブロック、Createの発電機はこの出力の対象外とする。同じCreateネットワーク内の他の動力源との競合はCreateの発電機の規則（より速い動力源が優先し、逆方向で同等以上の速度に駆動されている場合はブロックが破壊される）に従う。

#### Acceptance Criteria

##### AC-F004-001: TFC動力の取込み
Preconditions: TFC GearBoxへ毎tick `π/5` radに相当する回転を入力し、直進方向と直交方向の有効面にCreate Shaftを接続している。  
Action: TFC側の動力源を稼働させる。  
Expected Result: 各Shaftが120 RPMに相当する速度で回転し、回転方向はGearBoxが各面へ出力するTFCの回転方向と整合する。

##### AC-F004-002: 応力容量と無入力
Preconditions: TFC GearBoxから有効な回転入力があり、CreateのStress Capacityを確認できる。  
Action: 稼働中のStress Capacityを確認し、続いてTFC入力を取り外す。さらにGearBoxをTFC Axleに置き換えて入力を戻す。  
Expected Result: 稼働中のCreate側Stress Capacityは標準設定で32 SUとなる。有効なTFC入力がない場合と、GearBox以外のTFC設備に隣接している場合はCreate側へ動力を生成しない。

### F-005: Gearbox連携の共存と循環防止

#### Description

Gearbox連携はTFCとCreateの既存の回転ネットワーク規則に従う。Create Gearboxの出力面に、別の動力源を持つTFCネットワークが既に接続されている場合、GearboxはTFCの動力源にならない。後から別の動力源が接続された場合はTFCの既存の接続・競合規則で処理する。

Create GearboxのCreateネットワークを、F-004によってTFC GearBoxから駆動されたCreateブロックだけが駆動している場合、GearboxはTFCへ速度0を出力する。これにより両Mod間の循環だけで持続的な動力生成は成立しない。外部の動力源で駆動されている循環は、外部動力源に従って安定して回転する。

#### Acceptance Criteria

##### AC-F005-001: TFCネットワークとの競合
Preconditions: Create GearboxがTFC Axleを駆動している。  
Action: TFC Axleの反対側へTFCの別の動力源を設置する。  
Expected Result: TFCの既存規則により、後から接続した動力源が拒否・除去される。

##### AC-F005-002: 循環の防止
Preconditions: Create Gearbox → TFC設備 → TFC GearBox → Create Shaft → Createネットワーク → 元のGearboxという循環を、外部のCreate動力源で駆動している。  
Action: 外部動力源を取り外す。  
Expected Result: 外部動力源がある間は両Mod側とも安定して回転し、取り外した後は両Mod側とも停止する。

### F-006: Sequenced AssemblyにおけるTFCの温度条件と温度継承

#### Description

CreateのSequenced Assemblyで、TFCの温度条件を満たすアイテムを主入力として受け付ける。温度条件の判定は工程開始時に実施する。工程中の中間アイテムは開始時の温度と熱容量を引き継ぎ、TFCの時間経過に従って自然冷却する。完成時はその時点の温度を、加熱可能な完成品へ引き継ぐ。完成品の以後の冷却は完成品自身の特性に従う。

#### Acceptance Criteria

##### AC-F006-001: 主入力の温度判定
Preconditions: TFC温度条件が設定されたSequenced Assemblyレシピと、その条件を満たす入力および満たさない入力を用意している。  
Action: 両方の入力で工程開始を試みる。  
Expected Result: 条件を満たす入力のみ工程を開始し、条件未満の入力は当該レシピの開始対象にならない。

##### AC-F006-002: 加工中の自然冷却と続行
Preconditions: 温度条件を満たす加熱済み入力でSequenced Assemblyを開始している。  
Action: 中間アイテムを工程間で保持し、経過時間によって開始条件の温度未満まで冷却させた後に処理を継続する。  
Expected Result: 中間アイテムは温度を保持しながら自然冷却し、開始済みの工程は途中の温度低下のみを理由として中断されない。

##### AC-F006-003: 完成品への温度引き継ぎ
Preconditions: 入力と完成品の双方がTFCの加熱に対応し、加工中に温度が変化している。  
Action: Sequenced Assemblyを完了して完成品の温度を確認する。  
Expected Result: 完成直前の中間アイテム温度が完成品へ引き継がれ、その後は完成品自身の冷却特性に従う。

##### AC-F006-004: 非加熱アイテムへの対応
Preconditions: 温度を持つ入力から、加熱に対応しない完成品を得るSequenced Assemblyレシピがある。  
Action: レシピを最後まで実行する。  
Expected Result: 正常に完成品が生成され、非対応の完成品に不正な温度情報は付与されない。

### F-007: Sequenced AssemblyによるBloomの精製

#### Description

既存のSequenced Assemblyレシピアセットを使用して、TFCの製鉄工程をCreate Mechanical Pressで処理する。両レシピとも主入力の最低温度は921.00006℃とし、3回のPressing工程を1組として3回繰り返す。

対象レシピは以下の2種類とする。

- `tfc:raw_iron_bloom` → `tfc:refined_iron_bloom`
- `tfc:refined_iron_bloom` → `tfc:metal/ingot/wrought_iron`

#### Acceptance Criteria

##### AC-F007-001: Raw Iron Bloomの精製
Preconditions: 921.00006℃以上の `tfc:raw_iron_bloom` と、必要なMechanical Press設備を用意している。  
Action: 対応するSequenced Assemblyを3工程×3周で完了する。  
Expected Result: `tfc:refined_iron_bloom` が1個生成され、途中のアイテム温度にはF-006の仕様が適用される。

##### AC-F007-002: Wrought Iron Ingotの製造
Preconditions: 921.00006℃以上の `tfc:refined_iron_bloom` と、必要なMechanical Press設備を用意している。  
Action: 対応するSequenced Assemblyを3工程×3周で完了する。  
Expected Result: `tfc:metal/ingot/wrought_iron` が1個生成され、途中のアイテム温度にはF-006の仕様が適用される。

##### AC-F007-003: 温度不足時の開始拒否
Preconditions: 2種類のレシピの入力アイテムをそれぞれ920℃まで冷却している。  
Action: Sequenced Assemblyを開始する。  
Expected Result: いずれも温度条件を満たさず、該当レシピが開始しない。

### F-008: CrucibleのDisplay Link出力

#### Description

Create Display Linkの情報源としてTFC Crucibleを使用する。現在温度を℃の数値またはTFCの温度色表現で表示する。十分な熱がない場合は `No heat` 相当の情報を出力する。情報源の識別IDは `poweredtfc:tfc_crucible` とする。

#### Acceptance Criteria

##### AC-F008-001: 温度表示モード
Preconditions: Crucible、Display Linkおよび表示先を接続している。  
Action: Crucibleを加熱し、数値表示と温度色表示を切り替える。  
Expected Result: 数値表示では℃表記の温度、温度色表示では現在温度に対応するTFCの色表現が表示される。

##### AC-F008-002: 無熱状態と更新
Preconditions: 温度の低いCrucibleが表示先に接続されている。  
Action: 温度を変化させ、再び無熱状態になるまで観察する。  
Expected Result: 表示内容が現在の状態に追従し、無熱状態では `No heat` 相当となる。

### F-009: Blast FurnaceのDisplay Link出力

#### Description

TFC Blast FurnaceをCreate Display Linkの情報源として使用する。情報源の識別IDは `poweredtfc:tfc_blast_furnace` とする。表示モードは温度数値、温度色、Input Count、Catalyst Count、Fuel Count、およびCompactの6種類とする。Compactでは温度と3種類の個数を1行で表す。

#### Acceptance Criteria

##### AC-F009-001: 6種類の表示モード
Preconditions: Blast Furnace、Display Link、表示先を接続し、投入物・触媒・燃料を確認できる。  
Action: 6種類の表示モードを順次選択する。  
Expected Result: 温度数値、温度色、投入物数、触媒数、燃料数がそれぞれ正しく表示され、Compactでは `温度℃ | 投入物数 | 触媒数 | 燃料数` の順で表示される。

##### AC-F009-002: 設備状態の更新
Preconditions: Blast FurnaceがDisplay Linkへ接続されている。  
Action: 燃料や投入物の追加、消費、温度変化を発生させる。  
Expected Result: 表示が現在の設備状態に更新され、手動でDisplay Linkを再設置する必要がない。

### F-010: Basinの液体入力拡張

#### Description

Create Basinの液体入力を独立した4区画へ拡張し、1区画あたり1000 mB、合計4000 mBを保持する。最大4種類のFluid Ingredientを要求するBasin加工レシピを認識する。変更対象は入力側のみとし、既存の液体出力制限や通常レシピの振る舞いは維持する。

#### Acceptance Criteria

##### AC-F010-001: 4系統の液体保持
Preconditions: 空のBasinと4種類の相互に異なる液体がある。  
Action: それぞれを1000 mBずつBasinへ供給する。  
Expected Result: 4種類が独立して保持され、各区画は1000 mBを超えて保持しない。

##### AC-F010-002: 3～4種類の液体レシピ
Preconditions: 3種類および4種類のFluid Ingredientを使用する有効なBasinレシピがある。  
Action: 必要な材料を投入してMixingまたはCompactingを行う。  
Expected Result: 液体入力数だけを理由としてレシピが拒否されず、条件を満たせば正常に加工される。

##### AC-F010-003: 既存加工との互換性
Preconditions: 通常の1～2種類の液体を使用するCreateレシピがある。  
Action: レシピを実行し、液体出力も確認する。  
Expected Result: 既存レシピが従来どおり実行され、液体出力の区画数・容量制限は変更されない。

### F-011: CreateアイテムのTFCサイズ・重量対応

#### Description

Powered TFC v0.4.3に含まれるTFC用のサイズ・重量定義資産を使用し、対象版Createのアイテム・ブロックアイテムをTFCのSize／Weight体系へ組み込む。対象版Createの740 IDを、重複なく明示的に分類する。分類値は既存アセットを基準とし、TFC側の表示・収納・重量制限へ反映する。

#### Acceptance Criteria

##### AC-F011-001: 分類の網羅と一意性
Preconditions: Create 6.0.10および本Modが導入され、対象ID一覧と既存サイズ・重量定義資産を利用できる。  
Action: 対象IDの分類を検査する。  
Expected Result: Create由来の740 IDに対してSizeとWeightが定義され、未分類・重複分類がない。

##### AC-F011-002: TFCでの反映
Preconditions: 既存アセットで異なるSize／Weightに分類された代表的なCreateアイテムを所持している。  
Action: TFCのサイズ・重量表示と、サイズ制限を持つ収納設備への出し入れを確認する。  
Expected Result: 各アイテムが定義された分類に従って表示・収納判定され、すべてが一律の初期分類として扱われない。

### F-012: 設定可能な連携パラメータ

#### Description

次の12項目を共通設定として提供する。既存8項目の名前、初期値、設定範囲は維持し、設定ファイルにない項目だけ既定値で補う。`low_heated.basicBurnerHeat` はF-013のBasic Burnerに適用する。F-015の加熱上限と水冷速度は、バーナーの供給温度やF-002の送風量とは独立して設定できる。`mechanical_converters.*` は旧Converterの設定名を維持し、`createToTfcStressImpact` はF-003のGearbox、`tfcToCreateStressCapacity` はF-004で駆動されるCreateブロックに適用する。

| 設定項目 | 初期値 | 設定可能範囲 |
| --- | ---: | ---: |
| `blaze_burner.smoulderingHeat` | 80 | 0～10000 |
| `blaze_burner.fadingHeat` | 1100 | 0～10000 |
| `blaze_burner.kindledHeat` | 1300 | 0～10000 |
| `blaze_burner.seethingHeat` | 1800 | 0～10000 |
| `low_heated.basicBurnerHeat` | 400 | 0～10000 |
| `encased_fan.baseAir` | 100 | 0～10000 |
| `encased_fan.speedMultiplier` | 1.0 | 0～100 |
| `encased_fan.fireHeat` | 400 | 0～10000 |
| `encased_fan.lavaHeat` | 1300 | 0～10000 |
| `encased_fan.waterCoolingRate` | 8.0 | 0～10000 |
| `mechanical_converters.createToTfcStressImpact` | 32 | 0～16384 |
| `mechanical_converters.tfcToCreateStressCapacity` | 32 | 0～16384 |

#### Acceptance Criteria

##### AC-F012-001: 設定値の反映
Preconditions: 既定値で熱源、Fanおよび両方向のGearbox連携が動作している。  
Action: 12項目を設定可能範囲内で変更して再読み込みする。

Expected Result: 基本構成の各機能が指定値に従って動作し、12項目の設定値は再起動後も保持される。Basic Burnerへの反映はAC-F013-003、Fanの温度設定の反映はAC-F015-006で確認する。

##### AC-F012-002: 範囲外設定の防止
Preconditions: 設定ファイルを編集できる。  
Action: 各項目に許容範囲外の値を指定する。  
Expected Result: 設定が安全に検証・補正または拒否され、値の不正によってゲームデータが破損しない。

### F-013: Create Low-HeatedのBasic BurnerによるTFC設備の加熱

#### Description

Create Low-Heated（`createlowheated`）の導入時、点火中のBasic Burner（`createlowheated:basic_burner`）は毎server tick、直上のTFC受熱設備にF-012の `low_heated.basicBurnerHeat`（既定400℃）に従って熱を供給する。消火中または設定値が0の場合は供給しない。設備の実温度と冷却はF-001と同様にTFCの規則に従う。

点火用アイテムタグ `#createlowheated:burner_starters` に `tfc:firestarter` と `tfc:flint_and_pyrite` を追加し、既存の着火具も維持する。燃料の要否と着火具の消耗はBasic Burner本来の点火規則に従う。

#### Acceptance Criteria

##### AC-F013-001: 点火・消火と供給位置
Preconditions: 基本構成にCreate Low-Heatedだけを追加し、Basic Burnerの直上と側面にTFC Crucibleを設置している。

Action: 既定設定でBasic Burnerを点火し、Blaze Burnerの温度設定だけを変更して再読み込みした後、Basic Burnerを消火する。

Expected Result: 点火中は設定変更の前後とも直上だけに400℃を供給する。消火すると供給が止まり、直上のCrucibleは自然冷却する。

##### AC-F013-002: 任意導入と既存の熱源
Preconditions: 基本構成と、基本構成にCreate Low-Heatedだけを追加した構成を用意する。

Action: 各構成でワールドを起動し、F-001のBlaze Burnerの加熱段階を切り替える。

Expected Result: どちらの構成でも起動でき、Blaze Burnerの供給温度と停止時の挙動がF-001に一致する。

##### AC-F013-003: 供給温度の変更と無効化
Preconditions: Basic Burnerの直上にTFC Crucibleがあり、従来の8項目だけを含む設定ファイルを用意している。

Action: 起動してBasic Burnerを点火し、点火したまま `low_heated.basicBurnerHeat` を600、0の順に変更して都度再読み込みする。

Expected Result: 既存の設定を維持したまま初回は400℃、変更後は600℃を供給し、0では点火中でも熱供給が止まる。Blaze Burnerの各段階の供給温度は変化しない。

##### AC-F013-004: TFCの着火具による点火
Preconditions: 燃料を入れた未点火のBasic Burnerを着火具ごとに用意する。

Action: `tfc:firestarter`、`tfc:flint_and_pyrite`、`minecraft:flint_and_steel` をそれぞれ使って点火する。

Expected Result: 3種類とも点火でき、各バーナーから直上への熱供給が始まる。点火用タグに既存の項目が残る。

### F-014: More Create BurnersのElectric BurnerによるTFC設備の加熱

#### Description

More Create Burners（`moreburners`）の導入時、Electric Burner（`moreburners:electric_burner`）は毎server tick、直上のTFC受熱設備に蓄熱量に比例した温度で熱を供給する。上限温度はF-012の設定を共用し、通常時は `blaze_burner.kindledHeat`（既定1300℃）、アップグレード時は `blaze_burner.seethingHeat`（既定1800℃）とする。設備の実温度と冷却はF-001と同様にTFCの規則に従う。

蓄熱率は現在の蓄熱量を、同じアップグレード状態で信号制限がないときの最大蓄熱量で割った値とする。レッドストーン信号がないときの出力上限率は1、信号強度が1～15のときは `信号強度 / 16` とする。供給温度は `上限温度 × min(蓄熱率, 出力上限率)` とし、最大蓄熱量または供給温度が0以下なら供給しない。

#### Acceptance Criteria

##### AC-F014-001: 蓄熱率・アップグレードと供給位置
Preconditions: 基本構成にMore Create Burnersだけを追加し、信号入力のないElectric Burnerの直上と側面にTFC Crucibleを設置している。F-012は既定値とする。

Action: 通常時とアップグレード時のそれぞれで、蓄熱率が0%、50%、100%のときの熱供給を確認する。

Expected Result: 0%では熱を供給しない。50%、100%の順に通常時は650℃、1300℃、アップグレード時は900℃、1800℃を直上だけに供給する。

##### AC-F014-002: レッドストーンによる出力制限
Preconditions: AC-F014-001の各バーナーを信号なしで最大まで蓄熱している。

Action: 強度8の信号を入力し、続いて信号を解除して再び最大まで蓄熱する。

Expected Result: 信号が反映されたtickから通常時は650℃、アップグレード時は900℃を上限とする。解除後は蓄熱量に応じてそれぞれ1300℃、1800℃まで回復する。

##### AC-F014-003: 上限温度の設定反映
Preconditions: AC-F014-001の各バーナーを信号なしで最大まで蓄熱している。

Action: `blaze_burner.kindledHeat` を1200、`blaze_burner.seethingHeat` を1600に変更して再読み込みし、続いて両方を0に変更して再読み込みする。

Expected Result: 通常時は1200℃、アップグレード時は1600℃に切り替わり、0に設定すると両方とも熱供給が止まる。

##### AC-F014-004: 任意導入と既存の熱源
Preconditions: 基本構成と、基本構成にMore Create Burnersだけを追加した構成を用意する。

Action: 各構成でワールドを起動し、F-001のBlaze Burnerの加熱段階を切り替える。

Expected Result: どちらの構成でも起動でき、Blaze Burnerの供給温度と停止時の挙動がF-001に一致する。

### F-015: Encased FanによるTFCアイテムの加熱・冷却

#### Description

CreateのEncased Fanの気流が炎・溶岩・水を通過すると、その先の有効範囲にあるTFCの温度を持てるアイテムに毎server tick作用する。対象はDepot上、Mechanical Belt上、ワールドにドロップされたアイテムとする。Createの気流の向き、到達範囲、遮蔽に従い、水平・垂直のどちらでも作用する。F-002のふいご用の送風量・周期・向きの制限は適用しない。

| 気流が通過するもの | Createの加工種別 | F-012の設定項目 | 既定の作用 |
| --- | --- | --- | --- |
| 通常の炎（`minecraft:fire`） | Smoking | `encased_fan.fireHeat` | 400℃まで加熱 |
| 溶岩（溶岩流を含む） | Blasting | `encased_fan.lavaHeat` | 1300℃まで加熱 |
| 水（水流を含む） | Splashing | `encased_fan.waterCoolingRate` | 0℃を下限に、TFC標準設定で毎tick 8℃冷却 |

炎と溶岩は加熱上限（℃）、水は冷却速度（℃/tick）をそれぞれ設定する。設定の再読み込み後、稼働中のFanも次の温度処理から新しい値を使う。0にした媒体だけF-015の温度変更とTFC加熱レシピの実行を停止し、Create本来の加工に従う。

加熱はTFCの熱容量と加熱設定に従って段階的に行う。加熱上限を超えているアイテムを上限まで強制的に冷却しない。水冷はTFCの設備温度の変化倍率に従う。風が届いている間の温度変化にRPMやスタック数による追加倍率を掛けない。通常風や魂の炎、バーナーなど表にない熱源にはこの温度連携を適用しない。Fanの停止や気流からの離脱後はTFCの自然冷却に従う。

炎・溶岩の気流では、温度更新後にTFC加熱レシピの入力・温度条件を満たし、出力がアイテムだけの場合に加工する。入力個数に応じたレシピ出力を一度だけ生成し、食品データなどレシピの指定を反映する。液体を含む出力は固体と液体の両方を生成せず、元のアイテムと個数を維持して温度だけを更新する。該当レシピがない場合や温度不足の場合も、温度を扱えるアイテムをCreateの精錬や焼失で失わない。

水冷ではTFC加熱レシピを実行せず、Createの洗浄レシピは通常どおり動作する。TFCの温度を持てないアイテムのCreate加工は変更しない。

#### Acceptance Criteria

AC-F015-001～005ではFanの温度設定を既定値とする。

##### AC-F015-001: 炎と溶岩の加熱上限
Preconditions: 基本構成で、炎または溶岩を通った気流の届くDepotに常温の錬鉄インゴットを置く。

Action: 各条件で温度を経時観測し、十分に加熱した後、溶岩で加熱したインゴットを炎の気流へ移す。

Expected Result: 温度は段階的に上昇し、炎では400℃、溶岩では1300℃が上限になる。高温のインゴットを炎の気流へ移しても400℃に急落しない。

##### AC-F015-002: 水冷と下限
Preconditions: TFC標準設定で、水を通った気流の届く位置に洗浄レシピのない加熱済みインゴットを置く。

Action: 水冷を継続して温度を確認し、0℃になった後も送風を続ける。

Expected Result: Fanの冷却分は毎tick最大8℃で、0℃を下回らない。アイテムの種類・個数は変化しない。

##### AC-F015-003: 固体出力の加熱レシピ
Preconditions: 腐っていない `tfc:food/beef` を複数個と、`tfc:ceramic/unfired_jug` を用意する。

Action: 牛肉には炎の気流を、水差しには溶岩の気流を当て続ける。

Expected Result: 牛肉は200℃未満では変換されず、200℃に達すると同数の `tfc:food/cooked_beef` になり、食品データはレシピに従う。焼成に1399℃を要する水差しは1300℃でも元のまま残る。

##### AC-F015-004: 液体出力がある場合の入力保持
Preconditions: 銅インゴットと、固体・液体の両方を出力する試験用TFC加熱レシピの入力を用意する。

Action: 溶岩の気流で銅を1080℃以上、試験用入力をレシピの必要温度以上に加熱し、通常のCreate加工時間を超えて送風する。

Expected Result: どちらも入力の種類と個数を維持したまま温度が上昇する。液体も副産物も発生せず、入力の消失や複製もない。

##### AC-F015-005: 気流の範囲と既存機能の維持
Preconditions: 同じ素材をDepot上、Mechanical Belt上、ドロップ状態で用意し、水平・垂直のFan、F-002の送風先、Createの通常加工用の材料を用意する。

Action: 各配置で炎・溶岩・水の気流を当て、気流の遮断、Fan停止、通常風への切り替えを試す。F-002の送風とCreateの燻製・精錬・洗浄も確認する。

Expected Result: 3種類の配置で向きにかかわらず有効範囲内だけに温度変化が生じ、遮断・停止・通常風では追加の温度操作が止まる。F-002の送風条件は変わらず、温度非対応品の通常加工と水流による洗浄は維持される。

##### AC-F015-006: 温度設定の再読み込みと個別の無効化
Preconditions: Fanの温度設定3項目がない既存の設定ファイルを使い、TFC標準設定で炎・溶岩・水の気流をそれぞれ用意する。

Action: 起動後に既定値を確認する。Fanを稼働させたまま `fireHeat` を300、`lavaHeat` を1200、`waterCoolingRate` を4.0に変更して再読み込みする。次に1項目ずつ0にして再読み込みし、他の2項目は有効に保つ。

Expected Result: 初回は既存の設定を保持し、炎400℃、溶岩1300℃、水冷8℃/tickが適用される。変更後は炎300℃、溶岩1200℃が加熱上限となり、水冷は4℃/tickになる。0にした媒体だけ温度連携が止まる。水冷を無効にしても洗浄は機能し、各変更でF-002の送風量とバーナーの供給温度は変わらない。

## Global Requirements

- **GR-001: 必須依存関係。** Minecraft 1.21.1のNeoForge環境で、Create 6.0.10、TerraFirmaCraft 4.2.12、Patchouli 1.21.1-93-NEOFORGEを基本構成とする。PatchouliはTFCに必要な依存Modである。F-013のCreate Low-HeatedとF-014のMore Create Burnersはそれぞれ独立した任意依存とする。
- **GR-002: バージョン基準。** 記載したバージョンは2026-10-28時点で確認したMinecraft 1.21.1対応の最新版である。実装開始時とリリース時に各配布元を再確認し、新版を採用する場合は必須構成全体で互換性を検証する。確認先は[NeoForge Maven](https://maven.neoforged.net/releases/net/neoforged/neoforge)、[Create](https://www.curseforge.com/minecraft/mc-mods/create/files/all?version=1.21.1)、[TFC](https://www.curseforge.com/minecraft/mc-mods/terrafirmacraft/files/all?version=1.21.1)、[Patchouli](https://www.curseforge.com/minecraft/mc-mods/patchouli/files/all?version=1.21.1)とする。
- **GR-003: アセット再利用。** [Powered TFC v0.4.3](https://github.com/lau-mods/powered-TFC/releases/tag/v0.4.3)を再利用元とし、必要な `assets/poweredtfc/` 内のlangおよび `data/poweredtfc/` 内のrecipe、TFC item_size、item_size tagsを利用する。資産に含まれる名称、モデル参照、レシピ、翻訳キー、識別IDは原則維持する。不要な資産の採用は必須としない。
- **GR-004: IDの継続性。** Mod IDは `poweredtfc` とし、Display Link情報源2種類のIDを維持する。既存のワールド・データ・リソースとの整合性を優先する。旧Converter 2種類（`poweredtfc:create_to_tfc_converter`、`poweredtfc:tfc_to_create_converter`）はF-003／F-004のGearbox連携へ置き換えて削除済みであり、設置済み・所持中のConverterはワールド読み込み時に失われる。
- **GR-005: 実装からの独立。** 本書の達成判定は外部から観察できる振る舞いと公開されたデータ資産に基づく。既存版のソースコード、内部クラス、Mixin、メソッド名、イベント構成、内部ストレージ設計等の知識を前提にしない。
- **GR-006: 一般的な互換性。** TFCとCreateが元来持つ動力網の制限、熱と自然冷却、レシピ管理、液体の入出力、ワールド保存・復元の規則を尊重する。追加機能が関係しない既存動作を変更しない。
- **GR-007: 動作環境。** シングルプレイと専用サーバーを対象とし、設定、設備状態、加工中アイテムの温度および回転・液体状態について、再ログイン、チャンク再読み込み、ワールド保存・再開後も整合性を保つ。
- **GR-008: 品質確認。** F-001～F-012とF-015は基本構成で検証する。F-013とF-014は各受入条件に従い、基本構成と、対象Modだけを追加した構成で個別に検証する。任意Modの試験基準版はCreate Low-Heated `1.21.1-6.0.10-2`、More Create Burners `1.21.1-0.3.6` とする。両方を同時に追加した構成の検証は不要とする。使用するJSON資産の構文・参照先、存在しないIDの扱い、レシピ登録、専用サーバー起動を検証する。基準版の更新時は回帰テストを再実施する。
- **GR-009: 資産と権利。** 既存アセットの再利用に当たり、配布元のライセンスと必要な権利表示を遵守する。Create本体のモデル等を参照する場合は、その参照を維持し、無断で複製して同梱しない。

## Constraints

- 対象のMinecraftバージョンは1.21.1に固定し、他バージョンへの移植を本プロジェクトの要件としない。
- 必須依存はGR-001の基本構成に限定する。任意Modを必要とする機能はそれぞれに対応するF-013、F-014に限定する。
- エンチャントテーブル、ラピスラズリ、エンチャント素材に関する互換機能は対象外とする。
- 新規のブロック・アイテムを登録せず、独自の鉱石、金属、鉱脈、作物、Mob、世界生成要素等を追加しない。
- 既存v0.4.3のアセットを参照するが、元実装のバイナリや内部ロジックへの依存、内部仕様の推測による再現を要求しない。
- 温度、回転速度、Stress、液体量はTFCとCreateの公開仕様・ゲーム内単位に整合させる。精度差の受入判定では、浮動小数点の丸め誤差を考慮する。
- 対象最新版同士の実動作互換性はリリース済みという事実だけでは保証されない。構築後の結合試験で確認する。

## Open Questions

None.
