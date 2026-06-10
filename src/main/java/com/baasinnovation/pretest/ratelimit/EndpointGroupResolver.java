package com.baasinnovation.pretest.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;

@Component
public class EndpointGroupResolver {

	public boolean shouldBypass(HttpServletRequest request) {
		String path = request.getRequestURI();
		return path.equals("/api/health")
				|| path.equals("/swagger-ui.html")
				|| path.startsWith("/swagger-ui/")
				|| path.equals("/v3/api-docs")
				|| path.startsWith("/v3/api-docs/");
	}

	public EndpointGroup resolve(HttpServletRequest request) {
		String method = request.getMethod();
		String path = request.getRequestURI();

		if (HttpMethod.POST.matches(method) && path.equals("/api/auth/login")) {
			return EndpointGroup.AUTH_LOGIN;
		}
		if (HttpMethod.GET.matches(method) && (path.equals("/api/products") || path.startsWith("/api/products/"))) {
			return EndpointGroup.PRODUCT_READ;
		}
		if (isProductAdminWrite(method, path)) {
			return EndpointGroup.PRODUCT_ADMIN_WRITE;
		}
		if (HttpMethod.POST.matches(method) && path.equals("/api/orders")) {
			return EndpointGroup.ORDER_WRITE;
		}
		if (HttpMethod.GET.matches(method) && path.equals("/api/admin/product-audit-logs")) {
			return EndpointGroup.AUDIT_READ;
		}

		return EndpointGroup.DEFAULT_API;
	}

	private boolean isProductAdminWrite(String method, String path) {
		return (path.equals("/api/admin/products") || path.startsWith("/api/admin/products/"))
				&& (HttpMethod.POST.matches(method)
						|| HttpMethod.PATCH.matches(method)
						|| HttpMethod.DELETE.matches(method));
	}

}
