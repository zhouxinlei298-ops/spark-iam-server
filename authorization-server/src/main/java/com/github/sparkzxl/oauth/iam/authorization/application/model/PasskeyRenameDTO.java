package com.github.sparkzxl.oauth.iam.authorization.application.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

/**
 * PasskeyRename请求参数。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 09:58
 */
@JsonIgnoreProperties
@Getter
@Setter
public class PasskeyRenameDTO {

    private String deviceName;
}
