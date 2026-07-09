package com.iflytek.skillhub.controller.admin;

import com.iflytek.skillhub.auth.rbac.PlatformPrincipal;
import com.iflytek.skillhub.controller.BaseApiController;
import com.iflytek.skillhub.dto.ApiResponse;
import com.iflytek.skillhub.dto.ApiResponseFactory;
import com.iflytek.skillhub.dto.PublishReviewSettingResponse;
import com.iflytek.skillhub.dto.UpdatePublishReviewRequest;
import com.iflytek.skillhub.service.AdminSettingsAppService;
import com.iflytek.skillhub.service.AuditRequestContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrative endpoints for the member publish-review policy setting.
 *
 * <p>Controls whether ordinary namespace members must go through review when
 * publishing to team namespaces. The setting never affects {@code SUPER_ADMIN}
 * publishes or publishes to the {@code global} namespace.
 */
@RestController
@RequestMapping("/api/v1/admin/settings/publish-review")
public class AdminPublishReviewSettingsController extends BaseApiController {

    private final AdminSettingsAppService adminSettingsAppService;

    public AdminPublishReviewSettingsController(AdminSettingsAppService adminSettingsAppService,
                                                ApiResponseFactory responseFactory) {
        super(responseFactory);
        this.adminSettingsAppService = adminSettingsAppService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN')")
    public ApiResponse<PublishReviewSettingResponse> getPublishReviewSetting() {
        return ok("response.success.read", adminSettingsAppService.getPublishReviewSetting());
    }

    @PutMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN')")
    public ApiResponse<PublishReviewSettingResponse> updatePublishReviewSetting(
            @Valid @RequestBody UpdatePublishReviewRequest request,
            @AuthenticationPrincipal PlatformPrincipal principal,
            HttpServletRequest httpRequest) {
        return ok("response.success.updated",
                adminSettingsAppService.updatePublishReviewSetting(
                        request.reviewRequired(),
                        principal.userId(),
                        AuditRequestContext.from(httpRequest)));
    }
}
