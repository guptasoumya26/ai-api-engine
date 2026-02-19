package com.aiapi.engine.service;

import com.aiapi.engine.model.ApiRequest;
import com.google.gson.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class PostmanImportService {

    private final StorageService storageService;

    public PostmanImportService(StorageService storageService) {
        this.storageService = storageService;
    }

    /**
     * Imports a Postman Collection (v2.0/v2.1) JSON file.
     * Returns the list of imported ApiRequests.
     */
    public List<ApiRequest> importCollection(Path filePath) throws IOException {
        String json = Files.readString(filePath);
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();

        String collectionId   = UUID.randomUUID().toString();
        String collectionName = "Imported Collection";

        if (root.has("info")) {
            JsonObject info = root.getAsJsonObject("info");
            if (info.has("name")) collectionName = info.get("name").getAsString();
        }

        List<ApiRequest> imported = new ArrayList<>();
        if (root.has("item")) {
            processItems(root.getAsJsonArray("item"), collectionId, collectionName, "", imported);
        }

        for (ApiRequest api : imported) {
            storageService.saveOrUpdateApi(api);
        }
        return imported;
    }

    private void processItems(JsonArray items, String collectionId, String collectionName,
                               String prefix, List<ApiRequest> result) {
        if (items == null) return;
        for (JsonElement elem : items) {
            if (!elem.isJsonObject()) continue;
            JsonObject item = elem.getAsJsonObject();

            if (item.has("item")) {
                // Folder — recurse
                String folderName = item.has("name") ? item.get("name").getAsString() : "";
                String newPrefix  = prefix.isEmpty() ? folderName : prefix + " / " + folderName;
                processItems(item.getAsJsonArray("item"), collectionId, collectionName, newPrefix, result);
            } else if (item.has("request")) {
                ApiRequest api = parseRequest(item, collectionId, collectionName, prefix);
                if (api != null) result.add(api);
            }
        }
    }

    private ApiRequest parseRequest(JsonObject item, String collectionId,
                                     String collectionName, String prefix) {
        try {
            ApiRequest api = new ApiRequest();
            api.setCollectionId(collectionId);
            api.setCollectionName(collectionName);

            String name = item.has("name") ? item.get("name").getAsString() : "Unnamed";
            api.setName(prefix.isEmpty() ? name : prefix + " / " + name);

            JsonObject request = item.getAsJsonObject("request");

            // Method
            if (request.has("method"))
                api.setMethod(request.get("method").getAsString().toUpperCase());

            // URL
            if (request.has("url")) {
                JsonElement urlElem = request.get("url");
                if (urlElem.isJsonPrimitive()) {
                    api.setUrl(urlElem.getAsString());
                } else if (urlElem.isJsonObject()) {
                    JsonObject urlObj = urlElem.getAsJsonObject();
                    if (urlObj.has("raw")) {
                        String raw = urlObj.get("raw").getAsString();
                        int qIdx = raw.indexOf('?');
                        api.setUrl(qIdx >= 0 ? raw.substring(0, qIdx) : raw);
                    }
                    // Query params
                    if (urlObj.has("query")) {
                        Map<String, String> params = new LinkedHashMap<>();
                        for (JsonElement qe : urlObj.getAsJsonArray("query")) {
                            if (!qe.isJsonObject()) continue;
                            JsonObject q = qe.getAsJsonObject();
                            boolean disabled = q.has("disabled") && q.get("disabled").getAsBoolean();
                            if (!disabled && q.has("key") && q.has("value"))
                                params.put(q.get("key").getAsString(), q.get("value").getAsString());
                        }
                        api.setQueryParams(params);
                    }
                }
            }

            // Headers
            if (request.has("header")) {
                Map<String, String> headers = new LinkedHashMap<>();
                for (JsonElement he : request.getAsJsonArray("header")) {
                    if (!he.isJsonObject()) continue;
                    JsonObject h = he.getAsJsonObject();
                    boolean disabled = h.has("disabled") && h.get("disabled").getAsBoolean();
                    if (!disabled && h.has("key") && h.has("value"))
                        headers.put(h.get("key").getAsString(), h.get("value").getAsString());
                }
                api.setHeaders(headers);
            }

            // Body
            if (request.has("body")) {
                JsonObject body = request.getAsJsonObject("body");
                if (body.has("raw")) api.setBody(body.get("raw").getAsString());
            }

            // Description
            if (request.has("description")) {
                JsonElement desc = request.get("description");
                if (desc.isJsonPrimitive()) api.setDescription(desc.getAsString());
            }

            return api;
        } catch (Exception e) {
            return null;
        }
    }
}
