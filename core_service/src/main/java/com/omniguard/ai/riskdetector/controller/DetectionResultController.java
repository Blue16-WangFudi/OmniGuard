package com.omniguard.ai.riskdetector.controller;


import com.omniguard.ai.riskdetector.config.enumeration.ResultCode;
import com.omniguard.ai.riskdetector.config.enumeration.detection.DetectionType;
import com.omniguard.ai.riskdetector.dto.ResultResponse;
import com.omniguard.ai.riskdetector.dto.SecurityRequest;
import com.omniguard.ai.riskdetector.dto.request.GetDetectionCategoryRequest;
import com.omniguard.ai.riskdetector.dto.request.GetDetectionResultRequest;
import com.omniguard.ai.riskdetector.model.database.DetectionTypeCategoryGroup;
import com.omniguard.ai.riskdetector.model.database.OmniGuardResult;
import com.omniguard.ai.riskdetector.repository.ResultRepository;
import com.omniguard.ai.riskdetector.service.ResultService;
import com.omniguard.ai.riskdetector.service.SecurityService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v5/detector/result")
public class DetectionResultController {

    @Autowired
    SecurityService securityService;

    @Autowired
    ResultService resultService;

    @PostMapping
    public ResultResponse<?> getDetectionResult(@RequestBody SecurityRequest<GetDetectionResultRequest> securityRequest) {
        // 权限校验
        if (!securityService.checkAccess(securityRequest, "omniguard.detectorcontroller.result")) {
            return new ResultResponse<>(ResultCode.UNAUTHORIZED, "无权访问接口", null);
        }
        // 获取识别结果
        String detectionId = securityRequest.getData().getDetectionId();
        OmniGuardResult result = resultService.getResult(detectionId);
        if (result == null) {
            return new ResultResponse<>(ResultCode.NOT_FOUND, "未找到识别结果", null);
        }
        return new ResultResponse<>(ResultCode.SUCCESS, "获取识别结果成功", result);

    }

    @Autowired
    ResultRepository resultRepository;

    @PostMapping("/category")
    public ResultResponse<?> getCategoryType(@RequestBody SecurityRequest<GetDetectionCategoryRequest> securityRequest) {
        // 权限校验
        if (!securityService.checkAccess(securityRequest, "omniguard.detectorcontroller.result")) {
            return new ResultResponse<>(ResultCode.UNAUTHORIZED, "无权访问接口", null);
        }

        // 从请求体中获取detectionType参数
        DetectionType detectionType = securityRequest.getData().getDetectionType();

        // 获取所有检测类型和分类的分组数据
        List<DetectionTypeCategoryGroup> allGroups = resultRepository.findGroupedDetectionTypeCategories_old();

        // 过滤出符合条件的分组
        if (detectionType == null) {
            return new ResultResponse<>(ResultCode.BAD_REQUEST, "检测类型不能为空", null);
        }

        List<DetectionTypeCategoryGroup> filteredGroups = allGroups.stream()
                .filter(group -> group.getDetectionType().equals(detectionType.name()))
                .collect(Collectors.toList());
        return new ResultResponse<>(ResultCode.SUCCESS, "获取分类成功", filteredGroups);
    }

}
