package com.petclinic;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 읽기 전용 모드 (환경 변수 READ_ONLY=true).
 * Failback 때 데이터 정합성을 검증하는 동안 사용자 데이터가 바뀌지 않게 한다.
 * 조회 · 로그인 · 로그아웃은 된다. 로그인과 로그아웃은 Spring Security 필터가 처리해 여기까지 오지 않는다.
 * 세션 테이블(SPRING_SESSION · SPRING_SESSION_ATTRIBUTES)은 계속 바뀌므로 정합성 비교에서 빼야 한다.
 */
@Configuration
public class ReadOnlyMode implements WebMvcConfigurer, HandlerInterceptor {
 static final String MESSAGE = "지금은 데이터 점검 중이라 조회만 할 수 있어요. 추가, 수정, 삭제와 회원가입은 점검이 끝난 뒤 이용해주세요.";
 private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");
 private final boolean enabled;
 public ReadOnlyMode(@Value("${petclinic.read-only}") boolean enabled) { this.enabled = enabled; }

 @Override public void addInterceptors(InterceptorRegistry registry) {
  if (enabled) registry.addInterceptor(this).addPathPatterns("/api/**");
 }

 @Override public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
  if (SAFE_METHODS.contains(request.getMethod())) return true;
  response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
  response.setContentType(MediaType.APPLICATION_JSON_VALUE);
  response.setCharacterEncoding(StandardCharsets.UTF_8.name());
  response.getWriter().write("{\"message\":\"" + MESSAGE + "\"}");
  return false;
 }

 /** 화면이 안내 배너를 띄울지 정할 때 읽는다. 로그인 전에도 볼 수 있다. */
 @RestController
 static class StatusController {
  private final boolean readOnly;
  StatusController(@Value("${petclinic.read-only}") boolean readOnly) { this.readOnly = readOnly; }
  @GetMapping("/api/status") public Map<String,Object> status() { return Map.of("readOnly", readOnly, "message", readOnly ? MESSAGE : ""); }
 }
}
