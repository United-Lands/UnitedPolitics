package org.unitedlands.politics.commands.diplomacy.treaty;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.politics.classes.commandhandlers.TreatyCommandHandler;
import org.unitedlands.politics.managers.TreatyManager;
import org.unitedlands.politics.models.Treaty;
import org.unitedlands.unitedlands.UnitedLands;
import org.unitedlands.unitedlands.classes.Confirmation;
import org.unitedlands.utils.United;

@UnitedSubCommand (
    parent = CmdDiplomacyTreaty.class,
    name = "leave",
    description = "Command for leaving treaties",
    usage = "/diplomacy treaty leave <treaty>"
)

public class CmdDiplomacyTreatyLeave extends TreatyCommandHandler {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (args.length != 1)
            return null;
        var context = validateTreaty(sender, false);
        if (context == null)
            return null;
        return TreatyManager.instance().getTreaties(context.country()).stream()
                .filter(t -> !t.isFounder(context.country()))
                .map(Treaty::getName)
                .toList();
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        if (args.length != 1) {
            sendUsage(sender);
            return;
        }

        var context = validateTreaty(sender);
        if (context == null)
            return;

        var treaty = TreatyManager.instance().getTreaty(args[0]);
        if (treaty == null) {
            United.messenger().send(sender, "errors.treaty.unknown-treaty", args[0]);
            return;
        }

        if (!treaty.hasMember(context.country())) {
            United.messenger().send(sender, "errors.treaty.not-member", context.country().getDisplayName(), treaty.getCleanName());
            return;
        }

        if (treaty.isFounder(context.country())) {
            United.messenger().send(sender, "errors.treaty.founder-leave");
            return;
        }

        var confirmation = new Confirmation("treaty-leave");
        confirmation.setValidator(() -> {
            if (!revalidateTreaty(context, context.player()))
                return false;
            var current = TreatyManager.instance().getTreaty(treaty.getUuid());
            if (current == null || !current.hasMember(context.country()) || current.isFounder(context.country())) {
                United.messenger().send(context.player(), "confirmation.conditions-changed", UnitedLands.instance());
                return false;
            }
            return true;
        });
        confirmation.setRunnable(() -> {
            var current = TreatyManager.instance().getTreaty(treaty.getUuid());
            if (current == null)
                return;

            current.removeMember(context.country());
            TreatyManager.instance().updateTreaty(current);

            for (var member : current.getMembers())
                applyPenalty(member, context.country(), "treaty-left");

            United.messenger().broadcast("success.treaty.broadcast-left", context.country().getDisplayName(), current.getCleanName());
        })
        .setTitle(United.messenger().get("treaty.confirm-leave", treaty.getCleanName()))
        .setSender(context.player())
        .setReceiver(context.player())
        .send();
    }

}
