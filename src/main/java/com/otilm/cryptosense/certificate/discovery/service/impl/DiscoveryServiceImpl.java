package com.otilm.cryptosense.certificate.discovery.service.impl;

import com.otilm.api.exception.NotFoundException;
import com.otilm.api.model.common.attribute.common.AttributeType;
import com.otilm.api.model.common.attribute.common.MetadataAttribute;
import com.otilm.api.model.common.attribute.common.content.AttributeContentType;
import com.otilm.api.model.common.attribute.common.content.data.CredentialAttributeContentData;
import com.otilm.api.model.common.attribute.common.properties.MetadataAttributeProperties;
import com.otilm.api.model.common.attribute.v2.MetadataAttributeV2;
import com.otilm.api.model.common.attribute.v2.content.IntegerAttributeContentV2;
import com.otilm.api.model.common.attribute.v2.content.StringAttributeContentV2;
import com.otilm.api.model.connector.discovery.DiscoveryDataRequestDto;
import com.otilm.api.model.connector.discovery.DiscoveryProviderDto;
import com.otilm.api.model.connector.discovery.DiscoveryRequestDto;
import com.otilm.api.model.core.discovery.DiscoveryStatus;
import com.otilm.core.util.AttributeDefinitionUtils;
import com.otilm.cryptosense.certificate.discovery.cryptosense.AnalyzerCertificate;
import com.otilm.cryptosense.certificate.discovery.cryptosense.AnalyzerProject;
import com.otilm.cryptosense.certificate.discovery.cryptosense.AnalyzerReport;
import com.otilm.cryptosense.certificate.discovery.dao.Certificate;
import com.otilm.cryptosense.certificate.discovery.dao.DiscoveryHistory;
import com.otilm.cryptosense.certificate.discovery.dto.AnalyzerRequestDto;
import com.otilm.cryptosense.certificate.discovery.repository.CertificateRepository;
import com.otilm.cryptosense.certificate.discovery.service.AnalyzerService;
import com.otilm.cryptosense.certificate.discovery.service.DiscoveryHistoryService;
import com.otilm.cryptosense.certificate.discovery.service.DiscoveryService;
import jakarta.transaction.Transactional;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@Transactional
public class DiscoveryServiceImpl implements DiscoveryService {

    private static final Logger logger = LoggerFactory.getLogger(DiscoveryServiceImpl.class);

    private static final int PAGE_SIZE = 100;
    private AnalyzerService analyzerService;
    private CertificateRepository certificateRepository;
    private DiscoveryHistoryService discoveryHistoryService;

    @Autowired
    public void setAnalyzerService(AnalyzerService analyzerService) {
        this.analyzerService = analyzerService;
    }

    @Autowired
    public void setCertificateRepository(CertificateRepository certificateRepository) {
        this.certificateRepository = certificateRepository;
    }

    @Autowired
    public void setDiscoveryHistoryService(DiscoveryHistoryService discoveryHistoryService) {
        this.discoveryHistoryService = discoveryHistoryService;
    }

    @Override
    public DiscoveryProviderDto getProviderDtoData(DiscoveryDataRequestDto request, DiscoveryHistory history) {
        DiscoveryProviderDto dto = new DiscoveryProviderDto();
        dto.setUuid(history.getUuid());
        dto.setName(history.getName());
        dto.setStatus(history.getStatus());
        dto.setMeta(AttributeDefinitionUtils.deserialize(history.getMeta(), MetadataAttribute.class));
        int totalCertificateSize = certificateRepository.findByDiscoveryId(history.getId()).size();
        dto.setTotalCertificatesDiscovered(totalCertificateSize);
        if (history.getStatus() == DiscoveryStatus.IN_PROGRESS) {
            dto.setCertificateData(new ArrayList<>());
            dto.setTotalCertificatesDiscovered(0);
        } else {
            Pageable page = PageRequest
                    .of(request.getPageNumber() <= 0 ? 0 : request.getPageNumber() - 1, request.getItemsPerPage());
            dto
                    .setCertificateData(certificateRepository
                            .findAllByDiscoveryId(history.getId(), page)
                            .stream()
                            .map(Certificate::mapToDto)
                            .toList());
        }
        return dto;
    }

    @Override
    @Async
    public void discoverCertificate(DiscoveryRequestDto request, DiscoveryHistory history) {
        try {
            discoverCertificateInternal(request, history);
        } catch (Exception e) {
            history.setStatus(DiscoveryStatus.FAILED);
            throw e;
        }
    }

