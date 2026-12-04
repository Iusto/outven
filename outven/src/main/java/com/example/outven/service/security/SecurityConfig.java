package com.example.outven.service.security;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.session.HttpSessionEventPublisher;

import java.nio.charset.StandardCharsets;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, UserDetailsService users, SessionRegistry sessions,
            @Value("${outven.security.remember-me-key}") String rememberMeKey) throws Exception {
        if (rememberMeKey.isBlank() || rememberMeKey.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("OUTVEN_REMEMBER_ME_KEY must contain at least 32 bytes");
        }
        http.authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/", "/index", "/mainSearch", "/loginForm", "/joinForm",
                        "/membersearch", "/idsearchForm", "/pwsearchForm", "/member/checkId", "/member/checkEmail",
                        "/member/checkNickName", "/css/**", "/js/**", "/lib/**", "/image/**", "/images/**", "/storage/**",
                        "/champion_image/**", "/champ_skin_icon_img/**", "/champ_skin_img/**", "/favicon.ico",
                        "/board/reporter_news_BoardList", "/board/tipBoardList", "/board/patchBoardList",
                        "/board/positionBoardList", "/board/recommend_BoardList", "/board/freeBoardList",
                        "/board/accidentBoardList", "/board/suggest_report_BoardList", "/board/imageBoardList",
                        "/board/view", "/board/imageBoardView", "/board/boardMainSearchView", "/board/popular",
                        "/champ_board/championList", "/champ_board/championView",
                        "/champ_skin/champSkinList", "/champ_skin/champSkinView").permitAll()
                .requestMatchers(HttpMethod.POST, "/join", "/idsearch", "/pwsearch", "/pwReset",
                        "/email/sendCode", "/email/verifyCode").permitAll()
                .anyRequest().authenticated())
            .formLogin(login -> login.loginPage("/loginForm").loginProcessingUrl("/login")
                    .defaultSuccessUrl("/", true).permitAll())
            .logout(logout -> logout.logoutUrl("/logout").logoutSuccessUrl("/")
                    .deleteCookies("JSESSIONID", "remember-me"))
            .rememberMe(remember -> remember.key(rememberMeKey).rememberMeParameter("remember-me")
                    .tokenValiditySeconds(7 * 24 * 60 * 60).userDetailsService(users))
            .sessionManagement(session -> session.maximumSessions(-1).sessionRegistry(sessions)
                    .expiredUrl("/loginForm?expired"));
        return http.build();
    }
}
