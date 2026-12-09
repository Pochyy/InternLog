package com.internlog.config;

import com.internlog.domain.User;
import com.internlog.repo.RevokedTokenRepository;
import com.internlog.repo.UserRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final RevokedTokenRepository revokedTokenRepository;

    public JwtAuthFilter(JwtService jwtService, UserRepository userRepository, RevokedTokenRepository revokedTokenRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.revokedTokenRepository = revokedTokenRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            chain.doFilter(request, response);
            return;
        }

        String token = header.substring(7);
        if (revokedTokenRepository.existsByToken(token)) {
            chain.doFilter(request, response);
            return;
        }

        try {
            Claims claims = jwtService.parse(token);
            String userId = claims.get("user_id", String.class);
            Optional<User> user = userRepository.findById(userId == null ? "" : userId);
            if (user.isEmpty()) {
                chain.doFilter(request, response);
                return;
            }

            int tokenVersion = claims.get("token_version", Integer.class) == null
                    ? 0
                    : claims.get("token_version", Integer.class);
            if (tokenVersion != user.get().getTokenVersion()) {
                chain.doFilter(request, response);
                return;
            }

            var authentication = new UsernamePasswordAuthenticationToken(
                    user.get(),
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + user.get().getRole())));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (Exception error) {
            SecurityContextHolder.clearContext();
        }

        chain.doFilter(request, response);
    }
}
