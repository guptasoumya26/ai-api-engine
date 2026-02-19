package com.aiapi.engine.service;

import com.aiapi.engine.model.*;
import com.google.gson.*;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Calls the OpenAI Chat Completions API with function/tool-use so the LLM can
 * list, inspect, and trigger saved APIs on behalf of the user.
 *
 * Conversation format follows the OpenAI spec:
 *   system → user ↔ assistant (with optional tool_calls / tool result turns)
 */
public class LLMService {

    private static final Logger log = Logger.getLogger(LLMService.class.getName());
    private static final String API_URL = "https://api.openai.com/v1/chat/completions";

    private final StorageService      storageService;
    private final ApiExecutorService  executorService;
    private final ReportService       reportService;
    private final TokenBudgetService  tokenBudget;
    private final HttpClient          httpClient;
    private final Gson                gson;

    public LLMService(StorageService storageService, ApiExecutorService executorService,
                      ReportService reportService, TokenBudgetService tokenBudget) {
        this.storageService  = storageService;
        this.executorService = executorService;
        this.reportService   = reportService;
        this.tokenBudget     = tokenBudget;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(30))
                .build();
        this.gson = new GsonBuilder().setPrettyPrinting().create();
    }

    /**
     * Send a chat turn.
     * @param messages  mutable list of {role, content} maps (conversation history)
     * @param onToolUse called on calling thread whenever a tool is invoked
     * @return assistant's final text reply
     */
    public String chat(List<Map<String, Object>> messages, Consumer<String> onToolUse) {
        AppSettings settings = storageService.getSettings();
        String apiKey = settings.getOpenAiApiKey();
        if (apiKey == null || apiKey.isBlank())
            return "Please configure your OpenAI API key in Settings → Preferences.";

        try {
            return callWithHistory(messages, settings, onToolUse, apiKey);
        } catch (Exception e) {
            log.severe("LLM error: " + e.getMessage());
            return "Error communicating with OpenAI: " + e.getMessage();
        }
    }

    // ── Core call loop ─────────────────────────────────────────────────────────

    private String callWithHistory(List<Map<String, Object>> messages,
                                   AppSettings settings,
                                   Consumer<String> onToolUse,
                                   String apiKey) throws Exception {
        // Build full message array (system + history)
        JsonArray msgArray = new JsonArray();

        JsonObject systemMsg = new JsonObject();
        systemMsg.addProperty("role", "system");
        systemMsg.addProperty("content", buildSystemPrompt());
        msgArray.add(systemMsg);

        for (Map<String, Object> m : messages) {
            msgArray.add(gson.toJsonTree(m));
        }

        // Build request body
        JsonObject body = new JsonObject();
        body.addProperty("model", settings.getOpenAiModel());
        body.addProperty("max_tokens", 4096);
        body.add("messages", msgArray);
        body.add("tools", TOOLS_JSON);
        body.addProperty("tool_choice", "auto");

        // Enforce token rate limits; blocks with countdown if minute window is full.
        tokenBudget.checkAndWait(onToolUse);

        String raw = httpPost(body.toString(), apiKey);
        JsonObject response = JsonParser.parseString(raw).getAsJsonObject();

        // Record token usage from the response (if present).
        if (response.has("usage") && !response.get("usage").isJsonNull()) {
            JsonObject usage = response.getAsJsonObject("usage");
            if (usage.has("total_tokens")) {
                tokenBudget.recordUsage(usage.get("total_tokens").getAsInt());
            }
        }

        if (response.has("error")) {
            JsonObject err = response.getAsJsonObject("error");
            return "API Error: " + err.get("message").getAsString();
        }

        return processResponse(response, messages, settings, onToolUse, apiKey);
    }

    // ── Response processing ────────────────────────────────────────────────────

    private String processResponse(JsonObject response,
                                   List<Map<String, Object>> messages,
                                   AppSettings settings,
                                   Consumer<String> onToolUse,
                                   String apiKey) throws Exception {

        JsonObject choice  = response.getAsJsonArray("choices").get(0).getAsJsonObject();
        JsonObject message = choice.getAsJsonObject("message");
        String finishReason = choice.has("finish_reason") ? choice.get("finish_reason").getAsString() : "";

        if ("tool_calls".equals(finishReason)) {
            // Add assistant message (with tool_calls) to history
            Map<String, Object> assistantMsg = gson.fromJson(message, Map.class);
            messages.add(assistantMsg);

            // Process each tool call and append tool results
            JsonArray toolCalls = message.getAsJsonArray("tool_calls");
            for (JsonElement tcElem : toolCalls) {
                JsonObject tc     = tcElem.getAsJsonObject();
                String toolCallId = tc.get("id").getAsString();
                JsonObject fn     = tc.getAsJsonObject("function");
                String toolName   = fn.get("name").getAsString();
                String argsStr    = fn.has("arguments") ? fn.get("arguments").getAsString() : "{}";
                JsonObject args   = JsonParser.parseString(argsStr).getAsJsonObject();

                if (onToolUse != null) onToolUse.accept("Calling: " + toolName + "…");
                String result = executeTool(toolName, args);

                Map<String, Object> toolResult = new LinkedHashMap<>();
                toolResult.put("role", "tool");
                toolResult.put("tool_call_id", toolCallId);
                toolResult.put("content", result);
                messages.add(toolResult);
            }

            // Continue conversation with tool results injected
            return callWithHistory(messages, settings, onToolUse, apiKey);

        } else {
            // Regular text response
            String content = message.has("content") && !message.get("content").isJsonNull()
                    ? message.get("content").getAsString() : "";
            return content;
        }
    }

    // ── Tool execution ─────────────────────────────────────────────────────────

    private String executeTool(String toolName, JsonObject input) {
        return switch (toolName) {
            case "list_apis" -> {
                JsonArray arr = new JsonArray();
                for (ApiRequest api : storageService.getAllApis()) {
                    JsonObject o = new JsonObject();
                    o.addProperty("id",     api.getId());
                    o.addProperty("name",   api.getName());
                    o.addProperty("method", api.getMethod());
                    o.addProperty("url",    api.getUrl());
                    arr.add(o);
                }
                yield gson.toJson(arr);
            }
            case "get_api_details" -> {
                String name = str(input, "api_name");
                ApiRequest api = findByName(name);
                if (api == null) yield "{\"error\":\"API not found: " + name + "\"}";
                yield gson.toJson(api);
            }
            case "trigger_api" -> {
                String name = str(input, "api_name");
                ApiRequest api = findByName(name);
                if (api == null) yield "{\"error\":\"API not found: " + name + "\"}";

                Map<String, String> hdr = objToMap(input, "header_overrides");
                Map<String, String> prm = objToMap(input, "param_overrides");
                String bodyOvr = input.has("body_override") && !input.get("body_override").isJsonNull()
                        ? input.get("body_override").getAsString() : null;

                ApiResponse resp = executorService.executeWithOverrides(api, hdr, prm, bodyOvr);

                ExecutionReport chatReport = new ExecutionReport();
                chatReport.setId(UUID.randomUUID().toString());
                chatReport.setTimestamp(LocalDateTime.now().toString());
                chatReport.setType(ExecutionReport.ReportType.CHAT);
                chatReport.setChatContext("Triggered via LLM chat: " + name);
                chatReport.addExecution(resp);
                reportService.saveReport(chatReport);

                JsonObject r = new JsonObject();
                r.addProperty("status_code",     resp.getStatusCode());
                r.addProperty("success",          resp.isSuccess());
                r.addProperty("response_time_ms", resp.getResponseTimeMs());
                r.addProperty("body",             resp.getBody());
                if (resp.getErrorMessage() != null) r.addProperty("error", resp.getErrorMessage());
                yield gson.toJson(r);
            }
            default -> "{\"error\":\"Unknown tool: " + toolName + "\"}";
        };
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private ApiRequest findByName(String name) {
        if (name == null || name.isBlank()) return null;
        List<ApiRequest> apis = storageService.getAllApis();
        for (ApiRequest a : apis) if (name.equalsIgnoreCase(a.getName())) return a;
        for (ApiRequest a : apis)
            if (a.getName() != null && a.getName().toLowerCase().contains(name.toLowerCase())) return a;
        return null;
    }

    private String str(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
    }

    private Map<String, String> objToMap(JsonObject o, String key) {
        if (!o.has(key) || o.get(key).isJsonNull()) return null;
        Map<String, String> map = new LinkedHashMap<>();
        o.getAsJsonObject(key).entrySet().forEach(e -> map.put(e.getKey(), e.getValue().getAsString()));
        return map;
    }

    private String buildSystemPrompt() {
        StringBuilder sb = new StringBuilder();
        sb.append("You are an intelligent API testing assistant embedded in AI API Engine. ");
        sb.append("Help users interact with their saved REST APIs using natural language.\n\n");
        sb.append("Saved APIs:\n");
        for (ApiRequest api : storageService.getAllApis())
            sb.append("  - ").append(api.getName())
              .append(" [").append(api.getMethod()).append("] ").append(api.getUrl()).append("\n");
        sb.append("\nRules:\n");
        sb.append("- When asked to run an API with modifications, use trigger_api with overrides.\n");
        sb.append("- Overrides are TEMPORARY and never modify the saved API.\n");
        sb.append("- Tell the user what you are doing before calling a tool.\n");
        return sb.toString();
    }

    private String httpPost(String body, String apiKey) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(API_URL))
                .header("Content-Type",  "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .timeout(Duration.ofSeconds(120))
                .build();
        return httpClient.send(req, HttpResponse.BodyHandlers.ofString()).body();
    }

    // ── Static tool schema (OpenAI function format) ────────────────────────────

    private static final JsonArray TOOLS_JSON = JsonParser.parseString("""
        [
          {
            "type": "function",
            "function": {
              "name": "list_apis",
              "description": "List all saved APIs with their names, methods, and URLs.",
              "parameters": { "type": "object", "properties": {} }
            }
          },
          {
            "type": "function",
            "function": {
              "name": "get_api_details",
              "description": "Get full configuration of a specific API.",
              "parameters": {
                "type": "object",
                "properties": {
                  "api_name": { "type": "string", "description": "Name of the API" }
                },
                "required": ["api_name"]
              }
            }
          },
          {
            "type": "function",
            "function": {
              "name": "trigger_api",
              "description": "Execute an API with optional temporary overrides (does NOT save changes).",
              "parameters": {
                "type": "object",
                "properties": {
                  "api_name":         { "type": "string", "description": "Name of the API to trigger" },
                  "header_overrides": { "type": "object", "description": "Temporary header key-value overrides" },
                  "param_overrides":  { "type": "object", "description": "Temporary query-param key-value overrides" },
                  "body_override":    { "type": "string", "description": "Full JSON body replacement string" }
                },
                "required": ["api_name"]
              }
            }
          }
        ]
        """).getAsJsonArray();
}
