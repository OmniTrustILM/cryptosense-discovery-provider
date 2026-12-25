package com.otilm.cryptosense.certificate.discovery.service;

import com.otilm.api.model.client.attribute.RequestAttribute;
import com.otilm.api.model.client.attribute.RequestAttributeV2;
import com.otilm.api.model.common.attribute.common.BaseAttribute;
import com.otilm.api.model.common.attribute.v2.content.StringAttributeContentV2;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
public class AttributeServiceTest {
    @Autowired
    private AttributeService attributeService;

    private List<RequestAttribute> attributes;

    @BeforeEach
    protected void setup() {
        RequestAttributeV2 apiUrl = new RequestAttributeV2();
        apiUrl.setUuid(UUID.fromString("1b6c48ad-c1c7-4c82-91ef-3e61bc9f52ac"));
        apiUrl.setContent(List.of(new StringAttributeContentV2("https://analyzer.cryptosense.com/api/v2")));
        apiUrl.setName("apiUrl");

        RequestAttributeV2 credentialKind = new RequestAttributeV2();
        apiUrl.setUuid(UUID.fromString("9379ca2c-aa51-42c8-8afd-2a2d16c99c56"));
        // apiUrl.setContent(null);
        apiUrl.setName("credentialKind");

        attributes = Arrays.asList(apiUrl, credentialKind);
    }

    @Test
    public void testAttributeResponse() {
        List<BaseAttribute> attributes = attributeService.getAttributes("Cryptosense");
        Assertions.assertNotNull(attributes);
    }

    @Test
    public void testValidateAttributes_Fail() {
        Assertions
                .assertThrows(NullPointerException.class,
                        () -> attributeService.validateAttributes("default", attributes));
    }
}
