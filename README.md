# 轻工坊 0.1.0

这是朋友服的试玩版。目标环境为 Paper 26.3、Java 25，原版客户端可用。构建用 Paper 26.3 build 278，测试用 MockBukkit 26.3。没有启动真实服务器。

## 从哪里改

- 想调玩法开关、配方、耗时、上限和伤害，先看 `src/main/resources/config.yml`。线上副本是 `plugins/TinyWorkshop/config.yml`。用 `/wf reload` 更新。
- 想换品种和料理，改 `Farm.java`、`Core.java` 和 `Items.java`。种子、物品和已放置工位有固定 ID，改中文名称不用动 ID。
- 小人、工坊和摊位在 `Stations.java`。寻脉镐和界门在 `Exploration.java`，光杖与灯路在 `Magic.java`，南瓜大王在 `HarvestBoss.java`。
- `Workshop.java` 管指令和事件分派。`src/test/resources/quick.yml` 是服主包里的快速配置。

## 重建和测试

安装 JDK 25 和 Python 3.10 或更高版本。设置 JAVA_HOME，或让 java 和 javac 在 PATH 中可用。进入本目录后运行

```text
python build.py --test
```

首次运行下载并校验固定版本的 Paper、对应原版包和测试依赖。脚本只从包里取编译库，不启动服务端。缓存完整后可执行 `python build.py --test --offline`。只编译可省略 `--test`。输出文件在 `build/TinyWorkshop-0.1.0.jar`。测试直接加载生成的 JAR，结果在 `build/test-results.txt`。

已有对应包也可以传入本地路径

```text
python build.py --test --offline --paper paper-26.3-278.jar --vanilla mojang_26.3.jar --test-libs build/test-deps
```

源码包不包含 Minecraft、Paper 或测试库。正式使用前应在独立测试世界里验证区块卸载、重启恢复、保护插件、多玩家和首领走位。

