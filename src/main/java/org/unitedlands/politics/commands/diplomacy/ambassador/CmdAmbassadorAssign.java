package org.unitedlands.politics.commands.diplomacy.ambassador;

import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.politics.classes.commandhandlers.DiplomacyCommandHandler;
import org.unitedlands.politics.classes.configs.UnitedPoliticsConfig;
import org.unitedlands.politics.managers.DiplomacyManager;
import org.unitedlands.politics.managers.ReputationManager;
import org.unitedlands.unitedlands.UnitedLands;
import org.unitedlands.unitedlands.classes.Citizen;
import org.unitedlands.unitedlands.classes.Confirmation;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.unitedlands.managers.UnitedLandsEconomyManager;
import org.unitedlands.utils.United;

@UnitedSubCommand (
    parent = CmdAmbassador.class,
    name = "assign",
    description = "Command for assigning ambassadors",
    usage = "/diplomacy ambassador assign <country> <citizen>"
)
public class CmdAmbassadorAssign extends DiplomacyCommandHandler {

    private static final String PERMISSION = "politics.ambassador";

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        switch (args.length) {
            case 1:
                return UnitedLandsDataManager.instance().getCountryNames();
            case 2:
                var context = validate(sender, PERMISSION, false);
                if (context != null) {
                    return context.country().getCitizens().stream().map(Citizen::getName).toList();
                }
                break;
            default:
                break;
        };
        return null;
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {
        
        if (args.length != 2) {
            sendUsage(sender);
            return;
        }

        var context = validate(sender, PERMISSION);
        if (context == null)
            return;
        
        var targetCountry = UnitedLandsDataManager.instance().getCountry(args[0]);
        if (targetCountry == null) {
            United.messenger().send(sender, "errors.general.geopol-obj-not-found", args[0]);
            return;
        }

        var citizen = UnitedLandsDataManager.instance().getCitizen(args[1]);
        if (citizen == null) {
            United.messenger().send(sender, "errors.general.citizen-not-found", args[1]);
            return;
        }

        var costs = calculateCosts(targetCountry);
        if (!checkCosts(sender, context.country(), costs))
            return;

        if (!checkAssign(sender, context.country(), targetCountry, citizen))
            return;

        if (findTargetLeader(sender, targetCountry) == null)
            return;

        Confirmation confirmation = new Confirmation("ambassador-sender");
        confirmation.setValidator(() -> revalidate(context, PERMISSION, context.player())
                && checkAssign(context.player(), context.country(), targetCountry, citizen)
                && checkCosts(context.player(), context.country(), calculateCosts(targetCountry))
                && findTargetLeader(context.player(), targetCountry) != null);
        confirmation.setRunnable(() -> {

            var targetLeaderPlayer = findTargetLeader(context.player(), targetCountry);
            if (targetLeaderPlayer == null)
                return;

            Confirmation confirmationTarget = new Confirmation("ambassador-target");
            confirmationTarget.setValidator(() -> {
                var currentLeader = targetCountry.getLeader();
                if (currentLeader == null || !currentLeader.getUuid().equals(targetLeaderPlayer.getUniqueId())) {
                    United.messenger().send(targetLeaderPlayer, "confirmation.conditions-changed", UnitedLands.instance());
                    return false;
                }
                if (!revalidate(context, PERMISSION, targetLeaderPlayer))
                    return false;
                if (!checkAssign(context.player(), context.country(), targetCountry, citizen)) {
                    United.messenger().send(targetLeaderPlayer, "confirmation.conditions-changed", UnitedLands.instance());
                    return false;
                }
                if (!checkCosts(context.player(), context.country(), calculateCosts(targetCountry))) {
                    United.messenger().send(targetLeaderPlayer, "confirmation.conditions-changed", UnitedLands.instance());
                    return false;
                }
                return true;
            });
            confirmationTarget.setRunnable(() -> {

                var record = DiplomacyManager.instance().getOrCreateDiplomacyRecord(context.country());
                record.addAmbassador(citizen, targetCountry);
                record.save();

                var entry = ReputationManager.instance().getOrCreateReputationScoreEntry(targetCountry.getUuid(), context.country().getUuid(), "ambassador");
                if (entry != null) {
                    ReputationManager.instance().resetToDefault(entry);
                    ReputationManager.instance().addOrUpdateReputationScoreEntry(entry);
                }

                United.messenger().broadcast("ambassador.broadcast", context.country().getDisplayName(), targetCountry.getDisplayName());
                        
            })
            .setTitle(United.messenger().get("ambassador.confirm-target", context.country().getDisplayName()))
            .setSender(context.player())
            .setReceiver(targetLeaderPlayer)
            .send();

        })
        .setTitle(United.messenger().get("ambassador.confirm-sender", targetCountry.getDisplayName(),
                UnitedLandsEconomyManager.instance().format(UnitedPoliticsConfig.get().ambassadors().upkeep()),
                String.format("%.2f", costs)))
        .setSender(context.player())
        .setReceiver(context.player())
        .send();

    }

    private double calculateCosts(Country targetCountry) {
        return UnitedPoliticsConfig.get().costModifiers().ambassador() * targetCountry.getUlcinc();
    }

    private boolean checkAssign(CommandSender recipient, Country country, Country targetCountry, Citizen citizen) {

        if (country.equals(targetCountry)) {
            United.messenger().send(recipient, "errors.ambassador.same-country");
            return false;
        }

        if (citizen.getCountry() == null || !citizen.getCountry().equals(country)) {
            United.messenger().send(recipient, "errors.ambassador.citizen-not-in-own-country", citizen.getName());
            return false;
        }

        if (DiplomacyManager.instance().isAmbassador(citizen)) {
            United.messenger().send(recipient, "errors.ambassador.citizen-is-ambassador", citizen.getName());
            return false;
        }

        if (DiplomacyManager.instance().hasAmbassador(country, targetCountry)) {
            United.messenger().send(recipient, "errors.ambassador.already-has-ambassador", country.getName(), targetCountry.getName());
            return false;
        }

        return true;
    }

    private Player findTargetLeader(CommandSender recipient, Country targetCountry) {

        var targetLeader = targetCountry.getLeader();
        if (targetLeader == null) {
            United.messenger().send(recipient, "errors.ambassador.target-npc", targetCountry.getName());
            return null;
        }

        var targetLeaderPlayer = Bukkit.getPlayer(targetLeader.getUuid());
        if (targetLeaderPlayer == null || !targetLeaderPlayer.isOnline()) {
            United.messenger().send(recipient, "errors.ambassador.target-leader-offline", targetCountry.getName());
            return null;
        }

        return targetLeaderPlayer;
    }

}
