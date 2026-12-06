package com.inventory.saas.user;

import com.inventory.saas.common.ApiResponse;
import com.inventory.saas.user.dto.EmployeeDto;
import com.inventory.saas.user.dto.InviteEmployeeRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Tag(name = "Team & Employees", description = "Admin-only endpoints for managing company staff and role-based permissions")
@RestController
@RequestMapping("/api/employees")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @Operation(summary = "Get list of team members in current company (Admin only)")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public ResponseEntity<ApiResponse<List<EmployeeDto>>> getCompanyMembers() {
        return ResponseEntity.ok(ApiResponse.success(userService.getCompanyMembers()));
    }

    @Operation(summary = "Add or invite a staff member to current company (Admin only)")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ResponseEntity<ApiResponse<EmployeeDto>> addEmployee(@Valid @RequestBody InviteEmployeeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Staff member added successfully", userService.addEmployee(request)));
    }

    @Operation(summary = "Update role of a staff member (Admin only)")
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{membershipId}/role")
    public ResponseEntity<ApiResponse<EmployeeDto>> updateRole(
            @PathVariable UUID membershipId,
            @RequestBody Map<String, String> body) {
        String role = body.get("role");
        String reason = body.get("reason");
        return ResponseEntity.ok(ApiResponse.success("Role updated successfully", userService.updateRole(membershipId, role, reason)));
    }

    @Operation(summary = "Remove staff member from current company (Admin only)")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{membershipId}")
    public ResponseEntity<ApiResponse<Void>> removeEmployee(@PathVariable UUID membershipId) {
        userService.removeEmployee(membershipId);
        return ResponseEntity.ok(ApiResponse.success("Staff member removed successfully", null));
    }
}
