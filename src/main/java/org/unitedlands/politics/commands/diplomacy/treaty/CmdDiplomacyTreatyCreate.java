package org.unitedlands.politics.commands.diplomacy.treaty;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.politics.classes.commandhandlers.TreatyCommandHandler;
import org.unitedlands.politics.managers.TreatyManager;
import org.unitedlands.politics.models.Treaty;
import org.unitedlands.politics.models.TreatyType;
import org.unitedlands.utils.United;

@UnitedSubCommand (
    parent = CmdDiplomacyTreaty.class,
    name = "create",
    description = "Command for creating treaties",
    usage = "/diplomacy treaty create <type> <name>"
)

public class CmdDiplomacyTreatyCreate extends TreatyCommandHandler {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        return switch (args.length) {
            case 1 -> Arrays.stream(TreatyType.values()).map(t -> t.toString().toLowerCase(Locale.ROOT)).toList();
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

        TreatyType type;
        try {
            type = TreatyType.valueOf(args[0].toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            United.messenger().send(sender, "errors.treaty.unknown-type", args[0]);
            return;
        }

        var name = args[1];
        if (!checkName(sender, name))
            return;

        if (!checkTreatyLimit(sender, context.country()))
            return;

        var treaty = new Treaty();
        treaty.setUuid(UUID.randomUUID());
        treaty.setTimestamp(System.currentTimeMillis());
        treaty.setType(type);
        treaty.setName(name);
        treaty.setFounder(context.country());
        treaty.addMember(context.country());

        TreatyManager.instance().addTreaty(treaty);

        United.messenger().broadcast("success.treaty.broadcast-create", context.country().getDisplayName(),
                type.toString().toLowerCase(Locale.ROOT).replace("_", "-"), treaty.getCleanName());
    }

}
