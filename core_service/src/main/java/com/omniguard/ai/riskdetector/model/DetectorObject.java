package com.omniguard.ai.riskdetector.model;


import com.omniguard.ai.riskdetector.config.enumeration.detection.DataType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
/**
 * 识别对象的模型，为了简化与统一，新版本仅支持对象存储提交
 */
public class DetectorObject {
    private DataType type; // 指定数据的类型
    private String fileKey; // 对象键，不接受URL
    private String hash; // 对象的哈希值
}
