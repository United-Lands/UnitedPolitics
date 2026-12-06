package org.unitedlands.politics.managers;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

import org.bukkit.entity.Player;
import org.unitedlands.politics.classes.configs.UnitedPoliticsConfig;
import org.unitedlands.politics.models.Treaty;
import org.unitedlands.politics.models.TreatyType;
import org.unitedlands.unitedlands.classes.BankRecordTransactionType;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.classes.configs.UnitedLandsConfig;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.unitedlands.managers.UnitedLandsEconomyManager;
import org.unitedlands.unitedlands.schedulers.NewDayScheduler;
import org.unitedlands.utils.United;

public class TreatyManager {

    private static TreatyManager instance;

    public static TreatyManager instance() {
        return instance;
    }

    private final DatabaseManager databaseManager;

    private Map<UUID, Treaty> treaties = new HashMap<>();

    public TreatyManager(DatabaseManager databaseManager) {
        instance = this;
        this.databaseManager = databaseManager;
    }

    // Treaties

    public boolean loadTreaties() {

        var service = databaseManager.getTreatyService();
        try {
            var entries = service.loadAllAsync().get();
            if (entries == null) {
                United.logger().error("Failed to load treaties, keeping the current data.", "UnitedPolitics");
                return false;
            }
            Map<UUID, Treaty> loadedTreaties = new HashMap<>();
            for (var entry : entries) {
                loadedTreaties.put(entry.getUuid(), entry);
            }
            treaties = loadedTreaties;
            United.logger().info("Loaded " + entries.size() + " treaties to memory.", "UnitedPolitics");
            return true;
        } catch (InterruptedException | ExecutionException e) {
            if (e instanceof InterruptedException)
                Thread.currentThread().interrupt();
            United.logger().error("Failed to load treaties: " + e.getMessage(), "UnitedPolitics");
            return false;
        }
    }

    public void addTreaty(Treaty treaty) {
        treaties.put(treaty.getUuid(), treaty);
        databaseManager.getTreatyService().createAsync(treaty);
    }

    public void updateTreaty(Treaty treaty) {
        treaties.put(treaty.getUuid(), treaty);
        databaseManager.getTreatyService().updateAsync(treaty);
    }

    public Treaty getTreaty(UUID uuid) {
        return treaties.get(uuid);
    }

    public Treaty getTreaty(String name) {
        return treaties.values().stream().filter(t -> t.getName().equals(name)).findFirst().orElse(null);
    }

    public Collection<Treaty> getTreaties() {
        return treaties.values();
    }

    public List<String> getTreatyNames() {
        return treaties.values().stream().map(t -> t.getName()).toList();
    }

    public List<Treaty> getTreaties(Country country) {
        return treaties.values().stream().filter(t -> t.hasMember(country)).toList();
    }

    public List<Treaty> getTreaties(Country country, TreatyType type) {
        return treaties.values().stream().filter(t -> t.getType() == type && t.hasMember(country)).toList();
    }

    public void removeTreaty(Treaty treaty) {
        treaties.remove(treaty.getUuid());
        databaseManager.getTreatyService().deleteAsync(treaty);
    }

    public void removeEverythingFor(Country country) {
        var treaties = getTreaties(country);

        List<Treaty> treatiesToRemove = new ArrayList<>();
        for (var treaty : treaties) {
            if (treaty.isFounder(country)) {
                treatiesToRemove.add(treaty);
            } else if (treaty.hasMember(country)) {
                treaty.removeMember(country.getUuid());
                if (treaty.getMemberCount() <= 1) {
                    treatiesToRemove.add(treaty);
                } else {
                    updateTreaty(treaty);
                }
            }
        }

        for (var treatyToRemove : treatiesToRemove) {
            removeTreaty(treatyToRemove);
        }
    }

    public List<Treaty> getFoundedTreaties(Country country) {
        return treaties.values().stream().filter(t -> t.isFounder(country)).toList();
    }

