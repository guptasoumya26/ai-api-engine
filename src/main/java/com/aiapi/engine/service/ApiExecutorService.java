package com.aiapi.engine.service;

import com.aiapi.engine.model.*;
import com.google.gson.*;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.PathNotFoundException;
import io.restassured.RestAssured;
import io.restassured.config.HttpClientConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import java.time.LocalDateTime;
import java.util.*;
import java.util.logging.Logger;

public class ApiExecutorService {

    private static final Logger log = Logger.getLogger(ApiExecutorService.class.getName());

    private final StorageService storageService;
    private final ReportService reportService;
    private final Map<String, ApiResponse> responseCache = new LinkedHashMap<>();
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    public ApiExecutorService(StorageService storageService, ReportService reportService) {
        this.storageService = storageService;
        this.reportService  = reportService;
        RestAssured.useRelaxedHTTPSValidation();
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /** Execute a saved API, resolving dependencies, and cache the response. */
    public ApiResponse execute(ApiRequest request) {
        return executeInternal(request, new HashSet<>(), true);
    }

    /**
     * Execute with temporary overrides — does NOT persist changes or overwrite the cache entry
     * for the original API so dependent APIs still see the real cached value.
     */
    public ApiResponse executeWithOverrides(ApiRequest original,
                                            Map<String, String> headerOverrides,
                                            Map<String, String> paramOverrides,
                                            String bodyOverride) {
        ApiRequest temp = original.deepCopy();
        if (headerOverrides != null)  temp.getHeaders().putAll(headerOverrides);
        if (paramOverrides  != null)  temp.getQueryParams().putAll(paramOverrides);
        if (bodyOverride    != null && !bodyOverride.isBlank()) temp.setBody(bodyOverride);
        return executeInternal(temp, new HashSet<>(), false);
    }

    /** Execute all provided APIs in dependency order (topological sort). */
    public ExecutionReport executeAll(List<ApiRequest> requests) {
        clearCache();
        ExecutionReport report = new ExecutionReport();
        report.setId(UUID.randomUUID().toString());
        report.setTimestamp(LocalDateTime.now().toString());
        report.setType(ExecutionReport.ReportType.BATCH);

        for (ApiRequest req : topologicalSort(requests)) {
            report.addExecution(executeInternal(req, new HashSet<>(), true));
        }
        reportService.saveReport(report);
        return report;
    }

    public void clearCache() { responseCache.clear(); }

    public Map<String, ApiResponse> getResponseCache() {
        return Collections.unmodifiableMap(responseCache);
    }

    // ── Internal execution ────────────────────────────────────────────────────

    private ApiResponse executeInternal(ApiRequest request, Set<String> visited, boolean cache) {
        if (visited.contains(request.getId())) {
            ApiResponse err = new ApiResponse();
            err.setApiId(request.getId());
            err.setApiName(request.getName());
            err.setSuccess(false);
            err.setErrorMessage("Circular dependency detected");
            return err;
        }
        visited.add(request.getId());

        ApiRequest resolved = resolveDependencies(request, visited, cache);
        ApiResponse response = callApi(resolved);

        if (cache) responseCache.put(request.getId(), response);
        return response;
    }

    // ── Dependency resolution ─────────────────────────────────────────────────

    private ApiRequest resolveDependencies(ApiRequest request, Set<String> visited, boolean cache) {
        if (request.getDependencies() == null || request.getDependencies().isEmpty()) return request;

        ApiRequest resolved = request.deepCopy();

        for (ApiDependency dep : request.getDependencies()) {
            ApiResponse parentResp = responseCache.get(dep.getParentApiId());

            if (parentResp == null) {
                ApiRequest parent = storageService.getApi(dep.getParentApiId());
                if (parent == null) {
                    log.warning("Parent API not found: " + dep.getParentApiId());
                    continue;
                }
                parentResp = executeInternal(parent, new HashSet<>(visited), cache);
                if (cache) responseCache.put(dep.getParentApiId(), parentResp);
            }

            if (!parentResp.isSuccess() || parentResp.getBody() == null) continue;

            try {
                Object extracted = JsonPath.read(parentResp.getBody(), dep.getParentResponsePath());
                String value = extracted != null ? extracted.toString() : "";

                switch (dep.getTargetType()) {
                    case HEADER     -> resolved.getHeaders().put(dep.getTargetKey(), value);
                    case QUERY_PARAM -> resolved.getQueryParams().put(dep.getTargetKey(), value);
                    case BODY       -> resolved.setBody(injectIntoBody(resolved.getBody(), dep.getTargetKey(), value));
                }
            } catch (PathNotFoundException e) {
                log.warning("JSONPath not found: " + dep.getParentResponsePath());
            } catch (Exception e) {
                log.warning("Dependency extraction error: " + e.getMessage());
            }
        }
        return resolved;
    }

    /** Injects a value into a JSON body at the given dot-notation key path. */
    private String injectIntoBody(String body, String targetKey, String value) {
        if (body == null || body.isBlank()) {
            return "{\"" + targetKey + "\": \"" + value + "\"}";
        }
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();
            String[] parts = targetKey.split("\\.");
            JsonObject cursor = root;
            for (int i = 0; i < parts.length - 1; i++) {
                if (!cursor.has(parts[i]) || !cursor.get(parts[i]).isJsonObject())
                    cursor.add(parts[i], new JsonObject());
                cursor = cursor.getAsJsonObject(parts[i]);
            }
            String leaf = parts[parts.length - 1];
            try { cursor.addProperty(leaf, Long.parseLong(value)); }
            catch (NumberFormatException e1) {
                try { cursor.addProperty(leaf, Double.parseDouble(value)); }
                catch (NumberFormatException e2) {
                    if ("true".equalsIgnoreCase(value) || "false".equalsIgnoreCase(value))
                        cursor.addProperty(leaf, Boolean.parseBoolean(value));
                    else
                        cursor.addProperty(leaf, value);
                }
            }
            return gson.toJson(root);
        } catch (Exception e) {
            return body;
        }
    }

