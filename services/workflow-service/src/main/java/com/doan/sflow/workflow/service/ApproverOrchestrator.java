package com.doan.sflow.workflow.service;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.workflow.repository.ApproverRepository;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ApproverOrchestrator {
  private final ApproverRepository approvers;

  public List<Map<String, Object>> preview(Map<String, Object> request) {
    String type = Objects.toString(request.get("approverType"), "");
    List<Long> candidates = switch (type) {
      case "SPECIFIC_USER" -> single(number(request.get("approverUserId")));
      case "SPECIFIC_ROLE" -> {
        Long roleId = number(request.get("approverRoleId"));
        yield roleId == null ? List.of() : approvers.findRoleMembers(roleId);
      }
      case "DEPARTMENT_POOL" -> {
        Long departmentId = number(request.get("handlingDepartmentId"));
        yield departmentId == null ? List.of() : approvers
            .findByDepartment_IdAndStatus(departmentId, "ACTIVE")
            .stream().map(ApproverRepository.UserId::getId).toList();
      }
      case "DEPARTMENT_MANAGER" -> {
        Long requesterId = number(request.get("sampleRequesterId"));
        yield requesterId == null ? List.of() : single(approvers.findDepartmentManager(requesterId));
      }
      case "RANK_THRESHOLD" -> {
        Long rank = number(request.get("approverRankLevel"));
        yield rank == null ? List.of() : approvers
            .findByPosition_RankLevelLessThanEqualAndStatus(rank.intValue(), "ACTIVE")
            .stream().map(ApproverRepository.UserId::getId).toList();
      }
      default -> throw new BusinessException("MSG-58", "Loại người xử lý không hợp lệ", HttpStatus.BAD_REQUEST);
    };
    var ids = candidates.stream().filter(id -> id != null && id > 0).distinct().toList();
    return ids.isEmpty() ? List.of() : approvers.findActiveCandidates(ids);
  }

  private static List<Long> single(Long id) {
    return id == null ? List.of() : List.of(id);
  }

  private static Long number(Object value) {
    if (value == null) return null;
    if (value instanceof Number number) return number.longValue();
    try {
      return Long.valueOf(value.toString());
    } catch (NumberFormatException ex) {
      throw new BusinessException("MSG-58", "Giá trị số không hợp lệ", HttpStatus.BAD_REQUEST);
    }
  }
}
