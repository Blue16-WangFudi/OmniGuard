package com.omniguard.ai.riskdetector.config.enumeration.capability;



// 虽然有些模型支持多模态，为了保证各项能力的独立性和微调的相关内容，我们分开定义
public enum CapabilityType {
    TEXT_FEATURE,
    IMAGE_FEATURE,
    AUDIO_FEATURE,
    VIDEO_FEATURE,
    PRECISE_DETECTION,//这个能力返回就是一个校验过的json
    FAST_DETECTION,
    SUMMARY_GENERATE,
    REPORT_GENERATOR
}
