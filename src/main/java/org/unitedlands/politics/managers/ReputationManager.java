package org.unitedlands.politics.managers;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.unitedlands.politics.UnitedPolitics;
import org.unitedlands.politics.classes.configs.RecordDefinitionConfig;
import org.unitedlands.politics.classes.configs.UnitedPoliticsConfig;
import org.unitedlands.politics.integrations.UnitedWar.utils.UnitedWarUtils;
import org.unitedlands.politics.models.ActorProfile;
import org.unitedlands.politics.models.ReputationScoreEntry;
import org.unitedlands.politics.utils.ColorFormatter;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.classes.Region;
import org.unitedlands.unitedlands.classes.Settlement;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;

public class ReputationManager {

    private static ReputationManager instance;

    public static ReputationManager instance() {
        return instance;
    }

    private final DatabaseManager databaseManager;
    private final UnitedWarUtils warUtils = new UnitedWarUtils();

    private Map<UUID, ReputationScoreEntry> reputationScoreEntries = new HashMap<>();
    private Map<UUID, Map<UUID, Map<UUID, ReputationScoreEntry>>> entriesByObserver = new HashMap<>();
    private Map<UUID, Map<UUID, Map<UUID, ReputationScoreEntry>>> entriesBySubject = new HashMap<>();

    private final Map<UUID, ReputationScoreEntry> pendingCreates = new LinkedHashMap<>();
    private final Map<UUID, ReputationScoreEntry> pendingUpdates = new LinkedHashMap<>();

    public ReputationManager(DatabaseManager databaseManager) {
        instance = this;
        this.databaseManager = databaseManager;
    }

    public void startFlushTask(Plugin plugin) {
        long intervalTicks = Math.max(1, UnitedPoliticsConfig.get().writeFlushInterval()) * 20L;
        Bukkit.getScheduler().runTaskTimer(plugin, this::flush, intervalTicks, intervalTicks);
    }

    public void flush() {
        if (pendingCreates.isEmpty() && pendingUpdates.isEmpty())
            return;
        var service = databaseManager.getReputationScoreEntryService();
        if (service == null)
            return;
        if (!pendingCreates.isEmpty())
            service.createAllAsync(List.copyOf(pendingCreates.values()));
        if (!pendingUpdates.isEmpty())
            service.updateAllAsync(List.copyOf(pendingUpdates.values()));
        pendingCreates.clear();
        pendingUpdates.clear();
    }

    private void markDirty(ReputationScoreEntry entry, boolean isNew) {
        var id = entry.getUuid();
        if (isNew || pendingCreates.containsKey(id))
            pendingCreates.put(id, entry);
        else
            pendingUpdates.put(id, entry);
    }

    private boolean discardPending(UUID entryId) {
        pendingUpdates.remove(entryId);
        return pendingCreates.remove(entryId) != null;
    }

    public boolean loadReputationRecords() {

        var service = databaseManager.getReputationScoreEntryService();
        try {
            var entries = service.loadAllAsync().get();
            if (entries == null) {
                United.logger().error("Failed to load reputation entries, keeping the current data.", "UnitedPolitics");
                return false;
            }
            reputationScoreEntries = new HashMap<>();
            entriesByObserver = new HashMap<>();
            entriesBySubject = new HashMap<>();
            pendingCreates.clear();
            pendingUpdates.clear();
            for (var entry : entries) {
                putEntry(entry);
            }
            United.logger().info("Loaded " + entries.size() + " reputation entries to memory.", "UnitedPolitics");
            return true;
        } catch (InterruptedException | ExecutionException e) {
            if (e instanceof InterruptedException)
                Thread.currentThread().interrupt();
            United.logger().error("Failed to load reputation entries: " + e.getMessage(), "UnitedPolitics");
            return false;
        }

    }

    private void putEntry(ReputationScoreEntry entry) {
        var previous = reputationScoreEntries.put(entry.getUuid(), entry);
        if (previous != null)
            unindexEntry(previous);
        indexEntry(entry);
    }

