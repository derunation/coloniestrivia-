package com.derunation.coloniestrivia.network;

import java.util.function.Consumer;

/**
 * Common-side relay for client-bound (S2C) payloads. A dedicated server keeps the no-op handler;
 * the physical client replaces it during ClientBootstrap without any common class importing a
 * client-only class.
 */
public final class ClientMessageRouter {
    private static Consumer<Object> handler = ignored -> {
    };

    private ClientMessageRouter() {
    }

    public static void setHandler(Consumer<Object> clientHandler) {
        handler = clientHandler == null ? ignored -> {
        } : clientHandler;
    }

    public static void dispatch(Object message) {
        handler.accept(message);
    }
}
