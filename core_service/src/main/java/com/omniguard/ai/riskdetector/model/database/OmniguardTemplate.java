package com.omniguard.ai.riskdetector.model.database;

import com.omniguard.ai.riskdetector.config.enumeration.detection.DetectionType;
import com.omniguard.ai.riskdetector.config.enumeration.detection.RuleType;
import com.omniguard.ai.riskdetector.config.enumeration.detection.StepType;
import com.omniguard.ai.riskdetector.config.enumeration.detection.TemplateType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.Map;

@Data
@Document(collection = "OmniGuard_template")
@NoArgsConstructor
@AllArgsConstructor
/**
 * 要检测的提示词模板，适用于LangChain
 */
public class OmniguardTemplate {
    @Id
    private String id;
    private DetectionType detectionType; //对应哪种检测规则的规则
    private TemplateType templateType; // 模板的类型，是system、user还是json
    private StepType stepType; // 模板的步骤，是特征提取、风险分类还是总结生成
    private String data; // 系统提示词正文内容（如果是json也转为文本保存）

}
