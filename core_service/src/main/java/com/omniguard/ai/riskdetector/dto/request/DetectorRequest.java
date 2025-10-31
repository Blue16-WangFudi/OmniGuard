package com.omniguard.ai.riskdetector.dto.request;


import com.omniguard.ai.riskdetector.config.enumeration.detection.DetectionMode;
import com.omniguard.ai.riskdetector.config.enumeration.detection.DetectionType;
import com.omniguard.ai.riskdetector.model.DetectorObject;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
/**
 * 一个通用识别请求
 */
public class DetectorRequest {
    private DetectionType detectionType;
    private DetectionMode detectionMode;
    private Map<String, Object> dataSource; //数据来源，预留位置
    private List<DetectorObject> objects;
    private long timeout = 100000; // 单次操作（大模型问答）响应超时时间
}
