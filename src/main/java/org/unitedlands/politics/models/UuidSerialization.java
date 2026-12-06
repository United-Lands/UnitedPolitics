package org.unitedlands.politics.models;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.unitedlands.utils.United;

final class UuidSerialization {

    private static final String ENTRY_SEPARATOR = "#";
    private static final String PAIR_SEPARATOR = ":";

    private UuidSerialization() {
    }

    static Set<UUID> parseSet(String serialized) {
        Set<UUID> result = new LinkedHashSet<>();
        if (serialized == null || serialized.isBlank())
            return result;
        for (var part : serialized.split(ENTRY_SEPARATOR)) {
            var id = parseUuid(part);
            if (id != null)
                result.add(id);
        }
        return result;
    }

    static Map<UUID, UUID> parseMap(String serialized) {
        Map<UUID, UUID> result = new LinkedHashMap<>();
        if (serialized == null || serialized.isBlank())
            return result;
        for (var entry : serialized.split(ENTRY_SEPARATOR)) {
            var parts = entry.split(PAIR_SEPARATOR);
            if (parts.length != 2) {
                United.logger().warning("Skipping invalid UUID map entry '" + entry + "'.", "UnitedPolitics");
                continue;
            }
            var key = parseUuid(parts[0]);
            var value = parseUuid(parts[1]);
            if (key != null && value != null)
                result.put(key, value);
        }
        return result;
    }

    static Map<UUID, Integer> parseIntMap(String serialized) {
        Map<UUID, Integer> result = new LinkedHashMap<>();
        if (serialized == null || serialized.isBlank())
            return result;
        for (var entry : serialized.split(ENTRY_SEPARATOR)) {
            var parts = entry.split(PAIR_SEPARATOR);
            if (parts.length != 2) {
                United.logger().warning("Skipping invalid UUID map entry '" + entry + "'.", "UnitedPolitics");
                continue;
            }
            var key = parseUuid(parts[0]);
            if (key == null)
                continue;
            try {
                result.put(key, Integer.parseInt(parts[1].trim()));
            } catch (NumberFormatException ex) {
                United.logger().warning("Skipping invalid number in UUID map entry '" + entry + "'.", "UnitedPolitics");
            }
        }
        return result;
    }

    static String joinIntMap(Map<UUID, Integer> values) {
        return values.entrySet().stream()
                .map(e -> e.getKey() + PAIR_SEPARATOR + e.getValue())
                .collect(Collectors.joining(ENTRY_SEPARATOR));
    }

    static String joinSet(Collection<UUID> ids) {
        return ids.stream().map(UUID::toString).collect(Collectors.joining(ENTRY_SEPARATOR));
    }

    static String joinMap(Map<UUID, UUID> ids) {
        return ids.entrySet().stream()
                .map(e -> e.getKey() + PAIR_SEPARATOR + e.getValue())
                .collect(Collectors.joining(ENTRY_SEPARATOR));
    }

    private static UUID parseUuid(String value) {
        var trimmed = value.trim();
        if (trimmed.isEmpty())
            return null;
        try {
            return UUID.fromString(trimmed);
        } catch (IllegalArgumentException ex) {
            United.logger().warning("Skipping invalid UUID '" + trimmed + "'.", "UnitedPolitics");
            return null;
        }
    }
}
