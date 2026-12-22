package com.doan.sflow.ticket.service;

import com.doan.sflow.domain.entity.*;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.response.PageMeta;
import com.doan.sflow.response.PageResult;
import com.doan.sflow.ticket.repository.NotificationContractRepository;
import com.doan.sflow.ticket.repository.TicketContractRepository;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationContractServiceImpl implements NotificationContractService {
  private final NotificationContractRepository notificationRepository;

  private final TicketContractRepository ticketRepository;

  public PageResult<Map<String, Object>> notifications(
      long actor, int page, int size, List<String> types, Boolean read) {
    if (page < 0 || size < 1 || size > 100)
      throw new BusinessException("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    List<String> allowed =
        List.of(
            "TICKET_ASSIGNED",
            "TICKET_APPROVED",
            "TICKET_REJECTED",
            "TICKET_REVISION",
            "TICKET_OVERDUE",
            "DELEGATION_RECEIVED",
            "ACCOUNT_CREATED",
            "INVOICE_CREATED",
            "REQUEST_DECIDED",
            "CONFIG_WARNING",
            "TICKET_CANCELLED");
    if (types != null && types.stream().anyMatch(type -> !allowed.contains(type)))
      throw new BusinessException("MSG-58", "Loại thông báo không hợp lệ", HttpStatus.BAD_REQUEST);
    var result = notificationRepository.findAll(
        NotificationContractRepository.forUser(actor, types, read),
        PageRequest.of(page, size, Sort.by("createdAt", "id").descending()));
    return PageResult.of(
        result.getContent().stream().map(row -> notificationView(row, true)).toList(),
        PageMeta.forPage(page, size, result.getTotalElements()).sort("createdAt,desc").build());
  }

  public long unreadCount(long actor) {
    return notificationRepository.countByUserIdAndIsReadFalse(actor);
  }

  @Transactional
  public Map<String, Object> markNotificationRead(long id, long actor) {
    Notification row = notificationRepository.findByIdAndUserId(id, actor)
        .orElseThrow(() -> new BusinessException("MSG-32", "Không tìm thấy thông báo", HttpStatus.NOT_FOUND));
    row.setIsRead(true);
    return notificationView(row, false);
  }

  private Map<String, Object> notificationView(Notification row, boolean showRevisionLink) {
    String link = null;
    if ("TICKET".equals(row.getReferenceType()) && row.getReferenceId() != null) {
      link = "/tickets/" + row.getReferenceId();
      if (showRevisionLink && "TICKET_REVISION".equals(row.getType())) link += "/revise";
    }
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("id", row.getId());
    result.put("type", row.getType());
    result.put("title", row.getTitle());
    result.put("content", row.getBody());
    result.put("link", link);
    result.put("isRead", row.getIsRead());
    result.put("createdAt", row.getCreatedAt());
    return result;
  }

  @Transactional
  public int markAllNotificationsRead(long actor) {
    return notificationRepository.markAllRead(actor);
  }

  public void notifyUser(long userId, String type, String title, long ticketId) {
    Ticket ticket = ticketRepository.findById(ticketId).orElse(null);
    String code = ticket == null || ticket.getTicketCode() == null ? "#" + ticketId : ticket.getTicketCode();
    String status = ticket == null ? "" : Objects.toString(ticket.getStatus(), "");
    String label =
        switch (status) {
          case "DRAFT" -> "đang là nháp";
          case "PENDING" -> "đang chờ xử lý";
          case "APPROVED" -> "đã được duyệt";
          case "REJECTED" -> "đã bị từ chối";
          case "REVISION_REQUESTED" -> "cần hiệu chỉnh";
          case "CANCELLED" -> "đã bị huỷ";
          case "RECALLED" -> "đã được thu hồi";
          default -> "đã thay đổi trạng thái";
        };
    String suffix = title == null || title.isBlank() ? "" : " — " + title;
    String message = "Đơn " + code + " " + label + suffix;
    notificationRepository.saveAndFlush(
        Notification.builder()
            .userId(userId)
            .type(type)
            .title(message)
            .body(message)
            .referenceType("TICKET")
            .referenceId(ticketId)
            .isRead(false)
            .createdAt(OffsetDateTime.now())
            .build());
  }
}