    @Override
    public void deleteDiscovery(String uuid) throws NotFoundException {
        DiscoveryHistory discoveryHistory = discoveryHistoryService.getHistoryByUuid(uuid);
        List<Certificate> certificates = certificateRepository.findByDiscoveryId(discoveryHistory.getId());
        certificateRepository.deleteAll(certificates);
        discoveryHistoryService.deleteHistory(discoveryHistory);
    }

    private void discoverCertificateInternal(DiscoveryRequestDto request, DiscoveryHistory history) {
        logger.info("Discovery initiated for the request with name {}", request.getName());
        String apiUrl = AttributeDefinitionUtils
                .getSingleItemAttributeContentValue(AttributeServiceImpl.ATTRIBUTE_API_URL, request.getAttributes(),
                        StringAttributeContentV2.class)
                .getData();
        CredentialAttributeContentData apiKeyCredential = AttributeDefinitionUtils
                .getCredentialContent("apiKey", request.getAttributes());
        final AnalyzerProject selectedProject = AttributeDefinitionUtils
                .getObjectAttributeContentData(AttributeServiceImpl.ATTRIBUTE_PROJECT, request.getAttributes(),
                        AnalyzerProject.class)
                .get(0);
        final AnalyzerReport selectedReport = AttributeDefinitionUtils
                .getObjectAttributeContentData(AttributeServiceImpl.ATTRIBUTE_REPORT, request.getAttributes(),
                        AnalyzerReport.class)
                .get(0);
        AnalyzerRequestDto analyzerRequestDto = new AnalyzerRequestDto();
        analyzerRequestDto.setApiUrl(apiUrl);
        analyzerRequestDto.setCredentialKind(apiKeyCredential);

        // get the certificates
        List<AnalyzerCertificate> listOfAllCertificates = new ArrayList<AnalyzerCertificate>();
        List<AnalyzerCertificate> listOfIncompleteCertificates = new ArrayList<AnalyzerCertificate>();
        if (selectedProject.getName().equals("ALL")) { // we need to search through all projects and reports
            logger.info("Searching for certificates in ALL projects and report");
            List<AnalyzerProject> listOfProjects = analyzerService.getAvailableProjects(analyzerRequestDto);
            for (AnalyzerProject analyzerProject : listOfProjects) {
                if (!analyzerProject.getName().equals("ALL")) {
                    List<AnalyzerReport> listOfReports = analyzerService
                            .getAvailableReports(analyzerRequestDto, analyzerProject.getId());
                    for (AnalyzerReport analyzerReport : listOfReports) {
                        if (!analyzerReport.getName().equals("ALL")) {
                            logger
                                    .info("Going to search in project {} and report {}", analyzerProject.getId(),
                                            analyzerReport.getId());
                            if (!discoverReport(analyzerRequestDto, history, analyzerProject, analyzerReport,
                                    listOfAllCertificates, listOfIncompleteCertificates)) {
                                return;
                            }
                        } else {
                            logger.info("Not going to search in ALL report");
                        }
                    }
                } else {
                    logger.info("Not going to search in ALL project");
                }
            }
        } else if (selectedReport.getName().equals("ALL")) { // we need to search through all reports in particular
                                                             // project
            logger.info("Searching for certificates in project {} and ALL reports", selectedProject.getId());
            List<AnalyzerReport> listOfReports = analyzerService
                    .getAvailableReports(analyzerRequestDto, selectedProject.getId());
            for (AnalyzerReport analyzerReport : listOfReports) {
                if (!analyzerReport.getName().equals("ALL")) {
                    logger
                            .info("Going to search in project {} and report {}", selectedProject.getId(),
                                    analyzerReport.getId());
                    if (!discoverReport(analyzerRequestDto, history, selectedProject, analyzerReport,
                            listOfAllCertificates, listOfIncompleteCertificates)) {
                        return;
                    }
                } else {
                    logger.info("Not going to search in ALL report");
                }
            }
        } else { // there is a particular project and report to search for certificates
            logger.info("Going to search in project {} and report {}", selectedProject.getId(), selectedReport.getId());
            if (!discoverReport(analyzerRequestDto, history, selectedProject, selectedReport, listOfAllCertificates,
                    listOfIncompleteCertificates)) {
                return;
            }
        }

        logger
                .info("Discovery {} has total of {} certificates", request.getName(),
                        listOfAllCertificates == null ? 0 : listOfAllCertificates.size());
        history.setStatus(DiscoveryStatus.COMPLETED);

        history
                .setMeta(AttributeDefinitionUtils
                        .serialize(getDiscoveryMeta(listOfAllCertificates == null ? 0 : listOfAllCertificates.size(),
                                listOfIncompleteCertificates.size())));
        discoveryHistoryService.setHistory(history);
        logger.info("Discovery Completed. Name of the discovery is {}", request.getName());
    }

