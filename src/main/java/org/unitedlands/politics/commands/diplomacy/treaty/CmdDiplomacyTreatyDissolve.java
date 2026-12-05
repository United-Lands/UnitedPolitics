package org.unitedlands.politics.commands.diplomacy.treaty;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.politics.classes.commandhandlers.TreatyCommandHandler;
import org.unitedlands.politics.managers.TreatyManager;
import org.unitedlands.unitedlands.classes.Confirmation;
import org.unitedlands.utils.United;

@UnitedSubCommand (
    parent = CmdDiplomacyTreaty.class,
    name = "dissolve",
    description = "Command for dissolving treaties",
    usage = "/diplomacy treaty dissolve <treaty>"
)

public class CmdDiplomacyTreatyDissolve extends TreatyCommandHandler {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        return switch (args.length) {
            case 1 -> getFoundedTreatyNames(sender);
            default -> null;
        };
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        if (args.length != 1) {
            sendUsage(sender);
            return;
        }

        var context = validateTreaty(sender);
        if (context == null)
            return;

        var treaty = findFoundedTreaty(sender, context.country(), args[0]);
        if (treaty == null)
            return;

        var confirmation = new Confirmation("treaty-dissolve");
        confirmation.setValidator(() -> revalidateTreaty(context, context.player())
                && refetchFoundedTreaty(treaty, context, context.player()) != null);
        confirmation.setRunnable(() -> {
            var current = TreatyManager.instance().getTreaty(treaty.getUuid());
            if (current == null)
                return;

            TreatyManager.instance().removeTreaty(current);

            United.messenger().broadcast("success.treaty.broadcast-deleted", current.getCleanName());
        })
        .setTitle(United.messenger().get("treaty.confirm-dissolve", treaty.getCleanName()))
        .setSender(context.player())
        .setReceiver(context.player())
        .send();
    }

}
