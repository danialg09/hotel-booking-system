package com.hotel.security.jwt;

import com.hotel.entity.RoleType;
import com.hotel.entity.User;
import com.hotel.security.AppUserDetails;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@RequiredArgsConstructor
@Slf4j
@Component
public class JwtTokenFilter extends OncePerRequestFilter {

    private final JwtUtils jwtUtils;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            String jwt = getToken(request);
            if (StringUtils.hasText(jwt) && jwtUtils.validateToken(jwt)) {
                Claims claims = jwtUtils.extractAllClaims(jwt);

                String username = claims.getSubject();
                Number rawId = claims.get("userId", Number.class);
                Long userId = rawId != null ? rawId.longValue() : null;
                String email = claims.get("email", String.class);

                @SuppressWarnings("unchecked")
                List<String> rawRoles = claims.get("roles", List.class);
                Set<RoleType> roles = rawRoles == null ? Set.of() : rawRoles.stream()
                        .map(RoleType::valueOf)
                        .collect(Collectors.toSet());

                User transientUser = User.builder()
                        .id(userId)
                        .name(username)
                        .email(email)
                        .roles(roles)
                        .build();

                AppUserDetails userDetails = new AppUserDetails(transientUser);

                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());

                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        } catch (Exception e) {
            log.error("Cannot set user authentication: {}", e.getMessage());
        }
        filterChain.doFilter(request, response);
    }

    private String getToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (StringUtils.hasText(header) && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        return null;
    }
}