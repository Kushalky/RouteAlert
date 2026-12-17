package com.routealert.interfaces;

import com.routealert.model.AlternativeRouteSuggestion;
import com.routealert.model.Event;
import com.routealert.model.RoadClosure;

import java.util.Optional;

/**
 * Extensible strategy interface for suggesting alternative routes around a disruption.
 * Currently backed by manual curated entries; designed so graph/routing APIs can plug in later.
 */
public interface RouteSuggestionStrategy {

    Optional<AlternativeRouteSuggestion> suggestRoute(Event event, RoadClosure roadClosure);
}
