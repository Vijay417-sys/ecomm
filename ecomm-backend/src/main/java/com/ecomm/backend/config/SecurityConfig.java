package com.ecomm.backend.config;

import com.ecomm.backend.enums.Role;
import com.ecomm.backend.repository.UserRepository;
import jakarta.servlet.DispatcherType;
import java.util.Base64;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

  @Bean
  SecurityFilterChain securityFilterChain(
    HttpSecurity http,
    UserRepository users
  ) throws Exception {
    return http
      .cors(Customizer.withDefaults())
      .csrf(AbstractHttpConfigurer::disable)
      .sessionManagement(session ->
        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
      )
      .authorizeHttpRequests(auth ->
        auth
          .dispatcherTypeMatchers(DispatcherType.ERROR)
          .permitAll()
          .requestMatchers(
            HttpMethod.GET,
            "/api/products/**",
            "/api/categories",
            "/api/health",
            "/api/images/**"
          )
          .permitAll()
          .requestMatchers(HttpMethod.POST, "/api/payments/webhook")
          .permitAll()
          .requestMatchers(
            HttpMethod.POST,
            "/api/auth/register",
            "/api/auth/login",
            "/api/auth/admin-login",
            "/api/auth/forgot-password",
            "/api/auth/reset-password"
          )
          .permitAll()
          .requestMatchers("/api/admin", "/api/admin/**")
          .access((authentication, context) -> {
            if (
              !(authentication.get() instanceof JwtAuthenticationToken jwt) ||
              !jwt.isAuthenticated()
            ) {
              return new AuthorizationDecision(false);
            }

            String subject = jwt.getToken().getSubject();
            if (subject == null) {
              return new AuthorizationDecision(false);
            }

            try {
              Long userId = Long.valueOf(subject);
              return new AuthorizationDecision(
                users
                  .findById(userId)
                  .filter(
                    u ->
                      u.enabled &&
                      Long.toString(u.sessionVersion).equals(
                        jwt.getToken().getClaimAsString("session")
                      ) &&
                      u.getRole() == Role.ADMIN
                  )
                  .isPresent()
              );
            } catch (NumberFormatException ex) {
              return new AuthorizationDecision(false);
            }
          })
          .anyRequest()
          .access((a, c) ->
            new AuthorizationDecision(
              a.get() instanceof JwtAuthenticationToken t &&
                users
                  .findById(Long.valueOf(t.getToken().getSubject()))
                  .filter(
                    u ->
                      u.enabled &&
                      Long.toString(u.sessionVersion).equals(
                        t.getToken().getClaimAsString("session")
                      )
                  )
                  .isPresent()
            )
          )
      )
      .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
      .build();
  }

  @Bean
  org.springframework.web.cors.UrlBasedCorsConfigurationSource corsConfigurationSource(
    @Value("${app.reset.base-url}") String origin
  ) {
    var config = new org.springframework.web.cors.CorsConfiguration();
    config.setAllowedOrigins(java.util.List.of(origin));
    config.setAllowedHeaders(
      java.util.List.of("Authorization", "Content-Type")
    );
    config.setAllowedMethods(
      java.util.List.of("GET", "POST", "PUT", "DELETE", "OPTIONS")
    );
    var source =
      new org.springframework.web.cors.UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/api/**", config);
    return source;
  }

  @Bean
  JwtDecoder jwtDecoder(
    @Value("${app.jwt.secret-base64}") String secretBase64
  ) {
    byte[] key = Base64.getDecoder().decode(secretBase64);
    SecretKeySpec signingKey = new SecretKeySpec(key, "HmacSHA256");

    NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(signingKey)
      .macAlgorithm(MacAlgorithm.HS256)
      .build();

    decoder.setJwtValidator(
      JwtValidators.createDefaultWithIssuer("ecomm-backend")
    );

    return decoder;
  }
}
