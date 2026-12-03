package com.ProyectoRincocito.Security;

import java.util.Locale;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

import com.ProyectoRincocito.Repository.UsuarioRepository;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf
                .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
            )
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/", "/login", "/registro-cliente", "/img/**", "/css/**")
                    .permitAll()
                .requestMatchers("/logout").permitAll()
                .requestMatchers("/pedidos/**").hasRole("CLIENTE")
                .requestMatchers(
                    "/dashboard",
                    "/usuarios/**",
                    "/empleados/**",
                    "/productos/**",
                    "/inventario/**",
                    "/movimientos/**",
                    "/ventas/**",
                    "/clientes/**",
                    "/proveedores/**",
                    "/reportes/**",
                    "/detalles-venta/**"
                ).hasAnyRole("ADMIN", "VENDEDOR")
                .requestMatchers("/vendedor/**").hasAnyRole("ADMIN", "VENDEDOR")
                .anyRequest().hasRole("ADMIN")
            )
            .formLogin(form -> form
                .loginPage("/login")
                .loginProcessingUrl("/login")
                .usernameParameter("usuario")
                .passwordParameter("clave")
                .successHandler((request, response, authentication) -> {
                    String destino = "/login?error=rol";
                    String modulo = request.getParameter("modulo");
                    String destinoModulo = switch (modulo == null ? "" : modulo) {
                        case "Usuarios" -> "/usuarios";
                        case "Empleados" -> "/vendedor/pedidos";
                        case "Inventario" -> "/inventario";
                        default -> null;
                    };
                    if (authentication.getAuthorities().contains(
                            new SimpleGrantedAuthority("ROLE_ADMIN"))) {
                        destino = destinoModulo == null ? "/dashboard" : destinoModulo;
                    } else if (authentication.getAuthorities().contains(
                            new SimpleGrantedAuthority("ROLE_VENDEDOR"))) {
                        destino = destinoModulo == null ? "/vendedor/pedidos" : destinoModulo;
                    } else if (authentication.getAuthorities().contains(
                            new SimpleGrantedAuthority("ROLE_CLIENTE"))) {
                        destino = "tienda".equals(request.getParameter("origen"))
                            ? "/#miPerfil"
                            : "/?accesoDenegado=panel";
                    }
                    response.sendRedirect(request.getContextPath() + destino);
                })
                .failureHandler((request, response, exception) -> {
                    String modulo = request.getParameter("modulo");
                    String moduloPermitido = switch (modulo == null ? "" : modulo) {
                        case "Usuarios", "Empleados", "Inventario" -> "&modulo=" + modulo;
                        default -> "";
                    };
                    String destino = "tienda".equals(request.getParameter("origen"))
                        ? "/login?modulo=Cliente&error=true"
                        : "/login?error=true" + moduloPermitido;
                    response.sendRedirect(request.getContextPath() + destino);
                })
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .invalidateHttpSession(true)
                .clearAuthentication(true)
                .deleteCookies("JSESSIONID")
                .logoutSuccessUrl("/?logout=true")
                .permitAll()
            )
            .exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint((request, response, exception) ->
                    response.sendRedirect(request.getContextPath() + "/login"))
                .accessDeniedHandler((request, response, exception) ->
                    response.sendRedirect(request.getContextPath() + "/?accesoDenegado=panel"))
            );

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(UsuarioRepository usuarioRepository) {
        return nombreUsuario -> usuarioRepository.findByUsernameIgnoreCase(nombreUsuario.trim())
            .map(usuario -> {
                String rolNormalizado = usuario.getRol() == null
                    ? ""
                    : usuario.getRol().trim().toUpperCase(Locale.ROOT);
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