    private ReputationScoreEntry removeEntry(UUID entryId) {
        var removed = reputationScoreEntries.remove(entryId);
        if (removed != null)
            unindexEntry(removed);
        return removed;
    }

    private void indexEntry(ReputationScoreEntry entry) {
        var observerId = entry.getObserver();
        var subjectId = entry.getSubject();
        if (observerId == null || subjectId == null)
            return;
        var pair = entriesByObserver.computeIfAbsent(observerId, k -> new HashMap<>())
                .computeIfAbsent(subjectId, k -> new HashMap<>());
        pair.put(entry.getUuid(), entry);
        entriesBySubject.computeIfAbsent(subjectId, k -> new HashMap<>()).putIfAbsent(observerId, pair);
    }

    private void unindexEntry(ReputationScoreEntry entry) {
        var observerId = entry.getObserver();
        var subjectId = entry.getSubject();
        if (observerId == null || subjectId == null)
            return;
        var subjects = entriesByObserver.get(observerId);
        if (subjects == null)
            return;
        var pair = subjects.get(subjectId);
        if (pair == null)
            return;
        pair.remove(entry.getUuid());
        if (!pair.isEmpty())
            return;
        subjects.remove(subjectId);
        if (subjects.isEmpty())
            entriesByObserver.remove(observerId);
        var observers = entriesBySubject.get(subjectId);
        if (observers != null) {
            observers.remove(observerId);
            if (observers.isEmpty())
                entriesBySubject.remove(subjectId);
        }
    }

    private Collection<ReputationScoreEntry> getPairEntries(UUID observerId, UUID subjectId) {
        var subjects = entriesByObserver.get(observerId);
        if (subjects == null)
            return List.of();
        var pair = subjects.get(subjectId);
        if (pair == null)
            return List.of();
        return pair.values();
    }

    private static List<ReputationScoreEntry> flatten(Map<UUID, Map<UUID, ReputationScoreEntry>> pairs) {
        List<ReputationScoreEntry> result = new ArrayList<>();
        if (pairs == null)
            return result;
        for (var pair : pairs.values()) {
            result.addAll(pair.values());
        }
        return result;
    }

    public List<String> getReputationKeys(UUID observerId, UUID subjectId) {
        return getPairEntries(observerId, subjectId).stream()
                .map(ReputationScoreEntry::getKey)
                .collect(Collectors.toList());
    }

    public double getTotalReputationScore(UUID observerId, UUID subjectId) {
        var dynamicScore = getPairEntries(observerId, subjectId).stream()
                .collect(Collectors.summingDouble(ReputationScoreEntry::getModifier));
        var staticScore = calculateStaticReputationScore(observerId, subjectId);
        return clampTotalReputation(staticScore + dynamicScore);
    }

    public double clampTotalReputation(double score) {
        var caps = UnitedPoliticsConfig.get().totalReputation();
        return Math.max(caps.lowCap(), Math.min(caps.highCap(), score));
    }

    public Map<GeopolObject, Double> getTotalReputationScores(UUID observerId) {

        var result = new HashMap<GeopolObject, Double>();
        var dynamicRecords = entriesByObserver.get(observerId);
        if (dynamicRecords == null)
            return result;

        for (var dynamicEntry : dynamicRecords.entrySet()) {
            var subjectObj = UnitedLandsDataManager.instance().getGeopolObject(dynamicEntry.getKey());
            if (subjectObj == null)
                continue;

            var dynamicScore = dynamicEntry.getValue().values().stream()
                    .collect(Collectors.summingDouble(r -> r.getModifier()));
            var staticScore = calculateStaticReputationScore(observerId, dynamicEntry.getKey());

            var totalScore = clampTotalReputation(staticScore + dynamicScore);
            result.put(subjectObj, totalScore);
        }

        return result;
    }

    public Collection<ReputationScoreEntry> getReputationScoreEntries(UUID observerId, UUID subjectId) {
        return new ArrayList<>(getPairEntries(observerId, subjectId));
    }

