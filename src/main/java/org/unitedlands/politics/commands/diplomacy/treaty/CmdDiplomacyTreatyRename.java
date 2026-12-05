package org.unitedlands.politics.commands.diplomacy.treaty;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.politics.classes.commandhandlers.TreatyCommandHandler;
import org.unitedlands.politics.managers.TreatyManager;
import org.unitedlands.utils.United;

@UnitedSubCommand (
    parent = CmdDiplomacyTreaty.class,
    name = "rename",
    description = "Command for renaming treaties",
    usage = "/diplomacy treaty rename <treaty> <new_name>"
)

public class CmdDiplomacyTreatyRename extends TreatyCommandHandler {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        return switch (args.length) {
            case 1 -> getFoundedTreatyNames(sender);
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

        var newName = args[1];
        if (!checkName(sender, newName))
            return;

        var oldName = treaty.getCleanName();
        treaty.setName(newName);
        TreatyManager.instance().updateTreaty(treaty);

        United.messenger().broadcast("success.treaty.broadcast-renamed", oldName, treaty.getCleanName());
    }

}
