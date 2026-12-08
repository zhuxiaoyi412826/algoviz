package com.algoviz.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "AI 服务配置写入请求")
public class AIConfigRequest {

    private String id;
    private String name;
    private String provider;
    private String apiUrl;
    private String model;
    private Integer maxTokens;
    private Double temperature;
    private Integer requestTimeout;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Schema(description = "API Key，仅写入", accessMode = Schema.AccessMode.WRITE_ONLY)
    private String apiKey;

    public AIConfigRequest() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }
    public String getApiUrl() { return apiUrl; }
    public void setApiUrl(String apiUrl) { this.apiUrl = apiUrl; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public Integer getMaxTokens() { return maxTokens; }
    public void setMaxTokens(Integer maxTokens) { this.maxTokens = maxTokens; }
    public Double getTemperature() { return temperature; }
    public void setTemperature(Double temperature) { this.temperature = temperature; }
    public Integer getRequestTimeout() { return requestTimeout; }
    public void setRequestTimeout(Integer requestTimeout) { this.requestTimeout = requestTimeout; }
    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }
}
