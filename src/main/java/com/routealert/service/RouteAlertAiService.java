package com.routealert.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.routealert.config.AiConfig;
import com.routealert.dao.EventDAO;
import com.routealert.model.Event;
import com.routealert.model.RoadClosure;
import com.routealert.model.RouteSearchResult;
import com.routealert.model.RouteSearchResult.MatchedDisruption;
import com.routealert.model.RouteSearchResult.Status;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Grounded AI Travel Assistant combining natural-language journey parsing,
 * real RouteSearchService routing + alternative path calculation, MySQL approved disruptions,
 * and optional external LLM explanation with reliable grounded fallback.
 */
@Service
public class RouteAlertAiService {

    private static final Logger log = LoggerFactory.getLogger(RouteAlertAiService.class);
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private static final Pattern FROM_TO_PATTERN = Pattern.compile(
            "(?i)\\bfrom\\s+([A-Za-z0-9 ,.&()'/-]{2,60}?)\\s+to\\s+([A-Za-z0-9 ,.&()'/-]{2,60}?)(?:\\s*(?:[?.!]|\\bare\\b|\\bis\\b|\\bany\\b|\\bplease\\b|\\btoday\\b|\\bnow\\b|\\band\\b|\\bwith\\b)|$)"
    );
    private static final Pattern BETWEEN_AND_PATTERN = Pattern.compile(
            "(?i)\\bbetween\\s+([A-Za-z0-9 ,.&()'/-]{2,60}?)\\s+and\\s+([A-Za-z0-9 ,.&()'/-]{2,60}?)(?:\\s*(?:[?.!]|\\bare\\b|\\bis\\b|\\bany\\b)|$)"
    );
    private static final Pattern SIMPLE_TO_PATTERN = Pattern.compile(
            "(?i)^\\s*(?:check\\s+|route\\s+)?([A-Za-z0-9 ,.&()'/-]{2,50}?)\\s+(?:to|->|→)\\s+([A-Za-z0-9 ,.&()'/-]{2,50}?)\\s*(?:[?.!].*)?$"
    );

