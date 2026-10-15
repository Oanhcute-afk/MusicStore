package vn.edu.iuh.musicstore.security;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.*;
import vn.edu.iuh.musicstore.repository.UserRepository;
import java.util.Arrays;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(UserRepository repo) {
        return username -> {
            var user = repo.findByUsername(username).orElseThrow(() -> new UsernameNotFoundException("User not found"));
            return new org.springframework.security.core.userdetails.User(user.getUsername(), user.getPasswordHash(),
                Boolean.TRUE.equals(user.getIsActive()),
                true, true, true, List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())));
        };
    }

    @Bean
    AuthenticationManager authenticationManager(UserDetailsService details, PasswordEncoder encoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(details);
        provider.setPasswordEncoder(encoder);
        return new ProviderManager(provider);
    }

    @Bean
    CorsConfigurationSource cors(@Value("${app.cors.allowed-origins:${app.frontend-url}}") String origins) {
        CorsConfiguration cfg = new CorsConfiguration();
        List<String> allowed = Arrays.stream(origins.split(","))
            .map(String::trim)
            .map(s -> s.endsWith("/") ? s.substring(0, s.length() - 1) : s)
            .filter(s -> !s.isEmpty())
            .toList();
        cfg.setAllowedOriginPatterns(allowed);
        cfg.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cfg.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Guest-Token", "X-Analytics-Consent"));
        cfg.setAllowCredentials(false);
        cfg.setMaxAge(1800L);
        UrlBasedCorsConfigurationSource src = new UrlBasedCorsConfigurationSource();
        src.registerCorsConfiguration("/**", cfg);
        return src;
    }

    @Bean
    SecurityFilterChain chain(HttpSecurity http, JwtFilter filter, RequestLimits limits) throws Exception {
        return http.csrf(csrf -> csrf.disable()).cors(cors -> {}).sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
            .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.ASYNC).permitAll()
            .requestMatchers("/error").permitAll()
            .requestMatchers("/api/auth/register",
            "/api/auth/login", "/api/auth/verify", "/api/auth/resend-verification", "/api/auth/password-reset/**").permitAll()
            .requestMatchers(HttpMethod.POST, "/api/ai/chat", "/api/ai/chat/stream", "/api/ai/compare", "/api/behavior/search",
            "/api/trends/products/*/view").permitAll()
            .requestMatchers(HttpMethod.DELETE, "/api/behavior/me").permitAll().requestMatchers("/api/ai/orders/**").hasRole("CUSTOMER")
            .requestMatchers("/api/ai/history/**", "/api/ai/history").hasRole("CUSTOMER")
            .requestMatchers(HttpMethod.GET, "/api/ai/status", "/api/semantic/status").hasRole("ADMIN")
            .requestMatchers(HttpMethod.GET, "/api/catalog/**", "/api/articles/**",
            "/api/reviews/product/**", "/api/reviews/images/**", "/api/comments/product/**", "/api/trends/**",
            "/api/ai/**", "/api/semantic/**", "/api/behavior/**").permitAll().requestMatchers("/api/cart",
            "/api/cart/**").permitAll().requestMatchers("/api/admin/**").hasRole("ADMIN").requestMatchers("/api/staff/**")
            .hasAnyRole("ADMIN",
            "STAFF", "STAFF_LEADER").requestMatchers("/api/leader/**").hasAnyRole("ADMIN", "STAFF_LEADER").anyRequest()
            .authenticated()).addFilterBefore(filter,
            UsernamePasswordAuthenticationFilter.class).addFilterBefore(new ApiRateFilter(limits), JwtFilter.class).build();
    }
}