    public ReputationScoreEntry getReputationScoreEntryWithKey(UUID observerId, UUID subjectId, String key) {
        return getPairEntries(observerId, subjectId).stream()
                .filter(r -> r.getKey().equalsIgnoreCase(key)).findFirst().orElse(null);
    }

    public Collection<ReputationScoreEntry> getReputationScoreEntriesForObject(UUID objectId) {
        var result = flatten(entriesByObserver.get(objectId));
        for (var entry : flatten(entriesBySubject.get(objectId))) {
            if (!objectId.equals(entry.getObserver()))
                result.add(entry);
        }
        return result;
    }

    public Collection<ReputationScoreEntry> getReputationScoreEntriesForObserver(UUID observerId) {
        return flatten(entriesByObserver.get(observerId));
    }

    public Collection<ReputationScoreEntry> getReputationScoreEntriesForSubject(UUID subjectId) {
        return flatten(entriesBySubject.get(subjectId));
    }

    public Collection<ReputationScoreEntry> calculateStaticReputationScoreEntries(UUID observerId, UUID subjectId) {
        List<ReputationScoreEntry> result = new ArrayList<>();
        for (var key : collectStaticReputationKeys(observerId, subjectId)) {
            var entry = createReputationScoreEntry(observerId, subjectId, key);
            if (entry != null)
                result.add(entry);
        }
        return result;
    }

    public double calculateStaticReputationScore(UUID observerId, UUID subjectId) {
        var recordDefinitions = RecordDefinitionConfig.get().recordDefinitions();
        double score = 0d;
        for (var key : collectStaticReputationKeys(observerId, subjectId)) {
            if (!recordDefinitions.has(key))
                continue;
            var definition = recordDefinitions.get(key);
            score += Math.max(definition.lowCap(), Math.min(definition.highCap(), definition.defaultValue()));
        }
        return score;
    }

