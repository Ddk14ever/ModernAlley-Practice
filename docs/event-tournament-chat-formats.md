# Event / Tournament 聊天提示现状

本清单针对左下角聊天栏。保留英文和 `&` 颜色码；`{...}` 表示运行时变量。

**已按选择将 A1（Event 招募卡片）与 A3（Tournament 周期广播）统一为 Tournament 的竖线卡片格式。** 两者共用 `common/text/HostedGameAnnouncement.java`，统一颜色、字段顺序、人数悬浮列表、状态和加入按钮。A2 单行公告独立保留。

生命周期通知、赛果、命令输出也不一致，下文逐项列出。源码中的颜色文字、悬浮文字及命令反馈另见 [逐项索引](event-tournament-chat-source-index.md)。这些大多硬编码在 Java 中，不是改一处 messages.yml 就能统一。

## A. 招募公告：A1 与 A3 已统一

### A1：Event 招募卡片（已采用 A3 格式）

```text
<空行>
&6&lEvent &7({eventName})
&6│ &fKit: &6{kit}
&6│ &fHosted By: &6{host}
&6│ &fPlayers: &6{current}/{max}
 &7Starting...
 &a&l(Click to Join)
<空行>
```

来源：`feature/event/internal/EventServiceImpl.java` → `broadcastEventInvitation`，使用共用卡片。向全服广播，点击执行 `/event join {id}`；已加入者显示 ` &a&lJOINED`。人数行悬浮在线参与者名单。启动该 event 的等待阶段时发送一次，没有周期重发该卡片。

### A2：Tournament 举办时的单行公告

```text
&6{host} &fhosted a &6{type} {kit} &ftournament! &7(/tournament join {id})
```

来源：`feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java` → `handleTournamentHosted`。向全服广播；这里只显示命令，没有点击事件。

### A3：Tournament 周期广播的竖线卡片

```text
<空行>
&6&lTournament &7({type})
&6│ &fKit: &6{kit}
&6│ &fHosted By: &6{host}
&6│ &fPlayers: &6{current}/{max}
 &7Waiting for players...
 &a&l(Click to Join)
<空行>
```

来源：`feature/tournament/task/TournamentBroadcastTask.java`，使用共用卡片。向全服发送，人数行悬浮玩家名单。已加入者最后一行是 ` &a&lJOINED`，不会再提供加入动作。

状态行分别为 `Waiting for players...`、`Starting...`、`In Progress...`、`Waiting for next round...`。比赛开始后，最后一行改为 ` &a&l(Click to View)`，点击 `/tournament info {id}`；比赛中/局间广播限制为至少间隔 30 秒。A2 与 A3 同时存在，因此同一场 tournament 会出现两套招募样式。

## B. 普通生命周期通知

| 编号 | 场景 / 接收者 | 当前文字模板 |
|---|---|---|
| B1 | Event 排队成功 / 主办者 | `&aQueued a &6{eventName} &aevent with the &6{kit} &akit.` |
| B2 | Event 加入 / 活动在线成员 | `&6{player} &fjoined the event. &7(&6{current}&7/&6{max}&7)` |
| B3 | Event 退出 / 退出者 | `&cYou left the event.` |
| B4 | Event 开始倒计时 / 全服 | `&6{eventName} &fevent starts in &6{seconds}&fs. &7(/event join {id})` |
| B5 | Event 开始 / 全服 | `&6&l{eventName} Event &fhas started with &6{players} &fplayers!` |
| B6 | Event 新一轮 / 全服 | `&6{eventName} &fround &6{round} &fis starting. &7({remaining} players left)` |
| B7 | Event 轮空 / 对应玩家 | `&aYou received a bye for this round.` |
| B8 | Tournament 加入 / 等待池 | `&e{profileColoredNames} &fhas joined!` 或 `have joined!` |
| B9 | Tournament 离开 / 等待池 | `&e{profileColoredNames} &fhas left!` 或 `have left!` |
| B10 | Tournament 满员 / 等待池 | `&aThe tournament is now full and will begin shortly!` |
| B11 | Tournament 首轮 / 下一轮倒计时 / 赛事成员 | `&6Round {round} &fstarts in &6{seconds}&f.` |
| B12 | Tournament 回合开始 / 参赛队伍 | `&6Round {round} &fhas started!` |
| B13 | Tournament 淘汰 / 赛事成员 | `&c{loserNames} &f{was/were} eliminated by {winnerNames}&f. (&6{remaining}&f/&6{initial}&f)` |
| B14 | Tournament 无胜者淘汰 / 赛事成员 | `&c{loserNames} &f{was/were} eliminated. (&6{remaining}&f/&6{initial}&f)` |

Event 文字来源为 `EventServiceImpl`。Tournament 文字来源为 `TournamentBroadcasterImpl`、`TournamentMessageBuilder`、`StandardExecutionStrategy`、`TournamentStartTask` 和 `TournamentRoundStartTask`。玩家名可能自带 profile 颜色，并非全部强制金色。

## C. 赛果 / 终止提示

### C1：Event 冠军卡片（全服）

