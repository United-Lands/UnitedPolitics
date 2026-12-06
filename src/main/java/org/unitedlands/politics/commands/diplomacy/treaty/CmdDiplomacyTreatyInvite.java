package org.unitedlands.politics.commands.diplomacy.treaty;

import java.util.List;
import java.util.Locale;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.politics.classes.commandhandlers.TreatyCommandHandler;
import org.unitedlands.politics.managers.TreatyManager;
import org.unitedlands.politics.models.Treaty;
import org.unitedlands.unitedlands.UnitedLands;
import org.unitedlands.unitedlands.classes.Confirmation;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;

@UnitedSubCommand (
    parent = CmdDiplomacyTreaty.class,
    name = "invite",
    description = "Command for inviting countries to a treaty",
    usage = "/diplomacy treaty invite <treaty> <country>"
)

public class CmdDiplomacyTreatyInvite extends TreatyCommandHandler {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        return switch (args.length) {
            case 1 -> getFoundedTreatyNames(sender);
            case 2 -> UnitedLandsDataManager.instance().getCountryNames();
            default -> null;
        };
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

        if (!checkInvite(sender, treaty, context.country(), targetCountry))
            return;

        if (!checkTreatyLimit(sender, targetCountry))
            return;

        if (!checkCosts(sender, context.country(), founderAdditionalCost(treaty, context.country(), targetCountry)))
            return;

        if (findTreatyManager(sender, targetCountry) == null)
            return;

        var founderTotalCost = treaty.getCostForWith(context.country(), targetCountry);

        var confirmation = new Confirmation("treaty-invite-sender");
        confirmation.setValidator(() -> {
            if (!revalidateTreaty(context, context.player()))
                return false;
            var current = refetchFoundedTreaty(treaty, context, context.player());
            return current != null
                    && checkInvite(context.player(), current, context.country(), targetCountry)
                    && checkTreatyLimit(context.player(), targetCountry)
                    && checkCosts(context.player(), context.country(), founderAdditionalCost(current, context.country(), targetCountry))
                    && findTreatyManager(context.player(), targetCountry) != null;
        });
        confirmation.setRunnable(() -> {

            var current = TreatyManager.instance().getTreaty(treaty.getUuid());
            if (current == null)
                return;

            var targetPlayer = findTreatyManager(context.player(), targetCountry);
            if (targetPlayer == null)
                return;

            var targetCost = current.getCostFor(targetCountry);

            var confirmationTarget = new Confirmation("treaty-invite-target");
            confirmationTarget.setValidator(() -> {
                if (!canManageTreaties(targetPlayer, targetCountry)) {
                    United.messenger().send(targetPlayer, "confirmation.conditions-changed", UnitedLands.instance());
                    return false;
                }
                if (!revalidateTreaty(context, targetPlayer))
                    return false;
                var latest = refetchFoundedTreaty(treaty, context, targetPlayer);
                if (latest == null)
                    return false;
                if (!checkInvite(targetPlayer, latest, context.country(), targetCountry))
                    return false;
                if (!checkCosts(context.player(), context.country(), founderAdditionalCost(latest, context.country(), targetCountry))) {
                    United.messenger().send(targetPlayer, "confirmation.conditions-changed", UnitedLands.instance());
                    return false;
                }
                if (!checkTreatyLimit(targetPlayer, targetCountry))
                    return false;
                return checkCosts(targetPlayer, targetCountry, latest.getCostFor(targetCountry));
            });
            confirmationTarget.setRunnable(() -> {
                var latest = TreatyManager.instance().getTreaty(treaty.getUuid());
                if (latest == null)
                    return;

                latest.addMember(targetCountry);
                TreatyManager.instance().updateTreaty(latest);

                United.messenger().broadcast("success.treaty.broadcast-join", targetCountry.getDisplayName(), latest.getCleanName());
            })
            .setTitle(United.messenger().get("treaty.confirm-invite-target", context.country().getDisplayName(),
                    typeName(current), current.getCleanName(), String.format("%.2f", targetCost)))
            .setSender(context.player())
            .setReceiver(targetPlayer)
            .send();

        })
        .setTitle(United.messenger().get("treaty.confirm-invite-sender", targetCountry.getDisplayName(),
                treaty.getCleanName(), String.format("%.2f", founderTotalCost)))
        .setSender(context.player())
        .setReceiver(context.player())
        .send();
    }

    private boolean checkInvite(CommandSender recipient, Treaty treaty, Country country, Country targetCountry) {

        if (country.equals(targetCountry)) {
            United.messenger().send(recipient, "errors.treaty.invite-self");
            return false;
        }

        if (!checkNotDissolving(recipient, treaty))
            return false;

        if (treaty.hasMember(targetCountry)) {
            United.messenger().send(recipient, "errors.treaty.already-member", targetCountry.getDisplayName());
            return false;
        }

        var maxMembers = TreatyManager.instance().getMaxTreatyMembers(country);
        if (treaty.getMemberCount() >= maxMembers) {
            United.messenger().send(recipient, "errors.treaty.max-members", treaty.getCleanName(), String.valueOf(maxMembers));
            return false;
        }

        return true;
    }

    private double founderAdditionalCost(Treaty treaty, Country country, Country targetCountry) {
        return treaty.getCostForWith(country, targetCountry) - treaty.getCostFor(country);
    }

    private String typeName(Treaty treaty) {
        return treaty.getType().toString().toLowerCase(Locale.ROOT).replace("_", "-");
    }

}
