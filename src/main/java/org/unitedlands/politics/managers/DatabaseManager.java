package org.unitedlands.politics.managers;

import java.sql.SQLException;

import org.unitedlands.politics.classes.configs.UnitedPoliticsConfig;
import org.unitedlands.politics.models.ActorProfile;
import org.unitedlands.politics.models.DiplomacyRecord;
import org.unitedlands.politics.models.ReputationScoreEntry;
import org.unitedlands.politics.models.SchemaVersion;
import org.unitedlands.politics.models.Treaty;
import org.unitedlands.politics.services.ActorProfileService;
import org.unitedlands.politics.services.DiplomacyRecordService;
import org.unitedlands.politics.services.ReputationScoreEntryService;
import org.unitedlands.politics.services.TreatyService;
import org.unitedlands.utils.United;
import org.unitedlands.classes.database.BaseDbService;

import org.unitedlands.libs.ormlite.dao.Dao;
import org.unitedlands.libs.ormlite.dao.DaoManager;
import org.unitedlands.libs.ormlite.jdbc.DataSourceConnectionSource;
import org.unitedlands.libs.ormlite.support.ConnectionSource;
import org.unitedlands.libs.ormlite.table.TableUtils;
import org.unitedlands.libs.zaxxer.hikari.HikariConfig;
import org.unitedlands.libs.zaxxer.hikari.HikariDataSource;

public class DatabaseManager {

    private HikariDataSource hikariDataSource;
    private ConnectionSource connectionSource;

    private ReputationScoreEntryService reputationScoreEntryService;
    private ActorProfileService actorProfileService;
    private TreatyService treatyService;
    private DiplomacyRecordService diplomacyRecordService;

    public boolean initialize() {

        var pluginConfig = UnitedPoliticsConfig.get();
        var mysql = pluginConfig.mysql();

        String host = mysql.host();
        int port = mysql.port();
        String database = mysql.database();
        String username = mysql.username();
        String password = mysql.password();

        String jdbcUrl = String.format(
                "jdbc:mysql://%s:%d/%s?useSSL=%s&serverTimezone=UTC&allowPublicKeyRetrieval=true",
                host,
                port,
                database,
                mysql.useSsl() ? "true" : "false");

        try {

            HikariConfig config = new HikariConfig();
            config.setJdbcUrl(jdbcUrl);
            config.setUsername(username);
            config.setPassword(password);

            // Connection pool settings
            config.setMaximumPoolSize(6);
            config.setMinimumIdle(2);
            config.setIdleTimeout(600000); // 10 minutes
            config.setMaxLifetime(1800000); // 30 minutes
            config.setConnectionTimeout(5000); // 5 seconds
            config.setValidationTimeout(3000); // 3 seconds

            // Validation query
            config.setConnectionTestQuery("SELECT 1");
            config.setLeakDetectionThreshold(15000); // Warn if connection held 15+ seconds

            hikariDataSource = new HikariDataSource(config);
            connectionSource = new DataSourceConnectionSource(hikariDataSource, jdbcUrl);

            United.logger().info("Connected to MySQL database with HikariCP.", "UnitedPolitics");

            if (mysql.resetDatabaseOnStart()) {
                United.logger().warning("**************************************************************", "UnitedPolitics");
                United.logger().warning("reset-database-on-start is enabled: ALL tables in database '" + database
                        + "' are being dropped and recreated. All data is lost.", "UnitedPolitics");
                United.logger().warning("**************************************************************", "UnitedPolitics");
            }

            verifySchemaVersion();
            registerServices();

            United.logger().info("DatabaseManager initialized successfully.", "UnitedPolitics");
            return true;

        } catch (Exception e) {
            United.logger().error("Failed to initialize database: " + e.getMessage(), "UnitedPolitics");
            e.printStackTrace();
            return false;
        }
    }

    private void registerServices() throws SQLException {
        this.reputationScoreEntryService = new ReputationScoreEntryService(getDao(ReputationScoreEntry.class));
        this.actorProfileService = new ActorProfileService(getDao(ActorProfile.class));
        this.treatyService = new TreatyService(getDao(Treaty.class));
        this.diplomacyRecordService = new DiplomacyRecordService(getDao(DiplomacyRecord.class));
    }

