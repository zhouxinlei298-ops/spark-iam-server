package com.github.sparkzxl.oauth.administration.shared.interfaces.http;

import java.util.function.BiConsumer;
import java.util.function.Function;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

/**
 * 管理PathID防护。
 *
 * @author zhouxinlei
 * @since 2026-07-24
 */
public final class AdministrationPathIdGuard {

    private AdministrationPathIdGuard() {
    }

    /**
     * 绑定PathID。
     *
     * @param pathId       pathID
     * @param command      command参数
     * @param idGetter     IDGetter参数
     * @param idSetter     IDSetter参数
     * @param resourceName 资源名称参数
     */
    public static <C> void bindPathId(Long pathId,
                                      C command,
                                      Function<C, Long> idGetter,
                                      BiConsumer<C, Long> idSetter,
                                      String resourceName) {
        if (command == null) {
            throw new ResponseStatusException(BAD_REQUEST, resourceName + " request is required");
        }
        Long bodyId = idGetter.apply(command);
        if (bodyId != null && !bodyId.equals(pathId)) {
            throw new ResponseStatusException(BAD_REQUEST, resourceName + " path id must match request body id");
        }
        idSetter.accept(command, pathId);
    }
}
