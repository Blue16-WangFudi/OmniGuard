package com.omniguard.ai.riskdetector.model.database;

import java.util.List;

public class DetectionTypeCategoryGroup {
    private String detectionType;
    private String category;
    private List<String> ids;

    // 构造方法、getter 和 setter
    public DetectionTypeCategoryGroup() {}

    public DetectionTypeCategoryGroup(String detectionType, String category, List<String> ids) {
        this.detectionType = detectionType;
        this.category = category;
        this.ids = ids;
    }

    // Getters and Setters
    public String getDetectionType() { return detectionType; }
    public void setDetectionType(String detectionType) { this.detectionType = detectionType; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public List<String> getIds() { return ids; }
    public void setIds(List<String> ids) { this.ids = ids; }
}