    public boolean isNameTaken(String name) {
        return treaties.values().stream().anyMatch(t -> t.getName().equalsIgnoreCase(name));
    }

    public int getMaxTreaties(Country country) {
        return getAttributeValue(country, "MAX_TREATIES");
    }

    public int getMaxTreatyMembers(Country country) {
        return getAttributeValue(country, "MAX_TREATY_MEMBERS");
    }

    private int getAttributeValue(Country country, String key) {
        var defaults = UnitedPoliticsConfig.get().geopolAttributeDefaults().get(key);
        var attribute = country.getModifiedAttribute(key, defaults);
        if (attribute == null) {
            United.logger().warning("No " + key + " attribute for " + country.getName()
                    + " and no default in geopol-attribute-defaults, using a value of 0.", "UnitedPolitics");
            return 0;
        }
        return (int) Math.floor(attribute.getCurrentValue());
    }

    public int getNoticeDays(TreatyType type) {
        var periods = UnitedPoliticsConfig.get().treatyNoticePeriods();
        int days = switch (type) {
            case TRADE -> periods.tradeTreaty();
            case NON_AGGRESSION -> periods.napTreaty();
            case ALLIANCE -> periods.allianceTreaty();
            default -> 0;
        };
        return Math.max(0, days);
    }

    public String describeNoticePeriod(int days) {
        var newDay = UnitedLandsConfig.get().general().newDay();
        var scheduler = NewDayScheduler.instance();
        if (!newDay.useInterval() && scheduler != null) {
            try {
                long seconds = scheduler.getSecondsUntilTime(newDay.newDayTime()) + (days - 1) * 86400L;
                return United.messenger().get("treaty.notice-exact", String.valueOf(days),
                        United.formatter().formatDuration(seconds * 1000L));
            } catch (IllegalArgumentException ex) {
                United.logger().warning("Could not determine the time of the next new day: " + ex.getMessage(), "UnitedPolitics");
            }
        }
        return United.messenger().get("treaty.notice-range", String.valueOf(days), String.valueOf(days - 1));
    }

    public void processNoticePeriods() {
        for (var treaty : new ArrayList<>(treaties.values())) {

            if (treaty.isDissolving()) {
                int remaining = treaty.getDissolveInDays() - 1;
                if (remaining <= 0) {
                    removeTreaty(treaty);
                    United.messenger().broadcast("success.treaty.broadcast-deleted", treaty.getCleanName());
                    continue;
                }
                treaty.setDissolveInDays(remaining);
                updateTreaty(treaty);
            }

            if (treaty.getPendingExits().isEmpty())
                continue;

            var dataManager = UnitedLandsDataManager.instance();
            for (var countryId : treaty.advancePendingExits()) {
                treaty.removeMember(countryId);
                var country = dataManager.getCountry(countryId);
                if (country != null)
                    United.messenger().broadcast("success.treaty.broadcast-exit-complete", country.getDisplayName(), treaty.getCleanName());
            }
            updateTreaty(treaty);
        }
    }

    public boolean haveAnyTreaty(Country first, Country second) {
        return treaties.values().stream().anyMatch(t -> t.hasMember(first) && t.hasMember(second));
    }


    public boolean haveTreaty(Country first, Country second, TreatyType type) {
        return treaties.values().stream().anyMatch(t -> t.hasMember(first) && t.hasMember(second) && t.getType() == type);
    }


    // Mechanics

    public static boolean isValidPaymentAmount(double amount) {
        return Double.isFinite(amount) && amount > 0;
    }

