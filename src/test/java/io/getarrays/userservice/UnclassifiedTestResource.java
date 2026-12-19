package io.getarrays.userservice;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UnclassifiedTestResource {

    @GetMapping("/test/security-default")
    public String securityDefault() {
        return "authenticated";
    }
}
