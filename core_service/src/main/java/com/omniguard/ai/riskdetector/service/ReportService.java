package com.omniguard.ai.riskdetector.service;


import com.omniguard.ai.riskdetector.config.enumeration.capability.CapabilityLocation;
import com.omniguard.ai.riskdetector.config.enumeration.capability.CapabilityType;
import com.omniguard.ai.riskdetector.model.database.OmniGuardResult;
import com.omniguard.ai.riskdetector.service.task.TaskService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class ReportService {
    @Autowired
    TaskService taskService;

    @Autowired
    ResultService resultService;

    private static final Logger logger = LoggerFactory.getLogger(ReportService.class);

    /**
     * 生成报告
     * @param detectionIds
     * @return 返回生成后的报告的reportId和基本信息
     */
    public Map<String,Object> generateReport(String[] detectionIds,long timeout){
        List<OmniGuardResult> results = new ArrayList<>();
        for (String detectionId : detectionIds) {
            try{
                OmniGuardResult result = resultService.getResult(detectionId);
                if (result != null) {
                    results.add(result);
                }
            }
            catch(Exception e){
                logger.error("获取结果失败",e);
            }

        }
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("results", results);
        String reportTaskId;
        try{
            reportTaskId = taskService.deployTask(CapabilityType.REPORT_GENERATOR, CapabilityLocation.OPTIMUM, parameters);
            // 轮询获取识别结果，超时时间为timeout
            long startTime = System.currentTimeMillis();
            Map<String,Object> reportResult = null;
            while (reportResult == null && (System.currentTimeMillis() - startTime) < timeout) {
                reportResult = taskService.getTaskResult(reportTaskId);
                if (reportResult == null) {
                    Thread.sleep(100); // 等待100毫秒后再尝试获取结果
                }
            }
            return reportResult;
        }
        catch (Exception e){
            return null;
        }

    }

}
