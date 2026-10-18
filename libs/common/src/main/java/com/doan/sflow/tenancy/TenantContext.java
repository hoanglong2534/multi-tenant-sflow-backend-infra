package com.doan.sflow.tenancy;

import java.util.regex.Pattern;

/** Giữ mã tenant của request hiện tại; phải luôn xoá trong khối finally. */
public final class TenantContext {
    private static final Pattern SAFE_TENANT_CODE = Pattern.compile("[a-z0-9][a-z0-9-]{0,29}");
    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void set(String tenantCode) {
        if (tenantCode == null || !SAFE_TENANT_CODE.matcher(tenantCode).matches()) {
            throw new IllegalArgumentException("Invalid tenant code");
        }
        CURRENT.set(tenantCode);
    }

    public static String current() {
        return CURRENT.get();
    }

    public static void clear() {
        CURRENT.remove();
    }
}
