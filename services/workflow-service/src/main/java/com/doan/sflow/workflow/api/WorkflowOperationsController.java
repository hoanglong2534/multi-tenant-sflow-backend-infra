package com.doan.sflow.workflow.api;

import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.workflow.service.WorkflowService;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
public class WorkflowOperationsController {
  private final WorkflowService service;

  public WorkflowOperationsController(WorkflowService service) {
    this.service = service;
  }

  @PostMapping("/api/workflows/{id}/activate")
  public ApiResponse<Map<String, Object>> activate(@PathVariable long id) {
    return ApiResponse.ok(service.setActive(id, true));
  }

  @PostMapping("/api/workflows/{id}/deactivate")
  public ApiResponse<Map<String, Object>> deactivate(@PathVariable long id) {
    return ApiResponse.ok(service.setActive(id, false));
  }

  @GetMapping("/api/workflows/{id}/steps")
  public ApiResponse<List<Map<String, Object>>> steps(@PathVariable long id) {
    return ApiResponse.ok(service.steps(id));
  }

  @GetMapping("/api/workflows/{id}/steps/{stepId}")
  public ApiResponse<Map<String, Object>> step(@PathVariable long id, @PathVariable long stepId) {
    return ApiResponse.ok(service.step(id, stepId));
  }
}
