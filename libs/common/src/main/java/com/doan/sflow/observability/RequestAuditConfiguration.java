package com.doan.sflow.observability;

import jakarta.servlet.Filter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Captures the resolved controller method for the request audit filter. */
@Configuration
public class RequestAuditConfiguration implements WebMvcConfigurer {
  @Bean
  FilterRegistrationBean<Filter> requestAuditFilter(
      @Value("${spring.application.name:unknown}") String serviceName) {
    FilterRegistrationBean<Filter> registration =
        new FilterRegistrationBean<>(new RequestAuditFilter(serviceName));
    registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);
    return registration;
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(new HandlerInterceptor() {
      @Override
      public boolean preHandle(
          jakarta.servlet.http.HttpServletRequest request,
          jakarta.servlet.http.HttpServletResponse response,
          Object handler) {
        if (handler instanceof HandlerMethod method) {
          request.setAttribute(RequestAuditFilter.HANDLER_CLASS, method.getBeanType().getName());
          request.setAttribute(RequestAuditFilter.HANDLER_METHOD, method.getMethod().getName());
        }
        return true;
      }
    });
  }
}
