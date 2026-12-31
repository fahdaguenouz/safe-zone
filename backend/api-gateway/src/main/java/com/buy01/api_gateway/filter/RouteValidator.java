package com.buy01.api_gateway.filter;

import org.springframework.http.HttpMethod;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;

import java.util.List;
import java.util.function.Predicate;

@Component
public class RouteValidator {

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    // "*" matches exactly one path segment, so these never cover more than intended
    private static final List<String> PUBLIC_POST = List.of("/auth/register", "/auth/login");
    private static final List<String> PUBLIC_GET = List.of(
            "/products", "/products/*",
            "/categories",
            "/api/media/*",
            "/users/*/public");

    // Matches "/products/*" but belongs to the logged-in seller
    private static final String MY_PRODUCTS = "/products/me";

    public Predicate<ServerHttpRequest> isSecured = request -> !isPublic(request);

    private static boolean isPublic(ServerHttpRequest request) {
        String path = request.getURI().getPath();
        if (HttpMethod.POST.equals(request.getMethod())) {
            return PUBLIC_POST.contains(path);
        }
        return HttpMethod.GET.equals(request.getMethod())
                && !MY_PRODUCTS.equals(path)
                && PUBLIC_GET.stream().anyMatch(pattern -> MATCHER.match(pattern, path));
    }
}
