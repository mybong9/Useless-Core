package com.sorrowmist.uselesscore.api.component;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

import java.util.Objects;

/** A missing component may use defaults. An unreadable component must keep its original payload. */
public record CoreComponentRead<T>(T value, String error) {
    static final String ROOT_TAG = "UselessCoreComponents";

    public CoreComponentRead {
        Objects.requireNonNull(error);
        if (value != null && !error.isEmpty()) throw new IllegalArgumentException("Partial component");
    }

    public static <T> CoreComponentRead<T> missing() {
        return new CoreComponentRead<>(null, "");
    }

    public static <T> CoreComponentRead<T> present(T value) {
        return new CoreComponentRead<>(Objects.requireNonNull(value), "");
    }

    public static <T> CoreComponentRead<T> invalid(String error) {
        if (error.isEmpty()) throw new IllegalArgumentException("Missing component error");
        return new CoreComponentRead<>(null, error);
    }

    public boolean isMissing() { return value == null && error.isEmpty(); }
    public boolean isInvalid() { return !error.isEmpty(); }
    public boolean isPresent() { return value != null; }

    static <T> CoreComponentRead<T> read(CompoundTag data, CoreDataComponentType<T> type) {
        if (data == null || !data.contains(ROOT_TAG)) return missing();
        String id = type.id().toString();
        if (!(data.get(ROOT_TAG) instanceof CompoundTag components)) {
            return invalid(id + ": Invalid component root");
        }
        Tag payload = components.get(id);
        if (payload == null) return missing();
        try {
            // A downstream codec may mutate nested tags. Never pass it the only saved copy.
            var parsed = type.persistentCodec().parse(NbtOps.INSTANCE, payload.copy());
            var value = parsed.result();
            if (value.isPresent()) return present(value.get());
            return invalid(id + ": " + parsed.error().map(e -> e.message()).orElse("Invalid component"));
        } catch (RuntimeException exception) {
            return invalid(id + ": " + exception.getClass().getSimpleName());
        }
    }
}
