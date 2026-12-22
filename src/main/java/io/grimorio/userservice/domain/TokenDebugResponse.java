package io.grimorio.userservice.domain;

import java.util.Map;

public record TokenDebugResponse(
        Map<String, Object> header,
        Map<String, Object> claims,
        boolean tokenValid) {
}
