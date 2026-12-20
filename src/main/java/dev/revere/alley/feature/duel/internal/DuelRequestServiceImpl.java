package dev.revere.alley.feature.duel.internal;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.bootstrap.annotation.Service;
import dev.revere.alley.common.text.CC;
import dev.revere.alley.common.text.ClickableUtil;
import dev.revere.alley.core.locale.LocaleService;
import dev.revere.alley.core.locale.internal.impl.message.GameMessagesLocaleImpl;
import dev.revere.alley.core.locale.internal.impl.message.GlobalMessagesLocaleImpl;
import dev.revere.alley.core.profile.Profile;
import dev.revere.alley.core.profile.ProfileService;
import dev.revere.alley.core.profile.enums.ProfileState;
import dev.revere.alley.feature.arena.Arena;
import dev.revere.alley.feature.arena.ArenaService;
import dev.revere.alley.feature.arena.internal.types.StandAloneArena;
import dev.revere.alley.feature.duel.DuelRequest;
import dev.revere.alley.feature.duel.DuelRequestService;
import dev.revere.alley.feature.duel.DuelRematchService;
import dev.revere.alley.feature.kit.Kit;
import dev.revere.alley.feature.match.MatchService;
import dev.revere.alley.feature.match.Match;
import dev.revere.alley.feature.match.model.GameParticipant;
import dev.revere.alley.feature.match.model.TeamGameParticipant;
import dev.revere.alley.feature.match.model.internal.MatchGamePlayer;
import dev.revere.alley.feature.party.Party;
import dev.revere.alley.feature.server.ServerService;
import lombok.Getter;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * @author Emmy
 * @project Alley
 * @date 17/10/2024 - 20:02
 */
@Getter
@Service(provides = DuelRequestService.class, priority = 260)
public class DuelRequestServiceImpl implements DuelRequestService {

    //TODO: Implement two separate request implementations to handle party duels and 1v1 duels. This will make the code cleaner and easier to manage.
    //TODO: 实现两个单独的请求实现来处理团队决斗和1v1决斗。这将使代码更清晰、更易于管理。
    // (One base class, two subclasses; DuelRequest and PartyDuelRequest - an idea for later)
    // （一个基类，两个子类：DuelRequest和PartyDuelRequest——后续的一个想法）

    private final ProfileService profileService;
    private final ArenaService arenaService;
    private final MatchService matchService;
    private final ServerService serverService;
    private final LocaleService localeService;

    private final List<DuelRequest> duelRequests = new ArrayList<>();

    /**
     * DI Constructor for the DuelRequestServiceImpl class.
     * DuelRequestServiceImpl类的依赖注入构造函数。
     *
     * @param profileService the profile service
     *                       玩家资料服务
     * @param arenaService   the arena service
     *                       竞技场服务
     * @param matchService   the match service
     *                       比赛服务
     * @param serverService  the server service
     *                       服务器服务
     * @param localeService  the locale service
     *                       语言/国际化服务
     */
    public DuelRequestServiceImpl(ProfileService profileService, ArenaService arenaService, MatchService matchService, ServerService serverService, LocaleService localeService) {
        this.profileService = profileService;
        this.arenaService = arenaService;
        this.matchService = matchService;
        this.serverService = serverService;
        this.localeService = localeService;
    }

    @Override
    public void createAndSendRequest(Player sender, Player initialTarget, Kit kit, @Nullable Arena arena) {
        createAndSendRequest(sender, initialTarget, kit, arena, null);
    }

    @Override
    public void createAndSendRematchRequest(Player sender, Player target, Kit kit, UUID rematchToken) {
        if (rematchToken == null) return;
        createAndSendRequest(sender, target, kit, null, rematchToken);
    }

