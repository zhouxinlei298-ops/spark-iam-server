package org.apollo.oauth.administration.api.access;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 菜单信息树结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MenuInfoTreeResult implements Serializable {

    private static final long serialVersionUID = -2806976403268340893L;
    private Long id;
    private String code;
    protected String label;
    protected Long parentId;
    private String type;
    private String typeName;
    private String path;
    private String icon;
    private boolean hidden;
    private String position;
    private String positionName;
    private String action;
    protected Integer sort;
    private List<ResourceResult> responseList;
    private List<ResourceResult> buttonList;
    private List<MenuInfoTreeResult> children;

}
