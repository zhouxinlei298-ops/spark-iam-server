package org.apollo.oauth.administration.principal.application.convert;

import java.util.List;
import java.util.stream.Collectors;
import org.apollo.oauth.administration.oauth.application.model.MenuSnapshot;
import org.apollo.oauth.administration.oauth.application.model.MenuResourceSnapshot;
import org.apollo.oauth.administration.principal.application.model.MenuInfoTree;
import org.apollo.oauth.administration.principal.infrastructure.entity.Resource;
import org.springframework.beans.BeanUtils;

/**
 * 将不可变读取快照转换为既有 HTTP 展示模型，不改变序列化契约。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
public final class MenuSnapshotViewAssembler {
    private MenuSnapshotViewAssembler() { }

    public static List<MenuInfoTree> toViews(List<MenuSnapshot> snapshots) {
        return snapshots.stream().map(snapshot -> {
            MenuInfoTree view = new MenuInfoTree();
            BeanUtils.copyProperties(snapshot, view);
            view.setApiList(snapshot.getApis().stream().map(MenuSnapshotViewAssembler::resource).collect(Collectors.toList()));
            view.setButtonList(snapshot.getButtons().stream().map(MenuSnapshotViewAssembler::resource).collect(Collectors.toList()));
            return view;
        }).collect(Collectors.toList());
    }

    private static Resource resource(MenuResourceSnapshot snapshot) {
        Resource view = new Resource();
        BeanUtils.copyProperties(snapshot, view);
        return view;
    }
}
