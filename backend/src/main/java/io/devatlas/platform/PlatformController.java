package io.devatlas.platform;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class PlatformController {
    private final ModuleRegistry registry;

    public PlatformController(ModuleRegistry registry) {
        this.registry = registry;
    }

    @GetMapping("/modules")
    public List<ModuleDescriptor> modules() {
        return registry.modules();
    }
}
