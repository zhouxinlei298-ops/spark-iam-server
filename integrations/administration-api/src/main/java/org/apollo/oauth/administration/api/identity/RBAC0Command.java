package org.apollo.oauth.administration.api.identity;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * RBAC0命令对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RBAC0Command implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long organizationId;
    private String socialCreditCode;
    private List<Long> roleIdList;
    private List<Long> stationIdList;
}
