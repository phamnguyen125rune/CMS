package IVS.CMS.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import IVS.CMS.security.CustomAuthenticationEntryPoint;
import IVS.CMS.security.OAuth2LoginFailureHandler;
import IVS.CMS.security.OAuth2LoginSuccessHandler;

@Configuration
@EnableMethodSecurity
public class SecurityConfiguration {

        @Value("${cms.openapi.enabled:true}")
        private boolean openApiEnabled;

        private final String[] publicEndpoints = {
                        "/",
                        "/uploads/**",
                        "/api/v1/auth/login",
                        "/api/v1/auth/refresh",
                        "/api/v1/auth/oauth/exchange",
                        "/api/v1/auth/mfa/verify",
                        "/api/v1/auth/mfa/resend",
                        "/api/v1/auth/mfa/setup-ticket/begin",
                        "/api/v1/auth/mfa/setup-ticket/confirm",
                        "/oauth2/**",
                        "/login/oauth2/**",
                        "/api/v1/auth/forgot-password/request-otp",
                        "/api/v1/auth/forgot-password/verify-otp",
                        "/api/v1/auth/forgot-password/reset",
                        "/api/v1/auth/customer/register/request-otp",
                        "/api/v1/auth/customer/register/verify-otp"
        };

        private final String[] openApiEndpoints = {
                        "/v3/api-docs/**",
                        "/swagger-ui/**",
                        "/swagger-ui.html"
        };

        @Bean
        public PasswordEncoder passwordEncoder() {
                return new BCryptPasswordEncoder();
        }

        @Bean
        public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
                return config.getAuthenticationManager();
        }

        @Bean
        public SecurityFilterChain filterChain(
                        HttpSecurity http,
                        CustomAuthenticationEntryPoint customAuthenticationEntryPoint,
                        OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler,
                        OAuth2LoginFailureHandler oAuth2LoginFailureHandler) throws Exception {

                http
                                .cors(Customizer.withDefaults())
                                .csrf(c -> c.disable())
                                .authorizeHttpRequests(authz -> {
                                                authz.requestMatchers(publicEndpoints).permitAll();
                                                if (openApiEnabled) {
                                                        authz.requestMatchers(openApiEndpoints).permitAll();
                                                }
                                                authz.requestMatchers(HttpMethod.POST,
                                                                                "/api/v1/form-details",
                                                                                "/api/v1/job-applications")
                                                                .permitAll()
                                                                .requestMatchers(HttpMethod.GET,
                                                                                "/api/v1/posts/public/**",
                                                                                "/api/v1/posts/*/comments",
                                                                                "/api/v1/categories/**",
                                                                                "/api/v1/tags/**",
                                                                                "/api/v1/media/**",
                                                                                "/api/v1/banners/public/**",
                                                                                "/api/v1/home-settings",
                                                                                "/api/v1/about/public",
                                                                                "/api/v1/projects/public/**",
                                                                                "/api/v1/project-categories/public/**",
                                                                                "/api/v1/general-info",
                                                                                "/api/v1/menus/**",
                                                                                "/api/v1/collaborator",
                                                                                "/api/v1/collaborator/*",
                                                                                "/api/v1/collaborator-settings",
                                                                                "/api/v1/appearance/client",
                                                                                "/api/v1/appearance/client/events",
                                                                                "/api/v1/form-categories/**",
                                                                                "/api/v1/job-application-categories/**",
                                                                                "/api/v1/legal-pages/**",
                                                                                "/api/v1/gmail/oauth/callback",
                                                                                "/api/v1/security/public-policy")
                                                                .permitAll()
                                                                .anyRequest().authenticated();
                                })
                                .oauth2Login(oauth2 -> oauth2
                                                .successHandler(oAuth2LoginSuccessHandler)
                                                .failureHandler(oAuth2LoginFailureHandler))
                                .oauth2ResourceServer(oauth2 -> oauth2
                                                .jwt(Customizer.withDefaults())
                                                .authenticationEntryPoint(customAuthenticationEntryPoint))
                                .formLogin(f -> f.disable())
                                .sessionManagement(session -> session
                                                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED));

                return http.build();
        }
}