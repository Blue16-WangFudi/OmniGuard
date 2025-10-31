package com.omniguard.ai.riskdetector.config.enumeration.detection;


/**
 * 预制规则的分类，用于大模型RAG提取规则并进行判定
 */
public enum RuleType {
    FEATURE,// 数据提取特征（四大数据类型，见DataType）
    RULE,// 识别规则
    CATEGORY// 预制分类
}
