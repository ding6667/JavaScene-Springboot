package com.amlve.teach.dto.request;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

@Data
public class ThemeValidateRequest {

    private JsonNode tokens;

    private JsonNode sampleJson;
}
