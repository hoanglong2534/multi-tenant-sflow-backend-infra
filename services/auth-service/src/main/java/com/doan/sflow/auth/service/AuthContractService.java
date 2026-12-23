package com.doan.sflow.auth.service;

import com.doan.sflow.auth.repository.AuthContractRepository;
import com.doan.sflow.auth.repository.AuthUserRepository;
import com.doan.sflow.auth.repository.TenantAuditLogRepository;
import com.doan.sflow.auth.security.JwtService;
import com.doan.sflow.domain.entity.TenantAuditLog;
import com.doan.sflow.domain.entity.User;
import com.doan.sflow.domain.master.PasswordResetToken;
import com.doan.sflow.domain.master.PlatformAuditLog;
import com.doan.sflow.domain.master.SystemAdmin;
import com.doan.sflow.domain.master.Tenant;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.master.dto.TenantPlan;
import com.doan.sflow.master.repository.PasswordResetTokenRepository;
import com.doan.sflow.master.repository.PlatformAuditLogRepository;
import com.doan.sflow.master.repository.SystemAdminRepository;
import com.doan.sflow.master.repository.TenantPlanRepository;
import com.doan.sflow.master.repository.TenantRepository;
import com.doan.sflow.tenancy.TenantContext;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.Base64;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

public interface AuthContractService {
  Map<String, Object> refresh(String tenant, String token);

  public Map<String, Object> loginInfo(String tenantCode);

  public Map<String, Object> login(String tenant, String username, String password);
  public Map<String, Object> login(String tenant, String username, String password, boolean includeRefreshToken);

  public Map<String, Object> platformLogin(String username, String password);
  public Map<String, Object> platformLogin(String username, String password, boolean includeRefreshToken);

  public Map<String, Object> platformMe(Jwt jwt);

  public void changePlatformPassword(Jwt jwt, String current, String next, String confirmation);

  public void platformLogout(Jwt jwt);

  public Map<String, Object> me(Jwt jwt);

  public Map<String, Object> profile(Jwt jwt);

  public Map<String, Object> updateProfile(Jwt jwt, Map<String, Object> input);

  public void updateLanguage(Jwt jwt, String language);

  public void deleteAvatar(Jwt jwt);

  public Map<String, Object> updateAvatar(Jwt jwt, MultipartFile file);

  public void acknowledgePrivacyNotice(Jwt jwt);

  public void changePassword(Jwt jwt, String current, String next);

  public void changePassword(Jwt jwt, String current, String next, String confirmation);

  public void logout(Jwt jwt);

  public void forgotPassword(String tenant, String email);

  public boolean verifyResetToken(String tenant, String rawToken);

  public String resetTokenExpiry(String tenant, String rawToken);

  public void resetPassword( String tenant, String rawToken, String newPassword, String confirmation);

  public void forgotPlatformPassword(String email);

  public boolean verifyPlatformResetToken(String rawToken);

  public void resetPlatformPassword(String rawToken, String next, String confirmation);
}
