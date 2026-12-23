package com.agenticreporter.limits;

import com.agenticreporter.identity.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Counts the calls of the ready-made reports. The reports themselves do not know about it. */
@Configuration(proxyBeanMethods = false)
class ReportRateConfiguration implements WebMvcConfigurer {

    private final CurrentUser currentUser;
    private final RequestRates rates;

    ReportRateConfiguration(CurrentUser currentUser, RequestRates rates) {
        this.currentUser = currentUser;
        this.rates = rates;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                rates.countReport(currentUser.scope());
                return true;
            }
        }).addPathPatterns("/api/v1/reports/**");
    }
}
