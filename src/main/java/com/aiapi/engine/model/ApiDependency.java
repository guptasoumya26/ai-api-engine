package com.aiapi.engine.model;

public class ApiDependency {

    public enum TargetType {
        HEADER, QUERY_PARAM, BODY
    }

    private String parentApiId;
    private String parentApiName;
    /** JSONPath expression to extract from parent response, e.g. $.token */
    private String parentResponsePath;
    private TargetType targetType;
    /** Key name in the target: header name, param name, or dot-notation body path */
    private String targetKey;

    public ApiDependency() {}

    public ApiDependency(String parentApiId, String parentApiName,
                         String parentResponsePath, TargetType targetType, String targetKey) {
        this.parentApiId = parentApiId;
        this.parentApiName = parentApiName;
        this.parentResponsePath = parentResponsePath;
        this.targetType = targetType;
        this.targetKey = targetKey;
    }

    public String getParentApiId() { return parentApiId; }
    public void setParentApiId(String parentApiId) { this.parentApiId = parentApiId; }

    public String getParentApiName() { return parentApiName; }
    public void setParentApiName(String parentApiName) { this.parentApiName = parentApiName; }

    public String getParentResponsePath() { return parentResponsePath; }
    public void setParentResponsePath(String parentResponsePath) { this.parentResponsePath = parentResponsePath; }

    public TargetType getTargetType() { return targetType; }
    public void setTargetType(TargetType targetType) { this.targetType = targetType; }

    public String getTargetKey() { return targetKey; }
    public void setTargetKey(String targetKey) { this.targetKey = targetKey; }

    @Override
    public String toString() {
        return parentApiName + " [" + parentResponsePath + "] → " + targetType + ":" + targetKey;
    }
}
