package org.unitedlands.politics.integrations.UnitedWar.listeners;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.politics.classes.configs.IntegrationsConfig;
import org.unitedlands.politics.managers.ReputationManager;
import org.unitedlands.politics.managers.TreatyManager;
import org.unitedlands.politics.models.TreatyType;
import org.unitedlands.politics.utils.ColorFormatter;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.war.WarFactionRole;
import org.unitedlands.wars.classes.wargoal.WarGoal;
import org.unitedlands.wars.events.WarGoalValidationEvent;
import org.unitedlands.wars.events.WarInviteEvent;
import org.unitedlands.wars.events.WarRegisteredEvent;

@UnitedListener (
    requirePlugins = "UnitedWars"
)
public class WarEventListeners implements Listener {

    @EventHandler
    public void onWarGoalValidation(WarGoalValidationEvent event) {

        // If the war is between countries, inspect treaties

        if (isCountryConflict(event.getWarGoal())) {

            var attacker = (Country) event.getAttacker();
            var defender = (Country) event.getDefender();

            if (TreatyManager.instance().haveTreaty(attacker, defender, TreatyType.ALLIANCE)) {
                event.setValidationMessage(United.messenger().get("war.validation.alliance"));
                event.setValid(false);
                return;
            }
            if (TreatyManager.instance().haveTreaty(attacker, defender, TreatyType.NON_AGGRESSION)) {
                event.setValidationMessage(United.messenger().get("war.validation.non-aggression"));
                event.setValid(false);
                return;
            }
        }

        // In all cases, see if attacker's opinion of the target isn't too high

        United.logger().debug("defender: " + event.getDefender().getName());

        // For conquest, claim dispute and revolt, the target for the opinion check
        // needs to be the target region's owner (not the region itself)
        // GeopolObject reputationTarget = event.getDefender();
        // switch (event.getWarGoal().getId()) {
        //     case "conquest":
        //     case "claim-dispute":
        //     case "revolt":
        //         reputationTarget = region.getCountry();
        //         break;
        //     default:
        //         break;
        // }

        var opinion = ReputationManager.instance().getTotalReputationScore(event.getAttacker().getUuid(),
                event.getDefender().getUuid());
        var threshold = IntegrationsConfig.get().unitedWars().warOpinionThreshold();

        if (opinion >= threshold) {
            event.setValidationMessage(United.messenger().get("war.validation.opinion-too-high",
                    event.getDefender().getCleanName(),
                    ColorFormatter.getAmountColored(opinion),
                    ColorFormatter.getAmountColored(threshold)));
            event.setValid(false);
            return;
        }

    }

    private boolean isCountryConflict(WarGoal warGoal) {
        switch (warGoal.getId()) {
            case "conquest":
            case "claim-dispute":
                return true;
            default:
                return false;
        }
    }

