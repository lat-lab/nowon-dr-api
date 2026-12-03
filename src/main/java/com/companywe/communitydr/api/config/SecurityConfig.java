package com.companywe.communitydr.api.config;

import com.companywe.communitydr.api.constant.PermissionCd;
import com.companywe.communitydr.api.jwt.JwtAccessDeniedHandler;
import com.companywe.communitydr.api.jwt.JwtAuthenticationEntryPoint;
import com.companywe.communitydr.api.jwt.JwtFilter;
import com.companywe.communitydr.api.jwt.JwtSecurityConfig;
import com.companywe.communitydr.api.jwt.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@RequiredArgsConstructor
@EnableWebSecurity
@EnableMethodSecurity(securedEnabled = true)
public class SecurityConfig {
    private final JwtUtil jwtUtil;
    private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
    private final JwtAccessDeniedHandler jwtAccessDeniedHandler;

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf().disable()
                .exceptionHandling()
                .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                .accessDeniedHandler(jwtAccessDeniedHandler)

                .and()
                .cors()

                .and()
                .sessionManagement()
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)

                .and()
                .authorizeHttpRequests()
                .requestMatchers(JwtFilter.PERMIT_ALL).permitAll()
                .requestMatchers("/app/**").hasRole(PermissionCd.MEMBER.name())
                .requestMatchers("/admin/**").hasAnyRole(PermissionCd.SYSTEM_ADMIN.name(), PermissionCd.BUILDING_ADMIN.name())
                .anyRequest().authenticated()

                .and()
                .apply(new JwtSecurityConfig(jwtUtil));

        return http.build();
    }

    @Bean
    public WebSecurityCustomizer webSecurityCustomizer() {
        return (web) -> web.ignoring()
                .requestMatchers("/favicon.ico");
    }
}
