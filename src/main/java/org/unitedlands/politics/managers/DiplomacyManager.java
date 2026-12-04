package org.unitedlands.politics.managers;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

import org.unitedlands.politics.classes.configs.UnitedPoliticsConfig;
import org.unitedlands.politics.models.DiplomacyRecord;
import org.unitedlands.unitedlands.classes.Citizen;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.utils.United;

public class DiplomacyManager {
    private static DiplomacyManager instance;

    public static DiplomacyManager instance() {
        return instance;
    }

    private final DatabaseManager databaseManager;
    private Map<UUID, DiplomacyRecord> diplomacyRecords = new HashMap<>();

    public DiplomacyManager(DatabaseManager databaseManager) {
        instance = this;
        this.databaseManager = databaseManager;
    }

    public boolean loadDiplomacyRecords() {

        var service = databaseManager.getDiplomacyRecordService();
        try {
            var entries = service.loadAllAsync().get();
            if (entries == null) {
                United.logger().error("Failed to load diplomacy records, keeping the current data.", "UnitedPolitics");
                return false;
            }
            Map<UUID, DiplomacyRecord> loadedRecords = new HashMap<>();
            for (var entry : entries) {
                loadedRecords.put(entry.getUuid(), entry);
            }
            diplomacyRecords = loadedRecords;
            United.logger().info("Loaded " + entries.size() + " diplomacy records to memory.", "UnitedPolitics");
            return true;
        } catch (InterruptedException | ExecutionException e) {
            if (e instanceof InterruptedException)
                Thread.currentThread().interrupt();
            United.logger().error("Failed to load diplomacy records: " + e.getMessage(), "UnitedPolitics");
            return false;
        }

    }

    public record DiplomacyPoints(double capacity, double ambassadors, double embargoes, double treaties) {
        public double spent() {
            return ambassadors + embargoes + treaties;
        }

        public double remaining() {
            return capacity - spent();
        }
    }

    public DiplomacyPoints getDiplomacyPoints(Country country) {
        double ambassadorPoints = 0d;
        double embargoPoints = 0d;

        var record = getDiplomacyRecord(country);
        if (record != null) {
            for (var assignedCountry : record.getAmbassadors().values()) {
                ambassadorPoints += ambassadorCost(assignedCountry);
            }
            for (var embargoedCountry : record.getEmbargoes()) {
                embargoPoints += embargoCost(embargoedCountry);
            }
        }

        double treatyPoints = 0d;
        for (var treaty : TreatyManager.instance().getTreaties(country)) {
            treatyPoints += treaty.getCostFor(country);
        }

        return new DiplomacyPoints(getDiplomacyCapacity(country), ambassadorPoints, embargoPoints, treatyPoints);
    }

    public double getRemainingDiplomacyPoints(Country country) {
        return getDiplomacyPoints(country).remaining();
    }

    public double ambassadorCost(Country targetCountry) {
        return UnitedPoliticsConfig.get().costModifiers().ambassador() * targetCountry.getUlcinc();
    }

    public double embargoCost(Country targetCountry) {
        return UnitedPoliticsConfig.get().costModifiers().embargo() * targetCountry.getUlcinc();
    }

    private double getDiplomacyCapacity(Country country) {
        var defaults = UnitedPoliticsConfig.get().geopolAttributeDefaults().get("DIPLOMACY");
        var attribute = country.getModifiedAttribute("DIPLOMACY", defaults);
        if (attribute == null) {
            United.logger().warning("No DIPLOMACY attribute for " + country.getName()
                    + " and no default in geopol-attribute-defaults, using a capacity of 0.", "UnitedPolitics");
            return 0d;
        }
        return attribute.getCurrentValue();
    }

    public DiplomacyRecord getDiplomacyRecord(Country country) {
        return diplomacyRecords.get(country.getUuid());
    }

    public DiplomacyRecord getOrCreateDiplomacyRecord(Country country) {
        var record = diplomacyRecords.get(country.getUuid());
        if (record == null)
            record = new DiplomacyRecord(country.getUuid());
        return record;
    }

    public void saveDiplomacyRecord(DiplomacyRecord record) {
        var service = databaseManager.getDiplomacyRecordService();
        if (diplomacyRecords.containsKey(record.getUuid())) {
            diplomacyRecords.put(record.getUuid(), record);
            service.updateAsync(record);
        } else {
            diplomacyRecords.put(record.getUuid(), record);
            service.createAsync(record);
        }
    }

    public void removeDiplomacyRecord(DiplomacyRecord record) {
        var removed = diplomacyRecords.remove(record.getUuid());
        if (removed != null)
            databaseManager.getDiplomacyRecordService().deleteAsync(removed);
    }

    public void removeEverythingFor(Country country) {
        var ownRecord = diplomacyRecords.get(country.getUuid());
        if (ownRecord != null)
            removeDiplomacyRecord(ownRecord);

        for (var record : new ArrayList<>(diplomacyRecords.values())) {
            boolean changed = record.removeEmbargo(country.getUuid());
            changed |= record.removeAmbassadorsIn(country.getUuid());
            if (changed)
                saveDiplomacyRecord(record);
        }
    }

    public void validateAmbassador(Citizen citizen) {
        if (!isAmbassador(citizen))
            return;

        for (var record : new ArrayList<>(diplomacyRecords.values())) {
            if (!record.isAmbassador(citizen))
                continue;

            var citizenCountry = citizen.getCountry();
            if (citizenCountry != null && citizenCountry.getUuid().equals(record.getUuid()))
                continue;

            var targetCountry = record.getAmbassadorCountry(citizen);
            record.removeAmbassador(citizen);
            saveDiplomacyRecord(record);

            if (targetCountry != null) {
                var entry = ReputationManager.instance().getReputationScoreEntryWithKey(targetCountry.getUuid(),
                        record.getUuid(), "ambassador");
                ReputationManager.instance().removeReputationEntry(entry);
            }

            United.logger().info("Removed ambassador " + citizen.getName()
                    + " because they are no longer a citizen of the sending country.", "UnitedPolitics");
        }
    }

    public boolean embargoExists(Country country, Country targetCountry) {
        var record = diplomacyRecords.get(country.getUuid());
        return record != null && record.isOnEmbargo(targetCountry);
    }

    public boolean isAmbassador(Citizen citizen) {
        return diplomacyRecords.values().stream().anyMatch(r -> r.isAmbassador(citizen));
    }

    public boolean hasAmbassador(Country country, Country targetCountry) {
        var record = diplomacyRecords.get(country.getUuid());
        return record != null && record.hasAmbassadorIn(targetCountry);
    }

}