    private List<String> collectStaticReputationKeys(UUID observerId, UUID subjectId) {
        List<String> keys = new ArrayList<>();

        // General geopol relations

        GeopolObject observerObj = UnitedLandsDataManager.instance().getGeopolObject(observerId);
        GeopolObject subjectObj = UnitedLandsDataManager.instance().getGeopolObject(subjectId);

        if (observerObj != null && subjectObj != null) {
            if (observerObj instanceof Settlement observerTown) {
                if (subjectObj instanceof Settlement subjectTown) {
                    // Town observing town

                    // Same region score
                    if (observerTown.getRegion() != null && subjectTown.getRegion() != null
                            && observerTown.getRegion().equals(subjectTown.getRegion())) {
                        keys.add("same-region");
                    }
                    // Same nation score
                    if (observerTown.getCountry() != null && subjectTown.getCountry() != null
                            && observerTown.getCountry().equals(subjectTown.getCountry())) {
                        keys.add("same-nation");
                    }

                } else if (subjectObj instanceof Region subjectRegion) {
                    // Town observing region

                    // Our region score
                    if (observerTown.getRegion() != null && observerTown.getRegion().equals(subjectRegion)) {
                        keys.add("our-region");
                    }

                    // Same nation score
                    if (observerTown.getCountry() != null && subjectRegion.getCountry() != null
                            && observerTown.getCountry().equals(subjectRegion.getCountry())) {
                        keys.add("same-nation");
                    }

                } else if (subjectObj instanceof Country subjectNation) {
                    // Town observing nation

                    // Our nation score
                    if (observerTown.getCountry() != null && observerTown.getCountry().equals(subjectNation)) {
                        keys.add("our-nation");
                    }
                }
            } else if (observerObj instanceof Region observerRegion) {
                if (subjectObj instanceof Settlement subjectTown) {
                    // Region observing town

                    // Our town score
                    if (subjectTown.getRegion() != null && subjectTown.getRegion().equals(observerRegion)) {
                        keys.add("our-town");
                    }

                } else if (subjectObj instanceof Region subjectRegion) {
                    // Region observing region

                    // Same nation score
                    if (observerRegion.getCountry() != null
                            && observerRegion.getCountry().equals(subjectRegion.getCountry())) {
                        keys.add("same-nation");
                    }

                } else if (subjectObj instanceof Country subjectNation) {
                    // Region observing nation

                    // Our nation score
                    if (observerRegion.getCountry() != null && observerRegion.getCountry().equals(subjectNation)) {
                        keys.add("our-nation");
                    }
                }
            } else if (observerObj instanceof Country observerNation) {
                if (subjectObj instanceof Settlement subjectTown) {
                    // Nation observing town

                    // Our town score
                    if (subjectTown.getCountry() != null && subjectTown.getCountry().equals(observerNation)) {
                        keys.add("our-town");
                    }

                } else if (subjectObj instanceof Region subjectRegion) {
                    // Nation observing region

                    // Our region score
                    if (subjectRegion.getCountry() != null && subjectRegion.getCountry().equals(observerNation)) {
                        keys.add("our-region");
                    }

                } else if (subjectObj instanceof Country subjectNation) {
                    // Nation observing nation
                    // TODO: Rivalry, allies etc.

                    // See if the subject has put the observer on a trade embargo
                    if (DiplomacyManager.instance().embargoExists(subjectNation, observerNation)) {
                        keys.add("embargo");
                    }
                }
            }

        }

        // Rivals and partners

        ActorProfile observerProfile = ActorProfileManager.instance().getActorProfile(observerId);

        if (observerProfile != null) {
            // Direct relations
            var observerPartners = observerProfile.getPartners();
            var observerRivals = observerProfile.getRivals();

            if (observerPartners != null && observerPartners.contains(subjectId)) {
                keys.add("our-partner");
            } else if (observerRivals != null && observerRivals.contains(subjectId)) {
                keys.add("our-rival");
            } else {
                // Indirect relations
                if (observerPartners != null) {
                    for (var partnerId : observerPartners) {
                        var partnerProfile = ActorProfileManager.instance().getActorProfile(partnerId);
                        if (partnerProfile == null)
                            continue;
                        if (partnerProfile.getPartners().contains(subjectId)) {
                            keys.add("our-partners-partner");
                        } else if (partnerProfile.getRivals().contains(subjectId)) {
                            keys.add("our-partners-rival");
                        }
                    }
                }

                if (observerRivals != null) {
                    for (var rivalId : observerRivals) {
                        var rivalprofile = ActorProfileManager.instance().getActorProfile(rivalId);
                        if (rivalprofile == null)
                            continue;
                        if (rivalprofile.getPartners() != null && rivalprofile.getPartners().contains(subjectId)) {
                            keys.add("our-rivals-partner");
                        } else if (rivalprofile.getRivals() != null && rivalprofile.getRivals().contains(subjectId)) {
                            keys.add("our-rivals-rival");
                        }
                    }
                }
            }
        }

        // Wars

        if (UnitedPolitics.instance().isUnitedWarsEnabled()) {
            if (warUtils.isActorInWar(observerObj)) {
                var opponents = warUtils.getOpponents(observerObj);
                var allies = warUtils.getAllies(observerObj);

                if (opponents.contains(subjectId)) {
                    keys.add("uw-enemy-in-war");
                } else if (allies.contains(subjectId)) {
                    keys.add("uw-ally-in-war");
                }
            }
        }

        return keys;
    }

    public void removeEverythingFor(UUID objectId) {
        var entriesToRemove = getReputationScoreEntriesForObject(objectId);
        if (entriesToRemove.isEmpty())
            return;
        List<ReputationScoreEntry> entriesToDelete = new ArrayList<>();
        for (var entry : entriesToRemove) {
            removeEntry(entry.getUuid());
            if (!discardPending(entry.getUuid()))
                entriesToDelete.add(entry);
        }
        if (!entriesToDelete.isEmpty())
            databaseManager.getReputationScoreEntryService().deleteAllAsync(entriesToDelete);
    }

