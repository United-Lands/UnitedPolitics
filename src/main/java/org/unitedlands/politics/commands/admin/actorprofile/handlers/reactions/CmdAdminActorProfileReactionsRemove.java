package org.unitedlands.politics.commands.admin.actorprofile.handlers.reactions;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.politics.classes.configs.RecordDefinitionConfig;
import org.unitedlands.politics.classes.configs.UnitedPoliticsConfig;
import org.unitedlands.politics.managers.ActorProfileManager;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;

@UnitedSubCommand(
    parent = CmdAdminActorProfileReactions.class,
    name = "remove",
    usage = "/upa actorprofile reactions remove <actor> <event> <reaction>",
    catchAll = true
)
public class CmdAdminActorProfileReactionsRemove implements UnitedCommandExecutor {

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
        if (args.length != 3) {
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

        if (actorReactions != null) {
            var reaction = actorReactions.stream()
                    .filter(r -> r.getEventKey().equals(eventKey) && r.getReactionReputationKey().equals(reactionRecordKey))
                    .findAny().orElse(null);
            if (reaction != null) {

                actorReactions.remove(reaction);
                profile.setEventReactions(actorReactions);

                if (ActorProfileManager.instance().updateActorProfile(profile)) {
                    var cmd = "upa actorprofile edit " + actor.getName();
                    Bukkit.dispatchCommand(sender, cmd);
                } else {
                    United.messenger().send(sender, "errors.general.db-save-error");
                }
            } else {
                United.messenger().send(sender, "errors.actorprofile.reaction-missing");
                return;
            }
        } else {
            United.messenger().send(sender, "errors.actorprofile.reaction-missing");
            return;
        }

    }

}