    /**
     * Stores the certificates of one report.
     *
     * @return false when the Analyzer did not return them; the discovery is then stored as failed
     */
    private boolean discoverReport(AnalyzerRequestDto analyzerRequestDto, DiscoveryHistory history,
            AnalyzerProject project, AnalyzerReport report, List<AnalyzerCertificate> allCertificates,
            List<AnalyzerCertificate> incompleteCertificates) {
        List<AnalyzerCertificate> certificates;
        try {
            certificates = analyzerService.listCertificates(analyzerRequestDto, report.getId());
        } catch (Exception e) {
            logger.error("Failed to discover Certificates: {}", e.getMessage());
            history.setStatus(DiscoveryStatus.FAILED);
            history.setMeta(AttributeDefinitionUtils.serialize(getReasonMeta(e.getMessage())));
            discoveryHistoryService.setHistory(history);
            return false;
        }
        allCertificates.addAll(certificates);
        for (AnalyzerCertificate certificate : certificates) {
            if (certificate.getEncoded() != null) {
                parseAndCreateCertificateEntry(certificate, history.getId(), project, report,
                        analyzerRequestDto.getApiUrl());
            } else {
                incompleteCertificates.add(certificate);
            }
        }
        return true;
    }

    private List<MetadataAttributeV2> getDiscoveryMeta(Integer totalCertificates, Integer incompleteCertificate) {
        List<MetadataAttributeV2> attributes = new ArrayList<>();

        // Total Certificates
        MetadataAttributeV2 attribute = new MetadataAttributeV2();
        attribute.setName("totalCertificates");
        attribute.setUuid("d3d8bdf8-60ed-11ed-9b6a-0242ac120002");
        attribute.setContentType(AttributeContentType.INTEGER);
        attribute.setType(AttributeType.META);
        attribute.setDescription("Total Number of Certificates Discovered");

        MetadataAttributeProperties attributeProperties = new MetadataAttributeProperties();
        attributeProperties.setLabel("Total Certificates Discovered");
        attributeProperties.setVisible(true);

        attribute.setProperties(attributeProperties);
        attribute.setContent(List.of(new IntegerAttributeContentV2(totalCertificates.toString(), totalCertificates)));
        attributes.add(attribute);

        // Incomplete Certificates
        MetadataAttributeV2 inCompleteAttribute = new MetadataAttributeV2();
        inCompleteAttribute.setName("incompleteCertificates");
        inCompleteAttribute.setUuid("d3d8c136-60ed-11ed-9b6a-0242ac120002");
        inCompleteAttribute.setContentType(AttributeContentType.INTEGER);
        inCompleteAttribute.setType(AttributeType.META);
        inCompleteAttribute.setDescription("Incomplete Certificates");

        MetadataAttributeProperties inCompleteAttributeProperties = new MetadataAttributeProperties();
        inCompleteAttributeProperties.setLabel("Incomplete Certificates");
        inCompleteAttributeProperties.setVisible(true);

        inCompleteAttribute.setProperties(inCompleteAttributeProperties);
        inCompleteAttribute
                .setContent(List
                        .of(new IntegerAttributeContentV2(incompleteCertificate.toString(), incompleteCertificate)));
        attributes.add(inCompleteAttribute);

        return attributes;
    }

    private List<MetadataAttributeV2> getReasonMeta(String exception) {
        List<MetadataAttributeV2> attributes = new ArrayList<>();

        // Exception Reason
        MetadataAttributeV2 attribute = new MetadataAttributeV2();
        attribute.setName("reason");
        attribute.setUuid("4dcdd7fc-60ed-11ed-9b6a-0242ac120002");
        attribute.setContentType(AttributeContentType.STRING);
        attribute.setType(AttributeType.META);
        attribute.setDescription("Reason for failure");

        MetadataAttributeProperties attributeProperties = new MetadataAttributeProperties();
        attributeProperties.setLabel("Reason");
        attributeProperties.setVisible(true);

        attribute.setProperties(attributeProperties);
        attribute.setContent(List.of(new StringAttributeContentV2(exception)));
        attributes.add(attribute);

        return attributes;
    }

