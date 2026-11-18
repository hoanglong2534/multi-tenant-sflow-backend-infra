package com.doan.sflow.org.api;

import com.doan.sflow.org.service.OrganizationService;
import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.response.PageMeta;
import java.net.URI;
import java.util.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class DepartmentPositionRoleController {
  private final OrganizationService service;

  public DepartmentPositionRoleController(OrganizationService service) {
    this.service = service;
  }

  @GetMapping("/api/departments")
  public ApiResponse<List<Map<String, Object>>> departments() {
    List<Map<String, Object>> rows = service.departmentTree();
    return ApiResponse.ok(
        rows,
        PageMeta.builder()
            .page(0)
            .size(rows.size())
            .totalElements(rows.size())
            .totalPages(rows.isEmpty() ? 0 : 1)
            .build());
  }

  @PostMapping("/api/departments")
  public ResponseEntity<ApiResponse<Map<String, Object>>> createDepartment(
      @RequestBody Map<String, Object> body) {
    Map<String, Object> result = service.createDepartment(body);
    return ResponseEntity.created(URI.create("/api/departments/" + result.get("id")))
        .body(ApiResponse.ok(result));
  }

  @GetMapping("/api/departments/{id}")
  public ApiResponse<Map<String, Object>> department(@PathVariable long id) {
    return ApiResponse.ok(service.department(id));
  }

  @PutMapping("/api/departments/{id}")
  public ApiResponse<Map<String, Object>> updateDepartment(
      @PathVariable long id, @RequestBody Map<String, Object> body) {
    return ApiResponse.ok(service.updateDepartment(id, body));
  }

  @DeleteMapping("/api/departments/{id}")
  public ApiResponse<Void> deleteDepartment(@PathVariable long id) {
    service.deleteDepartment(id);
    return ApiResponse.ok(null);
  }

  @GetMapping("/api/departments/{id}/members")
  public ApiResponse<List<Map<String, Object>>> members(@PathVariable long id) {
    return ApiResponse.ok(service.members(id));
  }

  @GetMapping("/api/users/anonymized")
  public ApiResponse<List<Map<String, Object>>> anonymizedUsers() {
    return ApiResponse.ok(service.anonymizedUsers());
  }

  @PostMapping("/api/users/{id}/roles")
  public ApiResponse<Map<String, Object>> assignRole(
      @PathVariable long id, @RequestBody Map<String, Object> body) {
    Object role = body.get("roleId");
    if (!(role instanceof Number n))
      throw new com.doan.sflow.exception.BusinessException(
          "MSG-58", "roleId là trường bắt buộc", org.springframework.http.HttpStatus.BAD_REQUEST);
    return ApiResponse.ok(service.assignRole(id, n.longValue()));
  }

  @DeleteMapping("/api/users/{id}/roles/{roleId}")
  public ApiResponse<Void> removeRole(@PathVariable long id, @PathVariable long roleId) {
    service.removeRole(id, roleId);
    return ApiResponse.ok(null);
  }
}
