package com.iflytek.skillhub.controller.cli;

import com.iflytek.skillhub.auth.rbac.PlatformPrincipal;
import com.iflytek.skillhub.controller.BaseApiController;
import com.iflytek.skillhub.domain.namespace.DefaultNamespaceMembershipService;
import com.iflytek.skillhub.domain.namespace.NamespaceRole;
import com.iflytek.skillhub.dto.ApiResponse;
import com.iflytek.skillhub.dto.ApiResponseFactory;
import com.iflytek.skillhub.dto.MyNamespaceResponse;
import com.iflytek.skillhub.dto.cli.CliMyNamespacesResponse;
import com.iflytek.skillhub.dto.cli.CliNamespaceItem;
import com.iflytek.skillhub.dto.cli.CliWhoAmIResponse;
import com.iflytek.skillhub.service.NamespacePortalQueryAppService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cli/v1/auth")
public class CliAuthController extends BaseApiController {

    private final NamespacePortalQueryAppService namespacePortalQueryAppService;
    private final DefaultNamespaceMembershipService defaultNamespaceMembershipService;

    public CliAuthController(ApiResponseFactory responseFactory,
                             NamespacePortalQueryAppService namespacePortalQueryAppService,
                             DefaultNamespaceMembershipService defaultNamespaceMembershipService) {
        super(responseFactory);
        this.namespacePortalQueryAppService = namespacePortalQueryAppService;
        this.defaultNamespaceMembershipService = defaultNamespaceMembershipService;
    }

    @GetMapping("/whoami")
    public ApiResponse<CliWhoAmIResponse> whoami(@AuthenticationPrincipal PlatformPrincipal principal) {
        return ok("response.success.read", new CliWhoAmIResponse(
                principal.userId(),
                principal.displayName(),
                principal.email()
        ));
    }

    @GetMapping("/namespaces")
    public ApiResponse<CliMyNamespacesResponse> myNamespaces(
            @RequestAttribute(value = "userNsRoles", required = false) Map<Long, NamespaceRole> userNsRoles) {
        List<MyNamespaceResponse> mine = namespacePortalQueryAppService.listMyNamespaces(userNsRoles);
        List<CliNamespaceItem> items = mine.stream()
                .map(ns -> new CliNamespaceItem(
                        ns.slug(),
                        ns.displayName(),
                        ns.currentUserRole() != null ? ns.currentUserRole().name() : null))
                .toList();
        String defaultNamespace = defaultNamespaceMembershipService.resolveDefaultSlug().orElse(null);
        return ok("response.success.read", new CliMyNamespacesResponse(defaultNamespace, items));
    }
}
