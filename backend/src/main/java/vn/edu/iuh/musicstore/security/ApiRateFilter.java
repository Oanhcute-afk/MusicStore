package vn.edu.iuh.musicstore.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.web.filter.OncePerRequestFilter;

/** Per-IP rate limit: strict for authentication endpoints, generous for the rest of /api. */
public class ApiRateFilter extends OncePerRequestFilter {
    private record Rule(String method, String path, int limit, long seconds) {}

    private static final List<Rule> RULES = List.of(
            new Rule("POST", "/api/auth/login", 30, 900),
            new Rule("POST", "/api/auth/register", 10, 3600),
            new Rule("POST", "/api/auth/resend-verification", 10, 3600),
            new Rule("POST", "/api/auth/password-reset/request", 10, 3600),
            new Rule("POST", "/api/auth/password-reset/verify", 30, 3600),
            new Rule("POST", "/api/auth/password-reset/confirm", 30, 3600));
    private static final int GENERAL_LIMIT = 600;
    private static final long GENERAL_SECONDS = 60;

    private final RequestLimits limits;

    public ApiRateFilter(RequestLimits limits) {
        this.limits = limits;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String path = req.getRequestURI();
        if (path == null || !path.startsWith("/api/") || "OPTIONS".equalsIgnoreCase(req.getMethod())) {
            chain.doFilter(req, res);
            return;
        }
        String ip = req.getRemoteAddr();
        for (Rule rule : RULES) {
            if (rule.method().equalsIgnoreCase(req.getMethod()) && rule.path().equals(path)) {
                String key = "ip:" + rule.path() + ":" + ip;
                if (!limits.allow(key, rule.limit(), rule.seconds())) {
                    reject(res, limits.retryAfterSeconds(key));
                    return;
                }
                break;
            }
        }
        String general = "ip:api:" + ip;
        if (!limits.allow(general, GENERAL_LIMIT, GENERAL_SECONDS)) {
            reject(res, limits.retryAfterSeconds(general));
            return;
        }
        chain.doFilter(req, res);
    }

    private void reject(HttpServletResponse res, long retryAfter) throws IOException {
        res.setStatus(429);
        res.setHeader("Retry-After", String.valueOf(retryAfter));
        res.setCharacterEncoding("UTF-8");
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write("{\"error\":\"Quá nhiều yêu cầu. Vui lòng thử lại sau.\"}");
    }
}
