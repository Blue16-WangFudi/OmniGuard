package com.omniguard.ai.riskdetector.config.enumeration.detection;

/**
 * 模板数据库的模板类型：系统提示词或functioncall(json)
 */
public enum TemplateType {
    SYSTEM,
    USER,// 带占位符的，用户提示词
    JSON
}
