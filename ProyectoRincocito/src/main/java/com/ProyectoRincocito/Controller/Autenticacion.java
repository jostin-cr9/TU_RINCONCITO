package com.ProyectoRincocito.Controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.ProyectoRincocito.Security.JWTService;

@Controller
public class Autenticacion {

    private static final String COOKIE_NAME = "AUTH_TOKEN";

    private final AuthenticationManager authenticationManager;
    private final JWTService jwtService;
    private final long expirationMs;

    public Autenticacion(
            AuthenticationManager authenticationManager,
            JWTService jwtService,
            @Value("${app.jwt.expiration-ms}") long expirationMs) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.expirationMs = expirationMs;
    }

    @PostMapping("/login")
    public String login(
            @RequestParam("usuario") String usuario,
            @RequestParam("clave") String clave,
            @RequestParam(required = false) String origen,
            HttpServletRequest request,
            HttpServletResponse response) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(usuario.trim(), clave)
            );
            if (authentication.getAuthorities()
                    .contains(new SimpleGrantedAuthority("ROLE_ADMIN"))) {
                agregarCookieAutenticacion(authentication, request, response);
                return "redirect:/dashboard";
            }
            if (authentication.getAuthorities()
                    .contains(new SimpleGrantedAuthority("ROLE_VENDEDOR"))) {
                agregarCookieAutenticacion(authentication, request, response);
                return "redirect:/vendedor/pedidos";
            }
            if (authentication.getAuthorities()
                    .contains(new SimpleGrantedAuthority("ROLE_CLIENTE"))) {
                agregarCookieAutenticacion(authentication, request, response);
                return "redirect:/#miPerfil";
            }
            return "redirect:/login?error=rol";
        } catch (AuthenticationException exception) {
            return "redirect:/login?" + ("tienda".equals(origen)
                ? "modulo=Cliente&error=true"
                : "error=true");
        }
    }

    private void agregarCookieAutenticacion(
            Authentication authentication,
            HttpServletRequest request,
            HttpServletResponse response) {
        String token = jwtService.generateToken(
            (UserDetails) authentication.getPrincipal()
        );
        response.addHeader(
            HttpHeaders.SET_COOKIE,
            crearCookie(token, request, expirationMs).toString()
        );
    }

    @PostMapping("/logout")
    public String logout(
            HttpServletRequest request,
            HttpServletResponse response) {
        response.addHeader(
            HttpHeaders.SET_COOKIE,
            crearCookie("", request, 0).toString()
        );
        return "redirect:/?logout=true";
    }

    private ResponseCookie crearCookie(
            String valor,
            HttpServletRequest request,
            long maxAgeMs) {
        return ResponseCookie.from(COOKIE_NAME, valor)
            .httpOnly(true)
            .secure(request.isSecure())
            .path("/")
            .maxAge(Math.max(0, maxAgeMs / 1000))
            .sameSite("Lax")
            .build();
    }
}
