package com.omniguard.ai.riskdetector.repository.database;


import com.omniguard.ai.riskdetector.config.enumeration.detection.DetectionType;
import com.omniguard.ai.riskdetector.config.enumeration.detection.RuleType;
import com.omniguard.ai.riskdetector.model.database.OmniguardRule;
import org.springframework.data.mongodb.repository.MongoRepository;


public interface RuleRepository extends MongoRepository<OmniguardRule, String> {
    OmniguardRule findOmniguardRuleByDetectionTypeAndRuleType(DetectionType detectionType, RuleType ruleType);
}