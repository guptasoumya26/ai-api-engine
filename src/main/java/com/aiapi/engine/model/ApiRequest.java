package com.aiapi.engine.model;

import java.time.LocalDateTime;
import java.util.*;

public class ApiRequest {
    private String id;
    private String name;
    private String description;
    private String url;
    private String method;
    private Map<String, String> headers;
    private Map<String, String> queryParams;
    private String body;
    private String collectionId;
    private String collectionName;
    private List<ApiDependency> dependencies;
    private String createdAt;
    private String updatedAt;

    public ApiRequest() {
        this.id = UUID.randomUUID().toString();
        this.headers = new LinkedHashMap<>();
        this.queryParams = new LinkedHashMap<>();
        this.dependencies = new ArrayList<>();
        this.method = "GET";
        this.collectionName = "Default";
        String now = LocalDateTime.now().toString();
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** Creates a deep copy for temporary (non-destructive) overrides */
    public ApiRequest deepCopy() {
        ApiRequest copy = new ApiRequest();
        copy.id = this.id;
        copy.name = this.name;
        copy.description = this.description;
        copy.url = this.url;
        copy.method = this.method;
        copy.headers = new LinkedHashMap<>(this.headers);
        copy.queryParams = new LinkedHashMap<>(this.queryParams);
        copy.body = this.body;
        copy.collectionId = this.collectionId;
        copy.collectionName = this.collectionName;
        copy.dependencies = new ArrayList<>(this.dependencies);
        copy.createdAt = this.createdAt;
        copy.updatedAt = this.updatedAt;
        return copy;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public String getMethod() { return method; }
    public void setMethod(String method) { this.method = method; }

    public Map<String, String> getHeaders() { return headers; }
    public void setHeaders(Map<String, String> headers) { this.headers = headers; }

    public Map<String, String> getQueryParams() { return queryParams; }
    public void setQueryParams(Map<String, String> queryParams) { this.queryParams = queryParams; }

    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }

    public String getCollectionId() { return collectionId; }
    public void setCollectionId(String collectionId) { this.collectionId = collectionId; }

    public String getCollectionName() { return collectionName; }
    public void setCollectionName(String collectionName) { this.collectionName = collectionName; }

    public List<ApiDependency> getDependencies() { return dependencies; }
    public void setDependencies(List<ApiDependency> dependencies) { this.dependencies = dependencies; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }

    @Override
    public String toString() { return name != null ? name : "Unnamed API"; }
}
