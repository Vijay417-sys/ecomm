package com.ecomm.backend.config;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.*;

@org.springframework.stereotype.Component
public class RateLimit
  extends org.springframework.web.filter.OncePerRequestFilter
{

  private long minute;
  private final Map<String, Integer> hits = new HashMap<>();

  private synchronized boolean limited(String ip) {
    long current = System.currentTimeMillis() / 60000;
    if (minute != current) {
      minute = current;
      hits.clear();
    }
    return hits.size() >= 10000 || hits.merge(ip, 1, Integer::sum) > 30;
  }

  @Override
  protected void doFilterInternal(
    HttpServletRequest req,
    HttpServletResponse res,
    FilterChain chain
  ) throws ServletException, IOException {
    if (
      "POST".equals(req.getMethod()) &&
      req.getRequestURI().startsWith("/api/auth/") &&
      limited(req.getRemoteAddr())
    ) {
      res.setStatus(429);
      return;
    }
    chain.doFilter(req, res);
  }
}
