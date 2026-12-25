package com.otilm.cryptosense.certificate.discovery.service;

import com.otilm.cryptosense.certificate.discovery.cryptosense.AnalyzerCertificate;
import com.otilm.cryptosense.certificate.discovery.cryptosense.AnalyzerProject;
import com.otilm.cryptosense.certificate.discovery.cryptosense.AnalyzerReport;
import com.otilm.cryptosense.certificate.discovery.dto.AnalyzerRequestDto;

import java.util.List;

public interface AnalyzerService {

    List<AnalyzerProject> getAvailableProjects(AnalyzerRequestDto request);

    List<AnalyzerReport> getAvailableReports(AnalyzerRequestDto request, String projectId);

    List<AnalyzerCertificate> listCertificates(AnalyzerRequestDto request, String reportId);
}
