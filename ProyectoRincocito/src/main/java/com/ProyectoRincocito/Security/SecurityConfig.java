package com.ProyectoRincocito.Security;

import java.util.Locale;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import com.ProyectoRincocito.Repository.UsuarioRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

@Configuration
public class SecurityConfig {

    @Bean
public SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        JWTService jwtService,
        UserDetailsService userDetailsService) throws Exception {

    http
        .csrf(csrf -> csrf
            .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
        )
        .sessionManagement(session -> session
            .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
        )
        .requestCache(cache -> cache.disable())
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/", "/login", "/registro-cliente", "/img/**")
                .permitAll()
            .requestMatchers("/logout").permitAll()
            .requestMatchers("/pedidos/**").hasRole("CLIENTE")
            .requestMatchers("/usuarios/**").hasRole("ADMIN")
            .requestMatchers("/vendedor/**").hasAnyRole("ADMIN", "VENDEDOR")
            .anyRequest().hasRole("ADMIN")
        )
        .addFilterBefore(
            new JwtAuthenticationFilter(jwtService, userDetailsService),
            UsernamePasswordAuthenticationFilter.class
        )
        .formLogin(form -> form.disable())
        .logout(logout -> logout.disable())
        .exceptionHandling(exceptions -> exceptions
            .authenticationEntryPoint((request, response, exception) ->
                response.sendRedirect(request.getContextPath() + "/login"))
            .accessDeniedHandler((request, response, exception) ->
                response.sendRedirect(request.getContextPath() + "/"))
        );

    return http.build();
}
@Bean
public AuthenticationManager authenticationManager(
        AuthenticationConfiguration configuration) throws Exception {
    return configuration.getAuthenticationManager();
}

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(UsuarioRepository usuarioRepository) {
        return nombreUsuario -> usuarioRepository.findByUsernameIgnoreCase(nombreUsuario.trim())
            .map(usuario -> {
                String rol = usuario.getRol();

                String rolNormalizado = rol == null
                    ? ""
                    : rol.trim().toUpperCase(Locale.ROOT);
                if (rolNormalizado.startsWith("ROLE_")) {
                    rolNormalizado = rolNormalizado.substring(5);
                }
                if (rolNormalizado.equals("EMPLEADO")) {
                    rolNormalizado = "VENDEDOR";
                }
                String autoridad = rolNormalizado.isBlank()
                    ? "ROLE_USER"
                    : "ROLE_" + rolNormalizado;

                return User.withUsername(usuario.getUsername())
                    .password(usuario.getPassword())
                    .authorities(new SimpleGrantedAuthority(autoridad))
                    .disabled(!usuario.isActivo())
                    .build();
            })
            .orElseThrow(() ->
                new UsernameNotFoundException("Usuario no encontrado: " + nombreUsuario));
    }
}
