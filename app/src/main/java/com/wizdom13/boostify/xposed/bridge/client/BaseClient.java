package com.wizdom13.boostify.xposed.bridge.client;

import com.wizdom13.boostify.xposed.bridge.BoostifyIIFace;

import java.util.concurrent.CompletableFuture;

public abstract class BaseClient {

    public abstract BoostifyIIFace getService();

    public abstract CompletableFuture<Boolean> connect();

    public abstract void tryReconnect();

}
