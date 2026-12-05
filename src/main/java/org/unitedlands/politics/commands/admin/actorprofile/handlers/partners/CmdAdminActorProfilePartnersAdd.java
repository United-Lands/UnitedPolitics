package org.unitedlands.politics.commands.admin.actorprofile.handlers.partners;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.politics.managers.ActorProfileManager;
import org.unitedlands.politics.utils.GeopolResolver;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.utils.United;

@UnitedSubCommand(
    parent = CmdAdminActorProfilePartners.class, 
    name = "add", 
    usage = "/upa actorprofile partners add <actor> <partner>", 
    catchAll = true
)
public class CmdAdminActorProfilePartnersAdd implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (args.length == 2) {
            return GeopolResolver.countryAndSettlementNames();
        }
        return new ArrayList<>();
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {
        if (args.length != 2) {
            sendUsage(sender);
            return;
        }

        GeopolObject actor = GeopolResolver.resolve(sender, args[0]);
        if (actor == null)
            return;

        var profile = ActorProfileManager.instance().getActorProfile(actor.getUuid());
        if (profile == null) {
            United.messenger().send(sender, "errors.actorprofile.no-profile");
            return;
        }

        GeopolObject partner = GeopolResolver.resolve(sender, args[1]);
        if (partner == null)
            return;

        if (partner.getUuid().equals(actor.getUuid())) {
            United.messenger().send(sender, "errors.actorprofile.self-reference");
            return;
        }

        var actorPartners = profile.getPartners();
        if (actorPartners != null) {
            if (actorPartners.stream().filter(r -> r.equals(partner.getUuid())).findAny().orElse(null) != null) {
                United.messenger().send(sender, "errors.actorprofile.partner-exists");
                return;
            }
        } else {
            actorPartners = new HashSet<>();
        }

        actorPartners.add(partner.getUuid());
        profile.setPartners(actorPartners);

        if (ActorProfileManager.instance().updateActorProfile(profile)) {
            var cmd = "upa actorprofile edit " + actor.getName();
            Bukkit.dispatchCommand(sender, cmd);
        } else {
            United.messenger().send(sender, "errors.general.db-save-error");
        }
    }

}
