package org.unitedlands.politics.classes.commandhandlers;

import java.util.List;
import java.util.regex.Pattern;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.unitedlands.politics.managers.ReputationManager;
import org.unitedlands.politics.managers.TreatyManager;
import org.unitedlands.politics.models.Treaty;
import org.unitedlands.unitedlands.UnitedLands;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.utils.United;

public class TreatyCommandHandler extends DiplomacyCommandHandler {

    private static final Pattern NAME_PATTERN = Pattern.compile("[\\p{L}\\p{N}_\\-]{1,64}");

    protected static final String PERMISSION = "politics.treaty";

    protected DiplomacyCommandHandlerContext validateTreaty(CommandSender sender) {
        return validate(sender, PERMISSION, true);
    }

    protected DiplomacyCommandHandlerContext validateTreaty(CommandSender sender, boolean notify) {
        return validate(sender, PERMISSION, notify);
    }

    protected boolean revalidateTreaty(DiplomacyCommandHandlerContext context, CommandSender recipient) {
        return revalidate(context, PERMISSION, recipient);
    }

    protected boolean canManageTreaties(Player player, Country country) {
        return holdsPermissionIn(player, country, PERMISSION);
    }

    protected List<String> getFoundedTreatyNames(CommandSender sender) {
        var context = validateTreaty(sender, false);
        if (context == null)
            return null;
        return TreatyManager.instance().getFoundedTreaties(context.country()).stream().map(Treaty::getName).toList();
    }

    protected Treaty findFoundedTreaty(CommandSender sender, Country country, String name) {
        var treaty = TreatyManager.instance().getTreaty(name);
        if (treaty == null) {
            United.messenger().send(sender, "errors.treaty.unknown-treaty", name);
            return null;
        }
        if (!treaty.isFounder(country)) {
            United.messenger().send(sender, "errors.treaty.not-founder", treaty.getCleanName());
            return null;
        }
        return treaty;
    }

    protected Treaty refetchFoundedTreaty(Treaty treaty, DiplomacyCommandHandlerContext context, CommandSender recipient) {
        var current = TreatyManager.instance().getTreaty(treaty.getUuid());
        if (current == null || !current.isFounder(context.country())) {
            United.messenger().send(recipient, "confirmation.conditions-changed", UnitedLands.instance());
            return null;
        }
        return current;
    }

    protected boolean checkName(CommandSender recipient, String name) {
        if (!NAME_PATTERN.matcher(name).matches()) {
            United.messenger().send(recipient, "errors.treaty.invalid-name", name);
            return false;
        }
        if (TreatyManager.instance().isNameTaken(name)) {
            United.messenger().send(recipient, "errors.treaty.name-exists", name);
            return false;
        }
        return true;
    }

    protected boolean checkTreatyLimit(CommandSender recipient, Country country) {
        var max = TreatyManager.instance().getMaxTreaties(country);
        if (TreatyManager.instance().getTreaties(country).size() >= max) {
            United.messenger().send(recipient, "errors.treaty.max-treaties", country.getDisplayName(), String.valueOf(max));
            return false;
        }
        return true;
    }

    protected boolean checkNotDissolving(CommandSender recipient, Treaty treaty) {
        if (treaty.isDissolving()) {
            United.messenger().send(recipient, "errors.treaty.dissolving", treaty.getCleanName());
            return false;
        }
        return true;
    }

    protected boolean checkNotEnding(CommandSender recipient, Treaty treaty, Country country) {
        if (!checkNotDissolving(recipient, treaty))
            return false;
        if (treaty.hasPendingExit(country)) {
            United.messenger().send(recipient, "errors.treaty.exit-pending", country.getDisplayName(), treaty.getCleanName());
            return false;
        }
        return true;
    }

    protected Player findTreatyManager(CommandSender recipient, Country country) {
        var player = findPermissionHolder(country, PERMISSION);
        if (player == null)
            United.messenger().send(recipient, "errors.treaty.target-unavailable", country.getDisplayName());
        return player;
    }

    protected void applyPenalty(Country observer, Country subject, String key) {
        var entry = ReputationManager.instance().getOrCreateReputationScoreEntry(observer.getUuid(), subject.getUuid(), key);
        if (entry != null) {
            ReputationManager.instance().resetToDefault(entry);
            ReputationManager.instance().addOrUpdateReputationScoreEntry(entry);
        }
    }

}
