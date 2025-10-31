package com.omniguard.ai.riskdetector.dto.request;


import com.omniguard.ai.riskdetector.config.enumeration.detection.DetectionType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GetDetectionCategoryRequest {
    private DetectionType detectionType;
}
