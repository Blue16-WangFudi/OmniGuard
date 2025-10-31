package com.omniguard.ai.riskdetector.controller;

import com.omniguard.ai.riskdetector.config.enumeration.ResultCode;
import com.omniguard.ai.riskdetector.dto.ResultResponse;
import com.omniguard.ai.riskdetector.dto.SecurityRequest;
import com.omniguard.ai.riskdetector.dto.request.ReportGenerateRequest;
import com.omniguard.ai.riskdetector.dto.request.ReportQueryRequest;
import com.omniguard.ai.riskdetector.model.database.OmniGuardReport;
import com.omniguard.ai.riskdetector.repository.storgae.ReportRepository;
import com.omniguard.ai.riskdetector.service.ReportService;
import com.omniguard.ai.riskdetector.service.SecurityService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;


@RestController
@RequestMapping("/api/v5/report")
public class ReportController {
    // 返回检测报告的下载地址（生成检测报告）

    @Autowired
    SecurityService securityService;

    @Autowired
    ReportService reportService;

    @Autowired
    ReportRepository reportRepository;

    @PostMapping("/generate")
    public ResultResponse<?> reportGenerator(@RequestBody SecurityRequest<ReportGenerateRequest> securityRequest){
        // 权限校验
        if (!securityService.checkAccess(securityRequest, "ominguard.reportcontroller.report.generate")) {
            return new ResultResponse<>(ResultCode.UNAUTHORIZED, "无权访问接口", null);
        }

        ReportGenerateRequest reportGenerateRequest = securityRequest.getData();


        // 生成报告
        Map<String, Object> stringObjectMap = reportService.generateReport(reportGenerateRequest.getDetectionIds(), reportGenerateRequest.getTimeout());
        if(stringObjectMap == null){
            return new ResultResponse<>(ResultCode.FAILURE, "生成报告失败", null);
        }
        String id = UUID.randomUUID().toString();
        OmniGuardReport omniGuardReport = new OmniGuardReport(id, new Date(), reportGenerateRequest.getDetectionIds(), stringObjectMap);
        reportRepository.save(omniGuardReport);
        // 返回报告的基本信息
        return new ResultResponse<>(ResultCode.SUCCESS,"成功",omniGuardReport);
    }

    @PostMapping("/query")
    public ResultResponse<?> reportQuery(@RequestBody SecurityRequest<ReportQueryRequest> securityRequest){
        // 权限校验
        if (!securityService.checkAccess(securityRequest, "ominguard.reportcontroller.report.query")) {
            return new ResultResponse<>(ResultCode.UNAUTHORIZED, "无权访问接口", null);
        }

        ReportQueryRequest reportQueryRequest = securityRequest.getData();

        OmniGuardReport example = new OmniGuardReport();
        example.setId(reportQueryRequest.getReportId());

        List<OmniGuardReport> reports = reportRepository.findAllByExample(example);
        if (reports.isEmpty()) {
            return new ResultResponse<>(ResultCode.NOT_FOUND, "未找到报告", null);
        }
        return new ResultResponse<>(ResultCode.SUCCESS, "查询成功", reports.getFirst());

    }

}
