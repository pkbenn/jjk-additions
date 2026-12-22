package com.jacob.jjk.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetwork {
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(SyncPayload.TYPE, SyncPayload.STREAM_CODEC, SyncPayload::handle);
        registrar.playToClient(SensePayload.TYPE, SensePayload.STREAM_CODEC, SensePayload::handle);
        registrar.playToClient(FxPayload.TYPE, FxPayload.STREAM_CODEC, FxPayload::handle);
        registrar.playToClient(DomainPayload.TYPE, DomainPayload.STREAM_CODEC, DomainPayload::handle);
        registrar.playToClient(RerollPayload.TYPE, RerollPayload.STREAM_CODEC, RerollPayload::handle);
        registrar.playToClient(QteControlPayload.TYPE, QteControlPayload.STREAM_CODEC, QteControlPayload::handle);
        registrar.playToServer(QtePayload.TYPE, QtePayload.STREAM_CODEC, QtePayload::handle);
        registrar.playToServer(ToolPayload.TYPE, ToolPayload.STREAM_CODEC, ToolPayload::handle);
        registrar.playToServer(com.jacob.jjk.protect.JoinProtection.LoadedPayload.TYPE, com.jacob.jjk.protect.JoinProtection.LoadedPayload.STREAM_CODEC, com.jacob.jjk.protect.JoinProtection.LoadedPayload::handle);
        registrar.playToServer(TechniquePayload.TYPE, TechniquePayload.STREAM_CODEC, TechniquePayload::handle);
    }

    private ModNetwork() {}
}
