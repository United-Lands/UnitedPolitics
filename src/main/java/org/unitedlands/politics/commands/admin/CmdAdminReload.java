package org.unitedlands.politics.commands.admin;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.politics.UnitedPolitics;
import org.unitedlands.politics.classes.configs.IntegrationsConfig;
import org.unitedlands.politics.classes.configs.RecordDefinitionConfig;
import org.unitedlands.politics.classes.configs.UnitedPoliticsConfig;
import org.unitedlands.politics.commands.CmdAdmin;
import org.unitedlands.politics.managers.ReputationManager;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.registrars.messages.UnitedMessagesRegistrar;
import org.unitedlands.utils.United;


@UnitedSubCommand (
    parent = CmdAdmin.class,
    name = "reload"
)
public class CmdAdminReload implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        United.logger().info("Reloading configs...", "UnitedPolitics");

        UnitedMessagesRegistrar.reload(UnitedPolitics.instance());
        UnitedPoliticsConfig.get().reload();
        UnitedPolitics.instance().registerGeopolAttributes();
        RecordDefinitionConfig.get().reload();
        IntegrationsConfig.get().reload();
        
        United.logger().info("Loading database entries...", "UnitedPolitics");

        ReputationManager.instance().flush();
        UnitedPolitics.instance().getDatabaseManager().awaitPendingWrites();

        if (!UnitedPolitics.instance().loadData()) {
            United.logger().error("Reload incomplete: some data could not be loaded, the previous data is still in use.", "UnitedPolitics");
            United.messenger().send(sender, "errors.general.reload-load-failed");
            return;
        }

        United.logger().info("Done.", "UnitedPolitics");

        United.messenger().send(sender, "reload");

    }



}
