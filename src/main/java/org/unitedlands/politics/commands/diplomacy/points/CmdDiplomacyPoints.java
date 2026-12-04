package org.unitedlands.politics.commands.diplomacy.points;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.politics.classes.commandhandlers.DiplomacyCommandHandler;
import org.unitedlands.politics.classes.configs.UnitedPoliticsConfig;
import org.unitedlands.politics.commands.CmdDiplomacy;
import org.unitedlands.politics.managers.DiplomacyManager;
import org.unitedlands.politics.managers.TreatyManager;
import org.unitedlands.politics.utils.ColorFormatter;
import org.unitedlands.utils.United;

@UnitedSubCommand (
    parent = CmdDiplomacy.class,
    name = "points",
    description = "Command for diplomacy points display",
    usage = "/diplomacy points",
    playerOnly = true
)

public class CmdDiplomacyPoints extends DiplomacyCommandHandler {

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        var context = validate(sender, null);
        if (context == null)
            return;

        United.messenger().send(sender, "points.header", context.country().getDisplayName());

        var diplomacyPoints = context.country().getModifiedAttribute("DIPLOMACY", UnitedPoliticsConfig.get().geopolAttributeDefaults().get("DIPLOMACY"));
        
        United.messenger().send(sender, "points.capacity", ColorFormatter.getAmountColored(diplomacyPoints.getCurrentValue()));
        United.messenger().send(sender, "points.spending");
        
        double spentPoints = 0d;

        var modifiers = UnitedPoliticsConfig.get().costModifiers();

        var record = DiplomacyManager.instance().getDiplomacyRecord(context.country());
        if (record != null) {

            var ambassadors = record.getAmbassadors();
            var spentAmbassadorPoints = 0d;
            for (var assignedCountry : ambassadors.values()) {
                spentAmbassadorPoints += modifiers.ambassador() * assignedCountry.getUlcinc();
                spentPoints += modifiers.ambassador() * assignedCountry.getUlcinc();
            }
            United.messenger().send(sender, "points.ambassadors", ColorFormatter.getAmountColored(spentAmbassadorPoints * -1));

            var embargoes = record.getEmbargoes();
            var spentEmbargoPoints = 0d;
            for (var embargoedCountry : embargoes) {
                spentEmbargoPoints += modifiers.embargo() * embargoedCountry.getUlcinc();
                spentPoints += modifiers.embargo() * embargoedCountry.getUlcinc();
            }
            United.messenger().send(sender, "points.embargoes", ColorFormatter.getAmountColored(spentEmbargoPoints * -1));
        }

        var treaties = TreatyManager.instance().getTreaties(context.country());
        var spentTreatyPoints = 0d;
        for (var treaty : treaties) {
            var cost = treaty.getCostFor(context.country());
            spentTreatyPoints += cost;
            spentPoints += cost;
        }
        United.messenger().send(sender, "points.treaties", ColorFormatter.getAmountColored(spentTreatyPoints * -1));

        var remaining = diplomacyPoints.getCurrentValue() - spentPoints;

        United.messenger().send(sender, "points.available", ColorFormatter.getAmountColored(remaining));
    }


}
