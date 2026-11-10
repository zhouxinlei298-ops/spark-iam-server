package org.apollo.oauth.iam.authorization.interfaces;

/**
 * 可信退出意图签发请求体。
 *
 * <p>显式建模 HTTP 合同，避免以 Map 解释请求体。字段由签发服务校验。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-08
 */
public class TrustedLogoutIntentIssueRequest {

    private String clientId;
    private String requestState;
    private String postLogoutRedirectUri;
    private String originalRequestUri;

    public String getClientId() {
        return clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public String getRequestState() {
        return requestState;
    }

    public void setRequestState(String requestState) {
        this.requestState = requestState;
    }

    public String getPostLogoutRedirectUri() {
        return postLogoutRedirectUri;
    }

    public void setPostLogoutRedirectUri(String postLogoutRedirectUri) {
        this.postLogoutRedirectUri = postLogoutRedirectUri;
    }

    public String getOriginalRequestUri() {
        return originalRequestUri;
    }

    public void setOriginalRequestUri(String originalRequestUri) {
        this.originalRequestUri = originalRequestUri;
    }
}
