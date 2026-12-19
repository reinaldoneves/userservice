package io.getarrays.userservice.resources;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@Slf4j
public class SampleResource {

    @GetMapping("/sample")
    public ResponseEntity<SampleResponse> getSample(Authentication authentication) {
        List<String> authorities = authentication.getAuthorities().stream()
                .map(authority -> authority.getAuthority())
                .toList();
        log.debug("Serving authenticated sample endpoint for {}", authentication.getName());
        return ResponseEntity.ok(new SampleResponse(
                "Authenticated request",
                authentication.getName(),
                authorities));
    }
}
