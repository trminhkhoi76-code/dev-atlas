package io.devatlas.platform;

import java.util.List;
import org.springframework.stereotype.Component;
import static io.devatlas.platform.ModuleDescriptor.Availability.PLANNED;

@Component
public final class ModuleRegistry {
    private final List<ModuleDescriptor> modules = List.of(
        new ModuleDescriptor("capture", "Website Capture", "Capture a website through the external screenshot worker.", PLANNED),
        new ModuleDescriptor("website-review", "Website Intelligence", "Evidence-based AI review of captured websites.", PLANNED),
        new ModuleDescriptor("job-center", "Job Center", "Track asynchronous tool runs and artifacts.", PLANNED)
    );

    public List<ModuleDescriptor> modules() {
        return modules;
    }
}
