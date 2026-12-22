package com.doan.sflow.ticket.api;

import com.doan.sflow.exception.BusinessException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

final class TicketRequestParams {
  private TicketRequestParams() {}

  static int parseInt(MultiValueMap<String, String> params, String key, int fallback) {
    try {
      return params.getFirst(key) == null ? fallback : Integer.parseInt(params.getFirst(key));
    } catch (NumberFormatException ex) {
      throw new BusinessException(
          "MSG-58", "Tham số " + key + " không hợp lệ", HttpStatus.BAD_REQUEST);
    }
  }

  static String joined(MultiValueMap<String, String> params, String key) {
    List<String> values = params.get(key);
    return values == null || values.isEmpty() ? null : String.join(",", values);
  }

  static long currentUser() {
    var auth =
        org.springframework.security.core.context.SecurityContextHolder.getContext()
            .getAuthentication();
    if (auth
        instanceof
        org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
                token) return Long.parseLong(token.getToken().getSubject());
    throw new BusinessException("MSG-16", "Cần đăng nhập", HttpStatus.UNAUTHORIZED);
  }
}