    public ReputationScoreEntry getOrCreateReputationScoreEntry(UUID observerId, UUID subjectId,
            String configSectionKey) {

        ReputationScoreEntry entry = getReputationScoreEntryWithKey(observerId, subjectId, configSectionKey);
        if (entry == null) {
            entry = createReputationScoreEntry(observerId, subjectId, configSectionKey);
        }

        return entry;
    }

    private ReputationScoreEntry createReputationScoreEntry(UUID observerId, UUID subjectId, String configSectionKey) {

        ReputationScoreEntry entry;

        var recordDefinitions = RecordDefinitionConfig.get().recordDefinitions();
        if (configSectionKey == null || !recordDefinitions.has(configSectionKey)) {
            United.logger().error("No record definition found for reputation key '" + configSectionKey
                    + "', entry not created.", "UnitedPolitics");
            return null;
        }

        var recordDefinition = recordDefinitions.get(configSectionKey);
        String description = recordDefinition.description();
        double lowCap = recordDefinition.lowCap();
        double highCap = recordDefinition.highCap();
        double decay = recordDefinition.decay();
        double defaultamount = recordDefinition.defaultValue();
        boolean ignoreDecayGracePeriod = recordDefinition.ignoreDecayGracePeriod();

        entry = new ReputationScoreEntry();
        entry.setUuid(UUID.randomUUID());
        entry.setTimestamp(System.currentTimeMillis());
        entry.setObserver(observerId);
        entry.setSubject(subjectId);
        entry.setKey(configSectionKey);
        entry.setDescription(description);
        entry.setLowCap(lowCap);
        entry.setHighCap(highCap);
        entry.setDecayRate(decay);
        entry.setModifier(defaultamount);
        entry.setIgnoreDecayGracePeriod(ignoreDecayGracePeriod);

        return entry;
    }

    public void resetToDefault(ReputationScoreEntry entry) {
        var recordDefinitions = RecordDefinitionConfig.get().recordDefinitions();
        if (entry == null || !recordDefinitions.has(entry.getKey()))
            return;
        entry.setModifier(recordDefinitions.get(entry.getKey()).defaultValue());
    }

    public boolean addOrUpdateReputationScoreEntry(ReputationScoreEntry entry) {

        if (entry == null || entry.getUuid() == null)
            return false;

        boolean isNew = !reputationScoreEntries.containsKey(entry.getUuid());
        putEntry(entry);
        markDirty(entry, isNew);
        return true;
    }

    public boolean removeReputationEntry(ReputationScoreEntry entry) {
        if (entry == null || entry.getUuid() == null)
            return false;

        var removed = removeEntry(entry.getUuid());
        if (removed == null)
            return false;

        if (!discardPending(removed.getUuid()))
            databaseManager.getReputationScoreEntryService().deleteAsync(removed);
        return true;
    }

    public void handleReputationChange(GeopolObject observer, GeopolObject subject, double modifier,
            String configKey, Player player, boolean doPassthrough) {

        if (observer == null || subject == null)
            return;

        // Main entry
        var entry = getOrCreateReputationScoreEntry(observer.getUuid(), subject.getUuid(), configKey);
        if (entry == null)
            return;

        double oldModifier = entry.getModifier();
        entry.setModifier(oldModifier + modifier);
        entry.setTimestamp(System.currentTimeMillis());

        if (addOrUpdateReputationScoreEntry(entry)) {
            logChange(observer, subject, configKey, entry.getModifier());
            if (player != null) {
                sendMessage(observer, subject, configKey, player, entry, oldModifier);
            }
        }

        int passthroughCount = 0;
        if (doPassthrough)
            passthroughCount = applyPassthrough(observer, subject, modifier, configKey);

        United.logger().info("Reputation {" + configKey + "} " + observer.getName() + " → " + subject.getName()
                + ": " + String.format("%+.4f", modifier) + " (" + passthroughCount + " passthrough entries)",
                "UnitedPolitics");
    }

