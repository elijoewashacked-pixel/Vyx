package com.apexac.check;

import com.apexac.violation.CheckSignal;
import org.bukkit.Bukkit;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

/** Shared metadata and signal emission for real detection implementations. */
public abstract class AbstractDetectionCheck extends AbstractCheck implements DetectionCheck {
    private final Consumer<CheckSignal> signalSink;

    protected AbstractDetectionCheck(String id, String name, CheckCategory category,
                                     Consumer<CheckSignal> signalSink) {
        super(id, name, category);
        this.signalSink = Objects.requireNonNull(signalSink, "signalSink");
    }

    protected final void signal(UUID playerId, double confidence, double vl, String detail) {
        if (playerId == null || !isEnabled()) return;
        signalSink.accept(new CheckSignal(playerId, id(), name(), category().name(),
                Bukkit.getCurrentTick(), System.currentTimeMillis(), confidence, vl, detail));
    }
}
