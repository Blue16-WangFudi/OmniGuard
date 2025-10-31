package com.omniguard.ai.riskdetector.controller;

import com.omniguard.ai.riskdetector.config.enumeration.ResultCode;
import com.omniguard.ai.riskdetector.config.enumeration.detection.DetectionMode;
import com.omniguard.ai.riskdetector.dto.CategoryProbability;
import com.omniguard.ai.riskdetector.dto.ResultResponse;
import com.omniguard.ai.riskdetector.dto.SecurityRequest;
import com.omniguard.ai.riskdetector.dto.request.DetectorRequest;
import com.omniguard.ai.riskdetector.model.DetectorObject;
import com.omniguard.ai.riskdetector.service.SecurityService;

import com.omniguard.ai.riskdetector.service.DetectorService;
import com.omniguard.ai.riskdetector.service.ResultService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.HashMap;



@RestController
@RequestMapping("/api/v5/detector/multimodal")
public class DetectorController {

    private static final Logger logger = LoggerFactory.getLogger(DetectorController.class);

    @Autowired
    private SecurityService securityService;

    @Autowired
    private ResultService resultService;

    @Autowired
    private DetectorService detectorService;

    @PostMapping()
    public ResultResponse<?> riskRetector(@RequestBody SecurityRequest<DetectorRequest> securityRequest) {
        // 权限校验
        if (!securityService.checkAccess(securityRequest, "omniguard.detectorcontroller.multimodal")) {
            return new ResultResponse<>(ResultCode.UNAUTHORIZED, "无权访问接口", null);
        }

        // 获取欲检测对象
        DetectorRequest detectorRequest = securityRequest.getData();
        List<DetectorObject> objects = detectorRequest.getObjects();
        
        // 参数校验
        if (objects == null || objects.isEmpty()) {
            return new ResultResponse<>(ResultCode.BAD_REQUEST, "检测对象不能为空", null);
        }
        // 初始化检测时间和检测结果存放变量
        long startTime = System.currentTimeMillis();
        Map<String, Object> detectionResult = new HashMap<>();
        // 接口封装：单模态（A文字、B图片、C音频、D视频）、E多模态
        // 下面是详细步骤
        // Step1：特征提取（并行）
        Map<String, Object> extractedFeatures = detectorService.featureAnalyse(objects,100000);
        // Step2：合并不同维度数据，然后进行风险评估，给出每一类风险的概率（数据库中定义的）：无风险、风险A、风险B、风险C、风险D（FAST）
        List<CategoryProbability> overallClassify = detectorService.overallClassify(extractedFeatures,100000);
        
        // 计算执行时间并添加到结果
        long executionTime = System.currentTimeMillis() - startTime;
        detectionResult.put("timeCost", executionTime);
        detectionResult.put("dataSource", detectorRequest.getDataSource());

        if(detectorRequest.getDetectionMode() == DetectionMode.FAST){
            // 创建category字段，符合OmniGuardResult的Map<String, Object>类型
            Map<String, Object> categoryMap = new HashMap<>();
            categoryMap.put("classify", overallClassify);
            detectionResult.put("category", categoryMap);
            
            // 保存检测结果到数据库（FAST模式下没有summary，传null）
            String detectionId = resultService.saveResult(
                detectorRequest.getDetectionType(), 
                detectorRequest.getDetectionMode(), 
                detectorRequest.getDataSource(), 
                objects, 
                overallClassify,
                null);
                
            detectionResult.put("id", detectionId);
            return new ResultResponse<>(ResultCode.SUCCESS, "检测成功", detectionResult);
        }

        // Step3：放置先验风险内容（取最高的），然后让大模型汇总分析给出详细分析报告和建议（PRECISE）
        Map<String, Object> summary = detectorService.summaryGenerate(extractedFeatures,overallClassify,100000);
        
        // 计算执行时间并添加到结果
        executionTime = System.currentTimeMillis() - startTime;
        detectionResult.put("timeCost", executionTime);
        detectionResult.put("dataSource", detectorRequest.getDataSource());

        // 创建category字段，符合OmniGuardResult的Map<String, Object>类型
        Map<String, Object> categoryMap = new HashMap<>();
        categoryMap.put("classify", overallClassify);
        detectionResult.put("category", categoryMap);
        detectionResult.put("summary", summary);
                   
        // 保存检测结果并返回（包含分类和摘要）
        String detectionId = resultService.saveResult(
            detectorRequest.getDetectionType(), 
            detectorRequest.getDetectionMode(), 
            detectorRequest.getDataSource(), 
            objects, 
            overallClassify,
            summary);
            detectionResult.put("id", detectionId);
        return new ResultResponse<>(ResultCode.SUCCESS, "检测成功", detectionResult);
    }
}
