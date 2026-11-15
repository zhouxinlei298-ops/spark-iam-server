package com.github.sparkzxl.oauth.administration.shared.infrastructure.utils;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Stream工具类。
 *
 * @author zhouxinlei
 * @since 2025-07-15 09:23:13
 */
public class StreamUtils {

    /**
     * distinct键。
     *
     * @param keyExtractor 键Extractor参数
     * @return 处理结果
     */
    public static <T> Predicate<T> distinctByKey(Function<? super T, ?> keyExtractor) {
        Map<Object, Boolean> seen = new ConcurrentHashMap<>();
        return t -> seen.putIfAbsent(keyExtractor.apply(t), Boolean.TRUE) == null;
    }

}
