package com.otilm.cryptosense.certificate.discovery.service;

import com.otilm.api.model.client.attribute.RequestAttributeV2;
import com.otilm.api.model.common.attribute.v2.content.StringAttributeContentV2;
import com.otilm.api.model.connector.discovery.DiscoveryDataRequestDto;
import com.otilm.api.model.connector.discovery.DiscoveryRequestDto;
import com.otilm.cryptosense.certificate.discovery.dao.DiscoveryHistory;
import jakarta.transaction.Transactional;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@Transactional
@Rollback
@ActiveProfiles(profiles = "non-async")
public class DiscoveryServiceTest {

    @Autowired
    private DiscoveryService discoveryService;

    private DiscoveryRequestDto discoveryProviderDtoTest;
    private DiscoveryDataRequestDto discoveryProviderDtoTestExists;
    private DiscoveryHistory discoveryHistory;

    @BeforeEach
    public void setUp() {
        discoveryProviderDtoTest = new DiscoveryRequestDto();
        discoveryProviderDtoTest.setName("test123");

        discoveryProviderDtoTestExists = new DiscoveryDataRequestDto();
        discoveryProviderDtoTestExists.setName("test123");
        discoveryProviderDtoTestExists.setPageNumber(0);
        discoveryProviderDtoTestExists.setItemsPerPage(100);

        RequestAttributeV2 apiUrl = new RequestAttributeV2();
        apiUrl.setUuid(UUID.fromString("1b6c48ad-c1c7-4c82-91ef-3e61bc9f52ac"));
        apiUrl.setContent(List.of(new StringAttributeContentV2("https://analyzer.cryptosense.com/api/v2")));
        apiUrl.setName("apiUrl");

        RequestAttributeV2 credentialKind = new RequestAttributeV2();
        credentialKind.setUuid(UUID.fromString("9379ca2c-aa51-42c8-8afd-2a2d16c99c56"));
        // credentialKind.setContent(null);
        credentialKind.setName("credentialKind");
        discoveryProviderDtoTest.setAttributes(Arrays.asList(apiUrl, credentialKind));

        discoveryHistory = new DiscoveryHistory();
        discoveryHistory.setName("test");
    }

    @Test
    public void getProviderDtoDataTest() {
        Assertions
                .assertAll(() -> discoveryService.getProviderDtoData(discoveryProviderDtoTestExists, discoveryHistory));
    }

    @Test
    public void discoveryTest() {
        Assertions.assertAll(() -> discoveryService.discoverCertificate(discoveryProviderDtoTest, discoveryHistory));
    }
}
