package tn.unishop.web.api;

import java.util.Map;

/** Réponse produite par un endpoint : code HTTP, corps (sérialisé en JSON) et en-têtes éventuels. */
public record ApiResponse(int status, Object body, Map<String, String> headers) {
    public static ApiResponse ok(Object body) { return new ApiResponse(200, body, Map.of()); }
    public static ApiResponse created(String location, Object body) { return new ApiResponse(201, body, Map.of("Location", location)); }
    public static ApiResponse noContent() { return new ApiResponse(204, null, Map.of()); }
    public static ApiResponse status(int status, Object body) { return new ApiResponse(status, body, Map.of()); }
}