    private void createAndSendRequest(Player sender, Player initialTarget, Kit kit, @Nullable Arena arena, UUID rematchToken) {
        if (sender == null || initialTarget == null || !sender.isOnline() || !initialTarget.isOnline()) return;
        Profile senderProfile = this.profileService.getProfile(sender.getUniqueId());
        Profile initialTargetProfile = this.profileService.getProfile(initialTarget.getUniqueId());
        if (senderProfile == null || initialTargetProfile == null) return;
        if (kit == null || !kit.isEnabled()) {
            sender.sendMessage(CC.translate("&cThat kit is no longer available."));
            return;
        }
        if (!this.serverService.isQueueingAllowed()) {
            sender.sendMessage(this.localeService.getString(GlobalMessagesLocaleImpl.QUEUE_TEMPORARILY_DISABLED));
            return;
        }
        if (!initialTargetProfile.getProfileData().getSettingData().isReceiveDuelRequestsEnabled()) {
            sender.sendMessage(this.localeService.getString(GlobalMessagesLocaleImpl.ERROR_DUEL_REQUESTS_REQUESTS_DISABLED_PLAYER)
                    .replace("{name-color}", String.valueOf(initialTargetProfile.getNameColor()))
                    .replace("{player}", initialTarget.getName()));
            return;
        }
        if (rematchToken != null && !AlleyPlugin.getInstance().getService(DuelRematchService.class)
                .canRematch(sender, initialTarget, kit, rematchToken)) {
            sender.sendMessage(CC.translate("&cThat rematch is no longer available."));
            return;
        }

        Party senderParty = senderProfile.getParty();
        Party targetParty = initialTargetProfile.getParty();

        boolean isPartyDuel = senderParty != null && targetParty != null;
        Player finalTarget;

        if (isPartyDuel) {
            finalTarget = Bukkit.getPlayer(targetParty.getLeader().getUniqueId());
        } else {
            finalTarget = initialTarget;
        }

        if (isRequestInvalid(sender, senderProfile, finalTarget, isPartyDuel, rematchToken != null)) {
            return;
        }

        // Requests refer to templates. Allocate a temporary arena only on acceptance.
        Arena finalArena = arena != null ? arena : selectArenaTemplate(kit);
        if (finalArena instanceof StandAloneArena && ((StandAloneArena) finalArena).getOriginalArenaName() != null) {
            finalArena = this.arenaService.getArenaByName(((StandAloneArena) finalArena).getOriginalArenaName());
        }

        if (finalArena == null) {
            sender.sendMessage(this.localeService.getString(GlobalMessagesLocaleImpl.ERROR_DUEL_REQUESTS_NO_ARENA));
            return;
        }

        DuelRequest duelRequest = new DuelRequest(sender, finalTarget, kit, finalArena, isPartyDuel);
        duelRequest.setRematchToken(rematchToken);
        this.addDuelRequest(duelRequest);

        String arenaDisplayName = finalArena.getDisplayName();

        if (isPartyDuel) {
            List<String> messages = this.localeService.getStringList(GameMessagesLocaleImpl.DUEL_REQUEST_SENT_PARTY);
            messages.forEach(message -> sender.sendMessage(CC.translate(message
                    .replace("{name-color}", String.valueOf(initialTargetProfile.getNameColor()))
                    .replace("{target}", Objects.requireNonNull(targetParty).getLeader().getName())
                    .replace("{kit}", kit.getName())
                    .replace("{arena}", arenaDisplayName)
                    .replace("{party-size}", String.valueOf(senderParty.getMembers().size()))
            )));
        } else {
            List<String> messages = this.localeService.getStringList(GameMessagesLocaleImpl.DUEL_REQUEST_SENT_SOLO);
            messages.forEach(message -> sender.sendMessage(CC.translate(message
                    .replace("{name-color}", String.valueOf(initialTargetProfile.getNameColor()))
                    .replace("{target}", finalTarget.getName())
                    .replace("{kit}", kit.getName())
                    .replace("{arena}", arenaDisplayName)
            )));
        }

        this.sendInvite(sender, finalTarget, kit, finalArena, isPartyDuel);
    }

    private Arena selectArenaTemplate(Kit kit) {
        List<Arena> candidates = this.arenaService.getArenas().stream()
                .filter(Arena::isEnabled)
                .filter(arena -> arena.getKits().contains(kit.getName()))
                .filter(arena -> !(arena instanceof StandAloneArena standalone && standalone.isSkyWarsArena()))
                .toList();
        return candidates.isEmpty() ? null : candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
    }

