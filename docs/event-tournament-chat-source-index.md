# Event / Tournament 聊天文字逐项源码索引

与 [格式对照](event-tournament-chat-formats.md) 配合阅读。按当前工作区源码抽取；不是服务器已加载配置或实际聊天日志。

范围：event/tournament 非 GUI 类及其共用招募卡片中的颜色文字，以及自然语言字符串。包含组件片段、hover、命令帮助、错误提示和结束原因；也保留命令描述等同文件的自然语言字符串，便于人工核对。动态变量、条件分支的最终拼接见对应源码。**片段数不能当成消息种数或格式种数。**
共 15 个文件、303 个文字片段位置。


## EventCommand

来源：[src/main/java/dev/revere/alley/feature/event/command/EventCommand.java](../src/main/java/dev/revere/alley/feature/event/command/EventCommand.java)

| 行号 | 原文片段（保留颜色码） |
|---|---|
| [20](../src/main/java/dev/revere/alley/feature/event/command/EventCommand.java#L20) | `View active server events.` |
| [24](../src/main/java/dev/revere/alley/feature/event/command/EventCommand.java#L24) | `&cThere are no active or queued events.` |
| [30](../src/main/java/dev/revere/alley/feature/event/command/EventCommand.java#L30) | `Lists active server events.` |
| [35](../src/main/java/dev/revere/alley/feature/event/command/EventCommand.java#L35) | `&6&lServer Events &7(` |
| [37](../src/main/java/dev/revere/alley/feature/event/command/EventCommand.java#L37) | ` &cNo events are active or queued.` |
| [40](../src/main/java/dev/revere/alley/feature/event/command/EventCommand.java#L40) | ` &6#` |
| [40](../src/main/java/dev/revere/alley/feature/event/command/EventCommand.java#L40) | ` &f` |
| [41](../src/main/java/dev/revere/alley/feature/event/command/EventCommand.java#L41) | ` &7- ` |
| [41](../src/main/java/dev/revere/alley/feature/event/command/EventCommand.java#L41) | ` &7(` |
| [48](../src/main/java/dev/revere/alley/feature/event/command/EventCommand.java#L48) | `Joins a server event.` |
| [53](../src/main/java/dev/revere/alley/feature/event/command/EventCommand.java#L53) | `&cUsage: /event join <id>` |
| [59](../src/main/java/dev/revere/alley/feature/event/command/EventCommand.java#L59) | `Leaves your current server event.` |
| [64](../src/main/java/dev/revere/alley/feature/event/command/EventCommand.java#L64) | `Force-starts an event.` |
| [69](../src/main/java/dev/revere/alley/feature/event/command/EventCommand.java#L69) | `&cThat event cannot be started.` |
| [75](../src/main/java/dev/revere/alley/feature/event/command/EventCommand.java#L75) | `Cancels an event.` |
| [81](../src/main/java/dev/revere/alley/feature/event/command/EventCommand.java#L81) | `&cUsage: /event cancel <id> [reason]` |
| [85](../src/main/java/dev/revere/alley/feature/event/command/EventCommand.java#L85) | `&cA running event cannot be cancelled while matches are active.` |
| [90](../src/main/java/dev/revere/alley/feature/event/command/EventCommand.java#L90) | `Cancelled by an administrator` |

## SkyWarsCommand

来源：[src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java)

| 行号 | 原文片段（保留颜色码） |
|---|---|
| [22](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L22) | `Shows SkyWars arena setup commands.` |
| [25](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L25) | `&b&lSkyWars Setup` |
| [26](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L26) | ` &b/skywars arena set <arena> &7- Mark a standalone arena as SkyWars.` |
| [27](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L27) | ` &b/skywars spawn add <arena> &7- Add a spawn at your location.` |
| [28](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L28) | ` &b/skywars spawn remove <arena> <number> &7- Remove a spawn.` |
| [29](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L29) | ` &b/skywars spawn list <arena> &7- List configured spawns.` |
| [30](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L30) | ` &b/skywars lootkit <skywarsKit> <resourceKit> &7- Set chest resource Kit.` |
| [31](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L31) | ` &7Use /arena addkit <arena> <skywarsKit> to link the arena and event Kit.` |
| [35](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L35) | `skywars arena set <arena>` |
| [35](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L35) | `Marks a standalone arena as a SkyWars arena.` |
| [46](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L46) | `&cThat arena must contain at least one chest before it can be used for SkyWars.` |
| [52](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L52) | `&aMarked &b` |
| [52](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L52) | ` &aas a dedicated SkyWars arena.` |
| [53](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L53) | `&7Add at least 4 spawns with &f/skywars spawn add ` |
| [57](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L57) | `skywars arena unset <arena>` |
| [57](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L57) | `Removes the SkyWars designation from an arena.` |
| [69](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L69) | `&eRemoved the SkyWars designation from &b` |
| [69](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L69) | `&e.` |
| [73](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L73) | `skywars spawn add <arena>` |
| [73](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L73) | `Adds a SkyWars spawn at your current location.` |
| [84](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L84) | `&cYou must stand inside the selected SkyWars arena.` |
| [90](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L90) | `&aAdded SkyWars spawn &b#` |
| [91](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L91) | ` &ato &b` |
| [91](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L91) | `&a.` |
| [95](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L95) | `skywars spawn remove <arena> <number>` |
| [95](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L95) | `Removes a SkyWars spawn.` |
| [109](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L109) | `&cThe spawn number must be a whole number.` |
| [113](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L113) | `&cThat SkyWars spawn does not exist.` |
| [119](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L119) | `&eRemoved SkyWars spawn &b#` |
| [119](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L119) | `&e.` |
| [123](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L123) | `skywars spawn clear <arena>` |
| [123](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L123) | `Clears all SkyWars spawns for an arena.` |
| [135](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L135) | `&eCleared all SkyWars spawns for &b` |
| [135](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L135) | `&e.` |
| [139](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L139) | `skywars spawn list <arena>` |
| [139](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L139) | `Lists SkyWars spawns for an arena.` |
| [150](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L150) | `&b&lSkyWars Spawns &7(` |
| [153](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L153) | ` &b#` |
| [153](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L153) | ` &7- &f` |
| [157](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L157) | `&cAt least 4 spawns are required before this arena can host SkyWars.` |
| [162](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L162) | `skywars lootkit <skywarsKit> <resourceKit>` |
| [162](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L162) | `Selects the source kit used for SkyWars chests.` |
| [174](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L174) | `&cBoth the SkyWars kit and resource kit must exist.` |
| [178](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L178) | `&cThe resource kit must contain at least 7 non-air inventory items.` |
| [184](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L184) | `&aSkyWars resource kit for &b` |
| [185](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L185) | ` &ais now &b` |
| [185](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L185) | `&a.` |
| [191](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L191) | `&cThat arena is not marked as a SkyWars arena. Use &f/skywars arena set ` |
| [192](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L192) | `&c first.` |
| [201](../src/main/java/dev/revere/alley/feature/event/command/SkyWarsCommand.java#L201) | `&cSkyWars requires a standalone arena with a schematic-backed map copy.` |

## EventServiceImpl

来源：[src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java)

| 行号 | 原文片段（保留颜色码） |
|---|---|
| [84](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L84) | `Server shutdown` |
| [98](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L98) | `&cYou must be in the lobby to host an event.` |
| [102](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L102) | `&cSumo events require a kit with the Sumo setting enabled.` |
| [109](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L109) | `&cSkyWars requires a selected resource kit with at least 7 non-air items.` |
| [113](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L113) | `&cSkyWars requires an enabled dedicated arena with this kit, ` |
| [114](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L114) | `at least one chest, and at least 4 spawns.` |
| [119](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L119) | `&cYou already have an active or queued event.` |
| [125](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L125) | `&cThe event queue is currently full.` |
| [133](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L133) | `&aQueued a &6` |
| [133](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L133) | ` &aevent with the &6` |
| [134](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L134) | ` &akit.` |
| [142](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L142) | `&cThat event is not accepting players.` |
| [148](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L148) | `&cYou cannot join an event right now.` |
| [152](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L152) | `&cYou have already joined this event.` |
| [156](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L156) | `&cThat event is full.` |
| [164](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L164) | `&6` |
| [164](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L164) | ` &fjoined the event. &7(&6` |
| [165](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L165) | `&7/&6` |
| [165](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L165) | `&7)` |
| [178](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L178) | `&cYou are not in an event.` |
| [195](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L195) | `&cYou left the event.` |
| [223](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L223) | `No winner` |
| [248](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L248) | `No winner` |
| [306](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L306) | `Host went offline` |
| [332](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L332) | `&6` |
| [332](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L332) | ` &fevent starts in &6` |
| [333](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L333) | `&fs. &7(/event join ` |
| [345](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L345) | `Not enough players` |
| [352](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L352) | `&6&l` |
| [352](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L352) | ` Event &fhas started with &6` |
| [353](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L353) | ` &fplayers!` |
| [369](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L369) | `No winner` |
| [381](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L381) | `&aYou received a bye for this round.` |
| [384](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L384) | `&6` |
| [384](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L384) | ` &fround &6` |
| [385](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L385) | ` &fis starting. &7(` |
| [385](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L385) | ` players left)` |
| [398](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L398) | `No compatible arena for ` |
| [428](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L428) | `No compatible arena for ` |
| [442](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L442) | `Failed to create event match` |
| [452](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L452) | `No dedicated SkyWars arena for ` |
| [457](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L457) | `The selected SkyWars arena has no chests` |
| [468](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L468) | `Not enough players` |
| [476](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L476) | `Failed to create SkyWars match` |
| [523](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L523) | `&6&l` |
| [523](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L523) | ` EVENT WINNER` |
| [524](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L524) | ` &f` |
| [524](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L524) | ` &7has won the event!` |
| [528](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L528) | `&cThe &f` |
| [528](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L528) | ` &cevent ended: &f` |
| [559](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L559) | `All players left` |
| [565](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L565) | `All players left` |
| [581](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L581) | `&6&lEvent &7(` |
| [583](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L583) | ` &7Starting...` |
| [586](../src/main/java/dev/revere/alley/feature/event/internal/EventServiceImpl.java#L586) | `/event join ` |

## SkyWarsMatch

来源：[src/main/java/dev/revere/alley/feature/event/skywars/SkyWarsMatch.java](../src/main/java/dev/revere/alley/feature/event/skywars/SkyWarsMatch.java)

| 行号 | 原文片段（保留颜色码） |
|---|---|
| [75](../src/main/java/dev/revere/alley/feature/event/skywars/SkyWarsMatch.java#L75) | `&7[&bSkyWars&7] &fThe battle begins with &b` |
| [76](../src/main/java/dev/revere/alley/feature/event/skywars/SkyWarsMatch.java#L76) | ` &fplayers.` |
| [95](../src/main/java/dev/revere/alley/feature/event/skywars/SkyWarsMatch.java#L95) | `SkyWars matches require a dedicated standalone arena.` |

## HostedGameAnnouncement

来源：[src/main/java/dev/revere/alley/common/text/HostedGameAnnouncement.java](../src/main/java/dev/revere/alley/common/text/HostedGameAnnouncement.java)

| 行号 | 原文片段（保留颜色码） |
|---|---|
| [17](../src/main/java/dev/revere/alley/common/text/HostedGameAnnouncement.java#L17) | `&6│ &fPlayers: &6` |
| [18](../src/main/java/dev/revere/alley/common/text/HostedGameAnnouncement.java#L18) | `&7No one has joined yet.` |
| [18](../src/main/java/dev/revere/alley/common/text/HostedGameAnnouncement.java#L18) | `&e` |
| [20](../src/main/java/dev/revere/alley/common/text/HostedGameAnnouncement.java#L20) | `&6&lJoined Players:\n` |
| [24](../src/main/java/dev/revere/alley/common/text/HostedGameAnnouncement.java#L24) | `&6│ &fKit: &6` |
| [25](../src/main/java/dev/revere/alley/common/text/HostedGameAnnouncement.java#L25) | `&6│ &fHosted By: &6` |
| [32](../src/main/java/dev/revere/alley/common/text/HostedGameAnnouncement.java#L32) | ` &a&lJOINED` |
| [32](../src/main/java/dev/revere/alley/common/text/HostedGameAnnouncement.java#L32) | ` &a&l(Click to Join)` |
| [33](../src/main/java/dev/revere/alley/common/text/HostedGameAnnouncement.java#L33) | `&aYou have already joined this ` |
| [34](../src/main/java/dev/revere/alley/common/text/HostedGameAnnouncement.java#L34) | `&aClick here to join the ` |

## TournamentBroadcasterImpl

来源：[src/main/java/dev/revere/alley/feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java](../src/main/java/dev/revere/alley/feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java)

| 行号 | 原文片段（保留颜色码） |
|---|---|
| [48](../src/main/java/dev/revere/alley/feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java#L48) | `&6&lTournament &7(` |
| [51](../src/main/java/dev/revere/alley/feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java#L51) | ` &6│ &f` |
| [53](../src/main/java/dev/revere/alley/feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java#L53) | ` &7(&6` |
| [55](../src/main/java/dev/revere/alley/feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java#L55) | `&7)` |
| [57](../src/main/java/dev/revere/alley/feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java#L57) | `&6&l✫1` |
| [57](../src/main/java/dev/revere/alley/feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java#L57) | `&7&l✫2` |
| [57](../src/main/java/dev/revere/alley/feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java#L57) | `&c&l✫3` |
| [85](../src/main/java/dev/revere/alley/feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java#L85) | `&6` |
| [87](../src/main/java/dev/revere/alley/feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java#L87) | ` &fhosted a &6` |
| [91](../src/main/java/dev/revere/alley/feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java#L91) | ` &ftournament! &7(/tournament join ` |
| [106](../src/main/java/dev/revere/alley/feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java#L106) | `has joined` |
| [106](../src/main/java/dev/revere/alley/feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java#L106) | `have joined` |
| [118](../src/main/java/dev/revere/alley/feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java#L118) | `&aThe tournament is now full and will begin shortly!` |
| [130](../src/main/java/dev/revere/alley/feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java#L130) | `&6Round ` |
| [130](../src/main/java/dev/revere/alley/feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java#L130) | ` &fhas started!` |
| [159](../src/main/java/dev/revere/alley/feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java#L159) | `&c%s &f%s eliminated by %s&f. (&6%d&f/&6%d&f)` |
| [164](../src/main/java/dev/revere/alley/feature/tournament/broadcast/internal/TournamentBroadcasterImpl.java#L164) | `&c%s &f%s eliminated. (&6%d&f/&6%d&f)` |

## TournamentCommand

来源：[src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java)

| 行号 | 原文片段（保留颜色码） |
|---|---|
| [43](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L43) | ` &6│ &6/tournament list &7&#124; View all active tournaments.` |
| [44](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L44) | ` &6│ &6/tournament join [id] &7&#124; Join an available tournament.` |
| [45](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L45) | ` &6│ &6/tournament leave &7&#124; Leave your current tournament.` |
| [46](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L46) | ` &6│ &6/tournament info &7&#124; View info about your tournament.` |
| [49](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L49) | ` &6│ &6/tournament start [id] &7&#124; &c(Admin) &7Force start a tournament.` |
| [50](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L50) | ` &6│ &6/tournament host <kit> <size> <max> &7&#124; &c(Admin) &7Host a tournament.` |
| [51](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L51) | ` &6│ &6/tournament cancel [id] <reason> &7&#124; &c(Admin) &7Cancel a tournament.` |
| [52](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L52) | ` &6│ &6/tournament disband [id] <reason> &7&#124; &c(Admin) &7Alias for cancel.` |
| [69](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L69) | `Base tournament command.` |
| [79](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L79) | `&cInvalid page number. Please use '/tournament list' to see tournaments.` |
| [85](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L85) | `&cNo more pages available.` |
| [90](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L90) | `&6&lTournament Commands &8(&7Page &f` |
| [90](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L90) | `&7/&f` |
| [90](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L90) | `&8)` |
| [101](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L101) | `Lists all active tournaments.` |
| [109](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L109) | `     &6&lActive Tournaments &f(` |
| [112](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L112) | `      &7│ &cNo active tournaments.` |
| [125](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L125) | `&6&lTournament Info &7[` |
| [126](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L126) | ` &6│ &fHost: &6` |
| [127](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L127) | ` &6│ &fType: &6` |
| [128](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L128) | ` &6│ &fKit: &6` |
| [131](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L131) | ` &6│ &fPlayers: &6` |
| [133](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L133) | ` &6│ &fRound: &6` |
| [134](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L134) | ` &6│ &fTeams Left: &6` |
| [136](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L136) | ` &6│ &fID: &7#` |
| [146](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L146) | `/tournament join ` |
| [147](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L147) | `Click to join tournament #` |
| [152](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L152) | `/tournament cancel ` |
| [153](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L153) | `Click to cancel tournament #` |
| [162](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L162) | `Shows info about your current tournament.` |
| [182](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L182) | `&6&lTournament` |
| [186](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L186) | ` &6│ &fMatches &7(&6` |
| [186](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L186) | `&7):` |
| [193](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L193) | `   &6` |
| [193](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L193) | ` &fvs. &6` |
| [198](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L198) | ` &6│ &fPlayers: &6` |
| [198](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L198) | `&7/&6` |
| [199](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L199) | ` &6│ &fHost: &6` |
| [200](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L200) | ` &6│ &fMode: &6` |
| [201](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L201) | ` &6│ &fRound: &6` |
| [214](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L214) | `&cThere are no tournaments waiting to be started.` |
| [222](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L222) | `&cThat tournament is not in a startable state.` |
| [230](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L230) | `&cNot enough teams to force-start. &7(Need at least &f` |
| [231](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L231) | `&7 teams, currently &f` |
| [231](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L231) | `&7)` |
| [235](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L235) | `&aAttempting to force-start the ` |
| [248](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L248) | `&cThere are no active tournaments to disband.` |
| [255](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L255) | `Tournament disbanded by an administrator.` |
| [256](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L256) | `&cDisbanding the ` |
| [258](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L258) | `&c&lTournament Disbanded &7(&f#` |
| [258](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L258) | `&7)` |
| [259](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L259) | ` &6│ &fHost: &6` |
| [260](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L260) | ` &6│ &fReason: &c` |
| [275](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L275) | `&cThere are no active tournaments to cancel.` |
| [282](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L282) | `No reason provided.` |
| [283](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L283) | `&cAttempting to cancel the ` |
| [299](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L299) | `&cNo tournaments are available to join.` |
| [319](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L319) | `&cUsage: /tournament host <kit> <teamSize> <maxTeams>` |
| [325](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L325) | `&cKit '` |
| [325](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L325) | `' not found.` |
| [334](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L334) | `&cTeam size and max teams must be valid numbers.` |
| [350](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L350) | `Waiting for players...` |
| [354](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L354) | `Waiting for next round...` |
| [389](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L389) | `&cNo active tournament with ID #` |
| [389](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L389) | ` was found.` |
| [393](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L393) | `&cUsage: /tournament info <id>` |
| [408](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L408) | `&cPlease specify a tournament: &f/tournament info <id>` |
| [439](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L439) | `&cNo tournament with ID #` |
| [439](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L439) | ` was found.` |
| [444](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L444) | `&cInvalid tournament ID. Please use the numeric ID shown in /tournament list.` |
| [449](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L449) | `&cMultiple tournaments are active. Please specify an ID. Use /tournament list.` |
| [453](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L453) | `&cThere are no relevant tournaments.` |
| [483](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L483) | `&cMultiple tournaments are available. Use &f/tournament join <id> &cor ` |
| [484](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L484) | `&f/tournament join host <name>&c.` |
| [491](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L491) | `&cUsage: /tournament join host <hostName>` |
| [500](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L500) | `&cNo waiting tournaments hosted by &f` |
| [500](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L500) | `&c.` |
| [506](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L506) | `&cMultiple tournaments found for host &f` |
| [507](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L507) | `&c. Please use the ID with &f/tournament join <id>&c.` |
| [520](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L520) | `&cNo tournament with ID #` |
| [520](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L520) | ` was found.` |
| [531](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L531) | `&cNo waiting tournaments found for &f` |
| [532](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L532) | `&c. Use &f/tournament join <id> &cor ` |
| [533](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L533) | `&f/tournament join host <name>&c.` |
| [539](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L539) | `&cMultiple tournaments found for host &f` |
| [540](../src/main/java/dev/revere/alley/feature/tournament/command/TournamentCommand.java#L540) | `&c. Please use the ID with &f/tournament join <id>&c.` |

## StandardExecutionStrategy

来源：[src/main/java/dev/revere/alley/feature/tournament/execution/internal/StandardExecutionStrategy.java](../src/main/java/dev/revere/alley/feature/tournament/execution/internal/StandardExecutionStrategy.java)

| 行号 | 原文片段（保留颜色码） |
|---|---|
| [68](../src/main/java/dev/revere/alley/feature/tournament/execution/internal/StandardExecutionStrategy.java#L68) | `Already ended` |
| [170](../src/main/java/dev/revere/alley/feature/tournament/execution/internal/StandardExecutionStrategy.java#L170) | `&e` |
| [171](../src/main/java/dev/revere/alley/feature/tournament/execution/internal/StandardExecutionStrategy.java#L171) | `&eA team` |
| [173](../src/main/java/dev/revere/alley/feature/tournament/execution/internal/StandardExecutionStrategy.java#L173) | `have left` |
| [173](../src/main/java/dev/revere/alley/feature/tournament/execution/internal/StandardExecutionStrategy.java#L173) | `has left` |
| [174](../src/main/java/dev/revere/alley/feature/tournament/execution/internal/StandardExecutionStrategy.java#L174) | `&e` |
| [174](../src/main/java/dev/revere/alley/feature/tournament/execution/internal/StandardExecutionStrategy.java#L174) | ` &f` |
| [255](../src/main/java/dev/revere/alley/feature/tournament/execution/internal/StandardExecutionStrategy.java#L255) | `&cThe tournament has been cancelled! &7(` |
| [263](../src/main/java/dev/revere/alley/feature/tournament/execution/internal/StandardExecutionStrategy.java#L263) | `Tournament cancelled` |
| [290](../src/main/java/dev/revere/alley/feature/tournament/execution/internal/StandardExecutionStrategy.java#L290) | `Tournament starting` |
| [317](../src/main/java/dev/revere/alley/feature/tournament/execution/internal/StandardExecutionStrategy.java#L317) | `Tournament begun` |
| [320](../src/main/java/dev/revere/alley/feature/tournament/execution/internal/StandardExecutionStrategy.java#L320) | `Failed to create matches` |
| [353](../src/main/java/dev/revere/alley/feature/tournament/execution/internal/StandardExecutionStrategy.java#L353) | `Round completed` |
| [374](../src/main/java/dev/revere/alley/feature/tournament/execution/internal/StandardExecutionStrategy.java#L374) | `Next round started` |
| [377](../src/main/java/dev/revere/alley/feature/tournament/execution/internal/StandardExecutionStrategy.java#L377) | `Failed to create round matches` |
| [424](../src/main/java/dev/revere/alley/feature/tournament/execution/internal/StandardExecutionStrategy.java#L424) | `Tournament ended` |

## TournamentMessageBuilder

来源：[src/main/java/dev/revere/alley/feature/tournament/internal/helpers/TournamentMessageBuilder.java](../src/main/java/dev/revere/alley/feature/tournament/internal/helpers/TournamentMessageBuilder.java)

| 行号 | 原文片段（保留颜色码） |
|---|---|
| [42](../src/main/java/dev/revere/alley/feature/tournament/internal/helpers/TournamentMessageBuilder.java#L42) | `&e` |
| [42](../src/main/java/dev/revere/alley/feature/tournament/internal/helpers/TournamentMessageBuilder.java#L42) | ` &f` |
| [88](../src/main/java/dev/revere/alley/feature/tournament/internal/helpers/TournamentMessageBuilder.java#L88) | `&7` |
| [112](../src/main/java/dev/revere/alley/feature/tournament/internal/helpers/TournamentMessageBuilder.java#L112) | `An unknown team` |
| [116](../src/main/java/dev/revere/alley/feature/tournament/internal/helpers/TournamentMessageBuilder.java#L116) | ` &fand ` |
| [120](../src/main/java/dev/revere/alley/feature/tournament/internal/helpers/TournamentMessageBuilder.java#L120) | `&f, ` |
| [121](../src/main/java/dev/revere/alley/feature/tournament/internal/helpers/TournamentMessageBuilder.java#L121) | ` &fand ` |
| [138](../src/main/java/dev/revere/alley/feature/tournament/internal/helpers/TournamentMessageBuilder.java#L138) | `&fAn unknown team` |
| [142](../src/main/java/dev/revere/alley/feature/tournament/internal/helpers/TournamentMessageBuilder.java#L142) | ` &fand ` |
| [144](../src/main/java/dev/revere/alley/feature/tournament/internal/helpers/TournamentMessageBuilder.java#L144) | `&f, ` |
| [145](../src/main/java/dev/revere/alley/feature/tournament/internal/helpers/TournamentMessageBuilder.java#L145) | ` &fand ` |

## MatchOrchestratorImpl

来源：[src/main/java/dev/revere/alley/feature/tournament/match/internal/MatchOrchestratorImpl.java](../src/main/java/dev/revere/alley/feature/tournament/match/internal/MatchOrchestratorImpl.java)

| 行号 | 原文片段（保留颜色码） |
|---|---|
| [75](../src/main/java/dev/revere/alley/feature/tournament/match/internal/MatchOrchestratorImpl.java#L75) | `&c&lYou are being skipped this round.` |
| [76](../src/main/java/dev/revere/alley/feature/tournament/match/internal/MatchOrchestratorImpl.java#L76) | `&c&lWe couldn't find a match for you.` |
| [87](../src/main/java/dev/revere/alley/feature/tournament/match/internal/MatchOrchestratorImpl.java#L87) | `No available arenas for kit: ` |
| [111](../src/main/java/dev/revere/alley/feature/tournament/match/internal/MatchOrchestratorImpl.java#L111) | `Could not determine match participants` |
| [224](../src/main/java/dev/revere/alley/feature/tournament/match/internal/MatchOrchestratorImpl.java#L224) | ` &aView Status: ` |
| [225](../src/main/java/dev/revere/alley/feature/tournament/match/internal/MatchOrchestratorImpl.java#L225) | `&7&o(Click Here)` |
| [226](../src/main/java/dev/revere/alley/feature/tournament/match/internal/MatchOrchestratorImpl.java#L226) | `/tournament info` |
| [228](../src/main/java/dev/revere/alley/feature/tournament/match/internal/MatchOrchestratorImpl.java#L228) | `&eClick to view tournament status.` |
| [234](../src/main/java/dev/revere/alley/feature/tournament/match/internal/MatchOrchestratorImpl.java#L234) | `&a&lYOU'VE WON THE ROUND` |
| [251](../src/main/java/dev/revere/alley/feature/tournament/match/internal/MatchOrchestratorImpl.java#L251) | ` &cView Status: ` |
| [252](../src/main/java/dev/revere/alley/feature/tournament/match/internal/MatchOrchestratorImpl.java#L252) | `&7&o(Click Here)` |
| [253](../src/main/java/dev/revere/alley/feature/tournament/match/internal/MatchOrchestratorImpl.java#L253) | `/tournament info` |
| [255](../src/main/java/dev/revere/alley/feature/tournament/match/internal/MatchOrchestratorImpl.java#L255) | `&eClick to view tournament status.` |
| [260](../src/main/java/dev/revere/alley/feature/tournament/match/internal/MatchOrchestratorImpl.java#L260) | `&c&lYOU'VE BEEN ELIMINATED` |
| [262](../src/main/java/dev/revere/alley/feature/tournament/match/internal/MatchOrchestratorImpl.java#L262) | `&7You placed #` |

## TournamentBroadcastTask

来源：[src/main/java/dev/revere/alley/feature/tournament/task/TournamentBroadcastTask.java](../src/main/java/dev/revere/alley/feature/tournament/task/TournamentBroadcastTask.java)

| 行号 | 原文片段（保留颜色码） |
|---|---|
| [77](../src/main/java/dev/revere/alley/feature/tournament/task/TournamentBroadcastTask.java#L77) | ` &7Starting...` |
| [80](../src/main/java/dev/revere/alley/feature/tournament/task/TournamentBroadcastTask.java#L80) | ` &7In Progress...` |
| [83](../src/main/java/dev/revere/alley/feature/tournament/task/TournamentBroadcastTask.java#L83) | ` &7Waiting for next round...` |
| [86](../src/main/java/dev/revere/alley/feature/tournament/task/TournamentBroadcastTask.java#L86) | ` &7Waiting for players...` |
| [94](../src/main/java/dev/revere/alley/feature/tournament/task/TournamentBroadcastTask.java#L94) | `&6&lTournament &7(` |
| [105](../src/main/java/dev/revere/alley/feature/tournament/task/TournamentBroadcastTask.java#L105) | `/tournament join ` |
| [107](../src/main/java/dev/revere/alley/feature/tournament/task/TournamentBroadcastTask.java#L107) | ` &a&l(Click to View)` |
| [109](../src/main/java/dev/revere/alley/feature/tournament/task/TournamentBroadcastTask.java#L109) | `&aClick to view the tournament status` |
| [112](../src/main/java/dev/revere/alley/feature/tournament/task/TournamentBroadcastTask.java#L112) | `/tournament info ` |

## TournamentRoundStartTask

来源：[src/main/java/dev/revere/alley/feature/tournament/task/TournamentRoundStartTask.java](../src/main/java/dev/revere/alley/feature/tournament/task/TournamentRoundStartTask.java)

| 行号 | 原文片段（保留颜色码） |
|---|---|
| [44](../src/main/java/dev/revere/alley/feature/tournament/task/TournamentRoundStartTask.java#L44) | `&6Round ` |
| [44](../src/main/java/dev/revere/alley/feature/tournament/task/TournamentRoundStartTask.java#L44) | ` &fstarts in &6` |
| [44](../src/main/java/dev/revere/alley/feature/tournament/task/TournamentRoundStartTask.java#L44) | `&f.` |

## TournamentStartTask

来源：[src/main/java/dev/revere/alley/feature/tournament/task/TournamentStartTask.java](../src/main/java/dev/revere/alley/feature/tournament/task/TournamentStartTask.java)

| 行号 | 原文片段（保留颜色码） |
|---|---|
| [43](../src/main/java/dev/revere/alley/feature/tournament/task/TournamentStartTask.java#L43) | `&6Round 1 &fstarts in &6` |
| [43](../src/main/java/dev/revere/alley/feature/tournament/task/TournamentStartTask.java#L43) | `&f.` |

## ParticipantValidatorImpl

来源：[src/main/java/dev/revere/alley/feature/tournament/validation/internal/ParticipantValidatorImpl.java](../src/main/java/dev/revere/alley/feature/tournament/validation/internal/ParticipantValidatorImpl.java)

| 行号 | 原文片段（保留颜色码） |
|---|---|
| [31](../src/main/java/dev/revere/alley/feature/tournament/validation/internal/ParticipantValidatorImpl.java#L31) | `&cThis tournament is no longer accepting players.` |
| [37](../src/main/java/dev/revere/alley/feature/tournament/validation/internal/ParticipantValidatorImpl.java#L37) | `&cYou are already in a tournament.` |
| [43](../src/main/java/dev/revere/alley/feature/tournament/validation/internal/ParticipantValidatorImpl.java#L43) | `&cOnly the party leader can join tournaments.` |
| [59](../src/main/java/dev/revere/alley/feature/tournament/validation/internal/ParticipantValidatorImpl.java#L59) | `&cThere is not enough space in this tournament for your party.` |

## TournamentValidationServiceImpl

来源：[src/main/java/dev/revere/alley/feature/tournament/validation/internal/TournamentValidationServiceImpl.java](../src/main/java/dev/revere/alley/feature/tournament/validation/internal/TournamentValidationServiceImpl.java)

| 行号 | 原文片段（保留颜色码） |
|---|---|
| [36](../src/main/java/dev/revere/alley/feature/tournament/validation/internal/TournamentValidationServiceImpl.java#L36) | `&cYou cannot host a tournament while participating in one.` |
| [40](../src/main/java/dev/revere/alley/feature/tournament/validation/internal/TournamentValidationServiceImpl.java#L40) | `&cA tournament is already active.` |
| [48](../src/main/java/dev/revere/alley/feature/tournament/validation/internal/TournamentValidationServiceImpl.java#L48) | `&cA tournament was hosted recently. Try again in &f` |
| [50](../src/main/java/dev/revere/alley/feature/tournament/validation/internal/TournamentValidationServiceImpl.java#L50) | `&c.` |
