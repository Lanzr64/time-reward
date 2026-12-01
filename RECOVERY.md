# 1.20.1 Forge 源码恢复记录

## 来源

以 `D:\workspace\LZ-DEV\dev-mc\time_reward-1.20.1-forge-0.1.1.jar` 为 1.20.1 实现基准。原 JAR 的 SHA-256 为 `56fdc2fa369898e7b588eeab8fc69b53ea1ef83542ba54c3edbf3577b90210ae`。

使用 CFR 0.152 反编译出 36 个 Java 顶层类，再用本机 ForgeGradle 缓存中的 1.20.1 `srg_to_official` 映射还原 Minecraft 方法和字段名。修正了反编译器生成的泛型、枚举分支和 try-with-resources 错误。评论记录工具等与 1.21 分支实现一致的文件直接用该分支的可读源码恢复。JAR 内的贴图、中文语言文件和访问转换器也已提取到 `src/main/resources`。

字节码无法恢复原作者的注释和局部变量名。部分复杂点击处理仍保留反编译器生成的控制流标签，但已通过 Java 编译。

## 当前功能

`/tyj-reward honor` 每次执行时向 mcbe 查询当前游戏 UUID 是否绑定正版，未绑定、查询失败或使用小号均不可领取。绑定使用网站主账号 UUID；无论使用网站启动器还是正版启动器登录，只要游戏内 UUID 是绑定的主账号即可。管理员通过 `/tyj-reward admin sethonor` 编辑独立的正版奖励池，和 `admin set` 的评论抽奖模板分开。玩家打开全部 104 格，不按评论等级限制；首次打开时复制正版奖励池，已领取状态独立存入世界存档 `lzFiles/player-honor-rewards`，不继承旧 `get` 奖励或评论抽奖记录。之后修改奖励池不会重置已创建的玩家奖励。`admin enable` 开关同时控制正版奖励和评论抽奖，关闭时不能打开正版奖励。`admin reset` 会重置指定玩家的正版奖励、旧奖励存档和评论抽奖次数。资格由 `MCBE_SERVER_TOKEN` 保护的 `/minecraft-binding/bridge/:uuid` 实时检查，后端不可用时不能打开。

正版奖励池首次创建时会填入固定预设；从旧版升级时尚未配置的空奖励池也会自动填入。内容包括 Minecraft 1.20.1 原版食物（不含迷之炖菜）、钻石套装和工具（钻石剑抢夺 V、钻石镐时运 V）、矿物及下界合金材料（铁锭共两组）、下界合金升级模板、甘蔗、黏液球、16 个书架、3 个潜影盒、32 个黑曜石，以及基础材料和工具；不含盔甲纹饰模板和烟花火箭。104 个预设物品占满奖励池，页面每页 45 格，最后一页余下的界面位置不可使用。已有非空奖励池不会自动覆盖；可执行 `/tyj-reward admin presethonor` 覆盖为预设，再使用 `sethonor` 调整。旧版奖励池超过 104 格的物品仍保留在世界数据中；如果玩家旧奖励存档超过 104 格的部分含有物品，升级后暂不打开该存档，以免丢失物品，需由管理员先处理旧存档。

- 原版箱子界面用于抽奖和管理员奖励模板编辑。
- `/tyj-reward rednote`、`admin set`、`admin enable [true|false]`、`admin preset`、`admin clean`、`admin reset <target>` 和 `admin view <playerId>`。
- 评论记录每满 30 天提升一级。奖励模板有 900 格，编辑界面每页 45 格，共 20 页。旧存档的物品保留在原槽位，新槽位初始为空。

0.1.8 起，评论记录由 mc-web 的「评论奖励」统一管理。游戏服使用 Yggdrasil 登录时的主账号 UUID 查询资格，小号不能领取。0.1.9 起，在 mcbe 和 Forge 进程中配置相同的 `MCBE_SERVER_TOKEN` 供聊天和评论奖励桥接共用。

0.1.10 起，TimeReward 与 VoteStopServer 共用 `BACKEND_HOST` 或 JVM 参数 `-Dbackend.host`，端口为 `8080`。配置的主机优先，连接失败时按 `host.docker.internal`、`172.17.0.1`、`localhost`、`127.0.0.1` 的顺序尝试。设置 `TIME_REWARD_WEB_URL` 时，TimeReward 只使用该完整地址，支持 HTTPS 和反代前缀。

管理员在网页「评论奖励」中添加、修改或删除记录。旧 `lzFiles/comment-record.json` 里的记录可以核对归属后用玩家注册邮箱补录。原先用相同游戏 UUID 保存的已用抽奖次数继续有效。

`admin reset <target>` 清除指定在线玩家的旧版奖励存档、领取标记和已用抽奖次数。玩家可按当前评论等级重新抽奖。

`admin view <playerId>` 可使用在线玩家名、服务器缓存的玩家名或 UUID 打开旧版奖励存档的只读分页菜单。没有存档时会提示管理员。

`/tyj-reward admin preset` 从当前启用的注册物品中随机填满 900 格奖励模板，排除空气。每格数量为该物品最大堆叠量的四分之一，向下取整且至少为 1。执行命令会覆盖当前模板。

`/tyj-reward admin enable [true|false]` 控制能否打开 `honor` 奖励和发起 `rednote` 抽奖，省略参数等同于 `true`。开关状态保存在世界存档中，新存档默认关闭。关闭时会关闭已打开的正版奖励界面；已打开的抽奖箱仍会在关箱时发放奖品。

`/tyj-reward rednote` 从 `admin set` 模板的非空槽位随机复制 27 组物品，沿用模板里的数量和数据。模板不足 27 格时按打乱后的顺序循环补满。模板为空时抽奖失败且不扣次数。抽奖箱打开后扣 1 次，关箱时奖品掉落在玩家位置。评论等级 1 级有 1 次，每升一级累计 0.5 次，向下取整，不设置总次数上限。1 至 5 级分别可累计抽 1、1、2、2、3 次，41 级累计 21 次。已用次数按玩家 UUID 保存在世界存档中，并从总次数中扣除。

## 构建

每次修改项目时，在 `gradle.properties` 中递增 `mod_version` 的补丁版本号，再按新版本重新构建。

在 PowerShell 中：

```powershell
$env:JAVA_HOME = 'D:\ENV\jdk\jdk-17.0.20.1+1'
$env:GRADLE_USER_HOME = 'D:\ENV\gradle-cache'
.\gradlew.bat build --offline --no-daemon --project-cache-dir 'D:\ENV\gradle-project-cache\time-reward'
```

产物：`build/libs/time_reward-1.20.1-forge-0.1.16.jar`。

0.1.7 将抽奖次数调整为 1 级有 1 次，每升一级累计 0.5 次，最多 20 次。

0.1.6 通过 `admin reset` 清除玩家的已用抽奖次数。

0.1.5 将奖励模板从 360 格扩到 900 格，保留旧存档的物品槽位。

0.1.4 按槽位保存奖励模板，加入从模板抽取奖品的 `/tyj-reward rednote` 抽奖箱，通过 `admin enable` 控制抽奖，并移除 `B` 键奖励背包。

0.1.3 修正客户端背包滚动行和窗口缩放的同步：缩放时重算可见行数，滚动位置锁定到整行，保持滚动条与菜单偏移一致；即使无需滚动条，也重新摆放玩家背包槽位。打开背包和排序后按绝对行号同步完整库存，让滚动立即显示对应行的物品。单个槽位更新也使用绝对索引。客户端和服务端都需要更新到此版本。