    @EventHandler
    public void onWarRegistered(WarRegisteredEvent event) {
        // var config = plugin.getConfig();
        // var geopolWrapper = UnitedPolitics.instance().getGeopolWrapper();

        // ITownWrapper attacker = geopolWrapper.getTown(event.getDeclaringTownId());
        // Country attackerNation = attacker.getNation();
        // List<ITownWrapper> attackerNationTowns = new ArrayList<>();
        // if (event.isNationWar()) {
        // if (attackerNation != null) {
        // attackerNationTowns.addAll(attacker.getNation().getTowns());
        // }
        // }

        // var defender = geopolWrapper.getTown(event.getTargetTownId());
        // var defenderNation = defender.getNation();

        // // ***********************
        // // Warred Us Handling
        // // ***********************

        // if (config.getBoolean("settings.uw-warred-us.enabled", false)) {

        // var penalty = config.getDouble("settings.uw-warred-us.amount", -200);

        // if (event.isNationWar()) {

        // if (defenderNation != null) {
        // if (!attackerNationTowns.isEmpty()) {
        // for (var attackerTown : attackerNationTowns) {
        // ReputationManager.instance().handleReputationChange(defenderNation,
        // attackerTown, penalty,
        // "uw-warred-us", null, true);
        // }
        // ReputationManager.instance().handleReputationChange(defenderNation,
        // attackerNation, penalty,
        // "uw-warred-us", null, true);
        // } else {
        // ReputationManager.instance().handleReputationChange(defenderNation, attacker,
        // penalty,
        // "uw-warred-us", null, true);
        // }
        // } else {
        // if (!attackerNationTowns.isEmpty()) {
        // for (var attackerTown : attackerNationTowns) {
        // ReputationManager.instance().handleReputationChange(defender, attackerTown,
        // penalty,
        // "uw-warred-us", null, true);
        // }
        // ReputationManager.instance().handleReputationChange(defender, attackerNation,
        // penalty,
        // "uw-warred-us", null, true);
        // } else {
        // ReputationManager.instance().handleReputationChange(defender, attacker,
        // penalty,
        // "uw-warred-us", null,
        // true);
        // }
        // }
        // } else {
        // ReputationManager.instance().handleReputationChange(defender, attacker,
        // penalty, "uw-warred-us", null,
        // true);
        // }

        // }

        // // ***********************
        // // Warred Friend handling
        // // ***********************

        // if (config.getBoolean("settings.uw-warred-friend.enabled", false)) {

        // var friendsThreshold =
        // config.getDouble("settings.uw-warred-friend.threshold", 100);
        // var penalty = config.getDouble("settings.uw-warred-friend.amount", -100);

        // var towns = UnitedPolitics.instance().getGeopolWrapper().getTowns();
        // for (var town : towns) {
        // var score =
        // ReputationManager.instance().getTotalReputationScore(town.getUUID(),
        // defender.getUUID());
        // if (score >= friendsThreshold) {
        // if (attackerNationTowns.isEmpty()) {
        // ReputationManager.instance().handleReputationChange(town, attacker, penalty,
        // "uw-warred-friend",
        // null, false);
        // } else {
        // for (var attackerTown : attackerNationTowns) {
        // ReputationManager.instance().handleReputationChange(town, attackerTown,
        // penalty,
        // "uw-warred-friend", null, false);

        // }
        // }
        // }
        // }

        // var nations = UnitedPolitics.instance().getGeopolWrapper().getNations();
        // for (var nation : nations) {
        // var score =
        // ReputationManager.instance().getTotalReputationScore(nation.getUUID(),
        // defender.getUUID());
        // if (score >= friendsThreshold) {
        // if (attackerNationTowns.isEmpty()) {
        // ReputationManager.instance().handleReputationChange(nation, attacker,
        // penalty,
        // "uw-warred-friend",
        // null, false);
        // } else {
        // for (var attackerTown : attackerNationTowns) {
        // ReputationManager.instance().handleReputationChange(nation, attackerTown,
        // penalty,
        // "uw-warred-friend", null, false);

        // }
        // }
        // }
        // }
        // }

        // // ***********************
        // // Warred Enemy handling
        // // ***********************

        // if (config.getBoolean("settings.uw-warred-enemy.enabled", false)) {

        // var enemyThreshold = config.getDouble("settings.uw-warred-enemy.threshold",
        // -100);
        // var bonus = config.getDouble("settings.uw-warred-enemy.amount", 100);

        // var towns = UnitedPolitics.instance().getGeopolWrapper().getTowns();
        // for (var town : towns) {
        // var score =
        // ReputationManager.instance().getTotalReputationScore(town.getUUID(),
        // defender.getUUID());
        // if (score <= enemyThreshold) {
        // if (attackerNationTowns.isEmpty()) {
        // ReputationManager.instance().handleReputationChange(town, attacker, bonus,
        // "uw-enemy-friend",
        // null, false);
        // } else {
        // for (var attackerTown : attackerNationTowns) {
        // ReputationManager.instance().handleReputationChange(town, attackerTown,
        // bonus,
        // "uw-warred-enemy", null, false);

        // }
        // }
        // }
        // }

        // var nations = UnitedPolitics.instance().getGeopolWrapper().getNations();
        // for (var nation : nations) {
        // var score =
        // ReputationManager.instance().getTotalReputationScore(nation.getUUID(),
        // defender.getUUID());
        // if (score <= enemyThreshold) {
        // if (attackerNationTowns.isEmpty()) {
        // ReputationManager.instance().handleReputationChange(nation, attacker, bonus,
        // "uw-warred-enemy",
        // null, false);
        // } else {
        // for (var attackerTown : attackerNationTowns) {
        // ReputationManager.instance().handleReputationChange(nation, attackerTown,
        // bonus,
        // "uw-warred-enemy", null, false);
        // }
        // }
        // }
        // }
        // }

        // ReputationEvent reputationEvent = new ReputationEvent("WAR_DECLARED",
        // attacker.getUUID());
        // reputationEvent.callEvent();
    }

    @EventHandler
    private void onWarInvite(WarInviteEvent event) {

        // Not all wars allow inviting more towns / nations. Only check for the relevant ones.
        switch (event.getWar().getWarGoal().getId()) {
            case "conquest":
            case "claim-dispute":
                validateAllyInvitation(event);
                break;
            case "revolt":
                if (event.getInviter().getRole() == WarFactionRole.DEFENDER)
                    validateAllyInvitation(event);
                else
                    validateRevoltInvitation(event);
                break;
            default:
                return;
        } 

    }

    private void validateAllyInvitation(WarInviteEvent event) {

        // Factions in country conflicts can ask their alliance members for assistance

        if (!(event.getReceiver() instanceof Country receiver)) {
            event.setCancelMessage(United.messenger().get("war.invite.receiver-not-country"));
            event.setCancelled(true);
            return;
        }

        var invitingCountry = UnitedLandsDataManager.instance().getCountry(event.getInviter().getFactionLeaderId());
        if (invitingCountry == null || !TreatyManager.instance().haveTreaty(invitingCountry, receiver, TreatyType.ALLIANCE)) {
            event.setCancelMessage(United.messenger().get("war.invite.alliance-required"));
            event.setCancelled(true);
            return;
        }

        validateNoTreatyWithEnemies(event, receiver);
    }

    private void validateNoTreatyWithEnemies(WarInviteEvent event, Country receiver) {
        for (var faction : event.getWar().getWarFactions()) {
            if (faction.equals(event.getInviter()))
                continue;
            for (var enemyCountry : faction.getCountries()) {
                if (TreatyManager.instance().haveAnyTreaty(enemyCountry, receiver)) {
                    event.setCancelMessage(United.messenger().get("war.invite.treaty-with-enemy"));
                    event.setCancelled(true);
                    return;
                }
            }
        }
    }

    private void validateRevoltInvitation(WarInviteEvent event) {
        if (event.getReceiver() instanceof Country receiver)
            validateNoTreatyWithEnemies(event, receiver);
    }
}
