package com.omniguard.ai.riskdetector.service;

import com.omniguard.ai.riskdetector.config.enumeration.capability.CapabilityLocation;
import com.omniguard.ai.riskdetector.config.enumeration.capability.CapabilityType;
import com.omniguard.ai.riskdetector.config.enumeration.detection.DetectionType;
import com.omniguard.ai.riskdetector.config.enumeration.detection.RuleType;
import com.omniguard.ai.riskdetector.config.enumeration.detection.StepType;
import com.omniguard.ai.riskdetector.config.enumeration.detection.TemplateType;
import com.omniguard.ai.riskdetector.dto.CategoryProbability;
import com.omniguard.ai.riskdetector.model.DetectorObject;
import com.omniguard.ai.riskdetector.model.database.OmniguardRule;
import com.omniguard.ai.riskdetector.model.database.OmniguardTemplate;
import com.omniguard.ai.riskdetector.repository.database.RuleRepository;
import com.omniguard.ai.riskdetector.repository.database.TemplateRepository;
import com.omniguard.ai.riskdetector.service.task.TaskService;

import com.omniguard.ai.riskdetector.service.DetectorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class DetectorService {
    
    private static final Logger logger = LoggerFactory.getLogger(DetectorService.class);

    @Autowired
    private RuleRepository ruleRepository;

    @Autowired
    private TaskService taskService;

    @Autowired
    private TemplateRepository templateRepository;

    public Map<String,Object> summaryGenerate(Map<String, Object> extractedFeatures,List<CategoryProbability> overallClassify, int timeout){
        // 获取系统提示词
        OmniguardTemplate systemPrompt = templateRepository.findOmniguardRuleByDetectionTypeAndTemplateTypeAndStepType(DetectionType.RISK, TemplateType.SYSTEM, StepType.summary_generate);
        String systemPromptTemplate = systemPrompt.getData();

        // 获取用户提示词
        OmniguardTemplate userPrompt = templateRepository.findOmniguardRuleByDetectionTypeAndTemplateTypeAndStepType(DetectionType.RISK, TemplateType.USER, StepType.summary_generate);
        String userPromptTemplate = userPrompt.getData();//等拼接好了再替换

        // 获取JSON Schema
        OmniguardTemplate jsonSchemaTemplate = templateRepository.findOmniguardRuleByDetectionTypeAndTemplateTypeAndStepType(DetectionType.RISK, TemplateType.JSON, StepType.summary_generate);
        String jsonSchema = jsonSchemaTemplate.getData();

        // 按概率降序排序并获取最高风险
        if (overallClassify == null || overallClassify.isEmpty()) {
            logger.warn("风险分类结果为空，无法生成汇总报告");
            return new HashMap<>();
        }

        // 按概率降序排序并获取最高风险(highestRisk)
        CategoryProbability highestRisk = null;
        if (overallClassify != null && !overallClassify.isEmpty()) {
            // 按概率降序排序
            overallClassify.sort((a, b) -> Double.compare(b.getConfidence(), a.getConfidence()));
            // 获取最高风险类别
            highestRisk = overallClassify.get(0);
            logger.debug("最高风险类别: {}, 概率: {}", highestRisk.getCategory(), highestRisk.getConfidence());
        } else {
            logger.warn("风险分类结果为空，无法确定最高风险类别");
        }

        // 拼接特征分析文本
        StringBuilder featureAnalyse = new StringBuilder();
        extractedFeatures.forEach((k,v) -> {
            Map<String,Object> feature = (Map<String,Object>)v;
            featureAnalyse.append(feature.get("type").toString().toUpperCase())
                        .append(":\n")
                        .append(feature.get("feature"))
                        .append("\n\n");
        });

        // 准备任务参数
        Map<String,Object> parameters = new HashMap<>();
        parameters.put("feature_analyse", featureAnalyse);
        parameters.put("system_prompt", systemPromptTemplate);
        parameters.put("user_prompt", userPromptTemplate);
        parameters.put("json_schema", jsonSchema);
        parameters.put("category", highestRisk);

        try {
            // 部署汇总任务
            String taskId = taskService.deployTask(
                CapabilityType.SUMMARY_GENERATE,
                CapabilityLocation.OPTIMUM,
                parameters
            );
            // 轮询任务结果
            long startTime = System.currentTimeMillis();
            Map<String,Object> result = null;
            while((System.currentTimeMillis() - startTime) < timeout) {
                result = taskService.getTaskResult(taskId);
                if(result!= null) break;
                Thread.sleep(500);
            }
            Map<String,Object> summary = (Map<String,Object>) result.get("summary");
            summary.put("confidence", highestRisk.getConfidence()); 
            summary.put("category", highestRisk.getCategory());
            return summary;
        }catch (Exception e) {
            logger.error("汇总任务执行失败", e);
            return null;
        }
    }

    
    public List<CategoryProbability> overallClassify(Map<String,Object> extractedFeatures,int timeout){
        // 获取系统提示词
        OmniguardTemplate systemPrompt = templateRepository.findOmniguardRuleByDetectionTypeAndTemplateTypeAndStepType(DetectionType.RISK, TemplateType.SYSTEM, StepType.overall_classify);
        String systemPromptTemplate = systemPrompt.getData();

        // 获取用户提示词
        OmniguardTemplate userPrompt = templateRepository.findOmniguardRuleByDetectionTypeAndTemplateTypeAndStepType(DetectionType.RISK, TemplateType.USER, StepType.overall_classify);
        String userPromptTemplate = userPrompt.getData();//等拼接好了再替换

        // 获取分类规则
        OmniguardRule categories = ruleRepository.findOmniguardRuleByDetectionTypeAndRuleType(DetectionType.RISK, RuleType.CATEGORY);
        Map<String,Object> categoryMap = categories.getData();

        // 拼接特征分析文本
        StringBuilder featureAnalyse = new StringBuilder();
        extractedFeatures.forEach((k,v) -> {
            Map<String,Object> feature = (Map<String,Object>)v;
            featureAnalyse.append(feature.get("type").toString().toUpperCase())
                .append(":\n")
                .append(feature.get("feature"))
                .append("\n\n");
        });

        // 准备任务参数
        Map<String,Object> parameters = new HashMap<>();
        parameters.put("system_prompt", systemPromptTemplate);
        parameters.put("user_prompt", userPromptTemplate);
        parameters.put("feature_analyse", featureAnalyse.toString());
        parameters.put("category", categoryMap);
  
        try {

            // 部署分类任务
            String taskId = taskService.deployTask(
                CapabilityType.FAST_DETECTION, 
                CapabilityLocation.OPTIMUM, 
                parameters
            );

            // 轮询任务结果
            long startTime = System.currentTimeMillis();
            Map<String,Object> result = null;
            while((System.currentTimeMillis() - startTime) < timeout) {
                result = taskService.getTaskResult(taskId);
                if(result != null) break;
                Thread.sleep(500);
            }         
            // TODO 修改映射代码   
            return ((List<?>)result.get("category")).stream()
                .map(obj -> new CategoryProbability(
                        ((Map<?,?>)obj).get("category").toString(),
                        Double.parseDouble(((Map<?,?>)obj).get("confidence").toString())))
                .collect(Collectors.toList());


        } catch (Exception e) {
            logger.error("分类任务执行失败", e);
            return null;
        }
    }
    
    public Map<String,Object> featureAnalyse(List<DetectorObject> objects, int timeout) {
        // 获取系统提示词
        OmniguardTemplate systemPrompt = templateRepository.findOmniguardRuleByDetectionTypeAndTemplateTypeAndStepType(DetectionType.RISK, TemplateType.SYSTEM, StepType.feature_analyse);
        String systemPromptTemplate = systemPrompt.getData();

        // 获取用户提示词
        OmniguardTemplate userPrompt = templateRepository.findOmniguardRuleByDetectionTypeAndTemplateTypeAndStepType(DetectionType.RISK, TemplateType.USER, StepType.feature_analyse);
        String userPromptTemplate = userPrompt.getData();//等拼接好了再替换

        // 获取提取规则
        
        OmniguardRule rulesAll = ruleRepository.findOmniguardRuleByDetectionTypeAndRuleType(DetectionType.RISK, RuleType.FEATURE);
        if (Objects.isNull(rulesAll)) {
            logger.error("特征提取规则不存在");
        }
        Map<String,Object> rules = rulesAll.getData();

        // 并发特征提取
        List<String> featureTaskIds = new ArrayList<>();
        for (DetectorObject object : objects) {


            // 构建用户提示词相关参数
                
            // Map<String, Object> userPromptParameters = new HashMap<>();
            // userPromptParameters.put("DataType", object.getType());
            
            // 根据内容类型选择对应的特征提取能力
            try {
                CapabilityType capabilityType = null;
                switch (object.getType()) {
                    case TEXT:
                        capabilityType = CapabilityType.TEXT_FEATURE;
                        break;
                    case IMAGE:
                        capabilityType = CapabilityType.IMAGE_FEATURE;
                        break;
                    case AUDIO:
                        capabilityType = CapabilityType.AUDIO_FEATURE;
                        break;
                    case VIDEO:
                        capabilityType = CapabilityType.VIDEO_FEATURE;
                        break;
                    default:
                        logger.warn("不支持的数据类型: {}", object.getType());
                }
                // userPromptParameters.put("Rules", rules.get(object.getType().toString())); 

                // 构建需要提交给任务的参数组
                Map<String, Object> parameters = new HashMap<>(); 
                parameters.put("system_prompt", systemPromptTemplate);
                parameters.put("user_prompt", userPromptTemplate);
                parameters.put("rules", rules.get(object.getType().toString()));
                parameters.put("fileKey", object.getFileKey());

                if (capabilityType != null) {
                    String taskId = taskService.deployTask(capabilityType, CapabilityLocation.OPTIMUM, parameters);
                    if (taskId != null) {
                        featureTaskIds.add(taskId);
                        logger.debug("成功部署{}特征提取任务，任务ID: {}", object.getType(), taskId);
                    } else {
                        logger.error("部署{}特征提取任务失败，返回的任务ID为空", object.getType());
                    }
                }
            } catch (Exception e) {
                logger.error("部署{}特征提取任务时发生异常: {}", object.getType(), e.getMessage(), e);
            }
        }
        
        // 轮询获取特征识别任务结果
        Map<String,Object> featureResults = new HashMap<>();
        for (String taskId : featureTaskIds) {
            if (taskId == null) {
                continue;
            }
            
            long startTime = System.currentTimeMillis();
            Map<String,Object> featureResult = null;
            
            // 轮询获取任务结果，直到超时
            while (featureResult == null && (System.currentTimeMillis() - startTime) < timeout) {
                featureResult = taskService.getTaskResult(taskId);
               try{
                if (featureResult == null) {
                    Thread.sleep(100); // 等待100毫秒后再尝试获取结果
                }
               }catch(Exception e){
                logger.error("轮询获取任务结果时发生异常: {}", e.getMessage(), e);
               }

            }
            
            if (featureResult != null) {
                featureResults.put(taskId, featureResult);
            } else {
                logger.warn("特征提取任务超时: {}", taskId);
            }
        }

        return featureResults;

        

    }

}
