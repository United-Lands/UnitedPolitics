package org.unitedlands.politics.listeners;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.politics.classes.configs.UnitedPoliticsConfig;
import org.unitedlands.politics.managers.DiplomacyManager;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.classes.GeopolAttribute;
import org.unitedlands.unitedlands.classes.events.DataLoadedEvent;
import org.unitedlands.unitedlands.classes.events.country.CountryCreatedEvent;
import org.unitedlands.unitedlands.classes.events.country.CountryUpkeepCalculatedEvent;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;

@UnitedListener (
    requirePlugins = { "UnitedLands" }
)
public class UnitedLandsListeners implements Listener {

    @EventHandler
    private void onDataLoaded(DataLoadedEvent event) {
        for (var country : UnitedLandsDataManager.instance().getCountries())
            addMissingAttributes(country, true);
    }

    @EventHandler
    private void onCountryCreated(CountryCreatedEvent event) {
        addMissingAttributes(event.getCountry(), false);
    }

    private void addMissingAttributes(Country country, boolean log) {
        var defaults = UnitedPoliticsConfig.get().geopolAttributeDefaults();
        boolean changed = false;
        for (var key : defaults.keys()) {
            if (!country.hasAttribute(key)) {
                if (log)
                    United.logger().info("Country " + country.getName() + " is missing attribute " + key + ", adding...", "UnitedPolitics");
                country.addAttribute(key, new GeopolAttribute(defaults.get(key)));
                changed = true;
            }
        }
        if (changed)
            country.save();
    }

    @EventHandler 
    private void onCountryUpkeepCalculated(CountryUpkeepCalculatedEvent event) {

        var record = DiplomacyManager.instance().getOrCreateDiplomacyRecord(event.getCountry());
        var cost = event.getFinalCosts()
                + UnitedPoliticsConfig.get().ambassadors().upkeep() * record.getAmbassadors().keySet().size();
        event.setFinalCosts(cost);
    }
}
