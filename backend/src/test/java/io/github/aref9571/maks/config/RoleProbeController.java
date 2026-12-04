package io.github.aref9571.maks.config;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class RoleProbeController {
    @GetMapping("/api/admin/test")
    String adminProbe() {
        return "admin";
    }

    @GetMapping("/api/test")
    String customerProbe() {
        return "customer";
    }
}
