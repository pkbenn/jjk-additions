package com.jacob.jjk.registry;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.sorcery.SorcererData;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, JJKMod.MODID);

    /** All sorcerer progression for a player. Survives death. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<SorcererData>> SORCERER =
            ATTACHMENTS.register("sorcerer", () -> AttachmentType.serializable(SorcererData::new).copyOnDeath().build());

    private ModAttachments() {}
}
