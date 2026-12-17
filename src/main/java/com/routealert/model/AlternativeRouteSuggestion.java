package com.routealert.model;

/**
 * Structured alternative route guidance returned by {@link com.routealert.interfaces.RouteSuggestionStrategy}.
 * Includes optional distance metadata so future automated routing providers can populate it seamlessly.
 */
public class AlternativeRouteSuggestion {

    private String originalRoad;
    private String suggestedAlternativeRoad;
    private String description;
    private String additionalInstructions;
    private String sourceType;

    public AlternativeRouteSuggestion() {
    }

    public AlternativeRouteSuggestion(String originalRoad, String suggestedAlternativeRoad,
                                      String description, String additionalInstructions, String sourceType) {
        this.originalRoad = originalRoad;
        this.suggestedAlternativeRoad = suggestedAlternativeRoad;
        this.description = description;
        this.additionalInstructions = additionalInstructions;
        this.sourceType = sourceType;
    }

    public String getOriginalRoad() {
        return originalRoad;
    }

    public void setOriginalRoad(String originalRoad) {
        this.originalRoad = originalRoad;
    }

    public String getSuggestedAlternativeRoad() {
        return suggestedAlternativeRoad;
    }

    public void setSuggestedAlternativeRoad(String suggestedAlternativeRoad) {
        this.suggestedAlternativeRoad = suggestedAlternativeRoad;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getAdditionalInstructions() {
        return additionalInstructions;
    }

    public void setAdditionalInstructions(String additionalInstructions) {
        this.additionalInstructions = additionalInstructions;
    }

    public String getSourceType() {
        return sourceType;
    }

    public void setSourceType(String sourceType) {
        this.sourceType = sourceType;
    }
}
