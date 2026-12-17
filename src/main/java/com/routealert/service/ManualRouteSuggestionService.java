package com.routealert.service;

import com.routealert.interfaces.RouteSuggestionStrategy;
import com.routealert.model.AlternativeRouteSuggestion;
import com.routealert.model.Event;
import com.routealert.model.RoadClosure;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Curated manual alternative route provider implementing {@link RouteSuggestionStrategy}.
 * Designed so automated graph-routing or third-party navigation APIs can replace or augment it later.
 */
@Service
public class ManualRouteSuggestionService implements RouteSuggestionStrategy {

    @Override
    public Optional<AlternativeRouteSuggestion> suggestRoute(Event event, RoadClosure roadClosure) {
        if (roadClosure == null || !roadClosure.hasAlternativeRoute()) {
            return Optional.empty();
        }
        String additionalGuidance = String.format(
                "Avoid %s near %s (%s impact). Always follow on-site traffic signage.",
                roadClosure.getRoadName(),
                event.getLocationName(),
                roadClosure.getDisruptionLevel() != null
                        ? roadClosure.getDisruptionLevel().getDisplayName()
                        : "Reported"
        );
        return Optional.of(new AlternativeRouteSuggestion(
                roadClosure.getRoadName(),
                roadClosure.getAlternativeRoute(),
                roadClosure.getRouteDescription(),
                additionalGuidance,
                "Community & Admin Verified Guidance"
        ));
    }
}