    private int applyPassthrough(GeopolObject observer, GeopolObject subject, double modifier, String configKey) {

        // Passthrough works up and down depending on the observer's and subject's
        // position in the geopolitical hierarchy.

        var config = UnitedPoliticsConfig.get();
        var upSettings = config.repPassthroughUp();
        var downSettings = config.repPassthroughDown();
        double minChange = config.repPassthroughMinChange();

        Map<GeopolObject, Double> observerPassthroughUp = upSettings.enabled()
                ? getPassthroughMapUp(observer, upSettings.factor())
                : Map.of();
        Map<GeopolObject, Double> observerPassthroughDown = downSettings.enabled()
                ? getPassthroughMapDown(observer, downSettings.factor())
                : Map.of();
        Map<GeopolObject, Double> subjectPassthroughUp = upSettings.enabled()
                ? getPassthroughMapUp(subject, upSettings.factor())
                : Map.of();

        int count = 0;

        // Pass reputation up
        for (var observerUpEntry : observerPassthroughUp.entrySet()) {
            // Change the main subject reputation
            if (addOrUpdatePassthroughEntry(observerUpEntry.getKey(), subject, modifier, configKey,
                    observerUpEntry.getValue(), minChange))
                count++;
            // Also let the reputation change pass through up the subject's
            // geopolitical layers, with increasingly smaller impact.
            for (var subjectUpEntry : subjectPassthroughUp.entrySet()) {
                if (addOrUpdatePassthroughEntry(observerUpEntry.getKey(), subjectUpEntry.getKey(), modifier,
                        configKey, subjectUpEntry.getValue() * observerUpEntry.getValue(), minChange))
                    count++;
            }
        }
        // Pass reputation down
        for (var observerDownEntry : observerPassthroughDown.entrySet()) {
            if (addOrUpdatePassthroughEntry(observerDownEntry.getKey(), subject, modifier, configKey,
                    observerDownEntry.getValue(), minChange))
                count++;
        }

        return count;
    }

    private boolean addOrUpdatePassthroughEntry(GeopolObject observer, GeopolObject subject, double modifier,
            String configKey, double factor, double minChange) {
        if (observer.getUuid().equals(subject.getUuid()))
            return false;
        double change = modifier * factor;
        var repEntry = getReputationScoreEntryWithKey(observer.getUuid(), subject.getUuid(), configKey);
        if (repEntry == null) {
            if (Math.abs(change) < minChange)
                return false;
            repEntry = createReputationScoreEntry(observer.getUuid(), subject.getUuid(), configKey);
            if (repEntry == null)
                return false;
        }
        repEntry.setModifier(repEntry.getModifier() + change);
        repEntry.setTimestamp(System.currentTimeMillis());
        if (!addOrUpdateReputationScoreEntry(repEntry))
            return false;
        logChange(observer, subject, configKey, repEntry.getModifier());
        return true;
    }

    private Map<GeopolObject, Double> getPassthroughMapUp(GeopolObject obj, Double factor) {
        Map<GeopolObject, Double> map = new HashMap<>();
        if (obj instanceof Settlement town) {
            if (town.getRegion() != null) {
                map.put(town.getRegion(), factor);
            }
            if (town.getCountry() != null) {
                map.put(town.getCountry(), factor * factor);
            }
        } else if (obj instanceof Region region) {
            if (region.getCountry() != null) {
                map.put(region.getCountry(), factor);
            }
        }
        return map;
    }

    private Map<GeopolObject, Double> getPassthroughMapDown(GeopolObject obj, Double factor) {
        Map<GeopolObject, Double> map = new HashMap<>();
        if (obj instanceof Country nation) {
            for (var region : nation.getRegions()) {
                map.put(region, factor);
            }
            for (var town : nation.getSettlements()) {
                map.put(town, factor * factor);
            }
        } else if (obj instanceof Region region) {
            for (var town : region.getSettlements()) {
                map.put(town, factor);
            }
        }
        return map;
    }

