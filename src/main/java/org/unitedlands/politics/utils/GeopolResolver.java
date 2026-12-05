package org.unitedlands.politics.utils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.bukkit.command.CommandSender;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.classes.Region;
import org.unitedlands.unitedlands.classes.Settlement;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;

public final class GeopolResolver {

    private static final String COUNTRY_PREFIX = "country:";
    private static final String REGION_PREFIX = "region:";
    private static final String SETTLEMENT_PREFIX = "settlement:";

    private GeopolResolver() {
    }

    public static GeopolObject resolve(CommandSender sender, String input) {
        var matches = findMatches(input);
        if (matches.isEmpty()) {
            United.messenger().send(sender, "errors.general.geopol-obj-not-found", input);
            return null;
        }
        if (matches.size() > 1) {
            var options = matches.stream().map(GeopolResolver::prefixedName).collect(Collectors.joining(", "));
            United.messenger().send(sender, "errors.general.geopol-obj-ambiguous", input, options);
            return null;
        }
        return matches.get(0);
    }

    public static GeopolObject resolveSilently(String input) {
        var matches = findMatches(input);
        return matches.size() == 1 ? matches.get(0) : null;
    }

    public static List<String> countryAndSettlementNames() {
        var data = UnitedLandsDataManager.instance();
        var counts = nameCounts();
        var names = new ArrayList<String>();
        for (var country : data.getCountries())
            names.add(completionName(country, counts));
        for (var settlement : data.getSettlements())
            names.add(completionName(settlement, counts));
        return names;
    }

    public static List<String> countryNames() {
        var counts = nameCounts();
        return UnitedLandsDataManager.instance().getCountries().stream()
                .map(c -> completionName(c, counts))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private static List<GeopolObject> findMatches(String input) {
        var matches = new ArrayList<GeopolObject>();
        if (input == null || input.isEmpty())
            return matches;

        var data = UnitedLandsDataManager.instance();
        var lower = input.toLowerCase();

        if (lower.startsWith(COUNTRY_PREFIX)) {
            addIfPresent(matches, data.getCountry(input.substring(COUNTRY_PREFIX.length())));
            return matches;
        }
        if (lower.startsWith(REGION_PREFIX)) {
            addIfPresent(matches, data.getRegion(input.substring(REGION_PREFIX.length())));
            return matches;
        }
        if (lower.startsWith(SETTLEMENT_PREFIX)) {
            addIfPresent(matches, data.getSettlement(input.substring(SETTLEMENT_PREFIX.length())));
            return matches;
        }

        addIfPresent(matches, data.getCountry(input));
        addIfPresent(matches, data.getRegion(input));
        addIfPresent(matches, data.getSettlement(input));
        return matches;
    }

    private static void addIfPresent(List<GeopolObject> list, GeopolObject obj) {
        if (obj != null)
            list.add(obj);
    }

    private static Map<String, Integer> nameCounts() {
        var data = UnitedLandsDataManager.instance();
        var counts = new HashMap<String, Integer>();
        data.getCountries().forEach(c -> counts.merge(c.getName(), 1, Integer::sum));
        data.getRegions().forEach(r -> counts.merge(r.getName(), 1, Integer::sum));
        data.getSettlements().forEach(s -> counts.merge(s.getName(), 1, Integer::sum));
        return counts;
    }

    private static String completionName(GeopolObject obj, Map<String, Integer> counts) {
        return counts.getOrDefault(obj.getName(), 0) > 1 ? prefixedName(obj) : obj.getName();
    }

    private static String prefixedName(GeopolObject obj) {
        if (obj instanceof Country)
            return COUNTRY_PREFIX + obj.getName();
        if (obj instanceof Region)
            return REGION_PREFIX + obj.getName();
        if (obj instanceof Settlement)
            return SETTLEMENT_PREFIX + obj.getName();
        return obj.getName();
    }
}
