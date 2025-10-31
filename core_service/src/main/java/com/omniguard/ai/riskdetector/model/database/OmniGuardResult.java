package com.omniguard.ai.riskdetector.model.database;

import com.omniguard.ai.riskdetector.config.enumeration.detection.DetectionMode;
import com.omniguard.ai.riskdetector.config.enumeration.detection.DetectionType;
import com.omniguard.ai.riskdetector.dto.CategoryProbability;
import com.omniguard.ai.riskdetector.model.DetectorObject;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.Date;
import java.util.List;
import java.util.Map;

@Data
@Document(collection = "OmniGuard_result")
@NoArgsConstructor
/**
 * 存储检测结果的模型
 */
@AllArgsConstructor
public class OmniGuardResult {
    @Id
    private String id;
    private Date createTime;
    private DetectionType detectionType;// 识别类型 ai risk deepfake
    private DetectionMode detectionMode;// 识别模式
    private Map<String,Object> dataSource; // 数据来源
    private List<DetectorObject> data;// 检测的数据来源
    private List<CategoryProbability> category; // 检测结果分类
    private Map<String, Object> summary; // 检测结果摘要


}