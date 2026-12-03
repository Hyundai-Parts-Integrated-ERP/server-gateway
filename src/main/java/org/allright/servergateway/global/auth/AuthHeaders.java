package org.allright.servergateway.global.auth;

import lombok.NoArgsConstructor;

@NoArgsConstructor
public final class AuthHeaders {
    public static final String EMPLOYEE_NUMBER = "X-Employee-Number";
    public static final String ROLE = "X-User-Role";
    public static final String TENANCY_TYPE = "X-Tenancy-Type";
    public static final String TENANCY_CODE = "X-Tenancy-Code";
    public static final String WORK_CONTEXT = "X-Work-Context";
}
