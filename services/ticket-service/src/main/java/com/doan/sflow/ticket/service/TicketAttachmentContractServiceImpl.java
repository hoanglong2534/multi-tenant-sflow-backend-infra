package com.doan.sflow.ticket.service;

import com.doan.sflow.domain.entity.*;
import com.doan.sflow.ticket.repository.*;
import com.doan.sflow.ticket.repository.TicketContractRepository;
import java.io.IOException;
import java.nio.file.*;
import java.time.OffsetDateTime;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import static com.doan.sflow.ticket.service.TicketListSupport.*;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class TicketAttachmentContractServiceImpl implements TicketAttachmentContractService {
  private final TicketAttachmentContractRepository attachmentRepository;
  private final TicketContractRepository ticketRepository;

  private final ObjectMapper mapper;
  private final TicketContractService tickets;

  public Map<String, Object> internalTicketAttachmentStorage() {
    Long totalBytes = attachmentRepository.sumAttachmentBytes();
    return Map.of("totalBytes", totalBytes == null ? 0L : totalBytes);
  }

  @Transactional
  public Map<String, Object> attach(
      long ticketId, long actor, String fieldKey, MultipartFile file) {
    Map<String, Object> ticket = tickets.requireOwnedTicket(ticketId, actor);
    if (!Set.of("DRAFT", "REVISION_REQUESTED", "RECALLED").contains(ticket.get("status")))
      throw error("MSG-34", "Không thể đính kèm tệp ở trạng thái hiện tại", HttpStatus.CONFLICT);
    if (!Boolean.TRUE.equals(ticketRepository.hasPermission("TICKET_CREATE", actor)))
      throw error("MSG-30", "Thiếu quyền TICKET_CREATE", HttpStatus.FORBIDDEN);
    if (file == null || file.isEmpty())
      throw error("MSG-84", "Tệp tải lên bị trống", HttpStatus.BAD_REQUEST);
    List<Map<String, Object>> fields =
        attachmentRepository.findAttachmentFields(ticket.get("form_id"), fieldKey);
    if (fields.isEmpty() || !"FILE".equals(fields.getFirst().get("field_type")))
      throw error(
          "MSG-84", "fieldKey không trỏ tới trường FILE của mẫu đơn", HttpStatus.BAD_REQUEST);
    String original = Objects.toString(file.getOriginalFilename(), "");
    String name = Paths.get(original.replace('\\', '/')).getFileName().toString();
    int dot = name.lastIndexOf('.');
    String extension = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    Set<String> allowed = Set.of("pdf", "png", "jpg", "jpeg", "txt", "csv", "docx", "xlsx");
    if (!allowed.contains(extension) || !validFileSignature(extension, file))
      throw error(
          "MSG-84", "Định dạng hoặc nội dung tệp không được chấp nhận", HttpStatus.BAD_REQUEST);
    long maxBytes = 10L * 1024 * 1024;
    Object rules = decodeJson(mapper, fields.getFirst().get("validation_rules"));
    if (rules instanceof Map<?, ?> m) {
      long configuredMax = configuredMaxSizeMb(m.get("maxSizeMb"));
      if (configuredMax > 0) maxBytes = Math.min(configuredMax, 100L * 1024 * 1024);
      Set<String> configured = configuredExtensions(m.get("allowedExtensions"));
      if (!configured.isEmpty() && !configured.contains(extension))
        throw error("MSG-84", "Đuôi tệp không nằm trong cấu hình trường", HttpStatus.BAD_REQUEST);
    }
    if (file.getSize() > maxBytes)
      throw error(
          "MSG-84",
          "Tệp vượt dung lượng tối đa " + (maxBytes / 1024 / 1024) + " MiB",
          HttpStatus.BAD_REQUEST);
    String tenant = com.doan.sflow.tenancy.TenantContext.current();
    if (tenant == null) throw error("MSG-16", "Thiếu ngữ cảnh tenant", HttpStatus.UNAUTHORIZED);
    Path base =
        Path.of(System.getenv().getOrDefault("SFLOW_FILE_STORAGE_PATH", "/var/lib/sflow/files"))
            .toAbsolutePath()
            .normalize();
    Path folder = base.resolve(tenant).normalize();
    if (!folder.startsWith(base))
      throw error("MSG-58", "Đường dẫn lưu tệp không hợp lệ", HttpStatus.BAD_REQUEST);
    String stored = UUID.randomUUID() + "." + extension;
    Path target = folder.resolve(stored);
    try {
      Files.createDirectories(folder);
      Files.write(target, file.getBytes(), StandardOpenOption.CREATE_NEW);
      TicketAttachment attachment =
          TicketAttachment.builder()
              .ticketId(ticketId)
              .fileName(name)
              .filePath(tenant + "/" + stored)
              .uploadedBy(actor)
              .uploadedAt(OffsetDateTime.now())
              .fileSize(file.getSize())
              .fieldKey(fieldKey)
              .build();
      attachmentRepository.saveAndFlush(attachment);
      return Map.of(
          "id",
          Objects.requireNonNull(attachment.getId()),
          "fileName",
          name,
          "fileSize",
          file.getSize(),
          "fieldKey",
          fieldKey);
    } catch (IOException ex) {
      throw error("MSG-58", "Không thể lưu tệp đính kèm", HttpStatus.INTERNAL_SERVER_ERROR);
    } catch (RuntimeException ex) {
      try {
        Files.deleteIfExists(target);
      } catch (IOException ignored) {
      }
      throw ex;
    }
  }

  public byte[] attachment(long ticketId, long attachmentId, long actor) {
    tickets.get(ticketId, actor);
    TicketAttachment row = attachmentRepository.findById(attachmentId).orElse(null);
    if (row == null || row.getTicketId() != ticketId)
      throw error("MSG-32", "Không tìm thấy tệp đính kèm", HttpStatus.NOT_FOUND);
    return readAttachmentFile(row.getFilePath());
  }

  @Transactional
  public void deleteAttachment(long ticketId, long attachmentId, long actor) {
    Map<String, Object> t = tickets.requireOwnedTicket(ticketId, actor);
    if (!Set.of("DRAFT", "REVISION_REQUESTED", "RECALLED").contains(t.get("status")))
      throw error("MSG-34", "Không thể gỡ tệp ở trạng thái hiện tại", HttpStatus.CONFLICT);
    if (!Boolean.TRUE.equals(ticketRepository.hasPermission("TICKET_CREATE", actor)))
      throw error("MSG-30", "Thiếu quyền TICKET_CREATE", HttpStatus.FORBIDDEN);
    TicketAttachment row = attachmentRepository.findById(attachmentId).orElse(null);
    if (row == null || row.getTicketId() != ticketId)
      throw error("MSG-32", "Không tìm thấy tệp đính kèm", HttpStatus.NOT_FOUND);
    Path base =
        Path.of(System.getenv().getOrDefault("SFLOW_FILE_STORAGE_PATH", "/var/lib/sflow/files"))
            .toAbsolutePath()
            .normalize();
    Path file = base.resolve(Objects.toString(row.getFilePath(), "")).normalize();
    if (!file.startsWith(base)) throw error("MSG-32", "Không tìm thấy tệp", HttpStatus.NOT_FOUND);
    try {
      Files.deleteIfExists(file);
    } catch (IOException ex) {
      throw error("MSG-58", "Không thể gỡ tệp", HttpStatus.INTERNAL_SERVER_ERROR);
    }
    attachmentRepository.delete(row);
  }

  private byte[] readAttachmentFile(String path) {
    Path base =
        Path.of(System.getenv().getOrDefault("SFLOW_FILE_STORAGE_PATH", "/var/lib/sflow/files"))
            .toAbsolutePath()
            .normalize();
    Path file = base.resolve(Objects.toString(path, "")).normalize();
    if (!file.startsWith(base)) throw error("MSG-32", "Không tìm thấy tệp", HttpStatus.NOT_FOUND);
    try {
      return Files.readAllBytes(file);
    } catch (IOException ex) {
      throw error("MSG-32", "Không tìm thấy tệp", HttpStatus.NOT_FOUND);
    }
  }

  private boolean validFileSignature(String extension, MultipartFile file) {
    try {
      byte[] b = file.getBytes();
      if (extension.equals("pdf"))
        return b.length >= 5
            && new String(b, 0, 5, java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF-");
      if (extension.equals("png"))
        return b.length >= 8 && (b[0] & 255) == 137 && b[1] == 80 && b[2] == 78 && b[3] == 71;
      if (extension.equals("jpg") || extension.equals("jpeg"))
        return b.length >= 3 && (b[0] & 255) == 255 && (b[1] & 255) == 216 && (b[2] & 255) == 255;
      if (extension.equals("docx") || extension.equals("xlsx"))
        return b.length >= 4 && b[0] == 'P' && b[1] == 'K' && b[2] == 3 && b[3] == 4;
      if (extension.equals("txt") || extension.equals("csv")) {
        for (byte x : b) if (x == 0) return false;
        return true;
      }
      return false;
    } catch (IOException e) {
      return false;
    }
  }

  private long configuredMaxSizeMb(Object raw) {
    if (raw instanceof Number n) return n.longValue() * 1024 * 1024;
    if (raw instanceof String s) {
      try {
        long mb = Long.parseLong(s.trim());
        return mb > 0 ? mb * 1024 * 1024 : 0;
      } catch (NumberFormatException ignored) {
      }
    }
    return 0;
  }

  private Set<String> configuredExtensions(Object raw) {
    Set<String> result = new HashSet<>();
    if (raw instanceof List<?> list) {
      list.forEach(x -> addExtension(result, Objects.toString(x, "")));
    } else if (raw instanceof String s) {
      for (String part : s.split(",")) addExtension(result, part);
    }
    return result;
  }

  private void addExtension(Set<String> target, String raw) {
    String value = raw.trim().replaceFirst("^\\.", "").toLowerCase(Locale.ROOT);
    if (!value.isEmpty()) target.add(value);
  }
}
