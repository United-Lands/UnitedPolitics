package org.unitedlands.politics.models;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;

import org.unitedlands.libs.ormlite.field.DataType;
import org.unitedlands.libs.ormlite.field.DatabaseField;
import org.unitedlands.politics.classes.configs.UnitedPoliticsConfig;
import org.unitedlands.classes.database.Identifiable;

public class Treaty implements Identifiable {

    @DatabaseField(id = true, width = 36, canBeNull = false)
    private UUID id;

    @DatabaseField(canBeNull = false)
    private Long timestamp;

    @DatabaseField(dataType = DataType.ENUM_STRING, canBeNull = false)
    private TreatyType type;

    @DatabaseField(canBeNull = false, width = 128)
    private String name;

    @DatabaseField(width = 36, canBeNull = false, columnName = "founder_id")
    private UUID founderId;

    @DatabaseField(canBeNull = false, dataType = DataType.LONG_STRING)
    private String members_serialized;

    private transient Set<UUID> memberIds;

    @DatabaseField(canBeNull = true, dataType = DataType.LONG_STRING, columnName = "pending_exits_serialized")
    private String pendingExitsSerialized;

    private transient Map<UUID, Integer> pendingExits;

    @DatabaseField(canBeNull = true, columnName = "dissolve_in_days")
    private Integer dissolveInDays;

    @Override
    public UUID getUuid() {
        return id;
    }

    @Override
    public void setUuid(UUID id) {
        this.id = id;
    }

    public Long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Long timestamp) {
        this.timestamp = timestamp;
    }

    public UUID getFounderId() {
        return founderId;
    }

    public void setFounderId(UUID founderId) {
        this.founderId = founderId;
    }

    public boolean isFounder(Country country) {
        return country != null && country.getUuid().equals(founderId);
    }

    public Country getFounder() {
        if (founderId == null)
            return null;
        return UnitedLandsDataManager.instance().getCountry(founderId);
    }

    public void setFounder(Country founder) {
        this.founderId = founder != null ? founder.getUuid() : null;
    }

    public TreatyType getType() {
        return type;
    }

    public void setType(TreatyType type) {
        this.type = type;
    }

    public String getName() {
        return name;
    }

    public String getCleanName() {
        return name.replace("_", " ");
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getMembers_serialized() {
        return members_serialized;
    }

    public void setMembers_serialized(String members_serialized) {
        this.members_serialized = members_serialized;
        this.memberIds = null;
    }

    private Set<UUID> memberIdSet() {
        if (memberIds == null)
            memberIds = UuidSerialization.parseSet(members_serialized);
        return memberIds;
    }

    public Set<UUID> getMemberIds() {
        return Collections.unmodifiableSet(memberIdSet());
    }

    public int getMemberCount() {
        return memberIdSet().size();
    }

    public Set<Country> getMembers() {
        var dataManager = UnitedLandsDataManager.instance();
        Set<Country> result = new HashSet<>();
        for (var id : memberIdSet()) {
            var country = dataManager.getCountry(id);
            if (country != null)
                result.add(country);
        }
        return result;
    }

    public boolean hasMember(Country country) {
        return country != null && memberIdSet().contains(country.getUuid());
    }

    public void addMember(Country country) {
        if (memberIdSet().add(country.getUuid()))
            members_serialized = UuidSerialization.joinSet(memberIds);
    }

    public void removeMember(Country country) {
        removeMember(country.getUuid());
    }

    public void removeMember(UUID countryId) {
        if (memberIdSet().remove(countryId))
            members_serialized = UuidSerialization.joinSet(memberIds);
        clearPendingExit(countryId);
    }

    private Map<UUID, Integer> pendingExitMap() {
        if (pendingExits == null)
            pendingExits = UuidSerialization.parseIntMap(pendingExitsSerialized);
        return pendingExits;
    }

    private void writePendingExits() {
        pendingExitsSerialized = pendingExits.isEmpty() ? null : UuidSerialization.joinIntMap(pendingExits);
    }

    public Map<UUID, Integer> getPendingExits() {
        return Collections.unmodifiableMap(pendingExitMap());
    }

    public boolean hasPendingExit(Country country) {
        return country != null && pendingExitMap().containsKey(country.getUuid());
    }

    public Integer getPendingExitDays(Country country) {
        return country == null ? null : pendingExitMap().get(country.getUuid());
    }

    public void setPendingExit(Country country, int days) {
        pendingExitMap().put(country.getUuid(), days);
        writePendingExits();
    }

    public void clearPendingExit(UUID countryId) {
        if (pendingExitMap().remove(countryId) != null)
            writePendingExits();
    }

    public Integer getDissolveInDays() {
        return dissolveInDays;
    }

    public void setDissolveInDays(Integer dissolveInDays) {
        this.dissolveInDays = dissolveInDays;
    }

    public boolean isDissolving() {
        return dissolveInDays != null;
    }

    public List<UUID> advancePendingExits() {
        List<UUID> due = new ArrayList<>();
        if (pendingExitMap().isEmpty())
            return due;
        for (var entry : pendingExits.entrySet()) {
            int remaining = entry.getValue() - 1;
            entry.setValue(remaining);
            if (remaining <= 0)
                due.add(entry.getKey());
        }
        writePendingExits();
        return due;
    }

    public double getCostModifier() {
        return switch (getType()) {
            case TRADE -> UnitedPoliticsConfig.get().costModifiers().tradeTreaty();
            case NON_AGGRESSION -> UnitedPoliticsConfig.get().costModifiers().napTreaty();
            case ALLIANCE -> UnitedPoliticsConfig.get().costModifiers().allianceTreaty();
            default -> 0d;
        };
    }

    public double getCostFor(Country country) {
        double cost = 0d;
        for (var member : getMembers()) {
            if (member.getUuid().equals(country.getUuid()))
                continue;
            cost += member.getUlcinc();
        }
        return cost * getCostModifier();
    }

    public double getCostForWith(Country country, Country additionalMember) {
        double cost = getCostFor(country);
        if (additionalMember != null && !hasMember(additionalMember) && !additionalMember.getUuid().equals(country.getUuid()))
            cost += additionalMember.getUlcinc() * getCostModifier();
        return cost;
    }

}
