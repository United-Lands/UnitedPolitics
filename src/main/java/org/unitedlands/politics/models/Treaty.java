package org.unitedlands.politics.models;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.unitedlands.utils.SerializationUtils;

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

    private transient Country founder;
    private transient Set<Country> members;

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
        if (country == null)
            return false;
        return country.equals(getFounder());
    }

    public Country getFounder() {
        if (founder == null && founderId != null)
            founder = UnitedLandsDataManager.instance().getCountry(founderId);
        return founder;
    }

    public void setFounder(Country founder) {
        if (founder != null) {
            this.founder = founder;
            this.founderId = founder.getUuid();
        } else {
            this.founder = null;
            this.founderId = null;
        }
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
    }

    public Set<Country> getMembers() {
        if (members == null) {
            members = new HashSet<>(SerializationUtils.deserializeUuidListToSet(members_serialized,
                    UnitedLandsDataManager.instance()::getCountry));
            members.removeIf(Objects::isNull);
        }
        return members;
    }

    public boolean hasMember(Country country) {
        return getMembers().contains(country);
    }

    public void setMembers(Set<Country> members) {
        this.members = members;
        this.members_serialized = members.stream()
                .map(c -> c.getUuid().toString())
                .collect(Collectors.joining("#"));
    }

    public void clearCachedObjects() {
        this.members = null;
    }

    public void addMember(Country country) {
        var t = new HashSet<>(getMembers());
        t.add(country);
        setMembers(t);
    }

    public void removeMember(Country country) {
        var t = new HashSet<>(getMembers());
        t.remove(country);
        setMembers(t);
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
            if (member.equals(country))
                continue;
            cost += member.getUlcinc();
        }
        return cost * getCostModifier();
    }

}
