package com.apexac.check;

import java.util.Locale;
import java.util.Objects;

/** Base metadata implementation for future checks; contains no detection logic. */
public abstract class AbstractCheck implements Check {
    private final String id;
    private final String name;
    private final CheckCategory category;
    private volatile boolean enabled;

    protected AbstractCheck(String id, String name, CheckCategory category) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Check id must not be blank");
        }
        if (!id.matches("[A-Za-z0-9._-]+")) {
            throw new IllegalArgumentException("Check id contains unsupported characters: " + id);
        }
        this.id = id.toLowerCase(Locale.ROOT);
        this.name = Objects.requireNonNull(name, "name").trim();
        if (this.name.isEmpty()) {
            throw new IllegalArgumentException("Check name must not be blank");
        }
        this.category = Objects.requireNonNull(category, "category");
    }

    @Override public final String id() { return id; }
    @Override public final String name() { return name; }
    @Override public final CheckCategory category() { return category; }
    @Override public final boolean isEnabled() { return enabled; }
    @Override public final void setEnabled(boolean enabled) { this.enabled = enabled; }
}
