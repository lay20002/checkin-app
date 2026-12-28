package com.boreymongkul.checkin;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** The Admin gate, error answers, photos, and the few facts a page needs before anyone signs in. */
@RestController
@RestControllerAdvice
class WebRules implements WebMvcConfigurer {
  record PageInfo(boolean loginPin) {}

  private final AdminAccounts accounts;
  private final PhotoStore photos;
  private final SettingsRepository settings;

  WebRules(AdminAccounts accounts, PhotoStore photos, SettingsRepository settings) {
    this.accounts = accounts;
    this.photos = photos;
    this.settings = settings;
  }

  /** Everything under /api/admin needs a session. A new Admin address is protected from the start. */
  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(new HandlerInterceptor() {
      @Override
      public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String header = request.getHeader("Authorization");
        request.setAttribute("admin", accounts.session(header != null && header.startsWith("Bearer ") ? header.substring(7) : null));
        return true;
      }
    }).addPathPatterns("/api/admin/**").excludePathPatterns("/api/admin/sign-in");
  }

  @ExceptionHandler(RuleException.class)
  ResponseEntity<Map<String, String>> rule(RuleException e) {
    return ResponseEntity.status(e.status).body(Map.of("message", e.getMessage()));
  }

  @GetMapping("/api/info")
  PageInfo info() {
    return new PageInfo(settings.loginPin());
  }

  @GetMapping("/api/photos/{id}")
  ResponseEntity<byte[]> photo(@PathVariable UUID id, @RequestParam long until, @RequestParam String sign) {
    return photos.open(id, until, sign)
        .map(p -> ResponseEntity.ok().contentType(MediaType.parseMediaType(p.contentType())).header("X-Content-Type-Options", "nosniff")
            .cacheControl(CacheControl.maxAge(Duration.ofMinutes(10)).cachePrivate()).body(p.data()))
        .orElseGet(() -> ResponseEntity.notFound().build());
  }
}
