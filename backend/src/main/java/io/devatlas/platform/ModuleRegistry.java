package io.devatlas.platform;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import static io.devatlas.platform.ModuleDescriptor.Availability.AVAILABLE;
import static io.devatlas.platform.ModuleDescriptor.Availability.PLANNED;

@Component
public final class ModuleRegistry {
    @Value("${devatlas.capture.enabled:false}")
    private boolean captureEnabled;
    @Value("${devatlas.review.enabled:false}")
    private boolean reviewEnabled;

    public List<ModuleDescriptor> modules() {
        return List.of(
            new ModuleDescriptor("capture", "Website Capture", "Capture a website through the external screenshot worker.",
                captureEnabled ? AVAILABLE : PLANNED),
            new ModuleDescriptor("website-review", "Website Intelligence", "Evidence-based AI review of captured websites.",
                captureEnabled && reviewEnabled ? AVAILABLE : PLANNED),
            new ModuleDescriptor("job-center", "Job Center", "Track asynchronous tool runs and artifacts.", PLANNED)
        );
    }
}