    public boolean payTribute(GeopolObject payer, GeopolObject receiver, double amount, Player player) {

        if (!isValidPaymentAmount(amount)) {
            United.logger().warning("Rejected invalid tribute amount " + amount + " from " + payer.getName(), "UnitedPolitics");
            return false;
        }

        if (payer.getUuid().equals(receiver.getUuid())) {
            United.logger().warning("Rejected tribute from " + payer.getName() + " to itself.", "UnitedPolitics");
            return false;
        }

        var sourceBalance = payer.getBalance();
        if (sourceBalance < amount) {
            United.logger().info("Bank account of " + payer.getName() + " too low.", "UnitedPolitics");
            return false;
        }

        var tributeConfig = UnitedPoliticsConfig.get().actions().tribute();
        String moneyLogReasonSource = tributeConfig.moneyLogReasonSource();
        String moneyLogReasonTarget = tributeConfig.moneyLogReasonTarget();

        var economy = UnitedLandsEconomyManager.instance();

        if (!withdraw(payer, amount, moneyLogReasonSource + receiver.getName())) {
            United.logger().warning("Failed to withdraw tribute from account of " + payer.getName(), "UnitedPolitics");
            return false;
        }

        boolean deposited;
        try {
            deposited = economy.deposit(receiver.getUuid(), amount, BankRecordTransactionType.DIPLOMACY,
                    moneyLogReasonTarget + payer.getName());
        } catch (Exception ex) {
            deposited = false;
        }

        if (!deposited) {
            United.logger().error("Failed to deposit tribute to account of " + receiver.getName()
                    + ", refunding " + payer.getName(), "UnitedPolitics");
            refund(payer, amount, moneyLogReasonSource + receiver.getName());
            return false;
        }

        double repPerUnit = tributeConfig.reputationPerMoneyUnit();
        double modifier = repPerUnit * amount;

        ReputationManager.instance().handleReputationChange(receiver, payer, modifier, "paid-tribute", player, false);
        ReputationManager.instance().flush();

        return true;
    }

    public boolean payPropaganda(GeopolObject payer, GeopolObject target, double amount, Player player) {

        if (!isValidPaymentAmount(amount)) {
            United.logger().warning("Rejected invalid propaganda amount " + amount + " from " + payer.getName(), "UnitedPolitics");
            return false;
        }

        if (payer.getUuid().equals(target.getUuid())) {
            United.logger().warning("Rejected propaganda from " + payer.getName() + " against itself.", "UnitedPolitics");
            return false;
        }

        var sourceBalance = payer.getBalance();
        if (sourceBalance < amount) {
            United.logger().info("Bank account of " + payer.getName() + " too low.", "UnitedPolitics");
            return false;
        }

        String moneyLogReasonSource = UnitedPoliticsConfig.get().actions().propaganda().moneyLogReasonSource();

        if (!withdraw(payer, amount, moneyLogReasonSource + target.getName())) {
            United.logger().warning("Failed to withdraw propaganda investment from account of " + payer.getName(), "UnitedPolitics");
            return false;
        }

        double repPerUnit = UnitedPoliticsConfig.get().actions().propaganda().reputationPerMoneyUnit();
        double modifier = repPerUnit * amount;

        ReputationManager.instance().handleReputationChange(payer, target, modifier, "paid-propaganda", player, false);
        ReputationManager.instance().flush();

        return true;
    }

    private boolean withdraw(GeopolObject payer, double amount, String reason) {
        try {
            return UnitedLandsEconomyManager.instance().withdraw(payer.getUuid(), amount,
                    BankRecordTransactionType.DIPLOMACY, reason);
        } catch (Exception ex) {
            return false;
        }
    }

    private void refund(GeopolObject payer, double amount, String reason) {
        boolean refunded;
        try {
            refunded = UnitedLandsEconomyManager.instance().deposit(payer.getUuid(), amount,
                    BankRecordTransactionType.DIPLOMACY, "Refund: " + reason);
        } catch (Exception ex) {
            refunded = false;
        }
        if (!refunded) {
            United.logger().error("Failed to refund " + amount + " to account of " + payer.getName()
                    + ", manual correction required.", "UnitedPolitics");
        }
    }
}
