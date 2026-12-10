package io.devatlas.platform;

public record ModuleDescriptor(String id, String name, String description, Availability availability) {
    public enum Availability { AVAILABLE, PLANNED }
}
