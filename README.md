# ModernAlley

**Developed** By [Ddk1] & [Revere Group]

*Primary Contributors*: [Hamza], [Remi] , [Emmy] & [Ddk1]

(Actually the 1.8.8Alley is **No longer in development**.This is an Alley fork by Ddk1 and All new codes is unrelated to the original developer [Revere Group]. If you need to get in touch, please contact Ddk1.)

**ModernAlley** is a fully custom, feature-rich 1.21.11 Practice PvP core that Modernized from the 1.8.8 Alley practice plugin, built for performance, flexibility, and competitive gameplay. It's modular, customizable, and designed to support server admins with powerful tools for match management, player control, and visuals.**AND It has the ability to turn the legacy（1.8）combat mechanics back to 1.21.11**

> ModernAlley is currently in **active development** and is **not** considered a final product.


## Table of Contents

- [Installation](#installation)
- [Usage](#usage)
- [Guidelines](#guidelines)
- [Contributing](#contributing)
- [Other Platforms](#other-platforms)
- [Authors](#authors)


## Installation

1. Clone this repository to your local machine.
2. Open the project in your preferred IDE and build it to generate `Alley.jar`.
3. Place the compiled `Alley.jar` into your server’s `plugins` directory.
4. Start your server. After startup, configure your database settings in `database.yml`.
5. Restart the server and once fully loaded — you're ready to go!


## Usage

ModernAlley is built to be easily configurable. After installation, access the configuration files in the `plugins` folder to customize settings such as match parameters, visuals, and player permissions to fit your server’s specific needs.

### Functional blocks and SkyWars loot

The `UseFunctionalBlocks` Kit setting is disabled by default. Enable it in the Kit settings menu to allow players to open containers and use enchanting tables, anvils, crafting tables, doors and other functional blocks. It applies to matches and FFA; Raiding role restrictions still apply. SkyWars event Kits must enable this setting so players can open their resource chests.

In Kit Manager, open a Kit and choose **SkyWars Resource Kit**, then choose **Normal Chest** or **Premium Chest** before selecting a resource Kit. Normal chests (`CHEST`) use only the normal resource Kit; trapped chests (`TRAPPED_CHEST`) use only the premium resource Kit. Each resource Kit must contain at least seven non-air inventory items. The two sources are saved independently in `storage/kits.yml` as `skywars.resource-kit` and `skywars.premium-resource-kit`.

Existing configurations keep their old source for normal chests and copy it to the premium source once during migration. Select a richer Kit for premium chests afterwards. Clearing or changing one source does not change the other. The command `/skywars lootkit <skywarsKit> <resourceKit> [normal|premium]` also selects a source; omitting the chest type selects normal chests.

### Hosting events on a selected arena

Host Event now asks for an Arena after the Kit. Sumo first lists enabled Kits with the Sumo setting, then lists only arenas assigned to the selected Kit in Arena Manager. Brackets and LMS list the entire Arena Manager pool without filtering by assigned Kits. SkyWars lists only arenas marked with `/skywars arena set <arena>`. Disabled or incomplete arenas display the reason they cannot be selected; SkyWars arenas also need at least four configured spawns and a chest. Sumo arena assignments are checked again when hosting and before each match starts.

The event uses the selected arena for every round. Standalone arenas get a separate temporary copy for each match. Bracket duels on shared arenas run one at a time to keep players in separate fights.


## Guidelines

By using ModernAlley, you agree to the following terms:

- This project may not be used for commercial gain without explicit permission from Revere. Credit must be given to the original authors by including their names and a link to the official repository in any distributed version.
- Do not claim this project as your own, and do not remove existing copyright notices or license information.
- ModernAlley must remain free of charge and may not be used as a paid product.


## Contributing

We welcome contributions to improve Alley! If you would like to contribute, please follow these steps:

1. Fork the repository and create a new branch.
2. Implement your changes and thoroughly test them.
3. Commit your changes with a descriptive message.
4. Push your changes to your forked repository.
5. Open a pull request with a summary of the changes and why they should be merged.

## Other Platforms

None so far.

## Authors

ModernAlley is developed and maintained by **Ddk1 & Revere Group**. For inquiries or to reach the team:

- **Website**: [revere.no]
- **Email**: [support@revere.no] , [Telethafoo@gmail.com] , [2717813126@qq.com] (The last two are Ddk1.)
Thank you for using and supporting Alley!
