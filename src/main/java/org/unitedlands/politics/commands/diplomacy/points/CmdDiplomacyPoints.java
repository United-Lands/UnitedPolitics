package org.unitedlands.politics.commands.diplomacy.points;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.politics.classes.commandhandlers.DiplomacyCommandHandler;
import org.unitedlands.politics.commands.CmdDiplomacy;
import org.unitedlands.politics.managers.DiplomacyManager;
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

        var points = DiplomacyManager.instance().getDiplomacyPoints(context.country());

        United.messenger().send(sender, "points.capacity", ColorFormatter.getAmountColored(points.capacity()));
        United.messenger().send(sender, "points.spending");

        if (DiplomacyManager.instance().getDiplomacyRecord(context.country()) != null) {
            United.messenger().send(sender, "points.ambassadors", ColorFormatter.getAmountColored(points.ambassadors() * -1));
            United.messenger().send(sender, "points.embargoes", ColorFormatter.getAmountColored(points.embargoes() * -1));
        }
        United.messenger().send(sender, "points.treaties", ColorFormatter.getAmountColored(points.treaties() * -1));

        United.messenger().send(sender, "points.available", ColorFormatter.getAmountColored(points.remaining()));
    }


}
