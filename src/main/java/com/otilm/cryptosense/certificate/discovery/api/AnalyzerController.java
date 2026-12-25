package com.otilm.cryptosense.certificate.discovery.api;

import com.otilm.api.model.common.attribute.v2.content.ObjectAttributeContentV2;
import com.otilm.cryptosense.certificate.discovery.cryptosense.AnalyzerCertificate;
import com.otilm.cryptosense.certificate.discovery.cryptosense.AnalyzerProject;
import com.otilm.cryptosense.certificate.discovery.cryptosense.AnalyzerReport;
import com.otilm.cryptosense.certificate.discovery.dto.AnalyzerRequestDto;
import com.otilm.cryptosense.certificate.discovery.service.AnalyzerService;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/discoveryProvider")
public class AnalyzerController {

    private AnalyzerService analyzerService;

    @Autowired
    public void setAnalyzerService(AnalyzerService analyzerService) {
        this.analyzerService = analyzerService;
    }

    @RequestMapping(path = "/listAvailableProjects", method = RequestMethod.POST)
    List<ObjectAttributeContentV2> listAvailableProjects(@RequestBody AnalyzerRequestDto request) {
        List<AnalyzerProject> analyzerProjectList = analyzerService.getAvailableProjects(request);
        List<ObjectAttributeContentV2> jsonAttributeContentList = new ArrayList<>();
        for (AnalyzerProject analyzerProject : analyzerProjectList) {
            ObjectAttributeContentV2 content = new ObjectAttributeContentV2(analyzerProject.getName(), analyzerProject);
            jsonAttributeContentList.add(content);
        }
        return jsonAttributeContentList;
    }

    @RequestMapping(path = "/listAvailableReports/{projectId}", method = RequestMethod.POST)
    List<ObjectAttributeContentV2> listAvailableReports(@RequestBody AnalyzerRequestDto request,
            @PathVariable String projectId) {
        List<AnalyzerReport> analyzerReportList = analyzerService.getAvailableReports(request, projectId);
        List<ObjectAttributeContentV2> jsonAttributeContentList = new ArrayList<>();
        for (AnalyzerReport analyzerReport : analyzerReportList) {
            ObjectAttributeContentV2 content = new ObjectAttributeContentV2(analyzerReport.getName(), analyzerReport);
            jsonAttributeContentList.add(content);
        }
        return jsonAttributeContentList;
    }

    @RequestMapping(path = "/listCertificates/{reportId}", method = RequestMethod.POST)
    List<ObjectAttributeContentV2> listCertificates(@RequestBody AnalyzerRequestDto request,
            @PathVariable String reportId) {
        List<AnalyzerCertificate> analyzerCertificateList = analyzerService.listCertificates(request, reportId);
        List<ObjectAttributeContentV2> jsonAttributeContentList = new ArrayList<>();
        for (AnalyzerCertificate analyzerCertificate : analyzerCertificateList) {
            ObjectAttributeContentV2 content = new ObjectAttributeContentV2(analyzerCertificate.getSubject(),
                    analyzerCertificate);
            jsonAttributeContentList.add(content);
        }
        return jsonAttributeContentList;
    }
}