    // ── HTTP call via REST Assured ────────────────────────────────────────────

    private ApiResponse callApi(ApiRequest request) {
        ApiResponse resp = new ApiResponse();
        resp.setApiId(request.getId());
        resp.setApiName(request.getName());
        resp.setTimestamp(LocalDateTime.now().toString());
        resp.setRequestUrl(request.getUrl());
        resp.setRequestMethod(request.getMethod());

        try {
            int timeout = storageService.getSettings().getRequestTimeout();
            RestAssuredConfig config = RestAssuredConfig.newConfig()
                    .httpClient(HttpClientConfig.httpClientConfig()
                            .setParam("http.connection.timeout", timeout)
                            .setParam("http.socket.timeout", timeout));
            RequestSpecification spec = RestAssured.given().config(config);

            if (request.getHeaders() != null && !request.getHeaders().isEmpty())
                spec = spec.headers(request.getHeaders());

            if (request.getQueryParams() != null && !request.getQueryParams().isEmpty())
                spec = spec.queryParams(request.getQueryParams());

            if (request.getBody() != null && !request.getBody().isBlank()) {
                String ct = request.getHeaders() != null
                        ? request.getHeaders().getOrDefault("Content-Type", "application/json")
                        : "application/json";
                spec = spec.body(request.getBody()).contentType(ct);
            }

            long start = System.currentTimeMillis();
            Response response = switch (request.getMethod() != null ? request.getMethod().toUpperCase() : "GET") {
                case "POST"    -> spec.post(request.getUrl());
                case "PUT"     -> spec.put(request.getUrl());
                case "DELETE"  -> spec.delete(request.getUrl());
                case "PATCH"   -> spec.patch(request.getUrl());
                default        -> spec.get(request.getUrl());
            };
            resp.setResponseTimeMs(System.currentTimeMillis() - start);
            resp.setStatusCode(response.getStatusCode());

            // Pretty-print JSON body
            String rawBody = response.getBody().asString();
            try {
                resp.setBody(gson.toJson(JsonParser.parseString(rawBody)));
            } catch (Exception e) {
                resp.setBody(rawBody);
            }

            Map<String, String> respHeaders = new LinkedHashMap<>();
            response.getHeaders().forEach(h -> respHeaders.put(h.getName(), h.getValue()));
            resp.setHeaders(respHeaders);

            resp.setSuccess(response.getStatusCode() >= 200 && response.getStatusCode() < 300);

        } catch (Exception e) {
            resp.setSuccess(false);
            resp.setErrorMessage(e.getMessage());
        }
        return resp;
    }

    // ── Topological sort ──────────────────────────────────────────────────────

    private List<ApiRequest> topologicalSort(List<ApiRequest> requests) {
        Map<String, ApiRequest> idMap = new LinkedHashMap<>();
        for (ApiRequest r : requests) idMap.put(r.getId(), r);

        List<ApiRequest> sorted  = new ArrayList<>();
        Set<String>      visited = new HashSet<>();
        Set<String>      inStack = new HashSet<>();

        for (ApiRequest r : requests)
            if (!visited.contains(r.getId()))
                dfsSort(r, idMap, visited, inStack, sorted);

        return sorted;
    }

    private void dfsSort(ApiRequest node, Map<String, ApiRequest> idMap,
                         Set<String> visited, Set<String> inStack, List<ApiRequest> sorted) {
        inStack.add(node.getId());
        if (node.getDependencies() != null) {
            for (ApiDependency dep : node.getDependencies()) {
                ApiRequest parent = idMap.get(dep.getParentApiId());
                if (parent != null && !visited.contains(parent.getId()) && !inStack.contains(parent.getId()))
                    dfsSort(parent, idMap, visited, inStack, sorted);
            }
        }
        inStack.remove(node.getId());
        visited.add(node.getId());
        sorted.add(node);
    }
}
