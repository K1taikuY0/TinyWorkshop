# 轻工坊 0.1.1

朋友服试玩版。目标环境为 Paper 26.3、Java 25，原版客户端可用。构建用 Paper 26.3 build 278，离线测试用 MockBukkit 26.3。尚未在真实服务器上验证。

## 进服先做什么

首次进入启用插件的世界会收到两本指南，手持右键就能读。

- **《工坊手册》** 先在工作台正中放木棍，四周放八份小麦。放下小麦小人，默认五分钟后空手右键木桶收货。往后可以做蒸汽锤和装配机，让工坊自动补灯。
- **《观微笔记》** 拿向日葵潜行右键成熟小麦，得到蜜香麦种子。种在耕地，成熟后空手右键收获。拿收成点空炼药锅做蜜香餐包。

背包满时，每两秒检查一次空位。重登、换世界和复活不重复发放。启用世界中死亡会保留指南。用 `/wf books` 补领随身缺卷，`/wf recipes` 查当前合成表。重载后自动刷新随身指南，`show-join-tip` 只控制自动提示。

## 安装与协作

从 [Releases](https://github.com/K1taikuY0/TinyWorkshop/releases) 获取服主包。先在测试世界停服备份，只放一份 JAR 到 `plugins`。从 0.1.0 升级时保留原数据目录，移出旧 JAR。详细步骤见 `试玩说明.txt`。服主可用 `/wf kit` 发放试玩材料给自己。

改玩法从 `main` 拉分支，先跑下方离线测试，提交合并请求时写清玩家能看到的变化、是否要换配置和已测范围。服主面板信息、真实存档、服务端和依赖包都留在仓库外。

## 从哪里改

- 想调玩法开关、配方、耗时、上限和伤害，先看 `src/main/resources/config.yml`。线上副本是 `plugins/TinyWorkshop/config.yml`。用 `/wf reload` 更新。
- 想换品种和料理，改 `Farm.java`、`Core.java` 和 `Items.java`。种子、物品和已放置工位有固定 ID，改中文名称不用动 ID。
- 小人、工坊和摊位在 `Stations.java`。寻脉镐和界门在 `Exploration.java`，光杖与灯路在 `Magic.java`，南瓜大王在 `HarvestBoss.java`。
- `Workshop.java` 管指令和事件分派。`Guides.java` 管发书和补领，`GuidePages.java` 管两本书的文字与图案。`src/test/resources/quick.yml` 是服主包里的快速配置。

## 重建和测试

安装 JDK 25 和 Python 3.10 或更高版本。设置 JAVA_HOME，或让 java 和 javac 在 PATH 中可用。进入本目录后运行

```text
python build.py --test
```

首次运行下载并校验固定版本的 Paper、对应原版包和测试依赖。脚本只从包里取编译库，不启动服务端。缓存完整后可执行 `python build.py --test --offline`。只编译可省略 `--test`。输出文件在 `build/TinyWorkshop-0.1.1.jar`。测试直接加载生成的 JAR，结果在 `build/test-results.txt`。通过后打开 `build/新手指南.html`，可以逐页查看从模拟玩家背包中读出的默认书页。网页样式与游戏界面有区别。

已有对应包也可以传入本地路径

```text
python build.py --test --offline --paper paper-26.3-278.jar --vanilla mojang_26.3.jar --test-libs build/test-deps
```

源码包不包含 Minecraft、Paper 或测试库。正式使用前应在独立测试世界里验证区块卸载、重启恢复、保护插件、多玩家和首领走位。

