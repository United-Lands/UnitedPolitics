package org.unitedlands.politics.classes.configs;

import java.util.List;

import org.unitedlands.annotations.UnitedConfig;
import org.unitedlands.annotations.UnitedSection;
import org.unitedlands.annotations.UnitedSetting;
import org.unitedlands.registrars.config.UnitedConfigHandler;
import org.unitedlands.registrars.config.UnitedConfigs;
import org.unitedlands.registrars.config.UnitedDynamicSection;
import org.unitedlands.unitedlands.classes.configs.UnitedLandsConfig.GeopolAttributeDefaults;

@UnitedConfig(file = "config.yml")
public interface UnitedPoliticsConfig extends UnitedConfigHandler {
    static UnitedPoliticsConfig get() { return UnitedConfigs.get(UnitedPoliticsConfig.class); }

    @UnitedSetting(key = "developer-mode", def = "false")
    boolean developerMode();

    @UnitedSection(key = "mysql")
    MysqlSettings mysql();

    @UnitedSetting(key = "write-flush-interval", def = "30")
    long writeFlushInterval();

    @UnitedSection(key = "rep-passthrough-up")
    PassthroughSettings repPassthroughUp();

    @UnitedSection(key = "rep-passthrough-down")
    PassthroughSettings repPassthroughDown();

    @UnitedSetting(key = "rep-passthrough-min-change", def = "0.01")
    double repPassthroughMinChange();

    @UnitedSetting(key = "rep-decay-grace-period", def = "259200")
    long repDecayGracePeriod();

    @UnitedSection(key = "total-reputation")
    TotalReputationSettings totalReputation();

    @UnitedSection(key = "ambassadors")
    AmbassadorSettings ambassadors();

    @UnitedSection(key = "geopol-attribute-defaults")
    UnitedDynamicSection<GeopolAttributeDefaults> geopolAttributeDefaults();
    
    @UnitedSection (key = "actions")
    ActionSettings actions();

    @UnitedSetting(key = "event-keys")
    List<String> eventKeys();

    @UnitedSection (key = "costs-modifiers")
    CostModifiers costModifiers();

    @UnitedSection (key = "treaty-notice-periods")
    TreatyNoticePeriods treatyNoticePeriods();

    record MysqlSettings(
            @UnitedSetting(key = "host",     def = "localhost")     String host,
            @UnitedSetting(key = "port",     def = "3306")          int    port,
            @UnitedSetting(key = "username", def = "unitedlands")   String username,
            @UnitedSetting(key = "password", def = "unitedlands")   String password,
            @UnitedSetting(key = "database", def = "unitedlands")   String database,
            @UnitedSetting(key = "use-ssl", def = "true")           boolean useSsl,
            @UnitedSetting(key = "reset-database-on-start", def = "false") boolean resetDatabaseOnStart
    ) {}

    record TotalReputationSettings(
        @UnitedSetting(key = "low-cap", def = "-200")   double lowCap,
        @UnitedSetting(key = "high-cap", def = "200")   double highCap
    ) { }

    record AmbassadorSettings(
        @UnitedSetting(key = "upkeep", def = "2500")   double upkeep
    ) { }

    record PassthroughSettings(
        @UnitedSetting(key = "enabled", def = "true")   boolean enabled,
        @UnitedSetting(key = "factor", def = "0.5")     double factor
    ) { }

    record ActionSettings(
        @UnitedSection (key = "tribute") TributeSettings tribute,
        @UnitedSection (key = "propaganda") PropagandaSettings propaganda,
        @UnitedSection (key = "killed") KillSettings killed
    ) { }

    record TributeSettings(
        @UnitedSetting(key = "reputation-per-money-unit", def = "0.0001")   double reputationPerMoneyUnit,
        @UnitedSetting(key = "money-log-reason-source", def = "Paid tribute to ")   String moneyLogReasonSource,
        @UnitedSetting(key = "money-log-reason-target", def = "Tribute paid by ")   String moneyLogReasonTarget
    ) { }

    record PropagandaSettings(
        @UnitedSetting(key = "reputation-per-money-unit", def = "-0.0001")   double reputationPerMoneyUnit,
        @UnitedSetting(key = "money-log-reason-source", def = "Paid propaganda against ")   String moneyLogReasonSource
    ) { }

    record KillSettings(
        @UnitedSetting(key = "enabled", def = "true")   boolean enabled,
        @UnitedSetting(key = "blacklisted-worlds")   List<String> blacklistedWorlds,
        @UnitedSetting(key = "amount", def = "-5")   double amount
    ) { }

    record CostModifiers(
        @UnitedSetting(key = "ambassador", def = "0.1")   double ambassador,
        @UnitedSetting(key = "trade-treaty", def = "0.25")   double tradeTreaty,
        @UnitedSetting(key = "nap-treaty", def = "1")   double napTreaty,
        @UnitedSetting(key = "alliance-treaty", def = "2.0")   double allianceTreaty,
        @UnitedSetting(key = "embargo", def = "0.5")   double embargo
    ) { }

    record TreatyNoticePeriods(
        @UnitedSetting(key = "trade-treaty", def = "1")   int tradeTreaty,
        @UnitedSetting(key = "nap-treaty", def = "3")   int napTreaty,
        @UnitedSetting(key = "alliance-treaty", def = "3")   int allianceTreaty
    ) { }


}
