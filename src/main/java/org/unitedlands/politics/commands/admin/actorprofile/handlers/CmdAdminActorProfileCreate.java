package org.unitedlands.politics.commands.admin.actorprofile.handlers;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.politics.commands.admin.actorprofile.CmdAdminActorProfile;
import org.unitedlands.politics.managers.ActorProfileManager;
import org.unitedlands.politics.models.ActorProfile;
import org.unitedlands.politics.utils.GeopolResolver;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.utils.United;

@UnitedSubCommand(
    parent = CmdAdminActorProfile.class,
    name = "create",
    usage = "/upa actorprofile create <actor>"
)
public class CmdAdminActorProfileCreate implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return GeopolResolver.countryAndSettlementNames();
        }
        return new ArrayList<>();
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {
        if (args.length != 1) {
            sendUsage(sender);
            return;
        }

        GeopolObject actor = GeopolResolver.resolve(sender, args[0]);
        if (actor == null)
            return;

        var existingProfile = ActorProfileManager.instance().getActorProfile(actor.getUuid());
        if (existingProfile != null) {
            United.messenger().send(sender, "errors.actorprofile.existing-record");
            return;
        }

        var profile = new ActorProfile(actor.getUuid());
        profile.setTimestamp(System.currentTimeMillis());

        if (ActorProfileManager.instance().addActorProfile(profile)) {
            United.messenger().send(sender, "success.actorprofile.create", args[0]);
        } else {
            United.messenger().send(sender, "errors.general.db-save-error");
        }
    }

}
