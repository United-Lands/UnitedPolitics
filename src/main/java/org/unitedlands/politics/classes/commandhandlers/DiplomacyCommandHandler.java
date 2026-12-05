package org.unitedlands.politics.classes.commandhandlers;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.unitedlands.politics.managers.DiplomacyManager;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.UnitedLands;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.classes.Region;
import org.unitedlands.unitedlands.classes.Settlement;
import org.unitedlands.unitedlands.managers.PermissionManager;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;

public class DiplomacyCommandHandler implements UnitedCommandExecutor {

    public record DiplomacyCommandHandlerContext(
            Player player,
            Country country) {
    }

    @Override
    public void handleCommand(CommandSender arg0, String[] arg1) {

    }

    @Override
    public List<String> handleTab(CommandSender arg0, String[] arg1) {
        return null;
    }

    protected DiplomacyCommandHandlerContext validate(CommandSender sender, String permission) {
        return validate(sender, permission, true);
    }

    protected DiplomacyCommandHandlerContext validate(CommandSender sender, String permission, boolean notify) {

        if (!(sender instanceof Player player)) {
            if (notify)
                United.messenger().send(sender, "errors.general.player-only");
            return null;
        }

        var nation = UnitedLandsDataManager.instance().getCountry(player);
        if (nation == null) {
            if (notify)
                United.messenger().send(sender, "errors.general.no-nation-resident");
            return null;
        }

        if (permission != null) {
            if (!PermissionManager.instance().hasRankPermission(permission, player)) {
                if (notify)
                    United.messenger().send(player, "general-errors.no-permission", UnitedLands.instance());
                return null;
            }
        }

        return new DiplomacyCommandHandlerContext(player, nation);
    }

    protected boolean revalidate(DiplomacyCommandHandlerContext context, String permission, CommandSender recipient) {

        var nation = UnitedLandsDataManager.instance().getCountry(context.player());
        boolean valid = nation != null && nation.equals(context.country());

        if (valid && permission != null)
            valid = PermissionManager.instance().hasRankPermission(permission, context.player());

        if (!valid)
            United.messenger().send(recipient, "confirmation.conditions-changed", UnitedLands.instance());

        return valid;
    }

    protected boolean holdsPermissionIn(Player player, Country country, String permission) {
        var playerCountry = UnitedLandsDataManager.instance().getCountry(player);
        return playerCountry != null && playerCountry.equals(country)
                && PermissionManager.instance().hasRankPermission(permission, player);
    }

    protected Player findPermissionHolder(Country country, String permission) {
        var candidates = country.getOnlinePlayers().stream().filter(p -> holdsPermissionIn(p, country, permission)).toList();
        if (candidates.isEmpty())
            return null;
        var leader = country.getLeader();
        if (leader != null) {
            for (var candidate : candidates) {
                if (candidate.getUniqueId().equals(leader.getUuid()))
                    return candidate;
            }
        }
        return candidates.get(0);
    }

    protected boolean checkCosts(CommandSender recipient, Country country, double costs) {
        var availableDiplomacyPoints = DiplomacyManager.instance().getRemainingDiplomacyPoints(country);
        if (costs <= availableDiplomacyPoints)
            return true;
        United.messenger().send(recipient,
                "errors.general.costs-too-high",
                String.format("%.2f", costs),
                String.format("%.2f", availableDiplomacyPoints));
        return false;
    }

    protected boolean belongsToCountry(Country country, GeopolObject object) {
        if (object instanceof Settlement settlement)
            return country.equals(settlement.getCountry());
        if (object instanceof Region region)
            return country.equals(region.getCountry());
        return false;
    }

}
