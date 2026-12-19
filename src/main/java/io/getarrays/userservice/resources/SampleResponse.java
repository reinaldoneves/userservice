package io.getarrays.userservice.resources;

import java.util.List;

public record SampleResponse(String message, String username, List<String> authorities) {
}
