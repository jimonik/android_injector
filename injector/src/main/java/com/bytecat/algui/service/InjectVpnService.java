package com.bytecat.algui.service;

import android.content.Intent;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;

import com.bytecat.algui.AlguiHacker.vpn_util.BytesParse;

import java.io.IOException;
import java.util.Objects;


public class InjectVpnService extends VpnService {
    public ParcelFileDescriptor descriptor;
    private Thread thread;
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        switch (Objects.requireNonNull(intent.getStringExtra("status"))) {
            case "start":
                setupVpn();
                break;
            case "stop":
                stopVpn();
                break;
        }
        return START_STICKY;
    }
    private synchronized void stopVpn() {
        try {
            if (descriptor != null) {
                descriptor.close();
            }
            if (thread != null) {
                thread.interrupt();
            }
        } catch (IOException ignored) {
        } finally {
            descriptor = null;
            stopSelf();
            onDestroy();
        }
    }
    private synchronized void setupVpn() {
        if (descriptor != null) return;
        try {
            descriptor = new Builder()
                    .addAddress("10.0.0.2", 32)
                    .addRoute("0.0.0.0", 0)
                    .addDnsServer("114.114.114.114")
                    .addDnsServer("8.8.8.8")
                    .addAllowedApplication(getPackageName())
                    .establish();
        } catch (Exception e) {
            throw new RuntimeException("VPN setup failed", e);
        }
        thread = new Thread(new BytesParse(this));
        thread.start();
    }
}