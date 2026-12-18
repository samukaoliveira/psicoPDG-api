package br.com.psicopdg;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
@RestController
public class PsicoApplication {

    public static void main(String[] args) {
        SpringApplication.run(PsicoApplication.class, args);
    }

    @Bean
    InMemoryUserDetailsManager users(
        @Value("${clinic.user}") String username,
        @Value("${clinic.password}") String password
    ) {
        if (
            username.isBlank() ||
            password.isBlank() ||
            password.length() < 12 ||
            password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72
        ) throw new IllegalArgumentException("Configure o acesso e uma senha de 12 caracteres a 72 bytes.");
        var encoder = new BCryptPasswordEncoder(12);
        return new InMemoryUserDetailsManager(
            User.withUsername(username)
                .password("{bcrypt}" + encoder.encode(password))
                .roles("CLINIC")
                .build()
        );
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http
            .authorizeHttpRequests(auth ->
                auth.requestMatchers("/api/csrf", "/error").permitAll().anyRequest().authenticated()
            )
            .requestCache(cache -> cache.disable())
            .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> res.setStatus(401)))
            .formLogin(f ->
                f
                    .loginProcessingUrl("/api/login")
                    .successHandler((req, res, auth) -> res.setStatus(204))
                    .failureHandler((req, res, ex) -> res.setStatus(401))
                    .permitAll()
            )
            .logout(l ->
                l.logoutUrl("/api/logout").logoutSuccessHandler((req, res, auth) -> res.setStatus(204))
            )
            .build();
    }

    @GetMapping("/api/csrf")
    Map<String, String> csrf(CsrfToken csrf) {
        return Map.of("token", csrf.getToken());
    }
}
