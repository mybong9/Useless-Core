package com.sorrowmist.uselesscore.api.component;

import appeng.api.stacks.GenericStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import com.sorrowmist.uselesscore.api.network.codec.CoreByteBufCodecs;
import com.sorrowmist.uselesscore.api.network.codec.CoreStreamCodec;

import java.util.ArrayList;
import java.util.List;

public record MultiblockRecoveryData(
        int version, long energy, List<GenericStack> contents, long automaticEnergyLimit) {
    private static final int LEGACY_DEFAULT_VERSION = 1;
    public static final int CURRENT_VERSION = 2;
    // DFU 6 optionalFieldOf treats malformed declared values as absent. Recovery must be all-or-nothing.
    public static final Codec<MultiblockRecoveryData> CODEC = CompoundTag.CODEC.comapFlatMap(
            MultiblockRecoveryData::decode, MultiblockRecoveryData::encode);
    public static final CoreStreamCodec<FriendlyByteBuf, MultiblockRecoveryData> STREAM_CODEC =
            CoreStreamCodec.composite(
                    CoreByteBufCodecs.VAR_INT, MultiblockRecoveryData::version,
                    CoreByteBufCodecs.VAR_LONG, MultiblockRecoveryData::energy,
                    com.sorrowmist.uselesscore.api.network.codec.CoreAeCodecs.GENERIC_STACK_STREAM
                            .apply(CoreByteBufCodecs.list()), MultiblockRecoveryData::contents,
                    CoreByteBufCodecs.VAR_LONG, MultiblockRecoveryData::automaticEnergyLimit,
                    MultiblockRecoveryData::new);

    private static DataResult<MultiblockRecoveryData> decode(CompoundTag tag) {
        for (String field : List.of("version", "energy", "automatic_energy_limit")) {
            if (tag.contains(field) && !integer(tag, field)) {
                return DataResult.error(() -> "Invalid recovery field: " + field);
            }
        }
        long version = tag.contains("version") ? tag.getLong("version") : LEGACY_DEFAULT_VERSION;
        if (version < LEGACY_DEFAULT_VERSION || version > CURRENT_VERSION) {
            return DataResult.error(() -> "Unsupported recovery version: " + version);
        }
        long energy = tag.getLong("energy");
        long limit = tag.contains("automatic_energy_limit") ? tag.getLong("automatic_energy_limit") : Long.MAX_VALUE;
        if (energy < 0 || limit < 0) return DataResult.error(() -> "Negative recovery energy or limit");
        List<GenericStack> contents = new ArrayList<>();
        if (tag.contains("contents")) {
            if (!(tag.get("contents") instanceof ListTag entries)) {
                return DataResult.error(() -> "Invalid recovery contents");
            }
            for (int i = 0; i < entries.size(); i++) {
                int index = i;
                CompoundTag entry = entries.getCompound(i);
                if (!integer(entry, "#") || entry.getLong("#") <= 0) {
                    return DataResult.error(() -> "Invalid recovery amount at index " + index);
                }
                GenericStack stack;
                try {
                    stack = GenericStack.readTag(entry);
                } catch (RuntimeException exception) {
                    return DataResult.error(() -> "Unreadable recovery stack at index " + index);
                }
                if (stack == null || stack.what() == null || stack.amount() <= 0) {
                    return DataResult.error(() -> "Invalid recovery stack at index " + index);
                }
                contents.add(stack);
            }
        }
        return DataResult.success(new MultiblockRecoveryData((int) version, energy, contents, limit));
    }

    private static boolean integer(CompoundTag tag, String key) {
        return switch (tag.getTagType(key)) {
            case Tag.TAG_BYTE, Tag.TAG_SHORT, Tag.TAG_INT, Tag.TAG_LONG -> true;
            default -> false;
        };
    }

    /** Same field names, widths and default omissions as the original v1/v2 codec. */
    private CompoundTag encode() {
        CompoundTag tag = new CompoundTag();
        if (version != LEGACY_DEFAULT_VERSION) tag.putInt("version", version);
        if (energy != 0) tag.putLong("energy", energy);
        if (!contents.isEmpty()) {
            ListTag entries = new ListTag();
            for (GenericStack stack : contents) entries.add(GenericStack.writeTag(stack));
            tag.put("contents", entries);
        }
        if (automaticEnergyLimit != Long.MAX_VALUE) tag.putLong("automatic_energy_limit", automaticEnergyLimit);
        return tag;
    }

    public MultiblockRecoveryData {
        energy = Math.max(0L, energy);
        contents = List.copyOf(contents == null ? List.of() : contents);
        automaticEnergyLimit = Math.max(0L, automaticEnergyLimit);
    }

    public MultiblockRecoveryData(int version, long energy, List<GenericStack> contents) {
        this(version, energy, contents, Long.MAX_VALUE);
    }

    public boolean isEmpty() {
        return energy <= 0L && contents.isEmpty() && automaticEnergyLimit == Long.MAX_VALUE;
    }
}
