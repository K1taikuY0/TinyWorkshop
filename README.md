# 轻工坊 TinyWorkshop 1.0.0

面向朋友服的原版客户端玩法插件。目标环境为 Paper 26.3、Java 25。下载 [服主包和面板试玩](https://github.com/K1taikuY0/TinyWorkshop/releases/tag/v1.0.0)，查阅 [一图上手](docs/quickstart-1.0.0.png)、[逐版报告与物品表](CHANGELOG.md)、[安装、升级和回退](试玩说明.txt)、[美术交接](docs/美术接口.md)。

## 进服先做三件事

1. 主手拿出生时收到的工坊指南针右键，或输入 `/wf`。打开“领取开局材料”，在生存模式点确认。
2. 领取后直接点木棍，用普通小麦 ×8、木棍 ×1 做小麦小人。放下小人后，用指南针对它右键收货、升级或换种。
3. 小人在生产时，拿向日葵潜行右键成熟小麦，种出蜜香麦。用指南针对空锅右键做两份餐包。也可以跟着面板做矿灯、搭灯阵、挑战四位首领。

对着工作台、小人、机器、小摊、作物、空锅、猪牛羊鸡、灯塔、灯笼、营火、召唤台或界门使用指南针，都有对应面板。手持材料的快捷交互保留。首领需手持相应材料潜行右键召唤台，打开面板不会开战。

## 1.0.0 长明灯塔

从指南针的「任务 → 旅程」看眼前要做什么，或者输入 `/wf journey`。章节可以提前完成，已有的旧版记录有效。随时点每章领奖，背包放不下时可稍后再来。

| 章节 | 做什么 |
| --- | --- |
| 安家 | 放下任一小人。收获新品种或钓到鱼 |
| 立业 | 工业锻主轴改装镐或斧，或魔法刻印记改装头盔或靴子 |
| 备战 | 小人送货到补给柜。装配机连柜交货或萤火灶烤熟一批，出门前从柜里补给 |
| 讨伐 | 打赢两位不同的首领，领取建塔材料 |
| 长明 | 指南针点钟组队，普通三波、英雄四波。每波接灯并清敌，最后一波趁骑士破甲反击 |

默认队长满足前四章条件即可单人或带最多三位朋友开普通难度。英雄难度还需守塔胜利并打赢四位首领。每位队员自行加入，死亡按服务器规则处理。站在钟边不会自动接灯。

- `/wf tower` 查看搭法、英雄周规则、个人战绩与长明祝福。
- `/wf market` 用小人的多余物资参加共建，凭工坊券学专长或换补给。
- `/wf armory` 查看垄作锄、巡猎弓与守心胸甲，用主轴或印记改装副手装备。
- 离线试玩页有五章旅程和接灯练习。点灯或用方向键接灯，按空格反击。示例只在本页生效。

<img src="docs/quickstart-1.0.0.png" width="600" alt="安家到守塔的旅程、长明灯塔俯视图和战斗要点">

## 营地与远行

先选一个出门目标。**小人 → 补给柜 → 三种出行方案** 可以直接查做法。用 1 个普通木桶配 1 根机械主轴或 1 枚微光印记做柜子。放在自己的小人八格内自动收货。空手开柜，指南针点柜子按现有库存补差额。

| 想出门做什么 | 在家准备什么 | 点一次补到 |
| --- | --- | --- |
| 挖矿 | 竹子做木棍，再配煤炭做火把 | 32 根火把 |
| 狩猎 | 箭小人直接往柜里送箭 | 32 支箭 |
| 飞行 | 甘蔗做纸，再配火药做烟花火箭 | 24 枚一档火箭 |

每套另补到 8 份普通熟食或面包。背包和柜里装不下的都留在原处。要自动化，可以搭两台装配机接入同一柜子，也可以在柜顶用微光杖标记一盏灯笼、柜旁点燃营火，用指南针开启萤火灶。

输入 `/wf camp` 查看两组扩建任务，完成任意一组自动增加一名小人。**安家**要让柜子收到小人产物，再钓到鱼或收获杂交作物。**远行**要让连柜装配机或萤火灶出货，再击败任一首领。默认 3 名，最多 5 名，顺序自由。

<details>
<summary>展开查看营地摆法图</summary>

<img src="docs/quickstart-0.4.0.png" width="660" alt="补给柜配方、双装配机生产线、萤火灶与营地扩建的图示">

</details>

## 按自己想玩的路线发展

首页固定五类玩法和一个开局或任务入口。工业与魔法都能单独完成进阶小人和装备。点“优先发展”能决定首页推荐顺序，可随时改选。默认最高里程碑为 22 项，38 项目标中，单人只选一条路线且不做交易仍能完成 29 项。

| 路线 | 先做什么 | 接着做什么 |
| --- | --- | --- |
| 小人 | 原版产物和木棍做基础小人 | 16 种作物和木材、13 种矿物、12 种怪物材料、12 种动物产物、7 种水产。选主轴提速或印记扩容 |
| 农牧 | 从成熟小麦开始杂交，培育有特长的猪、牛、羊、鸡 | 新品种做料理或交给小人量产。锄头自动补种，改装潮声钓竿，制作三种远行料理 |
| 工业 | 蒸汽锤用铁锭和燃料生产主轴 | 可加日光发电，改装连采镐、伐木斧。连接装配机做纸、火箭、箭、火把、木棍、面包或铜矿灯 |
| 魔法 | 微光杖标记灯笼，用紫水晶碎片和发光浆果刻印 | 改装守夜头盔、风行靴。守夜灯阵解锁随身工作台，垫紫水晶块催生作物 |
| 冒险 | 探矿、对付野外变体 | 四场首领战、普通与英雄守塔、远征装备和界门 |

直接使用 `/wf minions` 选小人，`/wf pack` 压块，`/wf tasks` 查任务与委托。手持指南针右键可打开现场面板。文字按钮用于导航，摆法图用格子。输入 `/wf layout` 切换显示方式。

## 安装和拆分

从发行页取一个服主包，解压并将其中的六个 JAR 放入服务端 `plugins/`。旧版请先停服备份整个实例、移出旧 JAR，保留原来的 `plugins/TinyWorkshop/`。文件名版本号一致，服务端正常启动后执行 `wf status`。只安装核心时不注册玩法配方。

| 插件 | 修改入口 | 负责的内容 |
| --- | --- | --- |
| TinyWorkshop | `src/main/java/cn/craftwork` | 命令、配置、物品标识、配方注册、背包交易、存储保护与公共接口 |
| WorkshopGuide | `modules/guide` | 发放和迁移指南针、面板导航、路线、开局、旅程、集市与每周共建 |
| WorkshopIndustry | `modules/industry` | 小人、工位存档、蒸汽锤、日光发电、主轴、装配机、补给柜、萤火灶与交易 |
| WorkshopFarm | `modules/farm` | 杂交、农田、动物遗传、钓鱼、料理与路标 |
| WorkshopMagic | `modules/magic` | 微光杖、印记、穿戴装备、灯路与守夜灯阵 |
| WorkshopAdventure | `modules/adventure` | 矿层、改镐、界门、八种自然变体、四场首领、守塔与远征装备 |

五个玩法插件分别依赖核心，编译单个玩法时不引入其他玩法 JAR。玩法通过 `Panel`、`WorkshopView` 和核心事件协作。移除指南插件后仍可使用材料和文本说明。只想关闭工业制作时保留工位插件并设置 `enabled.industry: false`，这样魔法路线和小人照常工作。移出整个 WorkshopIndustry 时，现有工位保持锁定。更换 JAR 应停服进行，`/wf reload` 仅重载配置和模型映射。

## 调整玩法

编辑 `plugins/TinyWorkshop/config.yml`。世界列表留空表示所有世界。旧配置无需覆盖。缺少 `enabled.supply` 时跟随小人开关。缺少 `helpers.camp-bonus` 时，基础上限为 3 的服默认可多 2 个，自定过其他上限的服默认不增加。补给柜和机器按 `industry.cycle-seconds` 调整运行间隔。首领开关与野外变体可分别设置。每版兼容变化见 [版本报告](CHANGELOG.md)。

| 想改什么 | 先改哪里 |
| --- | --- |
| 小人分类、产物和强化 | `Helpers.java` 定义种类，`HelperDesk.java` 管制作 |
| 小人上限、产速、仓库、费用 | 配置 `helpers` 和纯 Java 类 `rules/Production.java` |
| 装备规则与原版交互 | `Equipment.java`、`PoweredTools.java`、`Spellcraft.java`、`Replant.java` |
| 指南界面与背包压块 | `DialogPages.java`、`Screen.java`、`Menus.java`、`Packing.java` |
| 杂交路线与遗传 | 配置 `crosses` 和 `rules/Breeding.java` |
| 合成图案、加工耗材 | 配置 `recipes`、`industry.inputs` 和 `rules/Crafting.java`、`rules/Processing.java` |
| 机器连接、产品和现场操作 | `MachineRunner.java`、`Assembly.java`、`StationPanels.java` |
| 营地进度、补给方案 | `Camp.java`、`Supplies.java`、`CampPages.java` |
| 收货、存取、共用柜与萤火灶 | `Depots.java`、`Stash.java`、`DepotPanels.java` |
| 钓竿、食谱与效果 | `Angling.java`、`Fishing.java`、`FieldMeal.java`、`Cooking.java` |
| 目标、每日委托、里程碑 | `Paths.java`、`Orders.java`、`Menus.java` |
| 怪物的比例和反制方式 | `wild.chance-percent` 和 `WildEncounters.java` |
| 首领召唤、计时、首胜、复战 | 配置 `boss` 和 `HarvestBoss.java` |
| 守塔人数、时限、休息时间、前置首领数 | 配置 `tower`，纯规则在 `rules/Watch.java`，战斗和现场在冒险模块的 `Tower*.java` |
| 章节前置与奖励 | `Journey.java` 和 `JourneyPages.java` |
| 每周共建、兑换商品与专长 | 配置 `market.weekly-goal`，`Projects.java`、`Market.java` 和 `Guild.java` |
| UI 与物品外观 | `plugins/TinyWorkshop/art.yml`，留空用原版外观 |

## 开发和测试

准备 JDK 25、Python 3.10 或更高版本。设置 JAVA_HOME，或让 java 和 javac 在 PATH 中可用。以下命令在仓库根目录执行。

```text
python build.py --rules
python build.py --test
python tools/panels.py
python tools/report.py
python tools/art.py
```

第一条仅检查 6 组纯 Java 规则。第二条会下载并校验固定版本 Paper 26.3 build 278、对应的原版包和测试依赖，使用其中的编译库，直接加载构建完成的 JAR 做离线测试。不会启动游戏服务端。后三条分别生成可点击的面板预览、版本报告和美术交接表。

- 仅编译用 `python build.py`。完整测试缓存齐备后可加 `--offline`。已有文件时可用 `python build.py --test --offline --paper paper-26.3-278.jar --vanilla mojang_26.3.jar --test-libs build/test-deps`。
- 更换版本时上次成功生成的同名旧版 JAR 会归档到 `build/previous`。输出在 `build/plugins`、`build/TinyWorkshop-1.0.0-plugins.zip`、`build/test-results.txt`、`build/TinyWorkshop-panels.html`、`build/TinyWorkshop-report.html` 和 `build/art`。
- 版本报告列出当前已测内容。真人走位、保护插件、长时间多玩家运行和重启恢复应在与实际服一致的环境再验。

## 协作与反馈

从 `main` 拉分支。每次发布更新 `CHANGELOG.md`，写清名称、玩家怎么获得、消耗、效果、数据迁移和验证范围。改动尽量放到对应模块，公共接口只保留跨模块实际使用的部分。提交前运行完整离线测试。

反馈时请写明版本、所在页面、手持物品、操作顺序、预期和实际结果。可附去掉玩家隐私的截图。真实存档、面板信息、访问凭据、服务端和第三方依赖均不要提交。
