
Installation information
=======

This template repository can be directly cloned to get you started with a new
mod. Simply create a new repository cloned from this one, by following the
instructions at [github](https://docs.github.com/en/repositories/creating-and-managing-repositories/creating-a-repository-from-a-template).

Once you have your clone, simply open the repository in the IDE of your choice. The usual recommendation for an IDE is either IntelliJ IDEA or Eclipse.

> **Note**: For Eclipse, use tasks in `Launch Group` instead of ones founds in `Java Application`. A preparation task must run before launching the game. NeoGradle uses launch groups to do these subsequently.

If at any point you are missing libraries in your IDE, or you've run into problems you can
run `gradlew --refresh-dependencies` to refresh the local cache. `gradlew clean` to reset everything 
{this does not affect your code} and then start the process again.

Mapping Names:
============
By default, the MDK is configured to use the official mapping names from Mojang for methods and fields 
in the Minecraft codebase. These names are covered by a specific license. All modders should be aware of this
license. For the latest license text, refer to the mapping file itself, or the reference copy here:
https://github.com/NeoForged/NeoForm/blob/main/Mojang.md

Additional Resources: 
==========
Community Documentation: https://docs.neoforged.net/  
NeoForged Discord: https://discord.neoforged.net/

## Minecraft 1.21 / NeoForge

使用 Java 21。执行 gradlew.bat build 后，JAR 位于 build/libs。

- /tyj-reward rednote 查询网页主账号的生效评论并抽奖。等级 1 或 2 可抽 1 次，此后每两级增加 1 次。关闭抽奖箱时奖品掉落。
- /tyj-reward honor 查询主账号的正版绑定，打开独立的 45 格奖励箱。
- 管理员通过 /tyj-reward admin enable [true|false] 控制奖励，通过 set、sethonor、preset、clean 管理模板，通过 view、reset 查看奖励背包或重置玩家记录。
- 网页奖励使用 Minecraft 服务端与 mcbe 共用的 MCBE_SERVER_TOKEN。通过 TIME_REWARD_WEB_URL 可指定 API 根地址，也可使用 BACKEND_HOST 或 Java 系统属性 backend.host 指定 8080 端口上的 mcbe。
- 保留 /tyj-reward get、B 键背包和 admin addRecord，可继续使用已有本地评论记录。
