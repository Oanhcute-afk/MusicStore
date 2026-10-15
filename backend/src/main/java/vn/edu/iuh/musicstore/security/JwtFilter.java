package vn.edu.iuh.musicstore.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import vn.edu.iuh.musicstore.repository.UserRepository;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

@Component
public class JwtFilter extends OncePerRequestFilter {
    private final JwtService jwt;
    private final UserDetailsService users;
    private final UserRepository userRepository;
    public JwtFilter(JwtService jwt, UserDetailsService users, UserRepository userRepository) {
        this.jwt = jwt;
        this.users = users;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain) throws ServletException,
        IOException {
        String auth = req.getHeader("Authorization");
        if (auth != null && auth.startsWith("Bearer ") && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                var claims = jwt.claims(auth.substring(7));
                String username = claims.getSubject();
                var dbUser = userRepository.findByUsername(username).orElse(null);
                Integer jwtVersion = claims.get("tv", Integer.class);
                if (dbUser != null && jwtVersion != null && jwtVersion.equals(dbUser.getTokenVersion() == null
                    ? 0 : dbUser.getTokenVersion())) {
                    UserDetails user = users.loadUserByUsername(username);
                    if (user.isEnabled()) {
                        var token = new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
                        token.setDetails(new WebAuthenticationDetailsSource().buildDetails(req));
                        SecurityContextHolder.getContext().setAuthentication(token);
                    }
                }
            } catch (Exception ignored) {
                SecurityContextHolder.clearContext();
            }
        }
        chain.doFilter(req, res);
    }
}
