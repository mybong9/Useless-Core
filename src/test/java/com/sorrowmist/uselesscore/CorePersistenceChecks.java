package com.sorrowmist.uselesscore;

import com.mojang.serialization.Codec;
import com.sorrowmist.uselesscore.api.component.CoreDataComponentType;
import com.sorrowmist.uselesscore.api.component.CoreEntityComponents;
import com.sorrowmist.uselesscore.api.component.ExternalInventoryReference;
import com.sorrowmist.uselesscore.api.component.MultiblockRecoveryData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/** Standalone NBT checks on the mapped Forge + AE2 classpath. No world or server required. */
public final class CorePersistenceChecks {
    public static void main(String[] args) {
        externalReference();
        recovery();
        System.out.println("Useless Core persistence checks passed");
    }

    private static void externalReference() {
        var type = type("external_inventory_reference", ExternalInventoryReference.CODEC);
        var data = new CompoundTag();
        check(CoreEntityComponents.read(data, type).isMissing() && data.isEmpty(), "Absent data stays absent");
        data.putString("UselessCoreComponents", "wrong type");
        check(CoreEntityComponents.read(data, type).isInvalid(), "Malformed root was treated as absent");
        var root = new CompoundTag();
        data.put("UselessCoreComponents", root);
        var entry = new CompoundTag();
        root.put(type.id().toString(), entry);
        var id = UUID.randomUUID();
        entry.putUUID("id", id);
        entry.putString("kind", "unknown_in_this_version");
        var original = data.copy();
        var bad = CoreEntityComponents.read(data, type);
        check(bad.isInvalid() && bad.value() == null && !bad.error().isBlank(), "Unknown kind must fail");
        check(data.equals(original), "Original NBT must survive an error");
        entry.putString("kind", "pattern_assembly");
        var valid = CoreEntityComponents.read(data, type);
        check(valid.isPresent() && valid.value().id().equals(id), "Reference must keep its UUID");
        entry.putIntArray("id", new int[3]);
        check(CoreEntityComponents.read(data, type).isInvalid(), "Short UUID must not trigger new storage");
    }

    private static void recovery() {
        var type = type("multiblock_recovery_data", MultiblockRecoveryData.CODEC);
        var data = new CompoundTag();
        var root = new CompoundTag();
        var saved = new CompoundTag();
        data.put("UselessCoreComponents", root);
        root.put(type.id().toString(), saved);
        saved.putLong("energy", 125L);
        var legacy = CoreEntityComponents.read(data, type).value();
        check(legacy.version() == 1 && legacy.energy() == 125L && legacy.automaticEnergyLimit() == Long.MAX_VALUE,
                "Legacy defaults changed");
        saved.putInt("version", 2);
        saved.putLong("automatic_energy_limit", 42L);
        var current = CoreEntityComponents.read(data, type).value();
        check(type.persistentCodec().encodeStart(NbtOps.INSTANCE, current).result().orElseThrow().equals(saved),
                "Version 2 must round-trip");
        saved.putString("contents", "wrong type");
        check(CoreEntityComponents.read(data, type).isInvalid(), "Declared contents must not default to empty");
        var entries = new ListTag();
        entries.add(new CompoundTag());
        saved.put("contents", entries);
        var original = data.copy();
        check(CoreEntityComponents.read(data, type).isInvalid() && data.equals(original), "Invalid recovery item lost");
        entries.getCompound(0).putLong("#", 1);
        check(CoreEntityComponents.read(data, type).isInvalid(), "Unresolved stack must reject the whole recovery");
        saved.remove("contents");
        saved.putInt("version", MultiblockRecoveryData.CURRENT_VERSION + 1);
        check(CoreEntityComponents.read(data, type).isInvalid(), "Unknown version must not be consumed");
    }

    private static <T> CoreDataComponentType<T> type(String id, Codec<T> codec) {
        return CoreDataComponentType.<T>builder(new ResourceLocation("useless_mod", id)).persistent(codec).build();
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