    @Override
    public void acceptPendingRequest(DuelRequest duelRequest) {
        if (!isValidAcceptRequest(duelRequest)) {
            return;
        }

        if (duelRequest.isParty()) {
            Profile senderProfile = this.profileService.getProfile(duelRequest.getSender().getUniqueId());
            Profile targetProfile = this.profileService.getProfile(duelRequest.getTarget().getUniqueId());

            Party partyA = senderProfile.getParty();
            Party partyB = targetProfile.getParty();

            if (partyA == null || partyB == null) {
                duelRequest.getSender().sendMessage(CC.translate("&cThe duel could not be started because one of the parties has disbanded."));
                duelRequest.getTarget().sendMessage(CC.translate("&cThe duel could not be started because one of the parties has disbanded."));
                removeDuelRequest(duelRequest);
                return;
            }

            MatchGamePlayer leaderA = new MatchGamePlayer(duelRequest.getSender().getUniqueId(), duelRequest.getSender().getName());
            MatchGamePlayer leaderB = new MatchGamePlayer(duelRequest.getTarget().getUniqueId(), duelRequest.getTarget().getName());

            GameParticipant<MatchGamePlayer> participantA = new TeamGameParticipant<>(leaderA);
            GameParticipant<MatchGamePlayer> participantB = new TeamGameParticipant<>(leaderB);

            UUID leaderAUUID = leaderA.getUuid();
            for (UUID memberUUID : partyA.getMembers()) {
                if (!memberUUID.equals(leaderAUUID)) {
                    Player memberPlayer = Bukkit.getPlayer(memberUUID);
                    if (memberPlayer != null) {
                        participantA.addPlayer(new MatchGamePlayer(memberPlayer.getUniqueId(), memberPlayer.getName()));
                    }
                }
            }

            UUID leaderBUUID = leaderB.getUuid();
            for (UUID memberUUID : partyB.getMembers()) {
                if (!memberUUID.equals(leaderBUUID)) {
                    Player memberPlayer = Bukkit.getPlayer(memberUUID);
                    if (memberPlayer != null) {
                        participantB.addPlayer(new MatchGamePlayer(memberPlayer.getUniqueId(), memberPlayer.getName()));
                    }
                }
            }

            boolean isTeamMatch = (!participantA.getPlayers().isEmpty() || !participantB.getPlayers().isEmpty());

            Match match = this.matchService.createAndStartDuel(
                    duelRequest.getKit(), this.arenaService.selectArenaWithPotentialTemporaryCopy(duelRequest.getArena()), participantA, participantB, isTeamMatch
            );
            if (match == null) return;

        } else {
            MatchGamePlayer playerA = new MatchGamePlayer(duelRequest.getSender().getUniqueId(), duelRequest.getSender().getName());
            MatchGamePlayer playerB = new MatchGamePlayer(duelRequest.getTarget().getUniqueId(), duelRequest.getTarget().getName());

            GameParticipant<MatchGamePlayer> participantA = new GameParticipant<>(playerA);
            GameParticipant<MatchGamePlayer> participantB = new GameParticipant<>(playerB);

            Arena arena = this.arenaService.selectArenaWithPotentialTemporaryCopy(duelRequest.getArena());
            if (arena == null) return;
            if (duelRequest.getRematchToken() != null && !AlleyPlugin.getInstance()
                    .getService(DuelRematchService.class).releaseForAcceptance(duelRequest)) return;
            Match match = this.matchService.createAndStartDuel(duelRequest.getKit(), arena, participantA, participantB, false);
            if (match == null) return;
            AlleyPlugin.getInstance().getService(DuelRematchService.class).clearForMatch(match);
        }
        // Both directions become stale once these players start their duel.
        List<DuelRequest> acceptedPair = this.duelRequests.stream()
                .filter(request -> (request.getSender().equals(duelRequest.getSender())
                        && request.getTarget().equals(duelRequest.getTarget()))
                        || (request.getSender().equals(duelRequest.getTarget())
                        && request.getTarget().equals(duelRequest.getSender())))
                .toList();
        acceptedPair.forEach(this::removeDuelRequest);
    }