    private void parseAndCreateCertificateEntry(AnalyzerCertificate analyzerCertificate, Long discoveryId,
            AnalyzerProject analyzerProject, AnalyzerReport analyzerReport, String apiUrl) {
        logger
                .info("Parsing certificate {} from report {} and project {}", analyzerCertificate.getId(),
                        analyzerReport.getId(), analyzerProject.getId());
        if (analyzerCertificate.getEncoded() != null) { // we want to include only certificates with full information
            URL url = null;
            try {
                url = new URL(apiUrl);
            } catch (MalformedURLException e) {
                logger.info("API URL is malformed: " + e.getMessage());
            }

            String certificateId = decodeId(analyzerCertificate.getId());
            String projectId = decodeId(analyzerProject.getId());
            String reportId = decodeId(analyzerReport.getId());

            String analyzerUrl = "unrecognized";
            if (url != null) {
                analyzerUrl = url.getProtocol() + "://" + url.getHost() + "/report/" + reportId + "/certificates/"
                        + certificateId;
            }

            Certificate cert = new Certificate();

            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("analyzerUrl", analyzerUrl);
            meta.put("analyzerProjectName", analyzerProject.getName());
            meta.put("analyzerProjectId", projectId);
            meta.put("analyzerReportName", analyzerReport.getName());
            meta.put("analyzerReportId", reportId);
            meta.put("analyzerCertificateId", certificateId);
            meta.put("discoverySource", "Analyzer");
            cert.setUuid(UUID.randomUUID().toString());
            cert.setDiscoveryId(discoveryId);
            cert.setBase64Content(analyzerCertificate.getEncoded());
            cert
                    .setMeta(AttributeDefinitionUtils
                            .serialize(getCertificateMeta(analyzerUrl, analyzerProject.getName(), projectId,
                                    analyzerReport.getName(), reportId, certificateId)));

            certificateRepository.save(cert);
        }
    }

    /**
     * Returns the part after the type in an Analyzer ID such as "Project:12", or the whole ID when it has no type.
     */
    static String decodeId(String encodedId) {
        String id = new String(Base64.getDecoder().decode(encodedId));
        return id.substring(id.indexOf(':') + 1);
    }

