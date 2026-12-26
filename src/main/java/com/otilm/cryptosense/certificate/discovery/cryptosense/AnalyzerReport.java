package com.otilm.cryptosense.certificate.discovery.cryptosense;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class AnalyzerReport implements Serializable {

    private String id;
    private String name;
    @JsonProperty("__typename")
    private String __typename;

}
