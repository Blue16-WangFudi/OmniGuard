package com.omniguard.ai.riskdetector.model.database;

import com.omniguard.ai.riskdetector.config.enumeration.detection.DetectionType;
import com.omniguard.ai.riskdetector.config.enumeration.detection.RuleType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.Map;

@Data
@Document(collection = "OmniGuard_rule")
@NoArgsConstructor
@AllArgsConstructor
public class OmniguardRule {
    @Id
    private String id;
    private DetectionType detectionType; //对应哪种检测规则的规则
    private RuleType ruleType; //规则类型
    /**
     * TODO 前面两个没有想好，预制分类的key为类别名称，value为描述
     */
    private Map<String,Object> data; //保存的数据，根据实际情况存储

}
