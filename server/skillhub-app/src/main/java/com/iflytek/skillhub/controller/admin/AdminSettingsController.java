package com.iflytek.skillhub.controller.admin;

import com.iflytek.skillhub.auth.rbac.PlatformPrincipal;
import com.iflytek.skillhub.controller.BaseApiController;
import com.iflytek.skillhub.dto.ApiResponse;
import com.iflytek.skillhub.dto.ApiResponseFactory;
import com.iflytek.skillhub.dto.DefaultNamespaceBackfillResponse;
import com.iflytek.skillhub.dto.DefaultNamespaceSettingResponse;
import com.iflytek.skillhub.dto.NamespaceResponse;
import com.iflytek.skillhub.dto.UpdateDefaultNamespaceRequest;
import com.iflytek.skillhub.service.AdminSettingsAppService;
import com.iflytek.skillhub.service.AuditRequestContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Administrative endpoints for platform settings, currently exposing the
 * default namespace assigned to newly registered or approved users.
 */
@RestController
@RequestMapping("/api/v1/admin/settings/default-namespace")
public class AdminSettingsController extends BaseApiController {

    private final AdminSettingsAppService adminSettingsAppService;

    public AdminSettingsController(AdminSettingsAppService adminSettingsAppService,
                                   ApiResponseFactory responseFactory) {
        super(responseFactory);
        this.adminSettingsAppService = adminSettingsAppService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN')")
    public ApiResponse<DefaultNamespaceSettingResponse> getDefaultNamespace() {
        return ok("response.success.read", adminSettingsAppService.getDefaultNamespace());
    }

    @GetMapping("/eligible-namespaces")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN')")
    public ApiResponse<List<NamespaceResponse>> listEligibleNamespaces() {
        return ok("response.success.read", adminSettingsAppService.listEligibleNamespaces());
    }

    @PutMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN')")
    public ApiResponse<DefaultNamespaceSettingResponse> updateDefaultNamespace(
            @Valid @RequestBody UpdateDefaultNamespaceRequest request,
            @AuthenticationPrincipal PlatformPrincipal principal,
            HttpServletRequest httpRequest) {
        return ok("response.success.updated",
                adminSettingsAppService.updateDefaultNamespace(
                        request.slug(), principal.userId(), AuditRequestContext.from(httpRequest)));
    }

    @PostMapping("/backfill")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN')")
    public ApiResponse<DefaultNamespaceBackfillResponse> backfill(
            @AuthenticationPrincipal PlatformPrincipal principal,
            HttpServletRequest httpRequest) {
        DefaultNamespaceBackfillResponse result = adminSettingsAppService.backfill(
                principal.userId(), AuditRequestContext.from(httpRequest));
        return ok("response.admin.settings.backfilled", result,
                result.createdCount(), result.existingCount(), result.totalProcessed());
    }
}