    private List<MetadataAttributeV2> getCertificateMeta(String url, String projectName, String projectId,
            String reportName, String reportId, String certId) {
        List<MetadataAttributeV2> attributes = new ArrayList<>();

        // Analyzer URL
        MetadataAttributeV2 attribute = new MetadataAttributeV2();
        attribute.setName("analyzerUrl");
        attribute.setUuid("88b104ec-60ee-11ed-9b6a-0242ac120002");
        attribute.setContentType(AttributeContentType.INTEGER);
        attribute.setType(AttributeType.META);
        attribute.setDescription("Analyzer URL from where the certificate is discovered");

        MetadataAttributeProperties attributeProperties = new MetadataAttributeProperties();
        attributeProperties.setLabel("Analyzer URL");
        attributeProperties.setVisible(true);

        attribute.setProperties(attributeProperties);
        attribute.setContent(List.of(new StringAttributeContentV2(url)));
        attributes.add(attribute);

        // Project Name
        MetadataAttributeV2 projectNameAttribute = new MetadataAttributeV2();
        projectNameAttribute.setName("analyzerProjectName");
        projectNameAttribute.setUuid("88b107d0-60ee-11ed-9b6a-0242ac120002");
        projectNameAttribute.setContentType(AttributeContentType.INTEGER);
        projectNameAttribute.setType(AttributeType.META);
        projectNameAttribute.setDescription("Project Name from where the certificate is discovered");

        MetadataAttributeProperties projectNameProperties = new MetadataAttributeProperties();
        projectNameProperties.setLabel("Project Name");
        projectNameProperties.setVisible(true);

        projectNameAttribute.setProperties(projectNameProperties);
        projectNameAttribute.setContent(List.of(new StringAttributeContentV2(projectName)));
        attributes.add(projectNameAttribute);

        // Project ID
        MetadataAttributeV2 projectIdAttribute = new MetadataAttributeV2();
        projectIdAttribute.setName("analyzerProjectId");
        projectIdAttribute.setUuid("88b109ce-60ee-11ed-9b6a-0242ac120002");
        projectIdAttribute.setContentType(AttributeContentType.STRING);
        projectIdAttribute.setType(AttributeType.META);
        projectIdAttribute.setDescription("Project ID from where the certificate is discovered");

        MetadataAttributeProperties projectIdAttributeProperties = new MetadataAttributeProperties();
        projectIdAttributeProperties.setLabel("Analyzer URL");
        projectIdAttributeProperties.setVisible(true);

        projectIdAttribute.setProperties(projectIdAttributeProperties);
        projectIdAttribute.setContent(List.of(new StringAttributeContentV2(projectId)));
        attributes.add(projectIdAttribute);

        // Report Name
        MetadataAttributeV2 reportNameAttribute = new MetadataAttributeV2();
        reportNameAttribute.setName("analyzerReportName");
        reportNameAttribute.setUuid("88b10b2c-60ee-11ed-9b6a-0242ac120002");
        reportNameAttribute.setContentType(AttributeContentType.STRING);
        reportNameAttribute.setType(AttributeType.META);
        reportNameAttribute.setDescription("Report Name from where the certificate is discovered");

        MetadataAttributeProperties reportNameAttributeProperties = new MetadataAttributeProperties();
        reportNameAttributeProperties.setLabel("Report Name");
        reportNameAttributeProperties.setVisible(true);

        reportNameAttribute.setProperties(reportNameAttributeProperties);
        reportNameAttribute.setContent(List.of(new StringAttributeContentV2(reportName)));
        attributes.add(reportNameAttribute);

        // Report ID
        MetadataAttributeV2 reportIdAttribute = new MetadataAttributeV2();
        reportIdAttribute.setName("analyzerReportId");
        reportIdAttribute.setUuid("88b1102c-60ee-11ed-9b6a-0242ac120002");
        reportIdAttribute.setContentType(AttributeContentType.STRING);
        reportIdAttribute.setType(AttributeType.META);
        reportIdAttribute.setDescription("Report ID from where the certificate is discovered");

        MetadataAttributeProperties reportIdAttributeProperties = new MetadataAttributeProperties();
        reportIdAttributeProperties.setLabel("Report ID");
        reportIdAttributeProperties.setVisible(true);

        reportIdAttribute.setProperties(reportIdAttributeProperties);
        reportIdAttribute.setContent(List.of(new StringAttributeContentV2(reportId)));
        attributes.add(reportIdAttribute);

        // Certificate ID
        MetadataAttributeV2 certificateIdAttribute = new MetadataAttributeV2();
        certificateIdAttribute.setName("analyzerCertificateId");
        certificateIdAttribute.setUuid("88b1128e-60ee-11ed-9b6a-0242ac120002");
        certificateIdAttribute.setContentType(AttributeContentType.STRING);
        certificateIdAttribute.setType(AttributeType.META);
        certificateIdAttribute.setDescription("Certificate ID from where the certificate is discovered");

        MetadataAttributeProperties certificateIdAttributeProperties = new MetadataAttributeProperties();
        certificateIdAttributeProperties.setLabel("Certificate ID");
        certificateIdAttributeProperties.setVisible(true);

        certificateIdAttribute.setProperties(certificateIdAttributeProperties);
        certificateIdAttribute.setContent(List.of(new StringAttributeContentV2(url)));
        attributes.add(certificateIdAttribute);

        // Source
        MetadataAttributeV2 sourceAttribute = new MetadataAttributeV2();
        sourceAttribute.setName("discoverySource");
        sourceAttribute.setUuid("0ee5fc56-60f0-11ed-9b6a-0242ac120002");
        sourceAttribute.setContentType(AttributeContentType.STRING);
        sourceAttribute.setType(AttributeType.META);
        sourceAttribute.setDescription("Discovery Source from where the certificate is discovered");

        MetadataAttributeProperties sourceAttributeProperties = new MetadataAttributeProperties();
        sourceAttributeProperties.setLabel("Discovery Source");
        sourceAttributeProperties.setVisible(true);

        sourceAttribute.setProperties(sourceAttributeProperties);
        sourceAttribute.setContent(List.of(new StringAttributeContentV2("Analyzer")));
        attributes.add(sourceAttribute);

        return attributes;
    }
}