    private void sendMessage(GeopolObject observer, GeopolObject subject, String configKey,
            Player player, ReputationScoreEntry entry, double oldModifier) {

        double change = entry.getModifier() - oldModifier;
        String changeString = ColorFormatter.getAmountColored(change);
        if (change == 0)
            changeString += " <yellow>(maxed)</yellow>";

        String displayName = RecordDefinitionConfig.get().recordDefinitions().get(configKey).displayName();
        if (displayName == null)
            displayName = configKey;

        var total = getTotalReputationScore(observer.getUuid(), subject.getUuid());
        United.messenger().send(player, "reputation-changed",
                observer.getName(),
                subject.getName(),
                changeString,
                displayName,
                ColorFormatter.getAmountColored(total));
    }

    private static boolean isDetailLogging() {
        return UnitedPoliticsConfig.get().developerMode();
    }

    private void logChange(GeopolObject observer, GeopolObject subject, String key, double amount) {
        if (observer == null || subject == null || !isDetailLogging())
            return;
        United.logger().info(
                "Added/updated reputation entry {" + key + "} of " + observer.getName() + " with " + subject.getName()
                        + ": " + amount,
                "UnitedPolitics");
    }

    public Collection<ReputationScoreEntry> getReputationScoreEntries() {
        return Collections.unmodifiableCollection(reputationScoreEntries.values());
    }

    public void doReputationDecay() {

        var service = databaseManager.getReputationScoreEntryService();

        List<ReputationScoreEntry> entriesToRemove = new ArrayList<>();
        int updatedCount = 0;

        var decayThreshold = UnitedPoliticsConfig.get().repDecayGracePeriod() * 1000;
        boolean detailLogging = isDetailLogging();
        long now = System.currentTimeMillis();

        for (ReputationScoreEntry entry : reputationScoreEntries.values()) {

            var timeStamp = entry.getTimestamp();
            if (timeStamp == null)
                timeStamp = 0L;

            var millisecondsSinceTimestamp = (now - timeStamp);

            if (millisecondsSinceTimestamp < decayThreshold && !entry.ignoreDecayGracePeriod()) {
                continue;
            }

            var decay = entry.getDecayRate();
            var currentModifier = entry.getModifier();
            if (decay == 0 && currentModifier != 0)
                continue;

            var newModifier = currentModifier + decay;

            if (currentModifier < 0 && decay > 0) {
                newModifier = Math.min(newModifier, 0);
            } else if (currentModifier > 0 && decay < 0) {
                newModifier = Math.max(newModifier, 0);
            }

            if (newModifier == 0) {
                entriesToRemove.add(entry);
                if (detailLogging)
                    United.logger().info("Reputation entry {" + entry.getKey() + "} of " + describeActor(entry.getSubject())
                            + " with " + describeActor(entry.getObserver()) + " reached 0, removed", "UnitedPolitics");
            } else {
                entry.setModifier(newModifier);
                if (entry.getModifier() == currentModifier)
                    continue;
                markDirty(entry, false);
                updatedCount++;
                if (detailLogging)
                    United.logger().info("Reputation entry {" + entry.getKey() + "} of " + describeActor(entry.getSubject())
                            + " with " + describeActor(entry.getObserver()) + ": " + currentModifier + " → "
                            + entry.getModifier(), "UnitedPolitics");
            }
        }

        List<ReputationScoreEntry> entriesToDelete = new ArrayList<>();
        for (var entry : entriesToRemove) {
            removeEntry(entry.getUuid());
            if (!discardPending(entry.getUuid()))
                entriesToDelete.add(entry);
        }

        if (!entriesToDelete.isEmpty())
            service.deleteAllAsync(entriesToDelete);

        United.logger().info("Daily reputation decay: " + updatedCount + " updated, " + entriesToRemove.size()
                + " removed.", "UnitedPolitics");
    }

    private static String describeActor(UUID actorId) {
        var actor = UnitedLandsDataManager.instance().getGeopolObject(actorId);
        return actor != null ? actor.getName() : String.valueOf(actorId);
    }

}