    private void verifySchemaVersion() throws SQLException {

        if (UnitedPoliticsConfig.get().mysql().resetDatabaseOnStart())
            return;

        Dao<SchemaVersion, Integer> versionDao = getDao(SchemaVersion.class);
        SchemaVersion version = versionDao.queryForId(1);

        if (version == null) {
            version = new SchemaVersion(1);
            versionDao.create(version);
        }

        applyMigrations(versionDao, version);
    }

    private void applyMigrations(Dao<SchemaVersion, Integer> versionDao, SchemaVersion version) throws SQLException {

        if (UnitedPoliticsConfig.get().mysql().resetDatabaseOnStart())
            return;

        if (version.getVersion() < 2) {
            if (tableExists(versionDao, "reputationscoreentry")
                    && !columnExists(versionDao, "reputationscoreentry", "ignoreDecayGracePeriod")) {
                versionDao.executeRaw(
                        "ALTER TABLE `reputationscoreentry` ADD COLUMN `ignoreDecayGracePeriod` BOOLEAN NOT NULL DEFAULT 0;");
            }

            version.setVersion(2);
            versionDao.update(version);
            United.logger().info("Migrated database schema to version 2.", "UnitedPolitics");
        }

        if (version.getVersion() < 3) {
            if (tableExists(versionDao, "treaty")) {
                if (!columnExists(versionDao, "treaty", "pending_exits_serialized"))
                    versionDao.executeRaw("ALTER TABLE `treaty` ADD COLUMN `pending_exits_serialized` LONGTEXT NULL;");
                if (!columnExists(versionDao, "treaty", "dissolve_in_days"))
                    versionDao.executeRaw("ALTER TABLE `treaty` ADD COLUMN `dissolve_in_days` INTEGER NULL;");
            }

            version.setVersion(3);
            versionDao.update(version);
            United.logger().info("Migrated database schema to version 3.", "UnitedPolitics");
        }

        // if (version.getVersion() < 2) {
        // // Migration 1 → 2: Add new field to `PlayerData`

        // versionDao.executeRaw("ALTER TABLE test_data ADD COLUMN new_field
        // VARCHAR(255) DEFAULT NULL;");

        // version.setVersion(2);
        // versionDao.update(version);
        // }
    }

    private boolean tableExists(Dao<?, ?> dao, String table) throws SQLException {
        return dao.queryRawValue(
                "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?",
                table) > 0;
    }

    private boolean columnExists(Dao<?, ?> dao, String table, String column) throws SQLException {
        return dao.queryRawValue(
                "SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?",
                table, column) > 0;
    }

    public <T, ID> Dao<T, ID> getDao(Class<T> clazz) throws SQLException {

        // In developer mode, drop the table if it exists
        if (UnitedPoliticsConfig.get().mysql().resetDatabaseOnStart())
            TableUtils.dropTable(connectionSource, clazz, true);

        TableUtils.createTableIfNotExists(connectionSource, clazz);
        return DaoManager.createDao(connectionSource, clazz);
    }

    public boolean awaitPendingWrites() {
        if (connectionSource == null)
            return true;
        return BaseDbService.awaitPendingWrites(connectionSource, 30);
    }

    public void close() {
        if (connectionSource != null)
            BaseDbService.shutdownWriter(connectionSource, 30);
        try {
            if (connectionSource != null) {
                connectionSource.close();
                United.logger().info("Disconnected from MySQL database.", "UnitedPolitics");
            }
            if (hikariDataSource != null) {
                hikariDataSource.close();
                United.logger().info("HikariCP connection closed.", "UnitedPolitics");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public ReputationScoreEntryService getReputationScoreEntryService() {
        return reputationScoreEntryService;
    }

    public ActorProfileService getActorProfileService() {
        return actorProfileService;
    }

    public TreatyService getTreatyService() {
        return treatyService;
    }

    public DiplomacyRecordService getDiplomacyRecordService() {
        return diplomacyRecordService;
    }

    public ConnectionSource getConnectionSource() {
        return connectionSource;
    }

}
