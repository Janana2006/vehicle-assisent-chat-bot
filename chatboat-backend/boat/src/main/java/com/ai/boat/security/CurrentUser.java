package com.ai.boat.security;

import com.ai.boat.exception.ApiException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** The id of the logged-in user for the current request. */
public final class CurrentUser {
    private CurrentUser() {}

    public static Long id() {
        var attrs = (ServletRequestAttributes) RequestContextHolder.currentRequestAttributes();
        Object id = attrs.getRequest().getAttribute(AuthInterceptor.USER_ID);
        if (id == null) throw ApiException.unauthorized("Please log in to use the assistant.");
        return (Long) id;
    }
}
