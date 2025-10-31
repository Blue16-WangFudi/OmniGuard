package com.omniguard.ai.riskdetector.service;


import com.omniguard.ai.riskdetector.config.enumeration.detection.DetectionMode;
import com.omniguard.ai.riskdetector.config.enumeration.detection.DetectionType;
import com.omniguard.ai.riskdetector.dto.CategoryProbability;
import com.omniguard.ai.riskdetector.model.DetectorObject;
import com.omniguard.ai.riskdetector.model.database.OmniGuardResult;
import com.omniguard.ai.riskdetector.repository.storgae.DetectionResultRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class ResultService {

    @Autowired
    DetectionResultRepository detectionResultRepository;

        /**
     * 保存检测结果
     * @param detectionType 检测类型
     * @param detectionMode 检测模式
     * @param dataSource 数据源
     * @param data 检测对象列表
     * @param result 检测结果
     * @return 生成的检测结果ID
     */
    public String saveResult(DetectionType detectionType, DetectionMode detectionMode, Map<String, Object> dataSource, List<DetectorObject> data, List<CategoryProbability> category,Map<String, Object> summary) {
        String id = UUID.randomUUID().toString();
        detectionResultRepository.save(new OmniGuardResult(id, new Date(), detectionType, detectionMode, dataSource, data, category,summary));
        return id;
    }

    public OmniGuardResult getResult(String id) {
        return detectionResultRepository.findById(id).get();
    }

    public List<OmniGuardResult> getResult(OmniGuardResult omniGuardResult){
        return detectionResultRepository.findAllByExample(omniGuardResult);

    }

}