    @Override
    public void denyPendingRequest(DuelRequest duelRequest) {
        if (duelRequest == null || !this.duelRequests.contains(duelRequest)) return;
        if (duelRequest.getTarget().isOnline()) {
            duelRequest.getTarget().sendMessage(this.localeService.getString(GameMessagesLocaleImpl.DUEL_REQUEST_DENIED)
                    .replace("{sender}", duelRequest.getSender().getName()));
        }
        if (duelRequest.getSender().isOnline()) {
            duelRequest.getSender().sendMessage(this.localeService.getString(GameMessagesLocaleImpl.DUEL_REQUEST_DENIED_SENDER)
                    .replace("{target}", duelRequest.getTarget().getName()));
        }
        this.removeDuelRequest(duelRequest);
    }

    @Override
    public DuelRequest getDuelRequest(Player sender, Player target) {
        for (DuelRequest duelRequest : this.duelRequests) {
            if (!duelRequest.hasExpired() && ((duelRequest.getSender().equals(sender) && duelRequest.getTarget().equals(target))
                    || (duelRequest.getSender().equals(target) && duelRequest.getTarget().equals(sender)))) {
                return duelRequest;
            }
        }
        return null;
    }

    @Override
    public DuelRequest getOutgoingDuelRequest(Player sender, Player target) {
        for (DuelRequest request : this.duelRequests) {
            if (!request.hasExpired() && request.getSender().equals(sender)
                    && request.getTarget().equals(target)) return request;
        }
        return null;
    }

    /**
     * The new, powerful validation method. It checks all conditions for sending a duel request.
     * This is now the single source of truth for validation.
     * 新的、强大的验证方法。它检查发送决斗请求的所有条件。
     * 现在是验证的唯一真实来源。
     *
     * @return true if the request is invalid, false otherwise.
     *         如果请求无效返回true，否则返回false。
     */
    private boolean isRequestInvalid(Player sender, Profile senderProfile, Player finalTarget, boolean isPartyDuel, boolean rematch) {
        if (finalTarget == null) {
            sender.sendMessage(this.localeService.getString(GlobalMessagesLocaleImpl.ERROR_INVALID_PLAYER));
            return true;
        }

        if (sender.equals(finalTarget)) {
            sender.sendMessage(this.localeService.getString(GlobalMessagesLocaleImpl.ERROR_DUEL_REQUESTS_CANT_DUEL_SELF));
            return true;
        }

        if (!rematch && senderProfile.getState() != ProfileState.LOBBY) {
            sender.sendMessage(this.localeService.getString(GlobalMessagesLocaleImpl.ERROR_YOU_MUST_BE_IN_LOBBY));
            return true;
        }

        Profile finalTargetProfile = this.profileService.getProfile(finalTarget.getUniqueId());
        if (!rematch && finalTargetProfile.getState() != ProfileState.LOBBY) {
            sender.sendMessage(this.localeService.getString(GlobalMessagesLocaleImpl.ERROR_PLAYER_IS_BUSY)
                    .replace("{name-color}", String.valueOf(finalTargetProfile.getNameColor()))
                    .replace("{player}", finalTarget.getName())
            );
            return true;
        }

        if (isPartyDuel) {
            if (!senderProfile.getParty().isLeader(sender)) {
                sender.sendMessage(this.localeService.getString(GlobalMessagesLocaleImpl.ERROR_YOU_NOT_PARTY_LEADER));
                return true;
            }
            if (senderProfile.getParty().equals(finalTargetProfile.getParty())) {
                sender.sendMessage(this.localeService.getString(GlobalMessagesLocaleImpl.ERROR_DUEL_REQUESTS_CANT_DUEL_SELF));
                return true;
            }
        } else {
            if (senderProfile.getParty() != null || finalTargetProfile.getParty() != null) {
                sender.sendMessage(CC.translate("&cTo send a 1v1 duel, neither you nor your target can be in a party."));
                return true;
            }
        }

        if (getOutgoingDuelRequest(sender, finalTarget) != null) {
            sender.sendMessage(this.localeService.getString(GlobalMessagesLocaleImpl.ERROR_DUEL_REQUESTS_ALREADY_PENDING_PARTY));
            return true;
        }

        return false;
    }

