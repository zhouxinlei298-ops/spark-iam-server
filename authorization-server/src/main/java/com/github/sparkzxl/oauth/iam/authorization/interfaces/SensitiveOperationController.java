package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import javax.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.iam.authorization.application.model.SensitiveOperationChallengeDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.SensitiveOperationChallengeVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.SensitiveOperationKnowledgeDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.SensitiveOperationKnowledgeVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.SensitiveOperationVerifyDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.SensitiveOperationVerifyVO;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationChallengeService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 管理端敏感操作 MFA 二次验证端点（051 方案 §4.3）。
 * </p>
 *
 * <p>经 {@code /bff/admin/**} BFF 会话 Cookie + CSRF 透传；租户上下文由 BFF 会话解析。
 * 挑战与证据全部由服务端裁决，前端不持有不回传任何 token；验证成功后前端重放原动作，
 * 由执行端点守卫原子消费证据。全部失败路径 fail-closed 并出审计。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Slf4j
@RestController
@Validated
@RequiredArgsConstructor
@RequestMapping("/admin/sensitive-operation")
@Api(tags = {"敏感操作二次验证"})
public class SensitiveOperationController {

    private final SensitiveOperationChallengeService challengeService;

    /**
     * 创建步进挑战：校验已绑因子（403 FACTOR_REQUIRED）、可达 ACR（403）、
     * 创建限流（429），SMS 默认方法时即时发码（发送失败即创建失败）。
     *
     * @param request 挑战创建请求
     * @return 挑战视图（challengeId / methods / expiresAt / summary）
     */
    @ApiOperation(value = "创建敏感操作验证挑战", httpMethod = "POST")
    @HttpRequestLog(value = "创建敏感操作验证挑战")
    @PostMapping("/challenges")
    public ResponseEntity<SensitiveOperationChallengeVO> createChallenge(
            @Validated @RequestBody SensitiveOperationChallengeDTO request) {
        SensitiveOperationChallengeService.SensitiveOperationChallengeView view =
                challengeService.createChallenge(request.getOperationType(),
                        request.getOperationReference(), request.getParams(),
                        request.getPreferredMethod());
        SensitiveOperationChallengeVO vo = new SensitiveOperationChallengeVO();
        vo.setChallengeId(view.getChallengeId());
        vo.setMethods(view.getMethods());
        vo.setDefaultMethod(view.getDefaultMethod());
        vo.setExpiresAt(view.getExpiresAt());
        vo.setSummary(view.getSummary());
        vo.setWebauthnOptions(view.getWebauthnOptions());
        vo.setKnowledgeRequired(view.isKnowledgeRequired());
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .cacheControl(CacheControl.noStore())
                .body(vo);
    }

    /**
     * 验证挑战：码错计次（≤5）、成功即焚并产出一次性执行证据。
     *
     * @param challengeId 挑战标识
     * @param request     验证请求
     * @return 验证结果（verified / achievedAcr / evidenceExpiresAt）
     */
    @ApiOperation(value = "验证敏感操作挑战", httpMethod = "POST")
    @HttpRequestLog(value = "验证敏感操作挑战", request = false)
    @PostMapping("/challenges/{challengeId}/verify")
    public ResponseEntity<SensitiveOperationVerifyVO> verifyChallenge(
            @PathVariable("challengeId") String challengeId,
            @Valid @RequestBody SensitiveOperationVerifyDTO request) {
        SensitiveOperationChallengeService.SensitiveOperationVerifyView view =
                challengeService.verifyChallenge(challengeId, request.getMethod(), request.getCode(),
                        request.getWebauthnAssertion());
        SensitiveOperationVerifyVO vo = new SensitiveOperationVerifyVO();
        vo.setVerified(view.isVerified());
        vo.setAchievedAcr(view.getAchievedAcr());
        vo.setEvidenceExpiresAt(view.getEvidenceExpiresAt());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(vo);
    }

    /**
     * 知识步密码再验证（0013 方案 §3.4）：错密与码错共享 5 次预算并计入 D9 全局失败；
     * 第 5 次错误挑战整体作废。密码不落日志（request = false）。
     *
     * @param challengeId 挑战标识
     * @param request     知识步请求（明文密码）
     * @return 知识步结果（knowledgeVerified=true）
     */
    @ApiOperation(value = "敏感操作知识步密码再验证", httpMethod = "POST")
    @HttpRequestLog(value = "敏感操作知识步密码再验证", request = false)
    @PostMapping("/challenges/{challengeId}/knowledge")
    public ResponseEntity<SensitiveOperationKnowledgeVO> verifyKnowledge(
            @PathVariable("challengeId") String challengeId,
            @Valid @RequestBody SensitiveOperationKnowledgeDTO request) {
        SensitiveOperationChallengeService.SensitiveOperationKnowledgeView view =
                challengeService.verifyKnowledge(challengeId, request.getPassword());
        SensitiveOperationKnowledgeVO vo = new SensitiveOperationKnowledgeVO();
        vo.setKnowledgeVerified(view.isKnowledgeVerified());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(vo);
    }
}
