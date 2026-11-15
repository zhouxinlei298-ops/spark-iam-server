package com.github.sparkzxl.integration.admin.api.shared.invocation;

/**
 * Invocation上下文Holder。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public final class InvocationContextHolder {

    private static final ThreadLocal<InvocationContext> HOLDER = new ThreadLocal<>();

    private InvocationContextHolder() {
    }

    /**
     * 获取。
     *
     * @return 处理结果
     */
    public static InvocationContext get() {
        return HOLDER.get();
    }

    /**
     * 绑定。
     *
     * @param context 上下文参数
     */
    public static void bind(InvocationContext context) {
        HOLDER.set(context);
    }

    /**
     * 清理。
     *
     */
    public static void clear() {
        HOLDER.remove();
    }
}