    /**
     * Send an invitation to the target player.
     * 向目标玩家发送邀请。
     *
     * @param sender the sender
     *               发送者
     * @param target the target
     *               目标
     * @param kit    the kit
     *               套件
     * @param arena  the arena
     *               竞技场
     */
    private void sendInvite(Player sender, Player target, Kit kit, Arena arena, boolean isParty) {
        List<String> message;
        String command;
        String hover;
        String format;
        TextComponent clickable;

        if (isParty) {
            command = this.localeService.getString(GameMessagesLocaleImpl.DUEL_REQUEST_RECEIVED_PARTY_CLICKABLE_COMMAND).replace("{sender}", sender.getName());
            hover = this.localeService.getString(GameMessagesLocaleImpl.DUEL_REQUEST_RECEIVED_PARTY_CLICKABLE_HOVER).replace("{sender}", sender.getName());
            format = this.localeService.getString(GameMessagesLocaleImpl.DUEL_REQUEST_RECEIVED_PARTY_CLICKABLE_FORMAT);
            message = this.localeService.getStringList(GameMessagesLocaleImpl.DUEL_REQUEST_RECEIVED_PARTY);
        } else {
            command = this.localeService.getString(GameMessagesLocaleImpl.DUEL_REQUEST_RECEIVED_SOLO_CLICKABLE_COMMAND).replace("{sender}", sender.getName());
            hover = this.localeService.getString(GameMessagesLocaleImpl.DUEL_REQUEST_RECEIVED_SOLO_CLICKABLE_HOVER).replace("{sender}", sender.getName());
            format = this.localeService.getString(GameMessagesLocaleImpl.DUEL_REQUEST_RECEIVED_SOLO_CLICKABLE_FORMAT);
            message = this.localeService.getStringList(GameMessagesLocaleImpl.DUEL_REQUEST_RECEIVED_SOLO);
        }

        clickable = ClickableUtil.createComponent(
                format,
                command,
                hover
        );
        TextComponent deny = ClickableUtil.createComponent(
                this.localeService.getString(isParty ? GameMessagesLocaleImpl.DUEL_REQUEST_RECEIVED_PARTY_DENY_CLICKABLE_FORMAT
                        : GameMessagesLocaleImpl.DUEL_REQUEST_RECEIVED_SOLO_DENY_CLICKABLE_FORMAT),
                this.localeService.getString(isParty ? GameMessagesLocaleImpl.DUEL_REQUEST_RECEIVED_PARTY_DENY_CLICKABLE_COMMAND
                        : GameMessagesLocaleImpl.DUEL_REQUEST_RECEIVED_SOLO_DENY_CLICKABLE_COMMAND).replace("{sender}", sender.getName()),
                this.localeService.getString(isParty ? GameMessagesLocaleImpl.DUEL_REQUEST_RECEIVED_PARTY_DENY_CLICKABLE_HOVER
                        : GameMessagesLocaleImpl.DUEL_REQUEST_RECEIVED_SOLO_DENY_CLICKABLE_HOVER).replace("{sender}", sender.getName()));

        message.forEach(line -> {
            line = line.replace("{sender}", sender.getName())
                    .replace("{name-color}", String.valueOf(this.profileService.getProfile(sender.getUniqueId()).getNameColor()))
                    .replace("{kit}", kit.getName())
                    .replace("{arena}", arena.getDisplayName())
                    .replace("{party-size}", isParty ? String.valueOf(Objects.requireNonNull(this.profileService.getProfile(sender.getUniqueId()).getParty()).getMembers().size()) : "1");

            if (line.contains("{clickable}")) {
                TextComponent row = new TextComponent();
                String[] parts = line.split("\\{clickable}", -1);
                row.addExtra(new TextComponent(TextComponent.fromLegacyText(CC.translate(parts[0]))));
                for (int index = 1; index < parts.length; index++) {
                    row.addExtra(clickable.duplicate());
                    row.addExtra(deny.duplicate());
                    row.addExtra(new TextComponent(TextComponent.fromLegacyText(CC.translate(parts[index]))));
                }
                target.spigot().sendMessage(row);
            } else {
                target.sendMessage(CC.translate(line));
            }
        });
    }

