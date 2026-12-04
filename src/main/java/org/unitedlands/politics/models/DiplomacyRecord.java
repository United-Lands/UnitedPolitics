package org.unitedlands.politics.models;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.unitedlands.libs.ormlite.field.DataType;
import org.unitedlands.libs.ormlite.field.DatabaseField;
import org.unitedlands.politics.managers.DiplomacyManager;
import org.unitedlands.classes.database.Identifiable;
import org.unitedlands.unitedlands.classes.Citizen;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;

public class DiplomacyRecord implements Identifiable {

    @DatabaseField(id = true, width = 36, canBeNull = false)
    private UUID id;


    @DatabaseField(dataType = DataType.LONG_STRING, columnName = "embargoes_serialized")
    private String embargoesSerialized;

    @DatabaseField(dataType = DataType.LONG_STRING, columnName = "ambassadors_serialized")
    private String ambassadorsSerialized;

    private transient Set<UUID> embargoIds;
    private transient Map<UUID, UUID> ambassadorIds;

    public DiplomacyRecord() {
    }

    public DiplomacyRecord(UUID id) {
        this.id = id;
    }

    @Override 
    public UUID getUuid() {
        return id;
    }

    @Override 
    public void setUuid(UUID id) {
        this.id = id;
    }


    public String getEmbargoesSerialized() {
        return embargoesSerialized;
    }

    public void setEmbargoesSerialized(String embargoesSerialized) {
        this.embargoesSerialized = embargoesSerialized;
        this.embargoIds = null;
    }

    private Set<UUID> embargoIdSet() {
        if (embargoIds == null)
            embargoIds = UuidSerialization.parseSet(embargoesSerialized);
        return embargoIds;
    }

    private void writeEmbargoes() {
        embargoesSerialized = embargoIds.isEmpty() ? null : UuidSerialization.joinSet(embargoIds);
    }

    public Set<Country> getEmbargoes() {
        var dataManager = UnitedLandsDataManager.instance();
        Set<Country> result = new HashSet<>();
        for (var id : embargoIdSet()) {
            var country = dataManager.getCountry(id);
            if (country != null)
                result.add(country);
        }
        return result;
    }

    public boolean isOnEmbargo(Country country) {
        return country != null && embargoIdSet().contains(country.getUuid());
    }

    public void addEmbargo(Country country) {
        if (embargoIdSet().add(country.getUuid()))
            writeEmbargoes();
    }

    public void removeEmbargo(Country country) {
        removeEmbargo(country.getUuid());
    }

    public boolean removeEmbargo(UUID countryId) {
        if (!embargoIdSet().remove(countryId))
            return false;
        writeEmbargoes();
        return true;
    }

    public String getAmbassadorsSerialized() {
        return ambassadorsSerialized;
    }

    public void setAmbassadorsSerialized(String ambassadorsSerialized) {
        this.ambassadorsSerialized = ambassadorsSerialized;
        this.ambassadorIds = null;
    }

    private Map<UUID, UUID> ambassadorIdMap() {
        if (ambassadorIds == null)
            ambassadorIds = UuidSerialization.parseMap(ambassadorsSerialized);
        return ambassadorIds;
    }

    private void writeAmbassadors() {
        ambassadorsSerialized = ambassadorIds.isEmpty() ? null : UuidSerialization.joinMap(ambassadorIds);
    }

    public Map<Citizen, Country> getAmbassadors() {
        var dataManager = UnitedLandsDataManager.instance();
        Map<Citizen, Country> result = new LinkedHashMap<>();
        for (var entry : ambassadorIdMap().entrySet()) {
            var citizen = dataManager.getCitizen(entry.getKey());
            var country = dataManager.getCountry(entry.getValue());
            if (citizen != null && country != null)
                result.put(citizen, country);
        }
        return result;
    }

    public boolean isAmbassador(Citizen citizen) {
        return citizen != null && ambassadorIdMap().containsKey(citizen.getUuid());
    }

    public boolean hasAmbassadorIn(Country targetCountry) {
        return targetCountry != null && ambassadorIdMap().containsValue(targetCountry.getUuid());
    }

    public Country getAmbassadorCountry(Citizen citizen) {
        if (citizen == null)
            return null;
        var countryId = ambassadorIdMap().get(citizen.getUuid());
        return countryId != null ? UnitedLandsDataManager.instance().getCountry(countryId) : null;
    }

    public void addAmbassador(Citizen citizen, Country country) {
        ambassadorIdMap().put(citizen.getUuid(), country.getUuid());
        writeAmbassadors();
    }

    public void removeAmbassador(Citizen citizen) {
        if (ambassadorIdMap().remove(citizen.getUuid()) != null)
            writeAmbassadors();
    }

    public boolean removeAmbassadorsIn(UUID countryId) {
        if (!ambassadorIdMap().values().removeIf(countryId::equals))
            return false;
        writeAmbassadors();
        return true;
    }

    public void save() {
        DiplomacyManager.instance().saveDiplomacyRecord(this);
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + ((id == null) ? 0 : id.hashCode());
        return result;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        if (obj == null)
            return false;
        if (getClass() != obj.getClass())
            return false;
        DiplomacyRecord other = (DiplomacyRecord) obj;
        if (id == null) {
            if (other.id != null)
                return false;
        } else if (!id.equals(other.id))
            return false;
        return true;
    }


}
