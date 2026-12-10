package com.hospital.sanjose.config;

import java.util.List;

import jakarta.servlet.DispatcherType;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.hospital.sanjose.security.WerkzeugCompatiblePasswordEncoder;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    AuthenticationManager authenticationManager(
            UserDetailsService userDetailsService,
            UserDetailsPasswordService userDetailsPasswordService,
            PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setUserDetailsPasswordService(userDetailsPasswordService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new WerkzeugCompatiblePasswordEncoder();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${app.frontend-origin}") String frontendOrigin) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of(frontendOrigin));
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Content-Type", "X-CSRF-TOKEN"));
        cors.setAllowCredentials(true);
        cors.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            SecurityContextRepository contextRepository,
            ObjectMapper objectMapper) throws Exception {
        AccessDeniedHandlerImpl pageAccessDeniedHandler = new AccessDeniedHandlerImpl();
        pageAccessDeniedHandler.setErrorPage("/error/403");

        http
            .cors(Customizer.withDefaults())
            .securityContext(context -> context.securityContextRepository(contextRepository))
            .authorizeHttpRequests(authorize -> authorize
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers(
                        "/", "/login", "/error", "/error/**",
                        "/css/**", "/js/**", "/img/**", "/images/**", "/assets/**",
                        "/fonts/**", "/webjars/**", "/favicon.ico", "/robots.txt",
                        "/nosotros", "/especialidades", "/servicios",
                        "/contacto", "/registro", "/recuperar", "/nueva-password",
                        "/nueva_password", "/verificar_codigo").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/auth/csrf").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                .requestMatchers(HttpMethod.POST,
                        "/api/auth/recovery/request",
                        "/api/auth/recovery/complete").permitAll()
                .requestMatchers("/perfil", "/perfil/**").authenticated()
                .requestMatchers("/api/perfil/**").authenticated()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .requestMatchers("/paciente/**").hasRole("PACIENTE")
                .requestMatchers(
                        "/api/ia/sqlgpt/**", "/api/ai/sqlgpt/**",
                        "/sqlgpt/**", "/admin/sqlgpt/**").hasRole("ADMIN")
                .requestMatchers(
                        "/api/ia/triaje/**", "/api/ai/triaje/**").hasRole("PACIENTE")
                .requestMatchers("/api/ai/**").hasRole("ADMIN")
                .requestMatchers("/dashboard/paciente", "/reservar", "/mis-citas",
                        "/cancelar-cita/**").hasRole("PACIENTE")
                .requestMatchers("/dashboard/medico", "/doctor/**").hasRole("MEDICO")
                .requestMatchers("/api/medico/**").hasRole("MEDICO")
                .requestMatchers("/api/paciente/**").hasRole("PACIENTE")
                .anyRequest().authenticated())
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
            .exceptionHandling(exceptions -> exceptions.accessDeniedHandler(
                (request, response, exception) -> {
                    if (request.getRequestURI().startsWith(request.getContextPath() + "/api/")) {
                    if (response.isCommitted()) {
                        return;
                    }
                        response.setStatus(HttpStatus.FORBIDDEN.value());
                        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                        response.setCharacterEncoding("UTF-8");
                        objectMapper.writeValue(
                                response.getOutputStream(),
                                new com.hospital.sanjose.dto.ApiError("Acceso denegado."));
                    } else {
                        pageAccessDeniedHandler.handle(request, response, exception);
                    }
                }))
            .logout(logout -> logout
                .logoutUrl("/api/auth/logout")
                .logoutSuccessHandler(
                        new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable);
        return http.build();
    }
}