    /**
     * Checks if the accept request is valid.
     * 检查接受请求是否有效。
     *
     * @param duelRequest the duel request
     *                    决斗请求
     * @return true if the request is valid, false otherwise
     *         如果请求有效返回true，否则返回false
     */
    private boolean isValidAcceptRequest(DuelRequest duelRequest) {
        if (duelRequest == null || !this.duelRequests.contains(duelRequest)
                || duelRequest.getSender() == null || duelRequest.getTarget() == null
                || !duelRequest.getSender().isOnline() || !duelRequest.getTarget().isOnline()) {
            return false;
        }

        if (!this.serverService.isQueueingAllowed()) {
            duelRequest.getTarget().sendMessage(this.localeService.getString(GlobalMessagesLocaleImpl.QUEUE_TEMPORARILY_DISABLED));
            return false;
        }

        if (duelRequest.hasExpired()) {
            duelRequest.getTarget().sendMessage(this.localeService.getString(GlobalMessagesLocaleImpl.ERROR_DUEL_REQUESTS_EXPIRED));
            return false;
        }
        if (duelRequest.getKit() == null || !duelRequest.getKit().isEnabled() || duelRequest.getArena() == null) return false;
        if (this.arenaService.getArenaByName(duelRequest.getArena().getName()) != duelRequest.getArena()
                || !duelRequest.getArena().isEnabled()
                || !duelRequest.getArena().getKits().contains(duelRequest.getKit().getName())) {
            duelRequest.getTarget().sendMessage(this.localeService.getString(GlobalMessagesLocaleImpl.ERROR_DUEL_REQUESTS_NO_ARENA));
            return false;
        }
        if (duelRequest.getRematchToken() != null) {
            return AlleyPlugin.getInstance().getService(DuelRematchService.class).canRematch(
                    duelRequest.getSender(), duelRequest.getTarget(), duelRequest.getKit(), duelRequest.getRematchToken());
        }

        Profile profile = this.profileService.getProfile(duelRequest.getSender().getUniqueId());
        if (profile.getState() != ProfileState.LOBBY) {
            duelRequest.getSender().sendMessage(this.localeService.getString(GlobalMessagesLocaleImpl.ERROR_YOU_MUST_BE_IN_LOBBY));
            return false;
        }

        if (duelRequest.getTarget() == null) {
            duelRequest.getSender().sendMessage(this.localeService.getString(GlobalMessagesLocaleImpl.ERROR_INVALID_PLAYER));
            return false;
        }

        Profile targetProfile = this.profileService.getProfile(duelRequest.getTarget().getUniqueId());
        if (targetProfile.getState() != ProfileState.LOBBY) {
            duelRequest.getSender().sendMessage(CC.translate("&cThat player is not in the lobby."));
            return false;
        }

        if (targetProfile.getParty() != null && profile.getParty() == null) {
            duelRequest.getSender().sendMessage(CC.translate("&cYou cannot accept a duel request from a player in a party if you are not in a party."));
            return false;
        }

        if (targetProfile.getParty() != null && targetProfile.getParty().getMembers().contains(duelRequest.getSender().getUniqueId())) {
            duelRequest.getSender().sendMessage(CC.translate("&cYou cannot accept a duel request from a player in your party."));
            return false;
        }

        if (targetProfile.getParty() == null && profile.getParty() != null) {
            duelRequest.getSender().sendMessage(CC.translate("&cYou cannot accept a duel request from a player who is not in a party."));
            return false;
        }

        if (duelRequest.isParty() && profile.getParty() == null) {
            duelRequest.getSender().sendMessage(CC.translate("&cYou can only accept party duel requests if you are in a party."));
            return false;
        }
        return true;
    }

    /**
     * Add a duel request to the list of duel requests.
     * 将一个决斗请求添加到决斗请求列表中。
     *
     * @param duelRequest the duel
     *                    决斗请求
     */
    public void addDuelRequest(DuelRequest duelRequest) {
        this.duelRequests.add(duelRequest);
        if (duelRequest.getRematchToken() != null) {
            AlleyPlugin.getInstance().getService(DuelRematchService.class).refreshItem(duelRequest.getTarget());
        }
    }

    /**
     * Remove duel request from the list of duel requests.
     * 从决斗请求列表中移除一个决斗请求。
     *
     * @param duelRequest the duel
     *                    决斗请求
     */
    public void removeDuelRequest(DuelRequest duelRequest) {
        this.duelRequests.remove(duelRequest);
        if (duelRequest.getRematchToken() != null) {
            AlleyPlugin.getInstance().getService(DuelRematchService.class).refreshItem(duelRequest.getTarget());
        }
    }
}
