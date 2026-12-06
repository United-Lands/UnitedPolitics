package org.unitedlands.politics.commands.diplomacy.treaty;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.politics.classes.commandhandlers.TreatyCommandHandler;
import org.unitedlands.politics.managers.TreatyManager;
import org.unitedlands.unitedlands.UnitedLands;
import org.unitedlands.unitedlands.classes.Confirmation;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;

@UnitedSubCommand (
    parent = CmdDiplomacyTreaty.class,
    name = "kick",
    description = "Command for removing countries from a treaty",
    usage = "/diplomacy treaty kick <treaty> <country>"
)

public class CmdDiplomacyTreatyKick extends TreatyCommandHandler {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        switch (args.length) {
            case 1:
                return getFoundedTreatyNames(sender);
            case 2:
                var treaty = TreatyManager.instance().getTreaty(args[0]);
                if (treaty != null)
                    return treaty.getMembers().stream().filter(c -> !treaty.isFounder(c) && !treaty.hasPendingExit(c)).map(Country::getName).toList();
                break;
            default:
                break;
        }
        return null;
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        if (args.length != 2) {
            sendUsage(sender);
            return;
        }

        var context = validateTreaty(sender);
        if (context == null)
            return;

        var treaty = findFoundedTreaty(sender, context.country(), args[0]);
        if (treaty == null)
            return;

        var targetCountry = UnitedLandsDataManager.instance().getCountry(args[1]);
        if (targetCountry == null) {
            United.messenger().send(sender, "errors.general.geopol-obj-not-found", args[1]);
            return;
        }

        if (targetCountry.equals(context.country())) {
            United.messenger().send(sender, "errors.treaty.kick-self");
            return;
        }

        if (!treaty.hasMember(targetCountry)) {
            United.messenger().send(sender, "errors.treaty.not-member", targetCountry.getDisplayName(), treaty.getCleanName());
            return;
        }

        if (!checkNotEnding(sender, treaty, targetCountry))
            return;

        var noticeDays = TreatyManager.instance().getNoticeDays(treaty.getType());

        var confirmation = new Confirmation("treaty-kick");
        confirmation.setValidator(() -> {
            if (!revalidateTreaty(context, context.player()))
                return false;
            var current = refetchFoundedTreaty(treaty, context, context.player());
            if (current == null)
                return false;
            if (!current.hasMember(targetCountry) || current.hasPendingExit(targetCountry) || current.isDissolving()) {
                United.messenger().send(context.player(), "confirmation.conditions-changed", UnitedLands.instance());
                return false;
            }
            return true;
        });
        confirmation.setRunnable(() -> {
            var current = TreatyManager.instance().getTreaty(treaty.getUuid());
            if (current == null)
                return;

            for (var member : current.getMembers()) {
                if (!member.equals(context.country()))
                    applyPenalty(member, context.country(), "treaty-kicked");
            }

            if (noticeDays <= 0) {
                current.removeMember(targetCountry);
                TreatyManager.instance().updateTreaty(current);
                United.messenger().broadcast("success.treaty.broadcast-kicked", context.country().getDisplayName(),
                        targetCountry.getDisplayName(), current.getCleanName());
                return;
            }

            current.setPendingExit(targetCountry, noticeDays);
            TreatyManager.instance().updateTreaty(current);

            United.messenger().broadcast("success.treaty.broadcast-expelling", context.country().getDisplayName(),
                    targetCountry.getDisplayName(), current.getCleanName(),
                    TreatyManager.instance().describeNoticePeriod(noticeDays));
        })
        .setTitle(noticeDays <= 0
                ? United.messenger().get("treaty.confirm-kick", targetCountry.getDisplayName(), treaty.getCleanName())
                : United.messenger().get("treaty.confirm-kick-notice", targetCountry.getDisplayName(), treaty.getCleanName(),
                        TreatyManager.instance().describeNoticePeriod(noticeDays)))
        .setSender(context.player())
        .setReceiver(context.player())
        .send();
    }

}
