package com.boreymongkul.checkin;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.apache.catalina.connector.Connector;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Staff and Admin each have their own address: server.port is Staff, checkin.admin-port is Admin.
 * On a real server, point one subdomain at each port. The Staff address never answers Admin calls.
 */
@Component
class TwoAddresses extends OncePerRequestFilter implements WebServerFactoryCustomizer<TomcatServletWebServerFactory> {
  private final int adminPort;
  private final String adminUrl;

  TwoAddresses(@Value("${checkin.admin-port}") int adminPort, @Value("${checkin.admin-url}") String adminUrl) {
    this.adminPort = adminPort;
    this.adminUrl = adminUrl;
  }

  @Override
  public void customize(TomcatServletWebServerFactory factory) {
    var admin = new Connector();
    admin.setPort(adminPort);
    factory.addAdditionalConnectors(admin);
  }

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
    String path = request.getServletPath();
    boolean home = path.isEmpty() || path.equals("/") || path.equals("/index.html");
    if (request.getLocalPort() == adminPort) {
      if (home) request.getRequestDispatcher("/admin.html").forward(request, response);
      else if (path.startsWith("/api/staff/")) response.sendError(HttpServletResponse.SC_NOT_FOUND);
      else chain.doFilter(request, response);
    } else {
      if (path.equals("/admin.html")) response.sendRedirect(adminUrl);
      else if (path.startsWith("/api/admin/")) response.sendError(HttpServletResponse.SC_NOT_FOUND);
      else chain.doFilter(request, response);
    }
  }
}
