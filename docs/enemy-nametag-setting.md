# EnemyNametag

控制参战玩家是否能看到敌方头顶名字。默认 `true`，旧 kit 缺少该字段时自动补齐为 `true`；已保存的 `false` 会被保留。

可在 kit 设置菜单中切换，或使用：

```text
/kit setsetting <kit> EnemyNametag false
/kit setsetting <kit> EnemyNametag true
```

对应 `storage/kits.yml` 中的 `kits.<kit>.settings.EnemyNametag`。菜单、命令和 Enable/Disable All 会立即刷新使用此 kit 的当前对局。

- 关闭：隐藏敌方头顶名字，队友仍可见；单挑、团队、Party FFA、常驻 FFA 均适用。
- 自己、旁观者视角、大厅及其他对局不按此开关隐藏；Tab 名单不受此开关影响。
- HideAndSeek 既有“搜寻者看不到躲藏者名字”的规则继续有效，开启本开关不会取消模式本身的隐藏规则。
- 使用每位观察者独立的 scoreboard team 可见性。修正 nametag 缓存的可见性比较，保证在同颜色下也能正常隐藏/恢复。

按项目约定未构建、打包或运行 Java 测试。已补充现有 `LegacyNametagRegression` 中的可见性切换回归用例，待用户明确要求编译验证时执行。

实服应检查：旧配置默认开启、关闭并重启仍关闭；1v1 互相隐藏；2v2 队友可见/敌方隐藏；两类 FFA 对手隐藏；观战能看到参战者名字；退出回大厅恢复；同场即时关/开可以恢复；HideAndSeek 的既有隐藏规则不被开启选项覆盖。
