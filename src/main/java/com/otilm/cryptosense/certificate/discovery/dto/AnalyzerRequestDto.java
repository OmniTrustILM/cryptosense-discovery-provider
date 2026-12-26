package com.otilm.cryptosense.certificate.discovery.dto;

import com.otilm.api.model.common.attribute.common.content.data.CredentialAttributeContentData;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class AnalyzerRequestDto {

    private String apiUrl;
    private CredentialAttributeContentData credentialKind;
}
