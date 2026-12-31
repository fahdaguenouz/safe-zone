package com.buy01.api_gateway.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;

class RouteValidatorTests {

    private final RouteValidator validator = new RouteValidator();

    @ParameterizedTest
    @CsvSource({
            "POST,   /auth/login,              false",
            "POST,   /auth/register,           false",
            "GET,    /products,                false",
            "GET,    /products/123,            false",
            "GET,    /api/media/123,           false",
            "GET,    /users/123/public,        false",
            "GET,    /categories,              false",
            "GET,    /products/me,             true",
            "POST,   /products,                true",
            "DELETE, /products/123,            true",
            "POST,   /categories,              true",
            "DELETE, /api/media/123,           true",
            "POST,   /api/media/upload,        true",
            "GET,    /users/123,               true",
            "GET,    /users/products,          true",
            "PUT,    /products/123,            true",
            "PATCH,  /users/123,               true",
            "DELETE, /users/123,               true",
    })
    void needsToken(String method, String path, boolean expected) {
        var request = MockServerHttpRequest.method(HttpMethod.valueOf(method), path).build();
        assertEquals(expected, validator.isSecured.test(request));
    }
}
