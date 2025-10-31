package com.omniguard.ai.riskdetector.model.database;

import com.omniguard.ai.riskdetector.config.enumeration.detection.DetectionMode;
import com.omniguard.ai.riskdetector.config.enumeration.detection.DetectionType;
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
@Document(collection = "OmniGuard_report")
@NoArgsConstructor
@AllArgsConstructor
/**
 * 存储生成的报告
 */
public class OmniGuardReport {
    @Id
    private String id;//报告的id
    private Date createTime;
    private String[] detectionIds;//依据的检测结果
    private Map<String,Object> data; //对象键（在obs中的存储位置）

}