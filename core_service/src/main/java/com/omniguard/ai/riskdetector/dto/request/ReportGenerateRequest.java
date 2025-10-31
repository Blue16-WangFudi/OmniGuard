package com.omniguard.ai.riskdetector.dto.request;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReportGenerateRequest {
    private String[] detectionIds;
    private long timeout = 100000; // 单次操作（大模型问答）响应超时时间
}