```text
<空行>
&6&l{eventName} EVENT WINNER
 &f{winner} &7has won the event!
<空行>
```

### C2：Event 结束原因（全服，单行）

```text
&cThe &f{eventName} &cevent ended: &f{reason}
```

包括人数不足、没有兼容地图、所有玩家离开、管理员取消等；原因文本和队列/模式校验文本也在逐项索引中。

### C3：Tournament 前三名卡片（全服）

```text
<空行>
&6&lTournament &7({type})
 &6│ &f{kit} &7(&6{initialPlayers}&7)
   &6&l✫1 {firstTeamProfileColoredNames}
   &7&l✫2 {secondTeamProfileColoredNames}
   &c&l✫3 {thirdTeamProfileColoredNames}
<空行>
```

来源：`TournamentBroadcasterImpl.broadcastResults`。只显示实际存在的前 3 名；没有个人 Event 的 `EVENT WINNER` 标题。

### C4：Tournament 单轮晋级（仅胜者）

```text
&a&lYOU'VE WON THE ROUND
 &aView Status: &7&o(Click Here)
<空行>
```

### C5：Tournament 被淘汰（仅败者）

```text
&c&lYOU'VE BEEN ELIMINATED
 &cView Status: &7&o(Click Here)
&7You placed #{teamsInRound}!
<空行>
```

C4/C5 来源：`MatchOrchestratorImpl`。点击执行 `/tournament info`，悬浮 `&eClick to view tournament status.`。这里目前不带 id，与 A3 的 `/tournament info {id}` 不同。

### C6：Tournament 找不到配对（仅轮空者）

```text
<空行>
&c&lYou are being skipped this round.
&c&lWe couldn't find a match for you.
<空行>
```

来源：`MatchOrchestratorImpl`。与 B7 的绿色单行轮空提示不同。

### C7：Tournament 取消（赛事成员）

```text
&cThe tournament has been cancelled! &7({reason})
```

来源：`StandardExecutionStrategy.handleCancellation`。

### C8：Tournament disband 额外广播（全服）

```text
&c&lTournament Disbanded &7(&f#{id}&7)
 &6│ &fHost: &6{host}
 &6│ &fReason: &c{reason}
<空行>
```

来源：`TournamentCommand.disband`。此实现随后进入取消流程并发送 C7。源码还把 `tournament.cancel` 同时声明为 disband 别名和独立命令，实际命令路由取决于注册顺序；这里分别列出两条实现的输出。

## D. 主动命令输出与校验提示

这些也会出现在左下角，但不会自动向全服反复发送。

| 场景 | 当前样式 / 来源 |
|---|---|
| `/event list` | `&6&lServer Events &7({count})` + ` &6#{id} &f{name} &7- {state} &7({current}/{max})`；`EventCommand` |
| `/tournament` 帮助 | `&6&lTournament Commands` 带分页；每条 ` &6│ &6/command &7\| description`；`TournamentCommand` |
| `/tournament list` | 标题有 **5 个前导空格**，条目有 **6 个前导空格** + `│`，附 `[Join]` / `[X]` 点击动作和赛事信息 hover；`TournamentCommand` |
| `/tournament info` | `&6&lTournament` + 竖线字段 `Matches`、`Players`、`Host`、`Mode`、`Round`；对阵行 `   &6{left} &fvs. &6{right}`；`TournamentCommand` |
| `/skywars` 地图管理 | 使用蓝色 `&b&lSkyWars Setup` 标题和 `&b` 命令行，区别于其他金色活动提示；`SkyWarsCommand`（也在 event 包中） |
| 校验失败 | 通常 `&c` 红色单行，无统一前缀；`EventCommand`、`EventServiceImpl`、`TournamentCommand`、`ParticipantValidatorImpl`、`TournamentValidationServiceImpl` |
| 管理员操作反馈 | 强制开始为绿/红色单行；取消和解散为红色单行，然后再触发 C7/C8；`TournamentCommand` |

所有颜色文字及源位置见逐项索引，包括参数用法、找不到 id/主办者、重复加入、容量不足、主办冷却、套件不兼容等。

## E. 活动内比赛共用的聊天消息

Event/Tournament 的实战仍使用 Match 系统，因此还能收到普通比赛的对阵、倒计时、死亡、击杀、结果、观战、奖励提示。它们不是另一个 event/tournament 广播实现，统一格式时也要决定是否覆盖。

- 常规 Match 结果：`MatchUtility.sendMatchResult`，读取 `game-messages.yml` 的 `match.ended.match-result.regular`。
- 团队 Match 结果：`MatchUtility.sendConjoinedMatchResult`，硬编码 `Winner Team`、`Loser Team` 和可点击的玩家列表。
- 淘汰赛 FFA Match 结果：`FFAMatch.broadcastFFAMatchOutcome`，读取 global messages 的 `match.ended.match-result.ffa`；未配置时使用 Java fallback。
- 其他 Match 提示：`Match`、`DefaultMatch`、`RoundsMatch` 及 `game-messages.yml` / cosmetic 消息包。

本次统一范围为 A1 与 A3 两种卡片。其他通知、赛果和主动命令输出继续作为现状清单列出。
