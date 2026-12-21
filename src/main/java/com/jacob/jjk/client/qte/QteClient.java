package com.jacob.jjk.client.qte;

import com.jacob.jjk.network.QteControlPayload;
import com.jacob.jjk.sorcery.Technique;
import net.minecraft.client.Minecraft;

/** Opens and closes the quick-time event screen when the server says so. */
public final class QteClient {
    public static void init() {
        QteControlPayload.clientHandler = QteClient::handle;
    }

    private static void handle(QteControlPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (p.action() == QteControlPayload.START) {
            Technique t = Technique.byId(p.technique());
            if (t != null) mc.setScreen(new QteScreen(t));
        } else if (mc.screen instanceof QteScreen screen) {
            screen.closeFromServer();
        }
    }

    private QteClient() {}
}
