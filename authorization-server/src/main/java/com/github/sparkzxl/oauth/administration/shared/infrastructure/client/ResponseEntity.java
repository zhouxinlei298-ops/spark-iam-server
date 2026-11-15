package com.github.sparkzxl.oauth.administration.shared.infrastructure.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.Data;

/**
 * 高德行政区划接口响应。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Data
public class ResponseEntity {

    private int status;

    private String info;

    @JsonProperty("infocode")
    private Integer infoCode;

    private Integer count;

    private List<AreaResponse> districts;
}
