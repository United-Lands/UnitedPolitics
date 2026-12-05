package org.unitedlands.politics.commands.diplomacy.treaty;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.politics.commands.CmdDiplomacy;
import org.unitedlands.registrars.command.UnitedCommandExecutor;

@UnitedSubCommand (
    parent = CmdDiplomacy.class,
    name = "treaty",
    description = "Command for treaty diplomacy actions",
    usage = "/diplomacy treaty <command> <args>"
)

public class CmdDiplomacyTreaty implements UnitedCommandExecutor {

    @Override
    public void handleCommand(CommandSender sender, String[] args) {
    }

}
