package org.unitedlands.politics.commands.admin.actorprofile.handlers.reactions;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.politics.classes.configs.UnitedPoliticsConfig;
import org.unitedlands.politics.classes.EventReaction;
import org.unitedlands.politics.classes.configs.RecordDefinitionConfig;
import org.unitedlands.politics.managers.ActorProfileManager;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;

@UnitedSubCommand(
    parent = CmdAdminActorProfileReactions.class,
    name = "create",
    usage = "/upa actorprofile reactions create <actor> <event> <reaction> <amount>",
    catchAll = true
)
public class CmdAdminActorProfileReactionsCreate implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (args.length == 2) {
            return UnitedPoliticsConfig.get().eventKeys();
        } else if (args.length == 3) {
            return RecordDefinitionConfig.get().recordDefinitions().keys().stream().toList();
        }
        return new ArrayList<>();
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {
        if (args.length != 4) {
            sendUsage(sender);
            return;
        }

        GeopolObject actor = UnitedLandsDataManager.instance().getGeopolObject(args[0]);
        if (actor == null) {
            United.messenger().send(sender, "errors.general.geopol-obj-not-found", args[0]);
            return;
        }

        var profile = ActorProfileManager.instance().getActorProfile(actor.getUuid());
        if (profile == null) {
            United.messenger().send(sender, "errors.actorprofile.no-profile");
            return;
        }

        var actorReactions = profile.getEventReactions();

        var eventKey = args[1];
        var reactionRecordKey = args[2];

        if (!UnitedPoliticsConfig.get().eventKeys().contains(eventKey)) {
            United.messenger().send(sender, "errors.actorprofile.unknown-event", eventKey);
            return;
        }

        if (!RecordDefinitionConfig.get().recordDefinitions().has(reactionRecordKey)) {
            United.messenger().send(sender, "errors.reputation.unknown-key", reactionRecordKey);
            return;
        }

        double amount;
        try {
            amount = Double.parseDouble(args[3]);
        } catch (Exception ex) {
            amount = Double.NaN;
        }
        if (!Double.isFinite(amount)) {
            United.messenger().send(sender, "errors.general.number-format-error", args[3]);
            return;
        }

        if (actorReactions != null) {
            if (actorReactions.stream().filter(
                    r -> r.getEventKey().equals(eventKey) && r.getReactionReputationKey().equals(reactionRecordKey))
                    .findAny().orElse(null) != null) {
                United.messenger().send(sender, "errors.actorprofile.reaction-exists");
                return;
            }
        } else {
            actorReactions = new ArrayList<>();
        }

        EventReaction reaction = new EventReaction(eventKey, reactionRecordKey, amount);
        actorReactions.add(reaction);

        profile.setEventReactions(actorReactions);

        if (ActorProfileManager.instance().updateActorProfile(profile)) {
            var cmd = "upa actorprofile edit " + actor.getName();
            Bukkit.dispatchCommand(sender, cmd);
        } else {
            United.messenger().send(sender, "errors.general.db-save-error");
        }
    }

}
