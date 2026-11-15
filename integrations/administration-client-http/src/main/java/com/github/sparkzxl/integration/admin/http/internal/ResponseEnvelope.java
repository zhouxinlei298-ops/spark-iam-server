package com.github.sparkzxl.integration.admin.http.internal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.NoArgsConstructor;

/**
 * 响应Envelope。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@NoArgsConstructor
final class ResponseEnvelope {

    @JsonProperty("code")
    int code;

    @JsonProperty("message")
    String message;

    @JsonProperty("success")
    boolean success;

    @JsonProperty("result")
    Object result;

    @JsonProperty("errorCode")
    String errorCode;

    @JsonProperty("errorMessage")
    String errorMessage;
}
