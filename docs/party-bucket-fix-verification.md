# Party 死亡收尾、桶同步及限高修复

## 修复范围

- `DefaultMatch`（含最终回合的 Rounds/StickFight）和 `FFAMatch` 在发布结果前处理 party 中死亡且仍在此对局的玩家：先保留物品快照，再清包并设置观战状态/飞行。
- 观战显示任务检查玩家在线、仍属于同一对局且仍为观战状态。已离开/切换对局时不会再把玩家拉回旧地图。
- 桶放置与方块放置共用目标高度和传送门保护范围检查；高度语义保持原有 `目标 Y > heightLimit` 禁止，等于限高可放置。
- 开局、收尾、重开回合、观战、死亡、禁止建造套件均禁止桶修改。拾取液体不受放置限高约束，可以清理已有高处液体。
- 放桶和收桶仅在 MONITOR 确认未取消后记入地图恢复账本。支持含水方块；bot 侧恢复账本也使用 `PlayerBucketEvent.getBlock()`。
- 桶操作/尝试后下一 tick 合并发送一次真实方块状态和背包状态；目标及相邻方块都同步。不模拟或重放桶操作。
- 禁止开门/栅栏门时，仅拒绝 block use，保留桶的 item use 结果；其他监听器的物品禁用不被覆盖。
- 已追踪的液体流动也会检查目标限高。

## 在线原理依据

- [Spigot PlayerInteractEvent](https://hub.spigotmc.org/javadocs/spigot/org/bukkit/event/player/PlayerInteractEvent.html)：方块交互与物品使用是两个独立结果，整体取消会影响物品使用；原版预测为无操作时事件也可能自带取消状态。
- [Spigot PlayerBucketEvent](https://hub.spigotmc.org/javadocs/spigot/org/bukkit/event/player/PlayerBucketEvent.html)：`getBlock()` 是实际变动方块，`getBlockClicked()` 是点击方块，两者不总是相邻关系（含水方块尤其如此）。
- [Paper 1.21.11 BucketItem 补丁](https://github.com/PaperMC/Paper/blob/ver/1.21.11/paper-server/patches/sources/net/minecraft/world/item/BucketItem.java.patch)：Fill/Empty 取消分支同步 container inventory 后返回 FAIL/false，未在该分支显式发送液体方块更新。因此本插件补充操作结束后的真实方块同步，覆盖客户端预测残留。

以上解释代码中确认的失败路径；没有服务器日志和在线复现，不能证明所有第三方插件、网络延迟或服务器配置引起的桶失败都来自相同原因。

## 验证状态

按 AGENTS.md 约定，本次没有构建、打包，也没有执行会编译 Java 的测试脚本。进行源码差异、调用路径、事件优先级、API 文档和空白错误检查；以下服务端行为仍需在实际 1.21.11 环境验证。

## 实服回归场景

1. Party Split 的普通单局、最后一回合 Rounds/StickFight、Party FFA：最后死亡者立即失去套件/护甲/副手，进入与此前淘汰者一致的观战状态；胜者套件和结果标题正常。
2. 检查 `/inventory` 快照仍保存死亡前装备；可复活的 Bed/Lives 中间死亡和非最终回合不应被最终赛果清理提前淘汰。
3. 最后一人死亡后马上退出、掉线或进入其他对局；下一 tick 不应被拉回旧地图。
4. BuildUHC 连续放/收水和岩浆，移动、快速切槽、主手/允许副手分别测试。客户端方块与服务端状态一致，没有空桶/满桶错位。
5. 对门、栅栏门等禁止交互方块使用桶：门保持关闭，合法目标可放/收桶；非建造套件仍不能放/收桶。
6. 对台阶、楼梯等含水方块放/收水，结束比赛后检查地图正确恢复；bot 对局也测试含水方块。
7. 设限高 H，测试普通方块、水、岩浆、含水方块在 H 与 H+1 的放置：H 允许，H+1 拒绝并回滚客户端。也测试点 H 顶面的放水（真实目标 H+1）。
8. 倒计时放 TNT 也必须遵守 H/H+1 限高；液体从已追踪源流动时不能流到 H 以上。
9. 在观战、比赛结束、回合重开、未启用 Build 的套件中尝试放/收桶，不能修改世界；被其他插件取消的桶操作不得被本修复重新放行。
10. 同一 tick 快速放收同一源、生成黑曜石/圆石，检查胜负结束后的地图恢复及客户端同步，不出现残留液体或方块。
