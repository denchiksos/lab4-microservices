package com.lab4.order.common.idempotency;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class IdempotencyFilter implements Filter {

    private record Cached(int status, String body, String contentType) {}
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;

        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            chain.doFilter(req, res);
            return;
        }

        String key = request.getHeader("Idempotency-Key");
        if (key == null || key.isBlank()) {
            chain.doFilter(req, res);
            return;
        }

        Cached cached = cache.get(key);
        if (cached != null) {
            response.setStatus(cached.status());
            response.setContentType(cached.contentType());
            response.getWriter().write(cached.body());
            return;
        }

        ContentCachingResponseWrapper wrapper = new ContentCachingResponseWrapper(response);
        chain.doFilter(req, wrapper);

        String body = new String(wrapper.getContentAsByteArray());
        cache.put(key, new Cached(wrapper.getStatus(), body, wrapper.getContentType()));
        wrapper.copyBodyToResponse();
    }
}