    private final AiConfig aiConfig;
    private final RouteSearchService routeSearchService;
    private final EventDAO eventDAO;
    private final I18nService i18n;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public RouteAlertAiService(AiConfig aiConfig,
                               RouteSearchService routeSearchService,
                               EventDAO eventDAO,
                               I18nService i18n,
                               ObjectMapper objectMapper) {
        this.aiConfig = aiConfig;
        this.routeSearchService = routeSearchService;
        this.eventDAO = eventDAO;
        this.i18n = i18n;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(8))
                .build();
    }

    public AiChatResponse askAssistant(String rawMessage, RouteSearchResult previousRoute, Locale locale) {
        String responseId = UUID.randomUUID().toString();
        String message = rawMessage == null ? "" : rawMessage.trim();
        if (message.isEmpty()) {
            return new AiChatResponse(
                    responseId,
                    i18n.get(locale, "ai.promptLocations"),
                    previousRoute,
                    false
            );
        }

        RoutePair extracted = extractRoutePair(message).orElseGet(() -> extractViaAiIfConfigured(message).orElse(null));

        RouteSearchResult evaluatedRoute = null;
        if (extracted != null) {
            evaluatedRoute = routeSearchService.searchRoute(extracted.source(), extracted.destination());
        } else if (previousRoute != null && isFollowUpRouteQuestion(message)) {
            evaluatedRoute = previousRoute;
        }

        if (evaluatedRoute != null) {
            final RouteSearchResult finalRoute = evaluatedRoute;
            String groundedContext = buildRouteFactsJson(message, finalRoute);
            Optional<String> aiReply = callAiWithGroundedFacts(message, groundedContext, locale);
            String finalReply = aiReply.orElseGet(() -> formatGroundedRouteReply(finalRoute, locale));
            return new AiChatResponse(responseId, finalReply, finalRoute, aiReply.isPresent());
        }

        // General disruption overview query backed strictly by real MySQL approved active disruptions
        List<Event> activeEvents = safeActiveApprovedEvents();
        String activeContext = buildActiveDisruptionsJson(message, activeEvents);
        Optional<String> aiReply = callAiWithGroundedFacts(message, activeContext, locale);
        String finalReply = aiReply.orElseGet(() -> formatGeneralDisruptionsReply(activeEvents, locale));
        return new AiChatResponse(responseId, finalReply, null, aiReply.isPresent());
    }

    Optional<RoutePair> extractRoutePair(String message) {
        Matcher m1 = FROM_TO_PATTERN.matcher(message);
        if (m1.find()) {
            return Optional.of(new RoutePair(cleanEndpoint(m1.group(1)), cleanEndpoint(m1.group(2))));
        }
        Matcher m2 = BETWEEN_AND_PATTERN.matcher(message);
        if (m2.find()) {
            return Optional.of(new RoutePair(cleanEndpoint(m2.group(1)), cleanEndpoint(m2.group(2))));
        }
        Matcher m3 = SIMPLE_TO_PATTERN.matcher(message);
        if (m3.matches()) {
            return Optional.of(new RoutePair(cleanEndpoint(m3.group(1)), cleanEndpoint(m3.group(2))));
        }
        return Optional.empty();
    }

    private String cleanEndpoint(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replaceAll("(?i)\\b(please|today|tomorrow|now|route|travel|travelling|going)\\b", "")
                .replaceAll("[,.;!?]+$", "")
                .trim();
    }

    private boolean isFollowUpRouteQuestion(String message) {
        String lower = message.toLowerCase(Locale.ROOT);
        return lower.contains("clear")
                || lower.contains("alternative")
                || lower.contains("closure")
                || lower.contains("avoid")
                || lower.contains("disruption")
                || lower.contains("detour")
                || lower.contains("this route")
                || lower.contains("my route");
    }

    private Optional<RoutePair> extractViaAiIfConfigured(String userMessage) {
        if (!aiConfig.isConfigured()) {
            return Optional.empty();
        }
        String systemPrompt = "Extract travel source and destination from the user's message. "
                + "Respond ONLY with strict JSON: {\"source\": \"...\", \"destination\": \"...\"} "
                + "with empty strings if both locations are not explicitly present.";
        Optional<String> raw = invokeExternalLlm(systemPrompt, userMessage);
        if (raw.isEmpty()) {
            return Optional.empty();
        }
        try {
            String jsonText = stripCodeFences(raw.get());
            JsonNode node = objectMapper.readTree(jsonText);
            String src = node.path("source").asText("").trim();
            String dst = node.path("destination").asText("").trim();
            if (!src.isBlank() && !dst.isBlank()) {
                return Optional.of(new RoutePair(src, dst));
            }
        } catch (Exception ex) {
            log.debug("AI endpoint extraction skipped: {}", ex.getMessage());
        }
        return Optional.empty();
    }

    private Optional<String> callAiWithGroundedFacts(String userMessage, String factsJson, Locale locale) {
        if (!aiConfig.isConfigured()) {
            return Optional.empty();
        }
        String langName = i18n.getLanguageDisplayName(i18n.normalizeCode(locale.getLanguage()));
        String systemPrompt = """
                You are RouteAlert AI, a factual community road awareness assistant.
                Strict rules:
                1. Use ONLY the verified database and routing facts provided in FACTS_JSON.
                2. NEVER invent road closures, events, street names, or live traffic speeds.
                3. If disruptionCount is 0 or activeDisruptions is empty, explicitly say "No reported disruptions found."
                4. When alternativeRoute.available is true, state the alternative distance, travel time, and extra distance/time from FACTS_JSON.
                5. When alternativeRoute.available is false and disruptions exist, clearly state that an alternative route could not be automatically calculated.
                6. Respond concisely in %s.
                """.formatted(langName);

        String prompt = "USER_QUESTION: " + userMessage + "\n\nFACTS_JSON:\n" + factsJson;
        return invokeExternalLlm(systemPrompt, prompt);
    }

    private Optional<String> invokeExternalLlm(String systemPrompt, String userPrompt) {
        try {
            String provider = aiConfig.getProvider() == null ? "gemini" : aiConfig.getProvider().trim().toLowerCase(Locale.ROOT);
            if ("openai".equals(provider)) {
                return callOpenAiCompatible(systemPrompt, userPrompt);
            }
            return callGeminiApi(systemPrompt, userPrompt);
        } catch (Exception ex) {
            log.warn("External AI API call failed; using deterministic RouteAlert fallback: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    private Optional<String> callGeminiApi(String systemPrompt, String userPrompt) throws Exception {
        String baseUrl = (aiConfig.getApiUrl() != null && !aiConfig.getApiUrl().isBlank())
                ? aiConfig.getApiUrl().trim()
                : "https://generativelanguage.googleapis.com/v1beta/models/" + aiConfig.getModel() + ":generateContent";
        String endpoint = baseUrl.contains("?") ? (baseUrl + "&key=" + aiConfig.getApiKey()) : (baseUrl + "?key=" + aiConfig.getApiKey());

        ObjectNode payload = objectMapper.createObjectNode();
        ObjectNode sysInstr = payload.putObject("systemInstruction");
        sysInstr.putArray("parts").addObject().put("text", systemPrompt);

        ArrayNode contents = payload.putArray("contents");
        contents.addObject().putArray("parts").addObject().put("text", userPrompt);

        ObjectNode genConfig = payload.putObject("generationConfig");
        genConfig.put("temperature", 0.2);
        genConfig.put("maxOutputTokens", 450);

        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(12))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            log.warn("Gemini API returned HTTP {}", response.statusCode());
            return Optional.empty();
        }

        JsonNode root = objectMapper.readTree(response.body());
        JsonNode textNode = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");
        if (textNode.isTextual() && !textNode.asText().isBlank()) {
            return Optional.of(textNode.asText().trim());
        }
        return Optional.empty();
    }

    private Optional<String> callOpenAiCompatible(String systemPrompt, String userPrompt) throws Exception {
        String endpoint = (aiConfig.getApiUrl() != null && !aiConfig.getApiUrl().isBlank())
                ? aiConfig.getApiUrl().trim()
                : "https://api.openai.com/v1/chat/completions";

        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("model", aiConfig.getModel());
        payload.put("temperature", 0.2);
        ArrayNode messages = payload.putArray("messages");
        messages.addObject().put("role", "system").put("content", systemPrompt);
        messages.addObject().put("role", "user").put("content", userPrompt);

        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(12))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + aiConfig.getApiKey())
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            log.warn("OpenAI-compatible API returned HTTP {}", response.statusCode());
            return Optional.empty();
        }

        JsonNode root = objectMapper.readTree(response.body());
        JsonNode textNode = root.path("choices").path(0).path("message").path("content");
        if (textNode.isTextual() && !textNode.asText().isBlank()) {
            return Optional.of(textNode.asText().trim());
        }
        return Optional.empty();
    }

    private String formatGroundedRouteReply(RouteSearchResult result, Locale locale) {
        if (result.getStatus() == Status.UNABLE_TO_DETERMINE_ROUTE) {
            return result.getMessage() + " " + i18n.get(locale, "ai.promptExample");
        }

        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.ROOT,
                "%s → %s (%.1f km, ~%d min%s)\n\n",
                result.getSourceLabel(),
                result.getDestinationLabel(),
                result.getRouteDistanceKm(),
                result.getEstimatedTravelMinutes(),
                result.isCorridorApproximation() ? ", corridor estimate" : ""));

        if (result.getStatus() == Status.NO_DISRUPTIONS_FOUND) {
            sb.append(i18n.get(locale, "home.search.clearTitle")).append(".\n");
            sb.append(i18n.get(locale, "ai.noTrafficDisclaimer"));
            return sb.toString();
        }

        sb.append(i18n.get(locale, "ai.foundCount", result.getMatchedDisruptions().size())).append("\n");
        for (MatchedDisruption match : result.getMatchedDisruptions()) {
            Event ev = match.event();
            RoadClosure rc = ev.getRoadClosure();
            String road = rc != null && rc.getRoadName() != null ? rc.getRoadName() : i18n.get(locale, "common.unspecifiedRoad");
            sb.append("• ").append(ev.getTitle())
                    .append(" — ").append(road)
                    .append(" (").append(ev.getLocationName()).append(")")
                    .append(" [").append(ev.getStartTime().format(FMT)).append(" – ").append(ev.getEndTime().format(FMT)).append("]");
            if (rc != null && rc.getAlternativeRoute() != null && !rc.getAlternativeRoute().isBlank()) {
                sb.append(" | Reported detour: ").append(rc.getAlternativeRoute());
            }
            sb.append("\n");
        }

        sb.append("\n");
        if (result.hasAlternativeRoute()) {
            String deltaDist = String.format(Locale.ROOT, "%+.1f km", result.getAdditionalDistanceKm());
            String deltaTime = String.format(Locale.ROOT, "%+d min", result.getAdditionalTravelMinutes());
            sb.append(i18n.get(locale, "ai.altCalculated",
                    String.format(Locale.ROOT, "%.1f", result.getAlternativeDistanceKm()),
                    result.getAlternativeEstimatedMinutes(),
                    deltaDist,
                    deltaTime));
        } else {
            sb.append(i18n.get(locale, "ai.altUnavailable"));
        }
        return sb.toString().trim();
    }

    private String formatGeneralDisruptionsReply(List<Event> activeEvents, Locale locale) {
        if (activeEvents.isEmpty()) {
            return i18n.get(locale, "home.search.clearTitle") + " " + i18n.get(locale, "ai.promptExample");
        }
        StringBuilder sb = new StringBuilder();
        sb.append(i18n.get(locale, "ai.activeSummaryHeader", activeEvents.size())).append("\n");
        int limit = Math.min(4, activeEvents.size());
        for (int i = 0; i < limit; i++) {
            Event ev = activeEvents.get(i);
            String road = ev.getRoadClosure() != null && ev.getRoadClosure().getRoadName() != null
                    ? ev.getRoadClosure().getRoadName()
                    : ev.getLocationName();
            sb.append("• ").append(ev.getTitle()).append(" — ").append(road)
                    .append(" (").append(ev.getLocationName()).append(")\n");
        }
        sb.append("\n").append(i18n.get(locale, "ai.promptExample"));
        return sb.toString();
    }

    private String buildRouteFactsJson(String question, RouteSearchResult result) {
        try {
            ObjectNode root = objectMapper.createObjectNode();
            root.put("status", result.getStatus().name());
            root.put("source", result.getSourceLabel());
            root.put("destination", result.getDestinationLabel());
            root.put("originalDistanceKm", Math.round(result.getRouteDistanceKm() * 10.0) / 10.0);
            root.put("originalEstimatedMinutes", result.getEstimatedTravelMinutes());
            root.put("corridorApproximation", result.isCorridorApproximation());
            root.put("disruptionCount", result.getMatchedDisruptions().size());

            ArrayNode disruptions = root.putArray("matchedDisruptions");
            for (MatchedDisruption m : result.getMatchedDisruptions()) {
                Event ev = m.event();
                ObjectNode d = disruptions.addObject();
                d.put("title", ev.getTitle());
                d.put("category", ev.getCategory().getDisplayName());
                d.put("location", ev.getLocationName());
                d.put("affectedRoad", ev.getRoadClosure() != null ? ev.getRoadClosure().getRoadName() : "Unspecified");
                d.put("manualAlternativeNote", ev.getRoadClosure() != null ? ev.getRoadClosure().getAlternativeRoute() : null);
                d.put("startTime", ev.getStartTime().format(FMT));
                d.put("endTime", ev.getEndTime().format(FMT));
                d.put("distanceFromRouteKm", Math.round(m.distanceFromRouteKm() * 100.0) / 100.0);
            }

            ObjectNode alt = root.putObject("alternativeRoute");
            alt.put("available", result.hasAlternativeRoute());
            if (result.hasAlternativeRoute()) {
                alt.put("distanceKm", Math.round(result.getAlternativeDistanceKm() * 10.0) / 10.0);
                alt.put("estimatedMinutes", result.getAlternativeEstimatedMinutes());
                alt.put("additionalDistanceKm", Math.round(result.getAdditionalDistanceKm() * 10.0) / 10.0);
                alt.put("additionalMinutes", result.getAdditionalTravelMinutes());
                alt.put("summary", result.getAlternativeSummary());
            }
            return objectMapper.writeValueAsString(root);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private String buildActiveDisruptionsJson(String question, List<Event> activeEvents) {
        try {
            ObjectNode root = objectMapper.createObjectNode();
            root.put("activeDisruptionCount", activeEvents.size());
            ArrayNode arr = root.putArray("activeDisruptions");
            int count = 0;
            for (Event ev : activeEvents) {
                if (count++ >= 6) break;
                ObjectNode d = arr.addObject();
                d.put("title", ev.getTitle());
                d.put("location", ev.getLocationName());
                d.put("affectedRoad", ev.getRoadClosure() != null ? ev.getRoadClosure().getRoadName() : "Unspecified");
                d.put("status", ev.getLifecycleLabel());
            }
            return objectMapper.writeValueAsString(root);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private List<Event> safeActiveApprovedEvents() {
        try {
            return eventDAO.findActiveAndUpcomingApprovedEvents();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String stripCodeFences(String raw) {
        String s = raw.trim();
        if (s.startsWith("```")) {
            int firstNewline = s.indexOf('\n');
            if (firstNewline > 0) {
                s = s.substring(firstNewline + 1);
            }
            if (s.endsWith("```")) {
                s = s.substring(0, s.length() - 3);
            }
        }
        return s.trim();
    }

    public record RoutePair(String source, String destination) {
    }

    public record AiChatResponse(String responseId,
                                 String replyText,
                                 RouteSearchResult routeResult,
                                 boolean usedLiveAiApi) {
    }
}
