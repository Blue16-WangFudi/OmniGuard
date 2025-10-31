package com.omniguard.ai.riskdetector.repository.database;


import com.omniguard.ai.riskdetector.config.enumeration.detection.DetectionType;
import com.omniguard.ai.riskdetector.config.enumeration.detection.StepType;
import com.omniguard.ai.riskdetector.config.enumeration.detection.TemplateType;
import com.omniguard.ai.riskdetector.model.database.OmniguardTemplate;
import org.springframework.data.mongodb.repository.MongoRepository;


public interface TemplateRepository extends MongoRepository<OmniguardTemplate, String> {
    OmniguardTemplate findOmniguardRuleByDetectionTypeAndTemplateType(DetectionType detectionType, TemplateType templateType);
    OmniguardTemplate findOmniguardRuleByDetectionTypeAndTemplateTypeAndStepType(DetectionType detectionType, TemplateType templateType, StepType stepType);
}