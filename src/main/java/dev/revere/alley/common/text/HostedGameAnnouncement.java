package dev.revere.alley.common.text;

import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.entity.Player;

import java.util.List;

/** Shared invitation card for hosted events and tournament broadcasts. */
public final class HostedGameAnnouncement {
    private final TextComponent[] lines;

    public HostedGameAnnouncement(String title, String kit, String host, int players, int maxPlayers,
                                  String status, List<String> joinedNames) {
        TextComponent playersLine = component("&6│ &fPlayers: &6" + players + "/" + maxPlayers);
        String names = joinedNames.isEmpty() ? "&7No one has joined yet." : "&e" + String.join(", ", joinedNames);
        playersLine.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new BaseComponent[]{
                component("&6&lJoined Players:\n" + names)
        }));
        this.lines = new TextComponent[]{
                component(title),
                component("&6│ &fKit: &6" + kit),
                component("&6│ &fHosted By: &6" + host),
                playersLine,
                component(status)
        };
    }

    public static TextComponent joinAction(boolean alreadyJoined, String gameName, String command) {
        TextComponent action = component(alreadyJoined ? " &a&lJOINED" : " &a&l(Click to Join)");
        String hover = alreadyJoined ? "&aYou have already joined this " + gameName + "."
                : "&aClick here to join the " + gameName + "!";
        action.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new BaseComponent[]{component(hover)}));
        if (!alreadyJoined) {
            action.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command));
        }
        return action;
    }

    public void sendTo(Player viewer, TextComponent action) {
        viewer.sendMessage("");
        for (TextComponent line : this.lines) {
            viewer.spigot().sendMessage(line);
        }
        viewer.spigot().sendMessage(action);
        viewer.sendMessage("");
    }

    private static TextComponent component(String text) {
        return new TextComponent(CC.translate(text));
    }
}
