# 轻工坊 0.1.2

朋友服试玩版。目标环境为 Paper 26.3、Java 25，原版客户端可用。构建用 Paper 26.3 build 278，离线测试用 MockBukkit 26.3。更新前先备份世界与插件目录。

## 进服先做什么

首次进入启用插件的世界会收到两本指南，手持右键就能读。

- **《工坊手册》** 先在工作台正中放木棍，四周放八份小麦。放下小麦小人，默认五分钟后空手右键木桶收货。往后可以做蒸汽锤和装配机，让工坊自动补灯。
- **《观微笔记》** 拿向日葵潜行右键成熟小麦，得到蜜香麦种子。种在耕地，成熟后空手右键收获。拿收成点空炼药锅做蜜香餐包。

背包满时，每两秒检查一次空位。重登、换世界和复活不重复发放。启用世界中死亡会保留指南。用 `/wf books` 补领随身缺卷，`/wf recipes` 查当前合成表。重载后自动刷新随身指南，`show-join-tip` 只控制自动提示。

## 安装与协作

从 [Releases](https://github.com/K1taikuY0/TinyWorkshop/releases) 获取服主包。先在测试世界停服备份，只放一份 JAR 到 `plugins`。从 0.1.0 或 0.1.1 升级时保留原数据目录，移出旧 JAR。详细步骤见 `试玩说明.txt`。服主可用 `/wf kit` 发放试玩材料给自己。

改玩法从 `main` 拉分支，先跑下方离线测试，提交合并请求时写清玩家能看到的变化、是否要换配置和已测范围。服主面板信息、真实存档、服务端和依赖包都留在仓库外。

## 从哪里改

先改 `src/main/resources/config.yml` 或服务器的 `plugins/TinyWorkshop/config.yml`，用 `/wf reload` 生效。配方错误时沿用上一次通过校验的设置。原版配置没有 `industry.inputs` 时沿用铁锭制轴、铜锭加火把制灯。

| 想改的部分 | 先看这里 |
| --- | --- |
| 玩法开关、速度、上限、工作台配方 | 配置里的 `enabled`、`helpers`、`industry`、`recipes` |
| 杂交路线、遗传与种子格式 | `crosses`、`rules/Breeding.java` |
| 小人产量、燃料、红石常备量 | `rules/Production.java` |
| 工作台图案与材料校验 | `rules/Crafting.java` |
| 加工配方与扣料 | `rules/Processing.java` 管规则，`MachineRunner.java` 对接木桶与多方块结构 |
| 工位保存和读档 | `StationStore.java`。改中文名时保留已有物品 ID 和存档字段 |
| 新手指引 | `Guides.java` 发书，`GuidePages.java` 编排书页，`Items.java` 提供名称 |
| 其他玩法 | `Farm.java` 农田动物，`Magic.java` 灯路，`HarvestBoss.java` 首领，`Exploration.java` 矿物和界门 |

在原有的 `industry` 段内修改 `inputs`。下面的示例让锤子每次用两块铁锭，装配机改用红石粉与火把。

```yaml
  inputs:
    hammer: [IRON_INGOT, IRON_INGOT]
    assembler: [REDSTONE, TORCH]
```

每轮可配置 1 到 4 份原版材料。煤和木炭在蒸汽锤里专门用作燃料。随身指南、工位放置提示与 `/wf industry` 会同步显示原料。机器默认产物仍为主轴和铜矿灯。试玩服可参考 `src/test/resources/quick.yml`。

## 复用或重写

`src/main/java/cn/craftwork/rules` 只用 Java 标准库。可以把这个目录和 `src/test/java/cn/craftwork/rules/RulesCheck.java` 一起复制到新项目。需要服务器参与的读写留在外层。比如更换多方块结构只改 `MachineRunner` 的连接判断，燃料算法、合成表和存档可以保留。

运行 `python build.py --rules` 用 JDK 25 单独校验规则，无需下载依赖。改过交互、物品或存档后，再跑完整测试。

## 重建和测试

安装 JDK 25 和 Python 3.10 或更高版本。设置 JAVA_HOME，或让 java 和 javac 在 PATH 中可用。进入本目录后运行

```text
python build.py --test
```

首次运行下载并校验固定版本的 Paper、对应原版包和测试依赖。脚本只从包里取编译库，不启动服务端。缓存完整后可执行 `python build.py --test --offline`。只编译可省略 `--test`。输出文件在 `build/TinyWorkshop-0.1.2.jar`。测试直接加载生成的 JAR，结果在 `build/test-results.txt`。通过后打开 `build/新手指南.html`，可以逐页查看从模拟玩家背包中读出的默认书页。网页样式与游戏界面有区别。

已有对应包也可以传入本地路径

```text
python build.py --test --offline --paper paper-26.3-278.jar --vanilla mojang_26.3.jar --test-libs build/test-deps
```

源码包不包含 Minecraft、Paper 或测试库。正式使用前应在独立测试世界里验证区块卸载、重启恢复、保护插件、多玩家和首领走位。
