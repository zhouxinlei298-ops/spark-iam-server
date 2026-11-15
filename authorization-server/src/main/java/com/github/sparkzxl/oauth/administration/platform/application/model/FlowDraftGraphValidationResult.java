package com.github.sparkzxl.oauth.administration.platform.application.model;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;

/**
 * <p>
 * 完整草稿图校验响应。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-05 10:00:00
 */
@Data
public class FlowDraftGraphValidationResult {
    private boolean valid;
    private List<String> errors = new ArrayList<String>();
    private List<String> warnings = new ArrayList<String>();
    private FlowDraftMutationPreview mutationPreview;
}
