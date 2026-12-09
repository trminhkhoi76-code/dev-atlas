package io.devatlas.platform;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class ModuleRegistryTest {
    @Test
    void moduleIdsAreUniqueAndUnimplementedModulesArePlanned() {
        var modules = new ModuleRegistry().modules();
        assertThat(modules).extracting(ModuleDescriptor::id)
            .containsExactly("capture", "website-review", "job-center")
            .doesNotHaveDuplicates();
        assertThat(modules).allMatch(m -> m.availability() == ModuleDescriptor.Availability.PLANNED);
    }
}
