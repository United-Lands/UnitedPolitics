package org.unitedlands.politics.commands.admin.treaty.handlers;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.politics.commands.admin.treaty.CmdAdminTreaty;
import org.unitedlands.politics.managers.TreatyManager;
import org.unitedlands.politics.models.Treaty;
import org.unitedlands.politics.models.TreatyType;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;

@UnitedSubCommand(parent = CmdAdminTreaty.class, name = "create", usage = "/upa treaty create <type> <founding_country> <treaty_name>", catchAll = true)
public class CmdAdminTreatyCreate implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        return switch (args.length) {
            case 1 -> Arrays.stream(TreatyType.values()).map(Enum::toString).toList();
            case 2 -> UnitedLandsDataManager.instance().getCountryNames();
            default -> null;
        };
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {
        if (args.length != 3) {
            sendUsage(sender);
            return;
        }

        TreatyType type;
        try {
            type = TreatyType.valueOf(args[0].toUpperCase(Locale.ROOT));
        } catch (Exception ex) {
            United.messenger().send(sender, "errors.treaty.unknown-type", args[0]);
            return;
        }

        var country = UnitedLandsDataManager.instance().getCountry(args[1]);
        if (country == null) {
            United.messenger().send(sender, "errors.general.geopol-obj-not-found", args[1]);
            return;
        }

        var name = args[2];

        if (TreatyManager.instance().getTreaties().stream().anyMatch(t -> t.getName().equalsIgnoreCase(name))) {
            United.messenger().send(sender, "errors.treaty.name-exists", name);
            return;
        }

        var treaty = new Treaty();
        treaty.setUuid(UUID.randomUUID());
        treaty.setTimestamp(System.currentTimeMillis());
        treaty.setType(type);
        treaty.setName(name);
        treaty.setFounder(country);
        treaty.addMember(country);

        TreatyManager.instance().addTreaty(treaty);

        United.messenger().broadcast("success.treaty.broadcast-create", country.getCleanName(), type.toString().toLowerCase(), treaty.getCleanName());

    }

}
